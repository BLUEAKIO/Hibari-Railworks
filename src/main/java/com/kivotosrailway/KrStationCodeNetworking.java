package com.kivotosrailway;

import io.netty.buffer.Unpooled;
import mtr.data.RailwayData;
import mtr.data.Route;
import mtr.data.Station;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import java.io.IOException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class KrStationCodeNetworking {
	public static final ResourceLocation REQUEST = id("station_codes_request");
	public static final ResourceLocation UPDATE = id("station_codes_update");
	public static final ResourceLocation BATCH_UPDATE = id("station_codes_batch_update");
	public static final ResourceLocation ROUTE_SERVICE_UPDATE = id("route_service_update");
	public static final ResourceLocation LINE_TEXT_COLOR_UPDATE = id("line_text_color_update");
	public static final ResourceLocation SNAPSHOT = id("station_codes_snapshot");
	public static final ResourceLocation CONSOLE_LINE_UPDATE = id("console_line_update");
	public static final ResourceLocation CONSOLE_SERVICE_UPDATE = id("console_service_update");
	public static final ResourceLocation CONSOLE_RESULT = id("console_save_result");
	public static final ResourceLocation LINE_SOURCE_UPDATE = id("line_source_update");
	public static final int RESULT_OK = 0;
	public static final int RESULT_NO_PERMISSION = 1;
	public static final int RESULT_INVALID_TARGET = 2;
	public static final int RESULT_INVALID_VALUE = 3;
	public static final int RESULT_RATE_LIMIT = 4;
	public static final int RESULT_CONFLICT = 5;
	public static final int RESULT_STORAGE_ERROR = 6;
	public static final int RESULT_CODE_COLLISION = 7;
	public static final int MAX_CODE_LENGTH = 24;
	public static final int MAX_SERVICE_NAME_LENGTH = 32;
	public static final int MAX_BATCH_ENTRIES = 1024;
	private static final long REQUEST_INTERVAL_NANOS = 2_000_000_000L;
	private static final long UPDATE_WINDOW_NANOS = 1_000_000_000L;
	private static final int MAX_UPDATES_PER_WINDOW = 32;
	private static final Map<UUID, Long> LAST_REQUEST = new ConcurrentHashMap<>();
	private static final Map<UUID, UpdateWindow> UPDATE_WINDOWS = new ConcurrentHashMap<>();
	private static final Map<UUID, UpdateWindow> BATCH_WINDOWS = new ConcurrentHashMap<>();
	private static final Set<net.minecraft.resources.ResourceKey<Level>> DIRTY_LEVELS = new HashSet<>();

	private KrStationCodeNetworking() {
	}

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendSnapshot(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			LAST_REQUEST.remove(handler.player.getUUID());
			UPDATE_WINDOWS.remove(handler.player.getUUID());
			BATCH_WINDOWS.remove(handler.player.getUUID());
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> sendSnapshot(player));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (final var dimension : DIRTY_LEVELS) {
				final ServerLevel level = server.getLevel(dimension);
				if (level != null && !level.players().isEmpty()) {
					final CompoundTag snapshot = KrStationCodes.get(level).displaySnapshot();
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
		ServerPlayNetworking.registerGlobalReceiver(ROUTE_SERVICE_UPDATE, (server, player, handler, packet, responseSender) -> {
			final long now = System.nanoTime();
			if (!UPDATE_WINDOWS.computeIfAbsent(player.getUUID(), id -> new UpdateWindow()).allow(now)) return;
			final long routeId = packet.readLong();
			final String name = packet.readUtf(MAX_SERVICE_NAME_LENGTH).trim();
			server.execute(() -> updateRouteService(player, routeId, name));
		});
		ServerPlayNetworking.registerGlobalReceiver(LINE_TEXT_COLOR_UPDATE, (server, player, handler, packet, responseSender) -> {
			final long now = System.nanoTime();
			if (!UPDATE_WINDOWS.computeIfAbsent(player.getUUID(), id -> new UpdateWindow()).allow(now)) return;
			final long routeId = packet.readLong();
			final int color = packet.readInt();
			final int mode = packet.readByte();
			server.execute(() -> updateLineTextColor(player, routeId, color, mode));
		});
		ServerPlayNetworking.registerGlobalReceiver(CONSOLE_LINE_UPDATE, (server, player, handler, packet, responseSender) -> {
			final int requestId = packet.readVarInt();
			if (!BATCH_WINDOWS.computeIfAbsent(player.getUUID(), id -> new UpdateWindow(2)).allow(System.nanoTime())) {
				server.execute(() -> sendConsoleResult(player, requestId, RESULT_RATE_LIMIT));
				return;
			}
			final long routeId = packet.readLong();
			final int color = packet.readInt();
			final String oldCode = packet.readUtf(MAX_CODE_LENGTH).trim();
			final String newCode = packet.readUtf(MAX_CODE_LENGTH).trim();
			final int oldTextColor = packet.readByte();
			final int newTextColor = packet.readByte();
			final int count = packet.readVarInt();
			if (count < 0 || count > MAX_BATCH_ENTRIES) {
				server.execute(() -> sendConsoleResult(player, requestId, RESULT_INVALID_VALUE));
				return;
			}
			final Map<Long, CodeChange> changes = new LinkedHashMap<>();
			for (int i = 0; i < count; i++) {
				final long stationId = packet.readLong();
				final String oldValue = packet.readUtf(MAX_CODE_LENGTH).trim();
				final String newValue = packet.readUtf(MAX_CODE_LENGTH).trim();
				if (changes.putIfAbsent(stationId, new CodeChange(oldValue, newValue)) != null) {
					server.execute(() -> sendConsoleResult(player, requestId, RESULT_INVALID_VALUE));
					return;
				}
			}
			final boolean confirmCodeCollision = packet.readableBytes() > 0 && packet.readBoolean();
			server.execute(() -> saveConsoleLine(player, requestId, routeId, color,
					oldCode, newCode, oldTextColor, newTextColor, changes, confirmCodeCollision));
		});
		ServerPlayNetworking.registerGlobalReceiver(CONSOLE_SERVICE_UPDATE, (server, player, handler, packet, responseSender) -> {
			final int requestId = packet.readVarInt();
			if (!UPDATE_WINDOWS.computeIfAbsent(player.getUUID(), id -> new UpdateWindow()).allow(System.nanoTime())) {
				server.execute(() -> sendConsoleResult(player, requestId, RESULT_RATE_LIMIT));
				return;
			}
			final long routeId = packet.readLong();
			final String oldName = packet.readUtf(MAX_SERVICE_NAME_LENGTH).trim();
			final String newName = packet.readUtf(MAX_SERVICE_NAME_LENGTH).trim();
			server.execute(() -> saveConsoleService(player, requestId, routeId, oldName, newName));
		});
		ServerPlayNetworking.registerGlobalReceiver(LINE_SOURCE_UPDATE, (server, player, handler, packet, responseSender) -> {
			final int requestId = packet.readVarInt();
			final ResourceLocation dimension = packet.readResourceLocation();
			final long expectedRevision = packet.readLong();
			final boolean expected = packet.readBoolean();
			final boolean enabled = packet.readBoolean();
			if (!UPDATE_WINDOWS.computeIfAbsent(player.getUUID(), id -> new UpdateWindow()).allow(System.nanoTime())) {
				server.execute(() -> sendConsoleResult(player, requestId, RESULT_RATE_LIMIT));
				return;
			}
			server.execute(() -> saveLineSource(player, requestId, dimension, expectedRevision, expected, enabled));
		});
	}

	private static void saveLineSource(ServerPlayer player, int requestId, ResourceLocation dimension,
			long expectedRevision, boolean expected, boolean enabled) {
		int result = RESULT_OK;
		if (RailwayData.hasNoPermission(player)) result = RESULT_NO_PERMISSION;
		else if (!player.serverLevel().dimension().location().equals(dimension)) result = RESULT_INVALID_TARGET;
		else {
			final KrStationCodes codes = KrStationCodes.get(player.server.overworld());
			if (codes.settingsRevision() != expectedRevision || codes.importMtrLineInfo() != expected)
				result = RESULT_CONFLICT;
			else {
				try {
					KrWorldDataStore.update(player.server.overworld(), (next, displays) -> {
						next.setImportMtrLineInfo(enabled);
						return null;
					});
					for (final ServerPlayer connected : player.server.getPlayerList().getPlayers()) sendSnapshot(connected);
				} catch (IOException error) {
					KivotosRailwayMod.LOGGER.error("Failed to save KR line source setting", error);
					result = RESULT_STORAGE_ERROR;
				}
			}
		}
		sendConsoleResult(player, requestId, result);
	}

	private record CodeChange(String oldValue, String newValue) { }

	private static void saveConsoleLine(ServerPlayer player, int requestId, long routeId, int color,
			String oldCode, String newCode, int oldTextColor, int newTextColor,
			Map<Long, CodeChange> changes, boolean confirmCodeCollision) {
		int result = RESULT_OK;
		if (RailwayData.hasNoPermission(player)) result = RESULT_NO_PERMISSION;
		else if (newTextColor < KrStationCodes.TEXT_COLOR_WHITE || newTextColor > KrStationCodes.TEXT_COLOR_BLACK
				|| oldTextColor < KrStationCodes.TEXT_COLOR_WHITE || oldTextColor > KrStationCodes.TEXT_COLOR_BLACK)
			result = RESULT_INVALID_VALUE;
		else {
			final ServerLevel level = player.serverLevel();
			final RailwayData railway = RailwayData.getInstance(level);
			final Route route = railway == null ? null : railway.routes.stream()
					.filter(entry -> entry.id == routeId && entry.color == color).findFirst().orElse(null);
			if (route == null) result = RESULT_INVALID_TARGET;
			else {
				final KrStationCodes codes = KrStationCodes.get(level);
				codes.rememberRoutes(railway.routes);
				final String currentCode = codes.lineCode(routeId, color);
				final String temporaryName = route.name.split("\\|", 2)[0].trim();
				final var lineRoutes = railway.routes.stream().filter(candidate -> candidate.color == color
						&& (currentCode.isBlank()
							? codes.lineCode(candidate.id, color).isBlank()
								&& (!KrStationCodes.get(player.server.overworld()).importMtrLineInfo() || candidate.name.split("\\|", 2)[0].trim().equalsIgnoreCase(temporaryName))
							: codes.lineCode(candidate.id, color).equalsIgnoreCase(currentCode))).toList();
				final Set<Long> stationIds = new HashSet<>();
				for (final Route sameColorRoute : lineRoutes) {
					for (final var platform : sameColorRoute.platformIds) {
						final Station station = railway.dataCache.platformIdToStation.get(platform.platformId);
						if (station != null) stationIds.add(station.id);
					}
				}
				if (!stationIds.containsAll(changes.keySet())) result = RESULT_INVALID_TARGET;
				else {
					if (!codes.lineCode(routeId, color).equals(oldCode)
							|| codes.lineTextColor(routeId, color) != oldTextColor
							|| changes.entrySet().stream().anyMatch(entry -> !codes.stationNumber(entry.getKey(), routeId, color)
									.equals(entry.getValue().oldValue()))) result = RESULT_CONFLICT;
					else if (!confirmCodeCollision && !newCode.isBlank()
							&& !KrLineCodeCollision.key(newCode).equals(KrLineCodeCollision.key(oldCode))
							&& (codes.hasLineRecord(newCode) || !KrLineCodeCollision.find(railway.routes.stream().map(candidate ->
								new KrLineCodeCollision.Assignment(candidate.id, candidate.color,
									codes.lineCode(candidate.id, candidate.color))).toList(),
								lineRoutes.stream().map(candidate -> candidate.id).toList(), newCode).isEmpty()))
							result = RESULT_CODE_COLLISION;
					else {
						try {
							KrWorldDataStore.update(level, (next, displays) -> {
								if (!newCode.equals(oldCode)) {
									next.assignCodeToRoutes(lineRoutes.stream().map(entry -> entry.id).toList(),
											color, oldCode, newCode, stationIds);
									if (lineRoutes.size() == railway.routes.stream().filter(entry -> entry.color == color).count()
											&& (next.lineCode(color).isBlank() || next.lineCode(color).equals(oldCode)))
										next.setLineCode(color, newCode);
									for (final Route lineRoute : lineRoutes) next.rememberRouteColor(lineRoute.id, color);
								}
								if (newTextColor != oldTextColor) next.setLineTextColor(routeId, color, newTextColor);
								changes.forEach((stationId, change) -> next.setStationNumber(stationId, routeId, color, change.newValue()));
								return null;
							});
							DIRTY_LEVELS.add(level.dimension());
							sendSnapshot(player);
						} catch (IOException error) {
							KivotosRailwayMod.LOGGER.error("Failed to save KR line configuration", error);
							result = RESULT_STORAGE_ERROR;
						}
					}
				}
			}
		}
		sendConsoleResult(player, requestId, result);
	}

	private static void saveConsoleService(ServerPlayer player, int requestId, long routeId,
			String oldName, String newName) {
		int result = RESULT_OK;
		if (RailwayData.hasNoPermission(player)) result = RESULT_NO_PERMISSION;
		else {
			final ServerLevel level = player.serverLevel();
			final RailwayData railway = RailwayData.getInstance(level);
			if (railway == null || railway.routes.stream().noneMatch(route -> route.id == routeId)) result = RESULT_INVALID_TARGET;
			else {
				final KrStationCodes codes = KrStationCodes.get(level);
				if (!codes.routeServiceName(routeId).equals(oldName)) result = RESULT_CONFLICT;
				else {
					try {
						KrWorldDataStore.update(level, (next, displays) -> {
							next.setRouteServiceName(routeId, newName);
							return null;
						});
						DIRTY_LEVELS.add(level.dimension());
						sendSnapshot(player);
					} catch (IOException error) {
						KivotosRailwayMod.LOGGER.error("Failed to save KR route service name", error);
						result = RESULT_STORAGE_ERROR;
					}
				}
			}
		}
		sendConsoleResult(player, requestId, result);
	}

	private static void sendConsoleResult(ServerPlayer player, int requestId, int result) {
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeVarInt(requestId);
		packet.writeByte(result);
		ServerPlayNetworking.send(player, CONSOLE_RESULT, packet);
	}

	private static void updateLineTextColor(ServerPlayer player, long routeId, int color, int mode) {
		if (RailwayData.hasNoPermission(player)
				|| mode < KrStationCodes.TEXT_COLOR_WHITE || mode > KrStationCodes.TEXT_COLOR_BLACK) return;
		final ServerLevel level = player.serverLevel();
		final RailwayData railway = RailwayData.getInstance(level);
		if (railway == null || railway.routes.stream().noneMatch(route -> route.id == routeId && route.color == color)) return;
		try {
			KrWorldDataStore.update(level, (codes, displays) -> {
				codes.setLineTextColor(routeId, color, mode);
				return null;
			});
			DIRTY_LEVELS.add(level.dimension());
		} catch (IOException error) {
			KivotosRailwayMod.LOGGER.error("Failed to save KR line text color", error);
		}
	}

	private static void updateRouteService(ServerPlayer player, long routeId, String name) {
		if (RailwayData.hasNoPermission(player)) return;
		final ServerLevel level = player.serverLevel();
		final RailwayData railway = RailwayData.getInstance(level);
		if (railway == null || railway.routes.stream().noneMatch(route -> route.id == routeId)) return;
		try {
			KrWorldDataStore.update(level, (codes, displays) -> {
				codes.setRouteServiceName(routeId, name);
				return null;
			});
			DIRTY_LEVELS.add(level.dimension());
		} catch (IOException error) {
			KivotosRailwayMod.LOGGER.error("Failed to save KR route service name", error);
		}
	}

	private static void updateBatch(ServerPlayer player, long routeId, int color, Map<Long, String> changes) {
		if (RailwayData.hasNoPermission(player)) return;
		final ServerLevel level = player.serverLevel();
		final RailwayData railway = RailwayData.getInstance(level);
		if (railway == null) return;
		final Route route = railway.routes.stream().filter(entry -> entry.id == routeId && entry.color == color).findFirst().orElse(null);
		if (route == null) return;
		final Set<Long> stationIds = new HashSet<>();
		for (final Route sameColorRoute : railway.routes) {
			if (sameColorRoute.color != color) continue;
			for (final var platform : sameColorRoute.platformIds) {
				final Station station = railway.dataCache.platformIdToStation.get(platform.platformId);
				if (station != null) stationIds.add(station.id);
			}
		}
		if (!stationIds.containsAll(changes.keySet())) return;
		try {
			KrWorldDataStore.update(level, (codes, displays) -> {
				changes.forEach((stationId, value) -> codes.setStationNumber(stationId, routeId, color, value));
				return null;
			});
			DIRTY_LEVELS.add(level.dimension());
		} catch (IOException error) {
			KivotosRailwayMod.LOGGER.error("Failed to save KR station numbers", error);
		}
	}

	private static void update(ServerPlayer player, boolean station, long id, int color, String value) {
		if (RailwayData.hasNoPermission(player)) return;
		final ServerLevel level = player.serverLevel();
		final RailwayData railway = RailwayData.getInstance(level);
		if (railway == null) return;
		final Route route;
		if (station) {
			final Station target = railway.stations.stream().filter(entry -> entry.id == id).findFirst().orElse(null);
			if (target == null || railway.routes.stream().noneMatch(entry -> entry.color == color && serves(entry, target, railway))) return;
			route = null;
		} else {
			route = railway.routes.stream().filter(entry -> entry.id == id && entry.color == color).findFirst().orElse(null);
			if (route == null) return;
			final KrStationCodes codes = KrStationCodes.get(level);
			final Integer previousColor = codes.previousRouteColor(id);
			final boolean continuingColorMigration = previousColor != null && previousColor != color
					&& KrLineCodeCollision.key(value).equals(KrLineCodeCollision.key(codes.lineCode(previousColor)));
			if (!value.isBlank() && !KrLineCodeCollision.key(value)
					.equals(KrLineCodeCollision.key(codes.lineCode(id, color)))
					&& !continuingColorMigration
					&& (codes.hasLineRecord(value) || !KrLineCodeCollision.find(railway.routes.stream().map(candidate ->
							new KrLineCodeCollision.Assignment(candidate.id, candidate.color,
									codes.lineCode(candidate.id, candidate.color))).toList(), Set.of(id), value).isEmpty())) {
				player.displayClientMessage(Component.translatable("gui.hibarirail.code_collision_legacy"), false);
				return;
			}
		}
		try {
			KrWorldDataStore.update(level, (codes, displays) -> {
				if (station) codes.setStationNumber(id, color, value);
				else applyRouteCode(railway, codes, route, color, value);
				return null;
			});
			DIRTY_LEVELS.add(level.dimension());
		} catch (IOException error) {
			KivotosRailwayMod.LOGGER.error("Failed to save KR route or station code", error);
		}
	}

	private static void applyRouteCode(RailwayData railway, KrStationCodes codes, Route target, int color, String value) {
		final Integer previousColor = codes.previousRouteColor(target.id);
		final String oldCode = previousColor == null ? "" : codes.lineCode(previousColor);
		final boolean keepExistingCode = previousColor != null && previousColor != color
				&& !codes.lineCode(color).isEmpty() && value.equals(oldCode);
		if (previousColor != null && previousColor != color) {
			if (railway.routes.stream().noneMatch(route -> route.color == previousColor)) {
				codes.moveColor(previousColor, color);
			} else {
				final Set<Long> stationIds = new HashSet<>();
				for (final var platform : target.platformIds) {
					final Station served = railway.dataCache.platformIdToStation.get(platform.platformId);
					if (served != null) stationIds.add(served.id);
				}
				codes.copyColor(previousColor, color, stationIds);
			}
		}
		codes.rememberRouteColor(target.id, color);
		if (!keepExistingCode) codes.setLineCode(color, value);
		codes.bindRouteCode(target.id, value);
	}

	private static boolean serves(Route route, Station station, RailwayData railway) {
		return route.platformIds.stream().anyMatch(platform -> {
			final Station found = railway.dataCache.platformIdToStation.get(platform.platformId);
			return found != null && found.id == station.id;
		});
	}

	public static void sendSnapshot(ServerPlayer player) {
		final ServerLevel level = player.serverLevel();
		final KrStationCodes codes = KrStationCodes.get(level);
		final RailwayData railway = RailwayData.getInstance(level);
		if (railway != null) codes.rememberRoutes(railway.routes);
		sendSnapshot(player, codes.displaySnapshot());
	}

	private static void sendSnapshot(ServerPlayer player, CompoundTag snapshot) {
		final KrStationCodes worldSettings = KrStationCodes.get(player.server.overworld());
		snapshot.putBoolean("import_mtr_line_info", worldSettings.importMtrLineInfo());
		snapshot.putLong("settings_revision", worldSettings.settingsRevision());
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
		return new ResourceLocation(KivotosRailwayMod.MOD_ID, path);
	}
}
