package dev.hibari.client.network;

import dev.hibari.door.HoshinoPsdDoorBlockEntity;
import dev.hibari.door.lamp.DoorLampClientCache;
import dev.hibari.door.lamp.DoorLampNetworking;
import dev.hibari.door.lamp.DoorLampPackets;
import dev.hibari.door.lamp.DoorLampRules;
import io.netty.buffer.Unpooled;
import mtr.MTRClient;
import dev.hibari.door.lamp.HoshinoLampVisual;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;

/** Fabric lifecycle and the thin rendering entry point for Hoshino. */
public final class DoorLampClient {
	private static final DoorLampClientCache CACHE = new DoorLampClientCache();
	private DoorLampClient() { }
	public static void register() {
		WorldRenderEvents.START.register(context -> CACHE.beginFrame());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> CACHE.clear());
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			world();
			if (client.level == null || client.isPaused()) return;
			CACHE.tick();
			if (!ClientPlayNetworking.canSend(DoorLampNetworking.QUERY)) return;
			DoorLampPackets.Query query = CACHE.query();
			if (query == null) return;
			FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer()); query.write(buffer);
			ClientPlayNetworking.send(DoorLampNetworking.QUERY, buffer);
		});
		ClientPlayNetworking.registerGlobalReceiver(DoorLampNetworking.SYNC, (client, handler, buffer, sender) -> {
			DoorLampPackets.Snapshot snapshot = DoorLampPackets.Snapshot.read(buffer);
			Level receivedWorld = client.level;
			client.execute(() -> { if (receivedWorld != null && receivedWorld == client.level) { world(); CACHE.receive(snapshot); } });
		});
	}
	private static void world() {
		Level level = Minecraft.getInstance().level;
		CACHE.world(level, level == null ? null : level.dimension().location());
	}
	public static float open(HoshinoPsdDoorBlockEntity entity) {
		return entity.getOpenForRender(CACHE.frame(), MTRClient.getLastFrameDuration());
	}
	private static void subscribe(Level level, BlockPos anchor) {
		world();
		var player = Minecraft.getInstance().player;
		//? if <1.18 {
		/*
		if (player != null && net.minecraft.world.phys.Vec3.atCenterOf(anchor).distanceToSqr(player.position()) <= (double) DoorLampPackets.RANGE * DoorLampPackets.RANGE)
		*/
		//? } else {
		if (player != null && anchor.distToCenterSqr(player.position()) <= (double) DoorLampPackets.RANGE * DoorLampPackets.RANGE)
		//? }
			HoshinoLampVisual.subscribe(level, anchor, CACHE);
	}
	public static DoorLampRules.Meaning meaning(Level level, BlockPos anchor) {
		subscribe(level, anchor);
		return HoshinoLampVisual.meaning(level, anchor, CACHE, MTRClient.getLastFrameDuration());
	}
	public static boolean lit(Level level, BlockPos anchor) {
		return HoshinoLampVisual.lit(level, anchor, meaning(level, anchor));
	}
	public static boolean lit(Level level, BlockPos anchor, boolean ordinary) {
		subscribe(level, anchor);
		return HoshinoLampVisual.lit(level, anchor, CACHE, ordinary);
	}
}
