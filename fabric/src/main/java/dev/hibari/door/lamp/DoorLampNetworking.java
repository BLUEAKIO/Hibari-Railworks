package dev.hibari.door.lamp;

import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Fabric hooks/transport; warning and exclusion decisions stay in common. */
public final class DoorLampNetworking {
	public static final ResourceLocation QUERY = new ResourceLocation("hibarirail", "door_lamp_query");
	public static final ResourceLocation SYNC = new ResourceLocation("hibarirail", "door_lamp_sync");
	private static final DoorLampService SERVICE = new DoorLampService(new HoshinoLampGroupAdapter(), (player, snapshot) -> {
		if (!ServerPlayNetworking.canSend(player, SYNC)) return;
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		snapshot.write(buffer); ServerPlayNetworking.send(player, SYNC, buffer);
	});
	private DoorLampNetworking() { }
	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SERVICE::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SERVICE.forget(handler.player.getUUID()));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> SERVICE.forget(player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SERVICE.clear());
		ServerPlayNetworking.registerGlobalReceiver(QUERY, (server, player, handler, buffer, sender) -> {
			DoorLampPackets.Query query = DoorLampPackets.Query.read(buffer);
			if (SERVICE.allowQuery(player.getUUID(), query.anchors().size())) server.execute(() -> SERVICE.query(player, query));
		});
	}
}
