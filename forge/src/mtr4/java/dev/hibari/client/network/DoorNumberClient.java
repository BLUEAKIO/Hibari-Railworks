package dev.hibari.client.network;

import dev.hibari.client.screen.DoorNumberPreviewScreen;
import dev.hibari.door.number.DoorNumberService;
import dev.hibari.door.number.DoorNumberSync;
import dev.hibari.forge.network.ForgeDoorNumberNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Batches visible door queries, retries unanswered requests and clears per-world state. */
@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class DoorNumberClient {
	private DoorNumberClient() { }

	@SubscribeEvent
	public static void tick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft client = Minecraft.getInstance();
		var batch = DoorNumberCache.tick(client.level, client.player != null);
		if (client.player == null || client.level == null) return;
		if (!batch.isEmpty()) ForgeDoorNumberNetwork.requestDoorNumbers(batch);
	}

	public static String numberAt(ClientLevel level, BlockPos anchor) {
		return DoorNumberCache.insideAt(level, anchor);
	}

	public static boolean apply(String start, List<String> inside, List<String> outside) {
		if (Minecraft.getInstance().player == null || inside.size() != outside.size()
				|| inside.isEmpty() || inside.size() > DoorNumberService.MAX_SYNC_ENTRIES) return false;
		ForgeDoorNumberNetwork.applyDoorNumbers(start.trim(), inside.stream().map(String::trim).toList(),
				outside.stream().map(String::trim).toList());
		return true;
	}

	public static void doorNumbers(DoorNumberSync packet) {
		DoorNumberCache.receive(packet);
	}

	public static void preview(ResourceLocation dimension, List<DoorNumberService.Entry> entries, boolean guangzhou) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || !client.level.dimension().location().equals(dimension)) return;
		client.setScreen(new DoorNumberPreviewScreen(entries.stream()
				.map(entry -> new DoorNumberPreviewScreen.Entry(entry.anchor(), entry.inside(), entry.outside())).toList(), guangzhou));
	}

	public static void result(boolean success, int count) {
		Minecraft client = Minecraft.getInstance();
		if (client.screen instanceof DoorNumberPreviewScreen screen) screen.onResult(success, count);
		else if (client.player != null) client.player.displayClientMessage(Component.translatable(
				success ? "gui.hibarirail.door_number_saved" : "gui.hibarirail.door_number_failed", count), false);
	}
}
