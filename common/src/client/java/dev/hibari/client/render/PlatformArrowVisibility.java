package dev.hibari.client.render;

import dev.hibari.door.HibariRailworksFacilities;
import mtr.block.BlockPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Selects the arrow-free YMTR platform model while rendering under a Hibari door row. */
public final class PlatformArrowVisibility {
	private PlatformArrowVisibility() {
	}

	public static BlockState withoutNativeArrow(BlockState state, BlockPos pos, BlockAndTintGetter level) {
		if (!(state.getBlock() instanceof BlockPlatform) || !state.hasProperty(BlockPlatform.SIDE)
				|| state.getValue(BlockPlatform.SIDE) == 0) return state;

		// Hibari doors and glass all draw their own ground guide. Hide the YMTR
		// native arrow not only under the Hibari block itself, but also on the
		// platform cell immediately beside it, where the outer end of the
		// guide sits.
		final BlockPos above = pos.above();
		if (isHibariPsdPart(level.getBlockState(above).getBlock())) {
			return state.setValue(BlockPlatform.SIDE, 0);
		}
		for (final Direction direction : Direction.Plane.HORIZONTAL) {
			if (isHibariPsdPart(level.getBlockState(above.relative(direction)).getBlock())) {
				return state.setValue(BlockPlatform.SIDE, 0);
			}
		}
		return state;
	}

	private static boolean isHibariPsdPart(Block block) {
		return HibariRailworksFacilities.matches(block, HibariRailworksFacilities.PSD_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.APG_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.HOSHINO_APG_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.HOSHINO_APG_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.HOSHINO_PSD_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.GUANGZHOU_EMERGENCY_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.PSD_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.PSD_GLASS_END_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.PSD_GLASS_COLOR_STRIP_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.HOSHINO_PSD_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.HOSHINO_PSD_GLASS_END_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.LANZHOU_PSD_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.LANZHOU_PSD_GLASS_END_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.TOKYU_PSD_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.TOKYU_PSD_GLASS_END_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_END_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.APG_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.APG_GLASS_END_BLOCK);
	}
}
