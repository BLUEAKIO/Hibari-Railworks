package dev.hibari.client.render;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.station.BranchTopology;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

import java.lang.ref.WeakReference;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.RandomAccess;
import java.util.function.Function;

final class PsdDisplayCache<Key, Value> {
	// Match YMTR's TileEntityRouteBase: use the data cache sync time, not a periodic route scan.
	// The slow fallback covers in-place edits by other mods which do not call DataCache.sync().
	private static final long FALLBACK_MS = 60_000;
	private static final Revisions REVISIONS = new Revisions();
	private static long checkedFrame = -1;
	private static long checkedDataRevision = -1;
	private static WeakReference<Level> world = new WeakReference<>(null);
	private final Map<Key, Entry<Value>> entries = new LinkedHashMap<>(16, 0.75F, true);
	private final Scope scope;
	private final int capacity;
	private final Function<Key, Value> build;
	private long loadedGeneration = -1;

	PsdDisplayCache(int capacity, Function<Key, Value> build) {
		this(Scope.SIGNS, capacity, build);
	}

	PsdDisplayCache(Scope scope, int capacity, Function<Key, Value> build) {
		this.scope = scope;
		this.capacity = capacity;
		this.build = build;
	}

	// Immutable route lists participate in record keys queried once per visible panel.
	// Cache their content hash, retaining structural equality even for hash collisions.
	static <T> List<T> stops(List<T> values) {
		return values.isEmpty() ? List.of() : new Stops<>(values);
	}

	private static final class Stops<T> extends AbstractList<T> implements RandomAccess {
		private final List<T> values;
		private final int hash;

		Stops(List<T> stops) {
			values = List.copyOf(stops);
			hash = values.hashCode();
		}

		@Override public T get(int index) { return values.get(index); }
		@Override public int size() { return values.size(); }
		@Override public int hashCode() { return hash; }
	}

	// An index only depends on YMTR. Sign text can also depend on resources, and only
	// Guangzhou and Tokyu read Hibari line codes / station numbers when building their specs.
	enum Scope { ROUTES, SIGNS, NUMBERED_SIGNS }

	static final class Revisions {
		private long routes, signs;
		private long checkedAt;

		void update(long now, boolean networkChanged) {
			if (networkChanged || now < checkedAt || now - checkedAt >= FALLBACK_MS) {
				invalidateRoutes();
				checkedAt = now;
			}
		}

		void invalidateRoutes() {
			routes++;
			invalidateSigns();
		}

		void invalidateSigns() {
			signs++;
		}

		long generation(Scope scope) {
			return switch (scope) {
				case ROUTES -> routes;
				case SIGNS, NUMBERED_SIGNS -> signs;
			};
		}
	}

	static void invalidate() {
		REVISIONS.invalidateRoutes();
		checkedFrame = -1;
	}

	static void reloadSigns() {
		REVISIONS.invalidateSigns();
		checkedFrame = -1;
	}

	private static void refreshIfNeeded() {
		long frame = PsdClientResources.frame();
		if (checkedFrame == frame) return;
		checkedFrame = frame;
		Level level = Minecraft.getInstance().level;
		boolean changedWorld = world.get() != level;
		if (changedWorld) world = new WeakReference<>(level);
		long dataRevision = PsdClientResources.dataRevision();
		boolean changedData = dataRevision != checkedDataRevision;
		checkedDataRevision = dataRevision;
		REVISIONS.update(System.currentTimeMillis(), changedWorld || changedData);
	}

	private record Entry<V>(V value, Reads reads) { }
	private record StationColor(long stationId, int color) { }

	// Specs and stop lists are built synchronously on the client thread. A parent references
	// the child's reads even on a cache hit, without copying a route per six-panel segment.
	private static Reads collecting;

	private static final class Reads {
		private final Map<Integer, String> lines = new HashMap<>();
		private final Map<StationColor, String> stations = new HashMap<>();
		private final List<Reads> children = new ArrayList<>();
		private int lineRevision = StationCodeClient.codes().lineRevision();
		private int stationRevision = StationCodeClient.codes().stationRevision();
		private int branchRevision = StationCodeClient.codes().branchRevision();
		private int expressRevision = StationCodeClient.codes().expressRevision();
		private Map<Long, Boolean> services;
		private BranchTopology.Key fork;
		private Long main;

		boolean current() {
			var codes = StationCodeClient.codes();
			if (lineRevision == codes.lineRevision() && stationRevision == codes.stationRevision()
					&& branchRevision == codes.branchRevision() && expressRevision == codes.expressRevision()) return true;
			if (services != null && expressRevision != codes.expressRevision()) {
				for (var service : services.entrySet()) {
					if (service.getValue() != codes.isExpress(service.getKey())) return false;
				}
			}
			if (fork != null && !java.util.Objects.equals(main, codes.mainArm(fork))) return false;
			if (lineRevision != codes.lineRevision()) {
				for (var line : lines.entrySet()) {
					if (!line.getValue().equals(codes.lineCode(line.getKey()))) return false;
				}
			}
			if (stationRevision != codes.stationRevision()) {
				for (var station : stations.entrySet()) {
					StationColor key = station.getKey();
					if (!station.getValue().equals(codes.stationNumber(key.stationId(), key.color()))) return false;
				}
			}
			for (Reads child : children) if (!child.current()) return false;
			lineRevision = codes.lineRevision();
			stationRevision = codes.stationRevision();
			branchRevision = codes.branchRevision();
			expressRevision = codes.expressRevision();
			return true;
		}
	}

	// Each branch match depends on just one fork. Its parent sign inherits this read on cache hits too.
	static Long mainArm(BranchTopology.Key key) {
		Long value = StationCodeClient.codes().mainArm(key);
		if (collecting != null) {
			collecting.fork = key;
			collecting.main = value;
		}
		return value;
	}

	static boolean isExpress(long routeId) {
		boolean value = StationCodeClient.codes().isExpress(routeId);
		if (collecting != null) {
			if (collecting.services == null) collecting.services = new HashMap<>();
			collecting.services.put(routeId, value);
		}
		return value;
	}

	static String lineCode(int color) {
		String value = StationCodeClient.lineCode(color);
		if (collecting != null) collecting.lines.put(color, value);
		return value;
	}

	static String stationNumber(long stationId, int color) {
		String value = StationCodeClient.stationNumber(stationId, color);
		if (collecting != null) collecting.stations.put(new StationColor(stationId, color), value);
		return value;
	}

	void clear() {
		entries.clear();
	}

	Value get(Key key) {
		refreshIfNeeded();
		return get(key, REVISIONS);
	}

	Value get(Key key, Revisions revisions) {
		long generation = revisions.generation(scope);
		if (loadedGeneration != generation) {
			entries.clear();
			loadedGeneration = generation;
		}
		Entry<Value> entry = entries.get(key);
		if (entry == null || entry.reads != null && !entry.reads.current()) {
			Reads parent = collecting;
			Reads reads = scope == Scope.NUMBERED_SIGNS ? new Reads() : null;
			try {
				collecting = reads;
				entry = new Entry<>(build.apply(key), reads);
			} finally {
				collecting = parent;
			}
			entries.put(key, entry);
			if (entries.size() > capacity) entries.remove(entries.keySet().iterator().next());
		}
		if (collecting != null && entry.reads != null) collecting.children.add(entry.reads);
		return entry.value;
	}
}
