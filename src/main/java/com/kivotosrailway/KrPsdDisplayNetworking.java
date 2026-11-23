package com.kivotosrailway;

import io.netty.buffer.Unpooled;
import mtr.data.RailwayData;
import mtr.data.Station;
import mtr.data.Route;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Permission-checked, revisioned updates for KR platform-door displays. */
public final class KrPsdDisplayNetworking {
	public static final ResourceLocation REQUEST = id("psd_display_request");
	public static final ResourceLocation SNAPSHOT = id("psd_display_snapshot");
	public static final ResourceLocation SAVE = id("psd_display_save");
	public static final ResourceLocation RESULT = id("psd_display_result");
	public static final int OK = 0;
	public static final int NO_PERMISSION = 1;
	public static final int INVALID = 2;
	public static final int CONFLICT = 3;
	public static final int DISCONNECTED = 4;
	public static final int AMBIGUOUS = 5;
	public static final int STORAGE_ERROR = 6;
	private static final Map<UUID, Long> LAST_SAVE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> LAST_REQUEST = new ConcurrentHashMap<>();

	private KrPsdDisplayNetworking() {
	}

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendSnapshot(handler.player));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> sendSnapshot(player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			LAST_SAVE.remove(handler.player.getUUID());
			LAST_REQUEST.remove(handler.player.getUUID());
		});
		ServerPlayNetworking.registerGlobalReceiver(REQUEST, (server, player, handler, packet, sender) -> {
			final long now = System.nanoTime();
			final boolean[] allowed = {false};
			LAST_REQUEST.compute(player.getUUID(), (id, previous) -> {
				if (previous == null || now - previous >= 1_000_000_000L) {
					allowed[0] = true;
					return now;
				}
				return previous;
			});
			if (allowed[0]) {
				server.execute(() -> sendSnapshot(player));
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(SAVE, (server, player, handler, packet, sender) -> {
			final int requestId = packet.readVarInt();
			final ResourceLocation dimension = packet.readResourceLocation();
			final KrPsdDisplayStyle style = KrPsdDisplayStyle.byId(packet.readUtf(16));
			final long stationId = packet.readLong();
			final long platformId = packet.readLong();
			final Direction facing = Direction.byName(packet.readUtf(8));
			final boolean group = packet.readBoolean();
			final BlockPos groupPos = group ? packet.readBlockPos() : null;
			final BlockPos groupFirst = group ? packet.readBlockPos() : null;
			final BlockPos groupLast = group ? packet.readBlockPos() : null;
			final boolean batch = packet.readBoolean();
			final long groupToken = packet.readLong();
			final long expectedRevision = packet.readLong();
			final boolean manual = packet.readBoolean();
			final int count = packet.readVarInt();
			if (count < 0 || count > KrPsdDisplayData.MAX_ROUTE_IDS) {
				server.execute(() -> sendResult(player, requestId, INVALID, 0));
				return;
			}
			final List<Long> routeIds = new ArrayList<>(count);
			for (int i = 0; i < count; i++) routeIds.add(packet.readLong());
			final int metaCount = packet.readVarInt();
			if (metaCount < 0 || metaCount > KrPsdDisplayData.MAX_ROUTE_IDS) {
				server.execute(() -> sendResult(player, requestId, INVALID, 0));
				return;
			}
			final Map<Long, KrPsdDisplayData.ServiceMeta> metadata = new HashMap<>();
			for (int i = 0; i < metaCount; i++) {
				final long routeId = packet.readLong();
				metadata.put(routeId, readMeta(packet));
			}
			server.execute(() -> save(player, dimension, style, requestId, stationId, platformId, facing,
					groupPos, groupFirst, groupLast,
					batch, groupToken, expectedRevision, manual, routeIds, metadata));
		});
	}

	private static KrPsdDisplayData.ServiceMeta readMeta(FriendlyByteBuf packet) {
		return new KrPsdDisplayData.ServiceMeta(packet.readUtf(64), packet.readUtf(64),
				packet.readUtf(16), packet.readUtf(64), packet.readUtf(64),
				packet.readUtf(64), packet.readUtf(64),
				packet.readBoolean(), packet.readBoolean(), packet.readBoolean(),
				packet.readUtf(64), packet.readUtf(64), packet.readUtf(64));
	}

	private static void save(ServerPlayer player, ResourceLocation dimension, KrPsdDisplayStyle style,
			int requestId, long stationId, long platformId, Direction facing,
			BlockPos groupPos, BlockPos groupFirst, BlockPos groupLast,
			boolean batch, long groupToken, long expectedRevision, boolean manual, List<Long> routeIds,
			Map<Long, KrPsdDisplayData.ServiceMeta> metadata) {
		if (!player.level().dimension().location().equals(dimension)) {
			sendResult(player, requestId, INVALID, 0);
			return;
		}
		if (RailwayData.hasNoPermission(player)) {
			sendResult(player, requestId, NO_PERMISSION, 0);
			return;
		}
		final long now = System.nanoTime();
		final Long previous = LAST_SAVE.put(player.getUUID(), now);
		if (previous != null && now - previous < 200_000_000L) {
			sendResult(player, requestId, INVALID, 0);
			return;
		}
		final ServerLevel level = player.serverLevel();
		final RailwayData railway = RailwayData.getInstance(level);
		if (railway == null || style == null || facing == null || !facing.getAxis().isHorizontal()
				|| (batch && groupPos != null)
				|| (!manual && !routeIds.isEmpty()) || routeIds.size() != routeIds.stream().distinct().count()) {
			sendResult(player, requestId, INVALID, 0);
			return;
		}
		final Station station = railway.dataCache.platformIdToStation.get(platformId);
		if (station == null || station.id != stationId) {
			sendResult(player, requestId, INVALID, 0);
			return;
		}
		if (manual && routeIds.stream().anyMatch(id -> railway.routes.stream().noneMatch(route ->
				route.id == id && KrPsdServiceResolver.boardingIndex(route, platformId, railway.dataCache) >= 0))) {
			sendResult(player, requestId, INVALID, 0);
			return;
		}
		if (manual && (metadata.keySet().stream().anyMatch(id -> !routeIds.contains(id))
				|| metadata.values().stream().anyMatch(meta -> !meta.valid())
				|| !KrPsdDisplayData.definitionsConsistent(routeIds, metadata))) {
			sendResult(player, requestId, INVALID, 0);
			return;
		}
		if (manual) {
			final List<Route> chosen = routeIds.stream().map(railway.dataCache.routeIdMap::get)
					.filter(java.util.Objects::nonNull).toList();
			if (!KrPsdServiceResolver.displayCollision(chosen, platformId, railway.dataCache,
					metadata, KrStationCodes.get(level)::routeServiceName).isEmpty()) {
				sendResult(player, requestId, AMBIGUOUS, 0);
				return;
			}
		}
		final KrPsdDisplayData data = KrPsdDisplayData.get(level);
		final KrPsdDisplayData.Scope scope = new KrPsdDisplayData.Scope(style, stationId, platformId, facing);
		final long revision;
		if (groupPos != null) {
			if (player.blockPosition().distSqr(groupPos) > 256) {
				sendResult(player, requestId, INVALID, 0);
				return;
			}
			final KrPsdDoorGroup.Range range = KrPsdDoorGroup.find(level, groupPos, scope,
					railway.platforms, railway.dataCache);
			if (range == null || range.length() < 2 || !range.first().equals(groupFirst)
					|| !range.last().equals(groupLast)) {
				sendResult(player, requestId, INVALID, 0);
				return;
			}
			final KrPsdDisplayData.GroupScope groupScope = new KrPsdDisplayData.GroupScope(scope, range);
			if (data.getGroup(groupScope).revision() != expectedRevision) {
				sendResult(player, requestId, CONFLICT, data.getGroup(groupScope).revision());
				return;
			}
			try {
				revision = KrWorldDataStore.update(level, (codes, next) ->
						next.setGroup(groupScope, manual, routeIds, metadata).revision());
			} catch (IOException error) {
				KivotosRailwayMod.LOGGER.error("Failed to save KR door group display", error);
				sendResult(player, requestId, STORAGE_ERROR, expectedRevision);
				return;
			}
		} else {
			if (data.get(scope).revision() != expectedRevision) {
				sendResult(player, requestId, CONFLICT, data.get(scope).revision());
				return;
			}
			if (batch && KrPsdDisplayData.groupToken(scope, data.groupEntries()) != groupToken) {
				sendResult(player, requestId, CONFLICT, data.get(scope).revision());
				return;
			}
			try {
				revision = KrWorldDataStore.update(level, (codes, next) -> {
				final long nextRevision = next.set(scope, manual, routeIds, metadata).revision();
				if (batch) next.groupEntries().keySet().stream()
						.filter(key -> key.platform().equals(scope) && next.getGroup(key).manual())
						.forEach(key -> next.setGroup(key, false, List.of(), Map.of()));
				return nextRevision;
			});
			} catch (IOException error) {
				KivotosRailwayMod.LOGGER.error("Failed to save KR platform display", error);
				sendResult(player, requestId, STORAGE_ERROR, expectedRevision);
				return;
			}
		}
		sendResult(player, requestId, OK, revision);
		for (final ServerPlayer viewer : level.players()) sendSnapshot(viewer);
	}

	private static void sendResult(ServerPlayer player, int requestId, int status, long revision) {
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeVarInt(requestId);
		packet.writeVarInt(status);
		packet.writeLong(revision);
		ServerPlayNetworking.send(player, RESULT, packet);
	}

	public static void sendSnapshot(ServerPlayer player) {
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeResourceLocation(player.serverLevel().dimension().location());
		packet.writeNbt(KrPsdDisplayData.get(player.serverLevel()).snapshot());
		ServerPlayNetworking.send(player, SNAPSHOT, packet);
	}

	private static ResourceLocation id(String name) {
		return new ResourceLocation(KivotosRailwayMod.MOD_ID, name);
	}
}
