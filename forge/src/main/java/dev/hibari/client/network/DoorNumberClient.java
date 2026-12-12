package dev.hibari.client.network;

import dev.hibari.forge.network.ForgeDisplayNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Queries door-group labels once per loaded world and position. */
public final class DoorNumberClient {
	private static final Map<Long, String> NUMBERS = new HashMap<>();
	private static final Set<Long> REQUESTED = new HashSet<>();
	private static ClientLevel world;

	private DoorNumberClient() { }

	public static String numberAt(ClientLevel level, BlockPos anchor) {
		if (level == null || level != Minecraft.getInstance().level) return "";
		if (world != level) clear(level);
		long pos = anchor.asLong();
		var player = Minecraft.getInstance().player;
		if (player != null && player.blockPosition().closerThan(anchor, 64)
				&& REQUESTED.add(pos)) ForgeDisplayNetwork.requestDoorNumber(anchor);
		return NUMBERS.getOrDefault(pos, "");
	}

	public static void receive(BlockPos pos, String label) {
		NUMBERS.put(pos.asLong(), label);
	}

	public static void clear(ClientLevel level) {
		NUMBERS.clear();
		REQUESTED.clear();
		world = level;
	}
}
