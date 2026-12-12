package dev.hibari.forge.network;

import dev.hibari.client.network.DoorNumberClient;
import dev.hibari.client.network.StationCodeClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/** Client-only packet handling, loaded only after receiving a client-bound message. */
final class ForgeClientPackets {
	private ForgeClientPackets() { }

	static void stationSnapshot(CompoundTag snapshot) {
		StationCodeClient.apply(snapshot);
	}

	static void doorNumber(ResourceLocation dimension, BlockPos pos, String label) {
		var level = Minecraft.getInstance().level;
		if (level != null && level.dimension().location().equals(dimension)) {
			DoorNumberClient.receive(pos, label);
		}
	}
}
