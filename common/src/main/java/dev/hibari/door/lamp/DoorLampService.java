package dev.hibari.door.lamp;

import dev.hibari.common.PacketRateLimiter;
import mtr.data.RailwayData;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Server-thread subscriptions and station detection. One calculation per platform, never per renderer. */
public final class DoorLampService {
	@FunctionalInterface public interface Transport { void send(ServerPlayer player, DoorLampPackets.Snapshot packet); }
	private static final class Subscription {
		final ResourceLocation dimension;
		final LinkedHashMap<BlockPos, Long> anchors = new LinkedHashMap<>(32, 0.75F, true);
		List<DoorLampPackets.Group> lastGroups = List.of();
		List<DoorLampPackets.Platform> lastPlatforms = List.of();
		long lastSent = Long.MIN_VALUE / 2;
		boolean dirty = true;
		Subscription(ResourceLocation dimension) { this.dimension = dimension; }
	}
	private static final class WorldState {
		final PlatformWarningTracker tracker = new PlatformWarningTracker();
		final YmtrPlatformTrainAdapter trains = new YmtrPlatformTrainAdapter();
		Set<Long> watched = Set.of();
		Map<Long, Integer> warnings = Map.of();
		long lastUsed;
	}
	private final DoorLampGroupAdapter adapter;
	private final Transport transport;
	private final PacketRateLimiter queries = new PacketRateLimiter(256, 256);
	private final Map<UUID, Subscription> subscriptions = new HashMap<>();
	private final Map<ServerLevel, WorldState> worlds = new HashMap<>();
	private long revision;

	public DoorLampService(DoorLampGroupAdapter adapter, Transport transport) {
		this.adapter = adapter; this.transport = transport;
	}

	/** Called before enqueuing work from the network thread. */
	public boolean allowQuery(UUID player, int count) {
		return count > 0 && count <= DoorLampPackets.MAX_QUERY && queries.allow(player, count);
	}

	public void query(ServerPlayer player, DoorLampPackets.Query packet) {
		//? if <1.20 {
		/*
		ServerLevel level = player.getLevel();
		*/
		//? } else {
		ServerLevel level = player.serverLevel();
		//? }
		if (!level.dimension().location().equals(packet.dimension()) || packet.anchors().size() > DoorLampPackets.MAX_QUERY) return;
		Subscription subscription = subscriptions.computeIfAbsent(player.getUUID(), ignored -> new Subscription(packet.dimension()));
		if (!subscription.dimension.equals(packet.dimension())) {
			subscription = new Subscription(packet.dimension()); subscriptions.put(player.getUUID(), subscription);
		}
		RailwayData railway = RailwayData.getInstance(level);
		for (BlockPos anchor : packet.anchors()) {
			if (!inRange(player, anchor) || !level.hasChunkAt(anchor) || level.isOutsideBuildHeight(anchor)) continue;
			DoorLampGroupAdapter.Group group = adapter.read(level, railway, anchor);
			if (group == null) continue;
			subscription.anchors.put(anchor.immutable(), level.getGameTime() + 100);
			while (subscription.anchors.size() > DoorLampPackets.MAX_GROUPS) {
				subscription.anchors.remove(subscription.anchors.keySet().iterator().next());
			}
		}
		subscription.dirty = true;
	}

	public void tick(MinecraftServer server) {
		worlds.keySet().removeIf(level -> server.getLevel(level.dimension()) != level);
		subscriptions.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			//? if <1.20 {
			/*
			return player == null || !player.level.dimension().location().equals(entry.getValue().dimension);
			*/
			//? } else {
			return player == null || !player.level().dimension().location().equals(entry.getValue().dimension);
			//? }
		});
		for (ServerLevel level : server.getAllLevels()) {
			long tick = level.getGameTime();
			if (tick % DoorLampRules.DETECTION_TICKS != 0) continue;
			Map<UUID, Subscription> viewers = new HashMap<>();
			for (var entry : subscriptions.entrySet()) {
				if (!entry.getValue().dimension.equals(level.dimension().location())) continue;
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				entry.getValue().anchors.entrySet().removeIf(anchor -> anchor.getValue() < tick || !inRange(player, anchor.getKey()));
				if (!entry.getValue().anchors.isEmpty()) viewers.put(entry.getKey(), entry.getValue());
			}
			WorldState state = worlds.get(level);
			if (viewers.isEmpty() && (state == null || tick - state.lastUsed > 120)) { worlds.remove(level); continue; }
			if (state == null) { state = new WorldState(); worlds.put(level, state); }
			RailwayData railway = RailwayData.getInstance(level);
			Map<BlockPos, DoorLampPackets.Group> groups = new HashMap<>();
			Set<Long> watched = new HashSet<>();
			for (Subscription viewer : viewers.values()) for (BlockPos anchor : viewer.anchors.keySet()) {
				if (groups.containsKey(anchor)) continue;
				DoorLampGroupAdapter.Group group = level.hasChunkAt(anchor) ? adapter.read(level, railway, anchor) : null;
				groups.put(anchor, group == null ? new DoorLampPackets.Group(anchor, 0, DoorLampRules.Eligibility.UNKNOWN) :
						new DoorLampPackets.Group(anchor, group.platformId(), group.eligibility()));
				if (group != null && group.platformId() != 0) watched.add(group.platformId());
			}
			if (!viewers.isEmpty()) { state.lastUsed = tick; state.watched = Set.copyOf(watched); }
			// Do not filter watched platforms by door eligibility. Every door may be locked or redstone-controlled.
			state.warnings = state.tracker.update(state.trains.collect(railway, state.watched, tick), tick);
			for (var viewer : viewers.entrySet()) {
				Subscription subscription = viewer.getValue();
				List<DoorLampPackets.Group> groupList = subscription.anchors.keySet().stream().map(groups::get)
						.sorted(Comparator.comparingLong(group -> group.anchor().asLong())).toList();
				List<DoorLampPackets.Platform> platformList = new ArrayList<>();
				groupList.stream().map(DoorLampPackets.Group::platformId).filter(id -> id != 0).distinct().sorted()
						.forEach(id -> platformList.add(new DoorLampPackets.Platform(id, worlds.get(level).warnings.getOrDefault(id, 0))));
				if (!subscription.dirty && groupList.equals(subscription.lastGroups) && platformList.equals(subscription.lastPlatforms)
						&& tick - subscription.lastSent < 20) continue;
				transport.send(server.getPlayerList().getPlayer(viewer.getKey()), new DoorLampPackets.Snapshot(
						level.dimension().location(), ++revision, tick, groupList, List.copyOf(platformList)));
				subscription.lastGroups = groupList; subscription.lastPlatforms = List.copyOf(platformList);
				subscription.lastSent = tick; subscription.dirty = false;
			}
		}
		subscriptions.values().removeIf(subscription -> subscription.anchors.isEmpty());
	}

	private static boolean inRange(ServerPlayer player, BlockPos anchor) {
		//? if <1.18 {
		/*
		return net.minecraft.world.phys.Vec3.atCenterOf(anchor).distanceToSqr(player.position()) <= (double) DoorLampPackets.RANGE * DoorLampPackets.RANGE;
		*/
		//? } else {
		return anchor.distToCenterSqr(player.position()) <= (double) DoorLampPackets.RANGE * DoorLampPackets.RANGE;
		//? }
	}
	public void forget(UUID player) { subscriptions.remove(player); queries.remove(player); }
	public void clear() { subscriptions.clear(); worlds.clear(); queries.clear(); revision = 0; }
}
