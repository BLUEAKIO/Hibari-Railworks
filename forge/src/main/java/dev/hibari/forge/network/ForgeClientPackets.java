package dev.hibari.forge.network;

import dev.hibari.client.network.DoorLampClient;
import dev.hibari.client.network.DoorNumberCache;
import dev.hibari.client.network.StationCodeClient;
import dev.hibari.client.screen.DoorNumberPreviewScreen;
import dev.hibari.door.lamp.DoorLampPackets;
import dev.hibari.door.number.DoorNumberService;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.List;

/** Client-only packet handling; registered packets are restricted to PLAY_TO_CLIENT. */
final class ForgeClientPackets {
	private ForgeClientPackets() { }

	static void stationSnapshot(CompoundTag snapshot) { if (snapshot != null) StationCodeClient.apply(snapshot); }

	static void lampSnapshot(DoorLampPackets.Snapshot snapshot) {
		DoorLampClient.receive(snapshot);
	}

	static void doorNumbers(ResourceLocation dimension, List<DoorNumberService.Entry> entries) {
		DoorNumberCache.receive(dimension, entries);
	}

	static void preview(ResourceLocation dimension, List<DoorNumberService.Entry> entries, boolean guangzhou) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || !client.level.dimension().location().equals(dimension)) return;
		client.setScreen(new DoorNumberPreviewScreen(entries.stream()
				.map(entry -> new DoorNumberPreviewScreen.Entry(entry.anchor(), entry.inside(), entry.outside())).toList(), guangzhou));
	}

	static void result(boolean success, int count) {
		Minecraft client = Minecraft.getInstance();
		if (client.screen instanceof DoorNumberPreviewScreen screen) screen.onResult(success, count);
		//? if <1.19 {
		/*
		else if (client.player != null) client.player.displayClientMessage(new net.minecraft.network.chat.TranslatableComponent(
		*/
		//? } else {
		else if (client.player != null) client.player.displayClientMessage(Component.translatable(
		//? }
				success ? "gui.hibarirail.door_number_saved" : "gui.hibarirail.door_number_failed", count), false);
	}
}
