package dev.hibari.forge.network;

import dev.hibari.door.lamp.DoorLampPackets;
import dev.hibari.door.lamp.DoorLampService;
import dev.hibari.door.lamp.HoshinoLampGroupAdapter;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** Dedicated lamp channel; does not change the existing display/numbering protocol. */
@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForgeDoorLampNetwork {
	private static final String VERSION = "1";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
			new ResourceLocation("hibarirail", "door_lamps"), () -> VERSION, VERSION::equals, VERSION::equals);
	private static final DoorLampService SERVICE = new DoorLampService(new HoshinoLampGroupAdapter(),
			(player, packet) -> CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet));
	private ForgeDoorLampNetwork() { }
	public static void register() {
		CHANNEL.registerMessage(0, DoorLampPackets.Query.class, DoorLampPackets.Query::write, DoorLampPackets.Query::read, (packet, supplier) -> {
			var context = supplier.get(); var player = context.getSender();
			if (player != null && SERVICE.allowQuery(player.getUUID(), packet.anchors().size())) context.enqueueWork(() -> SERVICE.query(player, packet));
			context.setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_SERVER));
		CHANNEL.registerMessage(1, DoorLampPackets.Snapshot.class, DoorLampPackets.Snapshot::write, DoorLampPackets.Snapshot::read, (packet, supplier) -> {
			var context = supplier.get();
			context.enqueueWork(() -> ForgeClientPackets.lampSnapshot(packet));
			context.setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}
	public static void query(DoorLampPackets.Query query) { CHANNEL.sendToServer(query); }
	@SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase == TickEvent.Phase.END) SERVICE.tick(event.getServer());
	}
	@SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { SERVICE.forget(event.getEntity().getUUID()); }
	@SubscribeEvent public static void changeWorld(PlayerEvent.PlayerChangedDimensionEvent event) { SERVICE.forget(event.getEntity().getUUID()); }
	@SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) { SERVICE.forget(event.getEntity().getUUID()); }
	@SubscribeEvent public static void stopped(ServerStoppedEvent event) { SERVICE.clear(); }
}
