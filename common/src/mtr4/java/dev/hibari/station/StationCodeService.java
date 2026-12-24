package dev.hibari.station;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import org.mtr.core.data.Data;
import org.mtr.core.data.Route;
import org.mtr.core.data.Station;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/** MTR 4 route/station checks use its live runtime table when available; data is always stored per dimension. */
public final class StationCodeService {
	private final Map<UUID, UpdateWindow> updates = new ConcurrentHashMap<>();
	private final Map<UUID, UpdateWindow> batches = new ConcurrentHashMap<>();
	private final Map<UUID, UpdateWindow> branches = new ConcurrentHashMap<>();
	private final Set<ResourceKey<Level>> dirtyLevels = new HashSet<>();

	static boolean canEdit(ServerPlayer player) {
		if (player.isRemoved()) return false;
		final GameType mode = player.gameMode.getGameModeForPlayer();
		return mode == GameType.CREATIVE || mode == GameType.SURVIVAL;
	}

	public boolean allowUpdate(UUID player) {
		return updates.computeIfAbsent(player, id -> new UpdateWindow(32)).allow(System.nanoTime());
	}

	public boolean allowBatch(UUID player) {
		return batches.computeIfAbsent(player, id -> new UpdateWindow(2)).allow(System.nanoTime());
	}

	public boolean allowBranch(UUID player) {
		return branches.computeIfAbsent(player, id -> new UpdateWindow(4)).allow(System.nanoTime());
	}

	public void forget(UUID player) {
		branches.remove(player);
		updates.remove(player);
		batches.remove(player);
	}

	public void clear() {
		branches.clear();
		updates.clear();
		batches.clear();
		dirtyLevels.clear();
	}

	public boolean updateExpress(ServerPlayer player, ExpressEdit edit) {
		if (!canEdit(player)) return false;
		final ServerLevel level = player.serverLevel();
		final Data data = TransitServerData.data(level);
		if (data != null && route(data, edit.routeId()) == null) return false;
		StationCodes.get(level).setExpress(edit.routeId(), edit.express());
		markDirty(level);
		return true;
	}

	public boolean updateBranch(ServerPlayer player, BranchEdit edit) {
		if (!canEdit(player) || !edit.key().valid()
				|| edit.main() != null && !edit.key().contains(edit.main())) return false;
		final ServerLevel level = player.serverLevel();
		final Data data = TransitServerData.data(level);
		if (data != null) {
			final Route route = route(data, edit.routeId());
			if (route == null || route.getColor() != edit.key().color()) return false;
			final Map<Long, Station> stations = platformStations(data);
			final var fork = BranchTopology.find(route, data.routes, stations, false,
					StationCodes.get(level)::isExpress);
			if (fork == null || !fork.editable() || !fork.key().equals(edit.key())) return false;
		}
		StationCodes.get(level).setBranch(edit.key(), edit.main());
		markDirty(level);
		return true;
	}

	public void updateBatch(ServerPlayer player, long routeId, int color, Map<Long, String> changes) {
		if (!canEdit(player) || changes.isEmpty() || changes.size() > StationCodeEdit.MAX_BATCH_ENTRIES) return;
		final ServerLevel level = player.serverLevel();
		final Data data = TransitServerData.data(level);
		if (data != null) {
			final Route route = route(data, routeId);
			if (route == null || route.getColor() != color) return;
			final Map<Long, Station> stations = platformStations(data);
			final Set<Long> served = new HashSet<>();
			for (final var entry : route.getRoutePlatforms()) {
				final Station station = platformStation(entry, stations);
				if (station != null) served.add(station.getId());
			}
			if (!served.containsAll(changes.keySet())) return;
		}
		final StationCodes codes = StationCodes.get(level);
		changes.forEach((stationId, value) -> codes.setStationNumber(stationId, color, value));
		markDirty(level);
	}

	public void update(ServerPlayer player, boolean station, long id, int color, String value) {
		if (!canEdit(player)) return;
		final ServerLevel level = player.serverLevel();
		final StationCodes codes = StationCodes.get(level);
		final Data data = TransitServerData.data(level);
		if (station) {
			if (data != null) {
				final Station target = station(data, id);
				if (target == null || !serves(data, target, color)) return;
			}
			codes.setStationNumber(id, color, value);
		} else {
			if (data != null) {
				final Route target = route(data, id);
				if (target == null || target.getColor() != color) return;
			}
			codes.rememberRouteColor(id, color);
			codes.setLineCode(color, value);
		}
		markDirty(level);
	}

	/** Called only after the client confirms no remaining route uses the old color. */
	public boolean migrateColor(ServerPlayer player, int oldColor, int newColor) {
		if (!canEdit(player) || oldColor == newColor) return false;
		final ServerLevel level = player.serverLevel();
		StationCodes.get(level).moveColor(oldColor, newColor);
		markDirty(level);
		return true;
	}

	public CompoundTag snapshot(ServerLevel level) {
		return StationCodes.get(level).displaySnapshot();
	}

	private static Route route(Data data, long routeId) {
		for (final Route route : data.routes) if (route.getId() == routeId) return route;
		return null;
	}

	private static Station station(Data data, long stationId) {
		for (final Station station : data.stations) if (station.getId() == stationId) return station;
		return null;
	}

	public static boolean routeExists(ServerLevel level, long routeId) {
		final Data data = TransitServerData.data(level);
		return data == null || route(data, routeId) != null;
	}

	private static boolean serves(Data data, Station target, int color) {
		for (final Route route : data.routes) {
			if (route.getColor() != color) continue;
			for (final var entry : route.getRoutePlatforms()) {
				final var platform = entry.getPlatform();
				if (platform != null && platform.area != null && platform.area.getId() == target.getId()) return true;
			}
		}
		return false;
	}

	private static Map<Long, Station> platformStations(Data data) {
		final Map<Long, Station> stations = new java.util.HashMap<>();
		for (final var platform : data.platforms) {
			if (platform.area != null) stations.put(platform.getId(), platform.area);
		}
		return stations;
	}

	private static Station platformStation(org.mtr.core.data.RoutePlatformData entry, Map<Long, Station> stations) {
		final var platform = entry.getPlatform();
		if (platform == null) return null;
		final Station station = stations.get(platform.getId());
		return station != null ? station : platform.area;
	}

	public void markDirty(ServerLevel level) {
		dirtyLevels.add(level.dimension());
	}

	public void flush(MinecraftServer server, BiConsumer<ServerPlayer, CompoundTag> send) {
		for (final ResourceKey<Level> dimension : dirtyLevels) {
			final ServerLevel level = server.getLevel(dimension);
			if (level != null && !level.players().isEmpty()) {
				final CompoundTag snapshot = StationCodes.get(level).displaySnapshot();
				level.players().forEach(player -> send.accept(player, snapshot));
			}
		}
		dirtyLevels.clear();
	}

	private static final class UpdateWindow {
		private final int limit;
		private long started;
		private int count;

		private UpdateWindow(int limit) {
			this.limit = limit;
		}

		private synchronized boolean allow(long now) {
			if (now - started >= 1_000_000_000L) {
				started = now;
				count = 0;
			}
			return ++count <= limit;
		}
	}
}
