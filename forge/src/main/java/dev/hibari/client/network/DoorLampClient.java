package dev.hibari.client.network;

import dev.hibari.door.HoshinoPsdDoorBlockEntity;
import dev.hibari.door.lamp.DoorLampClientCache;
import dev.hibari.door.lamp.DoorLampPackets;
import dev.hibari.door.lamp.DoorLampRules;
import dev.hibari.forge.network.ForgeDoorLampNetwork;
import mtr.MTRClient;
import dev.hibari.door.lamp.HoshinoLampVisual;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Forge lifecycle and the thin rendering entry point for Hoshino. */
@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class DoorLampClient {
	private static final DoorLampClientCache CACHE = new DoorLampClientCache();
	private DoorLampClient() { }
	@SubscribeEvent public static void frame(TickEvent.RenderTickEvent event) { if (event.phase == TickEvent.Phase.START) CACHE.beginFrame(); }
	//? if <1.19 {
	/*
	@SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggedOutEvent event) { CACHE.clear(); }
	*/
	//? } else {
	@SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { CACHE.clear(); }
	//? }
	@SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END) return;
		world();
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.isPaused()) return;
		CACHE.tick(); DoorLampPackets.Query query = CACHE.query();
		if (query != null && client.getConnection() != null) ForgeDoorLampNetwork.query(query);
	}
	public static void receive(DoorLampPackets.Snapshot snapshot) { world(); CACHE.receive(snapshot); }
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
