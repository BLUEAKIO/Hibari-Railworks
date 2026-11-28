package com.kivotosrailway.client;

import com.kivotosrailway.KrDoorNumberNetworking;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Receives server-approved door groups and opens the local preview screen. */
public final class KrDoorNumberClient {
	private static final Map<Long, String> NUMBERS = new HashMap<>();
	private static final Set<Long> PENDING = new HashSet<>();
	private static final Set<Long> REQUESTED = new HashSet<>();
	private static ClientLevel world;
	private static int ticks;

	private KrDoorNumberClient() {
	}

	public static void register() {
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (world != client.level) {
				clear();
				world = client.level;
			}
			if (++ticks % 5 != 0 || PENDING.isEmpty() || !ClientPlayNetworking.canSend(KrDoorNumberNetworking.QUERY)) return;
			final List<Long> batch = PENDING.stream().limit(128).toList();
			final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
			packet.writeVarInt(batch.size());
			for (final long pos : batch) {
				packet.writeBlockPos(BlockPos.of(pos));
				PENDING.remove(pos);
				REQUESTED.add(pos);
			}
			ClientPlayNetworking.send(KrDoorNumberNetworking.QUERY, packet);
		});
		ClientPlayNetworking.registerGlobalReceiver(KrDoorNumberNetworking.SYNC, (client, handler, packet, sender) -> {
			final ResourceLocation dimension = packet.readResourceLocation();
			final int count = packet.readVarInt();
			if (count < 0 || count > 128) return;
			final List<NumberEntry> entries = new ArrayList<>(count);
			for (int i = 0; i < count; i++) entries.add(new NumberEntry(packet.readBlockPos().asLong(), packet.readUtf(24)));
			client.execute(() -> {
				if (client.level == null || !client.level.dimension().location().equals(dimension)) return;
				for (final NumberEntry entry : entries) {
					NUMBERS.put(entry.pos(), entry.label());
					PENDING.remove(entry.pos());
					REQUESTED.remove(entry.pos());
				}
			});
		});
		ClientPlayNetworking.registerGlobalReceiver(KrDoorNumberNetworking.PREVIEW, (client, handler, packet, sender) -> {
			final int count = packet.readVarInt();
			if (count < 1 || count > 128) return;
			final boolean guangzhou = packet.readBoolean();
			final List<KrDoorNumberPreviewScreen.Entry> entries = new ArrayList<>(count);
			for (int i = 0; i < count; i++) {
				entries.add(new KrDoorNumberPreviewScreen.Entry(packet.readBlockPos(), packet.readUtf(24), packet.readUtf(24)));
			}
			client.execute(() -> client.setScreen(new KrDoorNumberPreviewScreen(List.copyOf(entries), guangzhou)));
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

	/** Returns a saved group label; unknown groups are queried in small client-tick batches. */
	public static String numberAt(ClientLevel level, BlockPos anchor) {
		if (level == null || level != Minecraft.getInstance().level) return "";
		if (world != level) {
			clear();
			world = level;
		}
		final long pos = anchor.asLong();
		if (!NUMBERS.containsKey(pos) && !REQUESTED.contains(pos)) PENDING.add(pos);
		return NUMBERS.getOrDefault(pos, "");
	}

	private static void clear() {
		NUMBERS.clear();
		PENDING.clear();
		REQUESTED.clear();
		world = null;
		ticks = 0;
	}

	private record NumberEntry(long pos, String label) { }

	public static boolean apply(String start, List<String> inside, List<String> outside) {
		if (!ClientPlayNetworking.canSend(KrDoorNumberNetworking.APPLY)) return false;
		if (inside.size() != outside.size() || inside.isEmpty() || inside.size() > 128) return false;
		final FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
		packet.writeUtf(start.trim(), 24);
		packet.writeVarInt(inside.size());
		for (int i = 0; i < inside.size(); i++) {
			packet.writeUtf(inside.get(i).trim(), 24);
			packet.writeUtf(outside.get(i).trim(), 24);
		}
		ClientPlayNetworking.send(KrDoorNumberNetworking.APPLY, packet);
		return true;
	}
}
