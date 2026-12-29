package dev.hibari.station;

import mtr.data.RailwayData;
import mtr.data.Route;
import mtr.data.Station;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/** Both loaders validate edits on the server and publish one snapshot per changed dimension per tick. */
public final class StationCodeService {
	private final Map<UUID, UpdateWindow> updates = new ConcurrentHashMap<>();
	private final Map<UUID, UpdateWindow> batches = new ConcurrentHashMap<>();
	private final Map<UUID, UpdateWindow> branches = new ConcurrentHashMap<>();
	private final Set<ResourceKey<Level>> dirtyLevels = new HashSet<>();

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
		if (player.isRemoved() || RailwayData.hasNoPermission(player)) return false;
		//? if <1.20 {
		/*
		ServerLevel level = player.getLevel();
		*/
		//? } else {
		ServerLevel level = player.serverLevel();
		//? }
		RailwayData railway = RailwayData.getInstance(level);
		if (railway == null || railway.routes.stream().noneMatch(r -> r.id == edit.routeId())) return false;
		StationCodes.get(level).setExpress(edit.routeId(), edit.express());
		markDirty(level);
		return true;
	}

	public boolean updateBranch(ServerPlayer player, BranchEdit edit) {
		if (player.isRemoved() || RailwayData.hasNoPermission(player)
				|| edit.main() != null && !edit.key().contains(edit.main())) return false;
		//? if <1.20 {
		/*
		ServerLevel level = player.getLevel();
		*/
		//? } else {
		ServerLevel level = player.serverLevel();
		//? }
		RailwayData railway = RailwayData.getInstance(level);
		if (railway == null) return false;
		Route route = railway.routes.stream().filter(r -> r.id == edit.routeId()).findFirst().orElse(null);
		if (route == null || route.color != edit.key().color()) return false;
		var codes = StationCodes.get(level);
		var fork = BranchTopology.find(route, railway.routes, railway.dataCache.platformIdToStation, false, codes::isExpress);
		if (fork == null || !fork.editable() || !fork.key().equals(edit.key())) return false;
		codes.setBranch(fork.key(), edit.main());
		markDirty(level);
		return true;
	}

	public void updateBatch(ServerPlayer player, long routeId, int color, Map<Long, String> changes) {
		if (player.isRemoved() || RailwayData.hasNoPermission(player)) return;
		//? if <1.20 {
		/*
		final ServerLevel level = player.getLevel();
		*/
		//? } else {
		final ServerLevel level = player.serverLevel();
		//? }
		final RailwayData railway = RailwayData.getInstance(level);
		if (railway == null) return;
		final Route route = railway.routes.stream().filter(entry -> entry.id == routeId && entry.color == color).findFirst().orElse(null);
		if (route == null) return;
		final Set<Long> stationIds = new HashSet<>();
		for (final var platform : route.platformIds) {
			final Station station = railway.dataCache.platformIdToStation.get(platform.platformId);
			if (station != null) stationIds.add(station.id);
		}
		if (!stationIds.containsAll(changes.keySet())) return;
		final StationCodes codes = StationCodes.get(level);
		changes.forEach((stationId, value) -> codes.setStationNumber(stationId, color, value));
		markDirty(level);
	}

	public void update(ServerPlayer player, boolean station, long id, int color, String value) {
		if (player.isRemoved() || RailwayData.hasNoPermission(player)) return;
		//? if <1.20 {
		/*
		final ServerLevel level = player.getLevel();
		*/
		//? } else {
		final ServerLevel level = player.serverLevel();
		//? }
		final RailwayData railway = RailwayData.getInstance(level);
		if (railway == null) return;
		if (station) {
			final Station target = railway.stations.stream().filter(entry -> entry.id == id).findFirst().orElse(null);
			if (target == null || railway.routes.stream().noneMatch(route -> route.color == color && serves(route, target, railway))) return;
			StationCodes.get(level).setStationNumber(id, color, value);
		} else {
			final Route target = railway.routes.stream().filter(entry -> entry.id == id).findFirst().orElse(null);
			if (target == null || target.color != color) return;
			final StationCodes codes = StationCodes.get(level);
			final Integer previousColor = codes.previousRouteColor(id);
			if (previousColor != null && previousColor != color
					&& railway.routes.stream().noneMatch(route -> route.color == previousColor)) {
				codes.moveColor(previousColor, color);
			}
			codes.rememberRouteColor(id, color);
			codes.setLineCode(color, value);
		}
		markDirty(level);
	}

	private static boolean serves(Route route, Station station, RailwayData railway) {
		return route.platformIds.stream().anyMatch(platform -> {
			final Station found = railway.dataCache.platformIdToStation.get(platform.platformId);
			return found != null && found.id == station.id;
		});
	}

	public CompoundTag snapshot(ServerLevel level) {
		final StationCodes codes = StationCodes.get(level);
		final RailwayData railway = RailwayData.getInstance(level);
		if (railway != null) railway.routes.forEach(route -> codes.rememberRouteColorIfAbsent(route.id, route.color));
		return codes.displaySnapshot();
	}

	public void markDirty(ServerLevel level) {
		dirtyLevels.add(level.dimension());
	}

	public void flush(MinecraftServer server, BiConsumer<ServerPlayer, CompoundTag> send) {
		for (final var dimension : dirtyLevels) {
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
