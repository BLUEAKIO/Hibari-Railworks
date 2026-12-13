package dev.hibari.client.network;

import dev.hibari.door.number.DoorNumberService;
import dev.hibari.forge.ForgeLegacyItemMigration;
import dev.hibari.forge.network.ForgeDisplayNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Batches visible door queries, retries unanswered requests and clears per-world state. */
@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class DoorNumberClient {
	private static final Map<Long, String> NUMBERS = new HashMap<>();
	private static final Set<Long> PENDING = new HashSet<>();
	private static final Map<Long, Integer> REQUESTED = new HashMap<>();
	private static ClientLevel world;
	private static int ticks;

	private DoorNumberClient() { }

	@SubscribeEvent
	public static void tick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft client = Minecraft.getInstance();
		if (world != client.level) clear(client.level);
		if (client.player == null || client.level == null) return;
		// Keep predicted inventory/cursor tooltips consistent with the server conversion.
		ForgeLegacyItemMigration.normalizePlayer(client.player);
		ticks++;
		REQUESTED.entrySet().removeIf(entry -> ticks - entry.getValue() >= 40);
		if (ticks % 5 != 0 || PENDING.isEmpty()) return;
		List<Long> batch = PENDING.stream().limit(DoorNumberService.MAX_SYNC_ENTRIES).toList();
		for (long pos : batch) { PENDING.remove(pos); REQUESTED.put(pos, ticks); }
		ForgeDisplayNetwork.requestDoorNumbers(batch.stream().map(BlockPos::of).toList());
	}

	public static String numberAt(ClientLevel level, BlockPos anchor) {
		if (level == null || level != Minecraft.getInstance().level) return "";
		if (world != level) clear(level);
		long pos = anchor.asLong();
		var player = Minecraft.getInstance().player;
		if (player != null && player.blockPosition().closerThan(anchor, 192)
				&& !NUMBERS.containsKey(pos) && !REQUESTED.containsKey(pos)) PENDING.add(pos);
		return NUMBERS.getOrDefault(pos, "");
	}

	public static void receive(BlockPos pos, String label) {
		NUMBERS.put(pos.asLong(), label);
		PENDING.remove(pos.asLong());
		REQUESTED.remove(pos.asLong());
	}

	public static boolean apply(String start, List<String> inside, List<String> outside) {
		if (Minecraft.getInstance().player == null || inside.size() != outside.size()
				|| inside.isEmpty() || inside.size() > DoorNumberService.MAX_SYNC_ENTRIES) return false;
		ForgeDisplayNetwork.applyDoorNumbers(start.trim(), inside.stream().map(String::trim).toList(),
				outside.stream().map(String::trim).toList());
		return true;
	}

	public static void clear(ClientLevel level) {
		NUMBERS.clear(); PENDING.clear(); REQUESTED.clear(); world = level; ticks = 0;
	}
}
