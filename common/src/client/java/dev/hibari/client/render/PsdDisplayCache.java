package dev.hibari.client.render;

import dev.hibari.client.network.StationCodeClient;
import mtr.client.ClientData;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

final class PsdDisplayCache<Key, Value> {
	private static long generation;
	private final Map<Key, Value> entries = new LinkedHashMap<>(16, 0.75F, true);
	private final int capacity;
	private final long lifetime;
	private final Function<Key, Value> build;
	private WeakReference<Level> world = new WeakReference<>(null);
	private long checkedAt;
	private long loadedGeneration = -1;
	private int codeRevision;

	PsdDisplayCache(int capacity, Function<Key, Value> build) {
		this(capacity, 1000, build);
	}

	PsdDisplayCache(int capacity, long lifetime, Function<Key, Value> build) {
		this.capacity = capacity;
		this.lifetime = lifetime;
		this.build = build;
	}

	static void invalidate() {
		generation++;
	}

	Value get(Key key) {
		Level level = Minecraft.getInstance().level;
		long now = System.currentTimeMillis();
		int revision = StationCodeClient.revision();
		if (loadedGeneration != generation || world.get() != level || revision != codeRevision
				|| now < checkedAt || now - checkedAt >= lifetime || ClientData.DATA_CACHE.needsRefresh(checkedAt)) {
			entries.clear();
			world = new WeakReference<>(level);
			checkedAt = now;
			loadedGeneration = generation;
			codeRevision = revision;
		}
		Value value = entries.get(key);
		if (value != null || entries.containsKey(key)) return value;
		value = build.apply(key);
		if (entries.size() >= capacity) entries.remove(entries.keySet().iterator().next());
		entries.put(key, value);
		return value;
	}
}
