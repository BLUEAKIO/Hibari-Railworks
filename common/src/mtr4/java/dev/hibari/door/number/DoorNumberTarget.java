package dev.hibari.door.number;

import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.PlatformDesign;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import org.mtr.mod.block.BlockPSDAPGDoorBase;

final class DoorNumberTarget {
	private DoorNumberTarget() { }

	static boolean canEdit(ServerPlayer player) {
		GameType mode = player.gameMode.getGameModeForPlayer();
		return mode == GameType.CREATIVE || mode == GameType.SURVIVAL;
	}

	static boolean isGuangzhou(Block block) { return HibariRailworksFacilities.design(block) == PlatformDesign.GUANGZHOU; }

	static boolean supportsNumbering(Block block) {
		return block instanceof BlockPSDAPGDoorBase && HibariRailworksFacilities.design(block) != null;
	}
}
