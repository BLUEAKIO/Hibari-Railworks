package dev.hibari.door;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/** A swinging support is not a YMTR glass block. Keep its cover fixed until the support is removed. */
abstract class EmergencyCompatibleTopBlock extends BlockPSDTop {
	@Override
	public @NotNull BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
			LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
		BlockState below = direction == Direction.DOWN ? neighbor : level.getBlockState(pos.below());
		return SwingEmergencyDoorBlock.supports(below, state) ? state
				: super.updateShape(state, direction, neighbor, level, pos, neighborPos);
	}

	@Override
	public @NotNull ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
		BlockState below = level.getBlockState(pos.below());
		return SwingEmergencyDoorBlock.supports(below, state) ? below.getBlock().getCloneItemStack(level, pos.below(), below)
				: ordinaryStack(below);
	}

	protected ItemStack ordinaryStack(BlockState below) {
		return new ItemStack(asItem());
	}
}
