package dev.hibari.door.lamp;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Client-thread cache without Minecraft client/loader dependencies. Expired state never forces a warning. */
public final class DoorLampClientCache {
	private static final class Visible {
		long touched;
		long requestAt;
		long received = Long.MIN_VALUE / 2;
		DoorLampPackets.Group group;
	}
	private final LinkedHashMap<BlockPos, Visible> visible = new LinkedHashMap<>(32, 0.75F, true);
	private final Map<Long, Integer> platforms = new HashMap<>();
	private Object world;
	private ResourceLocation dimension;
	private long ticks;
	private long revision = -1;
	private long frame;

	public void world(Object identity, ResourceLocation dimension) {
		if (world == identity) return;
		clear(); this.world = identity; this.dimension = dimension;
	}
	public void clear() { visible.clear(); platforms.clear(); world = null; dimension = null; ticks = 0; revision = -1; }
	public void beginFrame() { frame++; }
	public long frame() { return frame; }
	public void tick() {
		ticks++; visible.values().removeIf(value -> ticks - value.touched > 60);
		platforms.keySet().removeIf(id -> visible.values().stream().noneMatch(value -> value.group != null && value.group.platformId() == id));
	}
	public void touch(BlockPos anchor) {
		Visible value = visible.computeIfAbsent(anchor.immutable(), ignored -> new Visible());
		value.touched = ticks;
		while (visible.size() > DoorLampPackets.MAX_GROUPS) visible.remove(visible.keySet().iterator().next());
	}
	public DoorLampPackets.Query query() {
		if (dimension == null || ticks % 5 != 0) return null;
		List<BlockPos> anchors = new ArrayList<>();
		for (var entry : visible.entrySet()) {
			Visible value = entry.getValue();
			if (value.requestAt > ticks) continue;
			anchors.add(entry.getKey()); value.requestAt = ticks + 40;
			if (anchors.size() == DoorLampPackets.MAX_QUERY) break;
		}
		return anchors.isEmpty() ? null : new DoorLampPackets.Query(dimension, List.copyOf(anchors));
	}
	public void receive(DoorLampPackets.Snapshot snapshot) {
		if (!snapshot.dimension().equals(dimension) || snapshot.revision() <= revision) return;
		revision = snapshot.revision();
		for (DoorLampPackets.Group group : snapshot.groups()) {
			Visible value = visible.get(group.anchor());
			if (value != null) { value.group = group; value.received = ticks; }
		}
		for (DoorLampPackets.Platform platform : snapshot.platforms()) platforms.put(platform.id(), platform.warnings());
	}
	public DoorLampRules.Meaning meaning(BlockPos anchor, float first, float second) {
		Visible value = visible.get(anchor);
		if (value == null || value.group == null || ticks - value.received > 60)
			return DoorLampRules.meaning(DoorLampRules.Eligibility.UNKNOWN, 0, first, second);
		return DoorLampRules.meaning(value.group.eligibility(), platforms.getOrDefault(value.group.platformId(), 0), first, second);
	}
}
