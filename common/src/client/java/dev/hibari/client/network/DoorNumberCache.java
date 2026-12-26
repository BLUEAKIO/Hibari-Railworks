package dev.hibari.client.network;

import dev.hibari.door.number.DoorNumberService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One query and one cache entry per door pair, shared by the two signs. */
public final class DoorNumberCache {
	private static final int LIMIT = 4096;
	private record Cached(DoorNumberService.Entry entry, int received) { }
	private static final Map<Long, Cached> numbers = new LinkedHashMap<>(256, 0.75f, true);
	private static final Set<Long> pending = new HashSet<>();
	private static final Map<Long, Integer> requested = new HashMap<>();
	private static ClientLevel world;
	private static int ticks;

	private DoorNumberCache() { }

	static void reset(ClientLevel level) {
		numbers.clear();
		pending.clear();
		requested.clear();
		world = level;
		ticks = 0;
	}

	static List<BlockPos> tick(ClientLevel level, boolean connected) {
		if (world != level) reset(level);
		if (level == null || !connected) return List.of();
		requested.entrySet().removeIf(entry -> ticks - entry.getValue() >= 40);
		if (++ticks % 20 == 0) {
			numbers.entrySet().removeIf(item -> ticks - item.getValue().received() >= 1200
					|| !level.hasChunkAt(item.getValue().entry().anchor()));
			pending.removeIf(pos -> !level.hasChunkAt(BlockPos.of(pos)));
		}
		if (ticks % 5 != 0 || pending.isEmpty()) return List.of();
		var batch = pending.stream().limit(DoorNumberService.MAX_SYNC_ENTRIES).map(BlockPos::of).toList();
		for (var pos : batch) {
			pending.remove(pos.asLong());
			requested.put(pos.asLong(), ticks);
		}
		return batch;
	}

	public static void receive(ResourceLocation dimension, List<DoorNumberService.Entry> entries) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null || !level.dimension().location().equals(dimension)) return;
		if (world != level) reset(level);
		for (var entry : entries) {
			long pos = entry.anchor().asLong();
			numbers.put(pos, new Cached(entry, ticks));
			if (numbers.size() > LIMIT) numbers.remove(numbers.keySet().iterator().next());
			pending.remove(pos);
			requested.remove(pos);
		}
	}

	private static DoorNumberService.Entry lookup(ClientLevel level, BlockPos anchor) {
		Minecraft client = Minecraft.getInstance();
		if (level == null || level != client.level) return null;
		if (world != level) reset(level);
		long pos = anchor.asLong();
		var entry = numbers.get(pos);
		if ((entry == null || ticks - entry.received() >= 600) && pending.size() < LIMIT
				&& !requested.containsKey(pos) && client.player != null
				&& client.player.blockPosition().closerThan(anchor, 192)) pending.add(pos);
		return entry == null ? null : entry.entry();
	}

	public static String insideAt(ClientLevel level, BlockPos anchor) {
		var entry = lookup(level, anchor);
		return entry == null ? "" : entry.inside();
	}

	public static String outsideAt(ClientLevel level, BlockPos anchor) {
		var entry = lookup(level, anchor);
		return entry == null ? "" : entry.outside();
	}
}
