package com.kivotosrailway.client;

import com.kivotosrailway.KrDoorNumberNetworking;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Receives server-approved door groups and opens the local preview screen. */
public final class KrDoorNumberClient {
	private KrDoorNumberClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(KrDoorNumberNetworking.PREVIEW, (client, handler, packet, sender) -> {
			final int count = packet.readVarInt();
			if (count < 1 || count > 128) return;
			final List<KrDoorNumberPreviewScreen.Entry> entries = new ArrayList<>(count);
			for (int i = 0; i < count; i++) {
				entries.add(new KrDoorNumberPreviewScreen.Entry(packet.readBlockPos(), packet.readUtf(24)));
			}
			client.execute(() -> client.setScreen(new KrDoorNumberPreviewScreen(List.copyOf(entries))));
		});
		ClientPlayNetworking.registerGlobalReceiver(KrDoorNumberNetworking.RESULT, (client, handler, packet, sender) -> {
			final boolean success = packet.readBoolean();
			final int count = packet.readVarInt();
			client.execute(() -> {
				if (client.screen instanceof KrDoorNumberPreviewScreen screen) screen.onResult(success, count);
				else if (client.player != null) client.player.displayClientMessage(Component.translatable(
						success ? "gui.hibarirail.door_number_saved" : "gui.hibarirail.door_number_failed", count), false);
			});
		});
	}

	public static boolean apply(String start) {
		if (!ClientPlayNetworking.canSend(KrDoorNumberNetworking.APPLY)) return false;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeUtf(start.trim(), 24);
		ClientPlayNetworking.send(KrDoorNumberNetworking.APPLY, packet);
		return true;
	}
}
