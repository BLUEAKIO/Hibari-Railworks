package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdDisplayData;
import com.kivotosrailway.KrPsdDisplayNetworking;
import com.kivotosrailway.KrPsdDoorGroup;
import mtr.client.ClientData;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

public final class KrPsdDisplayClient {
	private static final Map<KrPsdDisplayData.Scope, KrPsdDisplayData.Config> CONFIGS = new HashMap<>();
	private static final Map<KrPsdDisplayData.GroupScope, KrPsdDisplayData.Config> GROUPS = new HashMap<>();
	private static final Set<KrPsdDisplayData.Scope> GROUPED_SCOPES = new HashSet<>();
	private static final Map<GroupQuery, CachedRange> RANGES = new HashMap<>();
	private record GroupQuery(KrPsdDisplayData.Scope scope, BlockPos pos) { }
	private record CachedRange(KrPsdDoorGroup.Range range, long computedAt) { }
	private static ResourceKey<Level> dimension;
	private static boolean ready;
	private static int revision;
	private static int nextRequestId;
	private static int pendingRequestId = -1;
	private static long pendingSince;
	private static BiConsumer<Integer, Long> pendingResult;
	public static final int TIMEOUT = -1;

	private KrPsdDisplayClient() {
	}

	public static void register() {
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (pendingRequestId >= 0 && System.nanoTime() - pendingSince > 10_000_000_000L) {
				pendingRequestId = -1;
				final BiConsumer<Integer, Long> callback = pendingResult;
				pendingResult = null;
				if (callback != null) callback.accept(TIMEOUT, 0L);
			}
			final ResourceKey<Level> current = client.level == null ? null : client.level.dimension();
			if (!java.util.Objects.equals(current, dimension)) {
				clear();
				dimension = current;
				if (current != null) request();
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(KrPsdDisplayNetworking.SNAPSHOT, (client, handler, packet, sender) -> {
			final ResourceLocation snapshotDimension = packet.readResourceLocation();
			final CompoundTag snapshot = packet.readNbt();
			client.execute(() -> {
				if (client.level == null || !client.level.dimension().location().equals(snapshotDimension)) return;
				dimension = client.level.dimension();
				CONFIGS.clear();
				CONFIGS.putAll(KrPsdDisplayData.readSnapshot(snapshot));
				GROUPS.clear();
				GROUPS.putAll(KrPsdDisplayData.readGroupSnapshot(snapshot));
				GROUPED_SCOPES.clear();
				GROUPS.forEach((scope, config) -> {
					if (config.manual()) GROUPED_SCOPES.add(scope.platform());
				});
				RANGES.clear();
				ready = true;
				revision++;
				KrLanzhouPsdSignTextureCache.invalidate();
				KrLanzhouPsdRouteTextureCache.invalidate();
				KrTokyuPsdTextureCache.invalidate();
				KrBasicPsdRouteTextureCache.invalidate();
				KrPsdMultiServiceTextureCache.invalidate();
			});
		});
		ClientPlayNetworking.registerGlobalReceiver(KrPsdDisplayNetworking.RESULT, (client, handler, packet, sender) -> {
			final int requestId = packet.readVarInt();
			final int status = packet.readVarInt();
			final long newRevision = packet.readLong();
			client.execute(() -> {
				if (requestId != pendingRequestId) return;
				pendingRequestId = -1;
				final BiConsumer<Integer, Long> callback = pendingResult;
				pendingResult = null;
				if (callback != null) callback.accept(status, newRevision);
			});
		});
	}

	public static void request() {
		if (ClientPlayNetworking.canSend(KrPsdDisplayNetworking.REQUEST)) {
			ClientPlayNetworking.send(KrPsdDisplayNetworking.REQUEST, new FriendlyByteBuf(Unpooled.buffer()));
		}
	}

	public static boolean save(KrPsdDisplayData.Scope scope, long expectedRevision, boolean manual,
			List<Long> routeIds, Map<Long, KrPsdDisplayData.ServiceMeta> metadata,
			BlockPos groupPos, boolean batch, BiConsumer<Integer, Long> result) {
		if (!ready || dimension == null || pendingRequestId >= 0
				|| !ClientPlayNetworking.canSend(KrPsdDisplayNetworking.SAVE)) return false;
		final KrPsdDoorGroup.Range groupRange = groupPos == null ? null : groupRange(scope, groupPos);
		if (groupPos != null && (groupRange == null || groupRange.length() < 2)) return false;
		final int requestId = nextRequestId++;
		pendingRequestId = requestId;
		pendingSince = System.nanoTime();
		pendingResult = result;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeVarInt(requestId);
		packet.writeResourceLocation(dimension.location());
		packet.writeUtf(scope.style().id(), 16);
		packet.writeLong(scope.stationId());
		packet.writeLong(scope.platformId());
		packet.writeUtf(scope.facing().getName(), 8);
		packet.writeBoolean(groupPos != null);
		if (groupPos != null) {
			packet.writeBlockPos(groupPos);
			packet.writeBlockPos(groupRange.first());
			packet.writeBlockPos(groupRange.last());
		}
		packet.writeBoolean(batch);
		packet.writeLong(KrPsdDisplayData.groupToken(scope, GROUPS));
		packet.writeLong(expectedRevision);
		packet.writeBoolean(manual);
		packet.writeVarInt(routeIds.size());
		routeIds.forEach(packet::writeLong);
		packet.writeVarInt(metadata.size());
		metadata.forEach((routeId, meta) -> {
			packet.writeLong(routeId);
			packet.writeUtf(meta.typeZh(), 64);
			packet.writeUtf(meta.typeEn(), 64);
			packet.writeUtf(meta.marker(), 16);
			packet.writeUtf(meta.lineGroupZh(), 64);
			packet.writeUtf(meta.lineGroupEn(), 64);
			packet.writeUtf(meta.branchZh(), 64);
			packet.writeUtf(meta.branchEn(), 64);
			packet.writeBoolean(meta.enabled());
			packet.writeBoolean(meta.showStops());
			packet.writeBoolean(meta.showDestination());
			packet.writeUtf(meta.typeId(), 64);
			packet.writeUtf(meta.lineGroupId(), 64);
			packet.writeUtf(meta.branchId(), 64);
		});
		ClientPlayNetworking.send(KrPsdDisplayNetworking.SAVE, packet);
		return true;
	}

	public static KrPsdDisplayData.Config get(KrPsdDisplayData.Scope scope) {
		if (!ready) return KrPsdDisplayData.WAITING;
		return CONFIGS.getOrDefault(scope, KrPsdDisplayData.AUTO);
	}

	public static KrPsdDoorGroup.Range groupRange(KrPsdDisplayData.Scope scope, BlockPos displayPos) {
		final var level = net.minecraft.client.Minecraft.getInstance().level;
		if (level == null) return null;
		final GroupQuery key = new GroupQuery(scope, displayPos.immutable());
		final long now = System.nanoTime();
		final CachedRange cached = RANGES.get(key);
		if (cached != null && now - cached.computedAt() < 500_000_000L) return cached.range();
		final KrPsdDoorGroup.Range range = KrPsdDoorGroup.find(level, displayPos, scope,
				ClientData.PLATFORMS, ClientData.DATA_CACHE);
		if (RANGES.size() > 1024) RANGES.clear();
		RANGES.put(key, new CachedRange(range, now));
		return range;
	}

	public static KrPsdDisplayData.Config getGroup(KrPsdDisplayData.GroupScope scope) {
		return ready ? GROUPS.getOrDefault(scope, KrPsdDisplayData.AUTO) : KrPsdDisplayData.WAITING;
	}

	public static int activeGroupCount(KrPsdDisplayData.Scope scope) {
		return KrPsdDisplayData.activeGroupCount(scope, GROUPS);
	}

	public static KrPsdDisplayData.Config effective(KrPsdDisplayData.Scope scope, BlockPos displayPos) {
		if (!GROUPED_SCOPES.contains(scope)) return get(scope);
		final KrPsdDoorGroup.Range range = groupRange(scope, displayPos);
		if (range != null) {
			final KrPsdDisplayData.Config override = getGroup(new KrPsdDisplayData.GroupScope(scope, range));
			if (override.manual()) return override;
		}
		return get(scope);
	}

	public static boolean isReady() {
		return ready;
	}

	public static int revision() {
		return revision;
	}

	public static Map<KrPsdDisplayData.Scope, KrPsdDisplayData.Config> configuredPlatforms() {
		return ready ? Map.copyOf(CONFIGS) : Map.of();
	}

	public static Map<KrPsdDisplayData.GroupScope, KrPsdDisplayData.Config> configuredGroups() {
		return ready ? Map.copyOf(GROUPS) : Map.of();
	}

	private static void clear() {
		final BiConsumer<Integer, Long> callback = pendingResult;
		CONFIGS.clear();
		GROUPS.clear();
		GROUPED_SCOPES.clear();
		RANGES.clear();
		ready = false;
		pendingRequestId = -1;
		pendingResult = null;
		dimension = null;
		revision++;
		if (callback != null) callback.accept(KrPsdDisplayNetworking.DISCONNECTED, 0L);
	}
}
