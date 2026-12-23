package dev.hibari.door;

import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

abstract class DirectionalCoverBlock extends BlockPSDTop {
	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return IBlock.checkHoldingBrush(level, player, () -> {
			Direction facing = state.getValue(FACING);
			level.setBlockAndUpdate(pos, state.cycle(ARROW_DIRECTION));
			propagate(level, pos, facing.getClockWise(), ARROW_DIRECTION, 1);
			propagate(level, pos, facing.getCounterClockWise(), ARROW_DIRECTION, 1);
		});
	}
}
