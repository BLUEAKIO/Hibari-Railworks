package dev.hibari.client.render;

import dev.hibari.door.HibariRailworksFacilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.mod.block.BlockPlatform;
import org.mtr.mod.block.PlatformHelper;

/** Selects the arrow-free MTR 4 platform model under and beside Hibari doors. */
public final class PlatformArrowVisibility {
	private PlatformArrowVisibility() { }

	public static BlockState withoutNativeArrow(BlockState state, BlockPos pos, BlockAndTintGetter level) {
		if (!(state.getBlock() instanceof BlockPlatform) || !state.hasProperty(PlatformHelper.SIDE.data)
				|| state.getValue(PlatformHelper.SIDE.data) == 0) return state;
		final BlockPos above = pos.above();
		if (isHibariPsdPart(level.getBlockState(above).getBlock())) {
			return state.setValue(PlatformHelper.SIDE.data, 0);
		}
		for (final Direction direction : Direction.Plane.HORIZONTAL) {
			if (isHibariPsdPart(level.getBlockState(above.relative(direction)).getBlock())) {
				return state.setValue(PlatformHelper.SIDE.data, 0);
			}
		}
		return state;
	}

	private static boolean isHibariPsdPart(Block block) {
		return HibariRailworksFacilities.design(block) != null
				|| HibariRailworksFacilities.emergencyDesign(block) != null;
	}
}
