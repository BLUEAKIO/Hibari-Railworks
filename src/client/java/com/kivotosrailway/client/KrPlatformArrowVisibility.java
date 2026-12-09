package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayFacilities;
import mtr.block.BlockPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Selects the arrow-free YMTR platform model while rendering under a KR door row. */
public final class KrPlatformArrowVisibility {
	private KrPlatformArrowVisibility() {
	}

	public static BlockState withoutNativeArrow(BlockState state, BlockPos pos, BlockAndTintGetter level) {
		if (!(state.getBlock() instanceof BlockPlatform) || !state.hasProperty(BlockPlatform.SIDE)
				|| state.getValue(BlockPlatform.SIDE) == 0) return state;

		// KR doors and glass all draw their own ground guide. Hide the YMTR
		// native arrow not only under the KR block itself, but also on the
		// platform cell immediately beside it, where the outer end of the
		// guide sits.
		final BlockPos above = pos.above();
		if (isKrPsdPart(level.getBlockState(above).getBlock())) {
			return state.setValue(BlockPlatform.SIDE, 0);
		}
		for (final Direction direction : Direction.Plane.HORIZONTAL) {
			if (isKrPsdPart(level.getBlockState(above.relative(direction)).getBlock())) {
				return state.setValue(BlockPlatform.SIDE, 0);
			}
		}
		return state;
	}

	private static boolean isKrPsdPart(Block block) {
		return block == KivotosRailwayFacilities.PSD_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.APG_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.TOKYU_PSD_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.GUANGZHOU_PSD_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.PSD_GLASS_BLOCK
				|| block == KivotosRailwayFacilities.PSD_GLASS_END_BLOCK
				|| block == KivotosRailwayFacilities.PSD_GLASS_COLOR_STRIP_BLOCK
				|| block == KivotosRailwayFacilities.LANZHOU_PSD_GLASS_BLOCK
				|| block == KivotosRailwayFacilities.LANZHOU_PSD_GLASS_END_BLOCK
				|| block == KivotosRailwayFacilities.TOKYU_PSD_GLASS_BLOCK
				|| block == KivotosRailwayFacilities.TOKYU_PSD_GLASS_END_BLOCK
				|| block == KivotosRailwayFacilities.TOKYU_PSD_GLASS_COLOR_STRIP_BLOCK
				|| block == KivotosRailwayFacilities.GUANGZHOU_PSD_GLASS_BLOCK
				|| block == KivotosRailwayFacilities.GUANGZHOU_PSD_GLASS_END_BLOCK
				|| block == KivotosRailwayFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK
				|| block == KivotosRailwayFacilities.APG_GLASS_BLOCK
				|| block == KivotosRailwayFacilities.APG_GLASS_END_BLOCK;
	}
}
