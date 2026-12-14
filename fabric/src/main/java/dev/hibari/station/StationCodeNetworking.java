package dev.hibari.station;

import dev.hibari.HibariRailworksMod;

import io.netty.buffer.Unpooled;
import mtr.data.RailwayData;
import mtr.data.Route;
import mtr.data.Station;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class StationCodeNetworking {
	public static final ResourceLocation REQUEST = id("station_codes_request");
	public static final ResourceLocation UPDATE = id("station_codes_update");
	public static final ResourceLocation BATCH_UPDATE = id("station_codes_batch_update");
	public static final ResourceLocation SNAPSHOT = id("station_codes_snapshot");
	public static final ResourceLocation POWER_SUPPLY_UPDATE = id("line_power_supply_update");
	private static final LinePowerSupplyService POWER_SUPPLIES = new LinePowerSupplyService();
	private static final int MAX_CODE_LENGTH = 24;
	public static final int MAX_BATCH_ENTRIES = 1024;
	private static final long REQUEST_INTERVAL_NANOS = 2_000_000_000L;
	private static final long UPDATE_WINDOW_NANOS = 1_000_000_000L;
	private static final int MAX_UPDATES_PER_WINDOW = 32;
	private static final Map<UUID, Long> LAST_REQUEST = new ConcurrentHashMap<>();
	private static final Map<UUID, UpdateWindow> UPDATE_WINDOWS = new ConcurrentHashMap<>();
	private static final Map<UUID, UpdateWindow> BATCH_WINDOWS = new ConcurrentHashMap<>();
	private static final Set<net.minecraft.resources.ResourceKey<Level>> DIRTY_LEVELS = new HashSet<>();

	private StationCodeNetworking() {
	}

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendSnapshot(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			LAST_REQUEST.remove(handler.player.getUUID());
			UPDATE_WINDOWS.remove(handler.player.getUUID());
			BATCH_WINDOWS.remove(handler.player.getUUID());
			POWER_SUPPLIES.forget(handler.player.getUUID());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> POWER_SUPPLIES.clear());
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> sendSnapshot(player));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (final var dimension : DIRTY_LEVELS) {
				final ServerLevel level = server.getLevel(dimension);
				if (level != null && !level.players().isEmpty()) {
					final CompoundTag snapshot = StationCodes.get(level).displaySnapshot();
					level.players().forEach(player -> sendSnapshot(player, snapshot));
				}
			}
			DIRTY_LEVELS.clear();
		});
		ServerPlayNetworking.registerGlobalReceiver(REQUEST, (server, player, handler, packet, responseSender) -> {
			final UUID playerId = player.getUUID();
			final long now = System.nanoTime();
			final boolean[] allowed = {false};
			LAST_REQUEST.compute(playerId, (id, previous) -> {
				if (previous == null || now - previous >= REQUEST_INTERVAL_NANOS) {
					allowed[0] = true;
					return now;
				}
				return previous;
			});
			if (allowed[0]) server.execute(() -> sendSnapshot(player));
		});
		ServerPlayNetworking.registerGlobalReceiver(UPDATE, (server, player, handler, packet, responseSender) -> {
			final long now = System.nanoTime();
			if (!UPDATE_WINDOWS.computeIfAbsent(player.getUUID(), id -> new UpdateWindow()).allow(now)) return;
			final boolean station = packet.readBoolean();
			final long id = packet.readLong();
			final int color = packet.readInt();
			final String value = packet.readUtf(MAX_CODE_LENGTH).trim();
			server.execute(() -> update(player, station, id, color, value));
		});
		ServerPlayNetworking.registerGlobalReceiver(POWER_SUPPLY_UPDATE, (server, player, handler, packet, responseSender) -> {
			if (!POWER_SUPPLIES.allowUpdate(player.getUUID())) return;
			final long routeId = packet.readLong();
			final String supplyId = packet.readUtf(LinePowerSupply.MAX_ID_LENGTH);
			server.execute(() -> {
				if (POWER_SUPPLIES.update(player, routeId, supplyId)) DIRTY_LEVELS.add(player.serverLevel().dimension());
				else if (!player.isRemoved()) sendSnapshot(player);
			});
		});
		ServerPlayNetworking.registerGlobalReceiver(BATCH_UPDATE, (server, player, handler, packet, responseSender) -> {
			final long now = System.nanoTime();
			if (!BATCH_WINDOWS.computeIfAbsent(player.getUUID(), id -> new UpdateWindow(2)).allow(now)) return;
			final long routeId = packet.readLong();
			final int color = packet.readInt();
			final int count = packet.readVarInt();
			if (count < 1 || count > MAX_BATCH_ENTRIES) return;
			final Map<Long, String> changes = new LinkedHashMap<>();
			for (int i = 0; i < count; i++) {
				final long stationId = packet.readLong();
				final String value = packet.readUtf(MAX_CODE_LENGTH).trim();
				if (changes.putIfAbsent(stationId, value) != null) return;
			}
			server.execute(() -> updateBatch(player, routeId, color, changes));
		});
	}

	private static void updateBatch(ServerPlayer player, long routeId, int color, Map<Long, String> changes) {
		if (RailwayData.hasNoPermission(player)) return;
		final ServerLevel level = player.serverLevel();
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
		DIRTY_LEVELS.add(level.dimension());
	}

	private static void update(ServerPlayer player, boolean station, long id, int color, String value) {
		if (RailwayData.hasNoPermission(player)) return;
		final ServerLevel level = player.serverLevel();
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
		DIRTY_LEVELS.add(level.dimension());
	}

	private static boolean serves(Route route, Station station, RailwayData railway) {
		return route.platformIds.stream().anyMatch(platform -> {
			final Station found = railway.dataCache.platformIdToStation.get(platform.platformId);
			return found != null && found.id == station.id;
		});
	}

	private static void sendSnapshot(ServerPlayer player) {
		final ServerLevel level = player.serverLevel();
		final StationCodes codes = StationCodes.get(level);
		final RailwayData railway = RailwayData.getInstance(level);
		if (railway != null) railway.routes.forEach(route -> codes.rememberRouteColorIfAbsent(route.id, route.color));
		sendSnapshot(player, codes.displaySnapshot());
	}

	private static void sendSnapshot(ServerPlayer player, CompoundTag snapshot) {
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeNbt(snapshot);
		ServerPlayNetworking.send(player, SNAPSHOT, packet);
	}

	private static final class UpdateWindow {
		private final int limit;
		private long started;
		private int count;

		private UpdateWindow() {
			this(MAX_UPDATES_PER_WINDOW);
		}

		private UpdateWindow(int limit) {
			this.limit = limit;
		}

		private synchronized boolean allow(long now) {
			if (now - started >= UPDATE_WINDOW_NANOS) {
				started = now;
				count = 0;
			}
			return ++count <= limit;
		}
	}

	private static ResourceLocation id(String path) {
		return new ResourceLocation(HibariRailworksMod.MOD_ID, path);
	}
}
