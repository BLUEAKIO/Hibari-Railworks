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
		ForgeLegacyItemMigration.normalizePlayer(client.player);
		if (!batch.isEmpty()) ForgeDisplayNetwork.requestDoorNumbers(batch);
	}

	public static String numberAt(ClientLevel level, BlockPos anchor) {
		return DoorNumberCache.insideAt(level, anchor);
	}

	public static boolean apply(String start, List<String> inside, List<String> outside) {
		if (Minecraft.getInstance().player == null || inside.size() != outside.size()
				|| inside.isEmpty() || inside.size() > DoorNumberService.MAX_SYNC_ENTRIES) return false;
		ForgeDisplayNetwork.applyDoorNumbers(start.trim(), inside.stream().map(String::trim).toList(),
				outside.stream().map(String::trim).toList());
		return true;
	}

}
