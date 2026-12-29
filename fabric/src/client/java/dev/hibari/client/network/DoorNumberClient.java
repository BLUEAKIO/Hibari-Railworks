package dev.hibari.client.network;

import dev.hibari.client.screen.DoorNumberPreviewScreen;
import dev.hibari.client.screen.DoorSettingsScreen;

import dev.hibari.door.number.DoorNumberNetworking;
import dev.hibari.door.number.DoorNumberService;
import dev.hibari.door.settings.DoorSettingsService;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Receives server-approved door groups and opens the local preview screen. */
public final class DoorNumberClient {
	private DoorNumberClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(DoorNumberNetworking.SETTINGS_OPEN, (client, handler, packet, sender) -> {
			var open = DoorSettingsService.Open.read(packet);
			client.execute(() -> DoorSettingsScreen.show(open, edit -> {
				FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
				edit.write(buffer);
				ClientPlayNetworking.send(DoorNumberNetworking.SETTINGS_SAVE, buffer);
			}));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> DoorNumberCache.reset(null));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			var batch = DoorNumberCache.tick(client.level, client.level != null && client.player != null
					&& ClientPlayNetworking.canSend(DoorNumberNetworking.QUERY));
			if (batch.isEmpty()) return;
			final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
			packet.writeVarInt(batch.size());
			batch.forEach(packet::writeBlockPos);
			ClientPlayNetworking.send(DoorNumberNetworking.QUERY, packet);
		});
		ClientPlayNetworking.registerGlobalReceiver(DoorNumberNetworking.SYNC, (client, handler, packet, sender) -> {
			final ResourceLocation dimension = packet.readResourceLocation();
			final int count = packet.readVarInt();
			if (count < 1 || count > DoorNumberService.MAX_SYNC_ENTRIES) return;
			final List<DoorNumberService.Entry> entries = new ArrayList<>(count);
			for (int i = 0; i < count; i++) entries.add(DoorNumberService.Entry.read(packet));
			client.execute(() -> DoorNumberCache.receive(dimension, entries));
		});
		ClientPlayNetworking.registerGlobalReceiver(DoorNumberNetworking.PREVIEW, (client, handler, packet, sender) -> {
			final int count = packet.readVarInt();
			if (count < 1 || count > 128) return;
			final boolean guangzhou = packet.readBoolean();
			final List<DoorNumberPreviewScreen.Entry> entries = new ArrayList<>(count);
			for (int i = 0; i < count; i++) {
				entries.add(new DoorNumberPreviewScreen.Entry(packet.readBlockPos(), packet.readUtf(24), packet.readUtf(24)));
			}
			client.execute(() -> client.setScreen(new DoorNumberPreviewScreen(List.copyOf(entries), guangzhou)));
		});
		ClientPlayNetworking.registerGlobalReceiver(DoorNumberNetworking.RESULT, (client, handler, packet, sender) -> {
			final boolean success = packet.readBoolean();
			final int count = packet.readVarInt();
			client.execute(() -> {
				if (client.screen instanceof DoorNumberPreviewScreen screen) screen.onResult(success, count);
				//? if <1.19 {
				/*
				else if (client.player != null) client.player.displayClientMessage(new net.minecraft.network.chat.TranslatableComponent(
				*/
				//? } else {
				else if (client.player != null) client.player.displayClientMessage(Component.translatable(
				//? }
						success ? "gui.hibarirail.door_number_saved" : "gui.hibarirail.door_number_failed", count), false);
			});
		});
	}

	/** Returns a saved group label; unknown groups are queried in small client-tick batches. */
	public static String numberAt(ClientLevel level, BlockPos anchor) {
		return DoorNumberCache.insideAt(level, anchor);
	}

	public static boolean apply(String start, List<String> inside, List<String> outside) {
		if (!ClientPlayNetworking.canSend(DoorNumberNetworking.APPLY)) return false;
		if (inside.size() != outside.size() || inside.isEmpty() || inside.size() > 128) return false;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeUtf(start.trim(), 24);
		packet.writeVarInt(inside.size());
		for (int i = 0; i < inside.size(); i++) {
			packet.writeUtf(inside.get(i).trim(), 24);
			packet.writeUtf(outside.get(i).trim(), 24);
		}
		ClientPlayNetworking.send(DoorNumberNetworking.APPLY, packet);
		return true;
	}
}
