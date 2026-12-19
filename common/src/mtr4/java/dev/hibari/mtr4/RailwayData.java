package dev.hibari.mtr4;

import java.util.*;
import dev.hibari.station.StationCodes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.mtr.core.operation.ListDataResponse;
import org.mtr.core.serializer.*;
import org.mtr.core.servlet.OperationProcessor;
import org.mtr.core.tool.Utilities;
import org.mtr.mod.Init;

/** One outstanding simulator request per active dimension. Never read simulator collections on the game thread. */
public final class RailwayData {
	private static final Map<ServerLevel, Pending> LEVELS = new WeakHashMap<>();
	private static final SerializedDataBase REQUEST = new SerializedDataBase() {
		public void updateData(ReaderBase reader) {}
		public void serializeData(WriterBase writer) {}
	};
	private static final class Pending {
		RailwayData data;
		long retry, generation;
		boolean loading;
		final List<Runnable> edits = new ArrayList<>();
	}
	public final DataCache dataCache;
	public final Collection<Platform> platforms;
	public final Collection<Station> stations;
	public final List<Route> routes;

	private RailwayData(SerializedDataBase message) {
		var data = new org.mtr.core.data.ClientData();
		new ListDataResponse(new JsonReader(Utilities.getJsonObjectFromData(message)), data).write();
		dataCache = new DataCache(data);
		platforms = dataCache.platformIdMap.values();
		stations = dataCache.stationIds.values();
		routes = dataCache.routes;
	}

	public static RailwayData getInstance(ServerLevel level) {
		var entry = LEVELS.computeIfAbsent(level, key -> new Pending());
		if (level.getGameTime() >= entry.retry && entry.edits.isEmpty()) request(level, entry);
		return entry.data;
	}

	/** A read already in flight can predate MTR's own route update. Batch edits at the end of
	 * the tick and run them against a response requested after the native edit packet. */
	public static void edit(ServerPlayer player, Runnable action) {
		if (player.isRemoved() || hasNoPermission(player)) return;
		ServerLevel level = player.serverLevel();
		var entry = LEVELS.computeIfAbsent(level, key -> new Pending());
		if (entry.edits.size() >= 256) return;
		entry.edits.add(() -> {
			if (player.serverLevel() == level && !player.isRemoved() && !hasNoPermission(player)
					&& level.getServer().getPlayerList().getPlayer(player.getUUID()) == player) action.run();
		});
	}

	public static void flush(MinecraftServer server) {
		for (var level : server.getAllLevels()) {
			var entry = LEVELS.get(level);
			if (entry != null && !entry.edits.isEmpty() && (!entry.loading || level.getGameTime() >= entry.retry)) {
				request(level, entry);
			}
		}
	}

	public static void clear() { LEVELS.clear(); }

	private static void request(ServerLevel level, Pending entry) {
		long generation = ++entry.generation;
		int count = entry.edits.size();
		entry.loading = true;
		entry.retry = level.getGameTime() + 200;
		Init.sendMessageC2S(OperationProcessor.LIST_DATA, new org.mtr.mapping.holder.MinecraftServer(level.getServer()),
			new org.mtr.mapping.holder.World(level), REQUEST, response -> {
				if (generation != entry.generation || LEVELS.get(level) != entry
						|| level.getServer().getLevel(level.dimension()) != level) return;
				boolean first = entry.data == null;
				entry.data = new RailwayData(response);
				entry.retry = level.getGameTime() + 100;
				entry.loading = false;
				if (first) {
					var codes = StationCodes.get(level);
					entry.data.routes.forEach(route -> codes.rememberRouteColorIfAbsent(route.id, route.color));
				}
				var ready = entry.edits.subList(0, count);
				ready.forEach(Runnable::run);
				ready.clear();
			}, SerializedDataBase.class);
	}

	public static boolean hasNoPermission(ServerPlayer player) {
		return !player.isCreative() || player.isSpectator();
	}
}
