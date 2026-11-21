package com.kivotosrailway;

import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/** Internal third block for the Lanzhou end panel; it has no separate item. */
public final class KrLanzhouPsdEndTopBlock extends BlockPSDTop {

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.LANZHOU_PSD_GLASS_END;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new KrLanzhouPsdEndTopBlockEntity(pos, state);
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		final var facing = state.getValue(FACING);
		if (state.getValue(AIR_LEFT) && !state.getValue(AIR_RIGHT)) {
			return Shapes.or(
					IBlock.getVoxelShapeByDirection(0, 0, 0, 6, 16, 16, facing),
					IBlock.getVoxelShapeByDirection(6, 0, 0, 16, 16, 6, facing));
		}
		if (state.getValue(AIR_RIGHT) && !state.getValue(AIR_LEFT)) {
			return Shapes.or(
					IBlock.getVoxelShapeByDirection(10, 0, 0, 16, 16, 16, facing),
					IBlock.getVoxelShapeByDirection(0, 0, 0, 10, 16, 6, facing));
		}
		return IBlock.getVoxelShapeByDirection(0, 0, 0, 16, 16, 6, facing);
	}

	@Override
	public @NotNull InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		// The end cap is a passive color strip, like the KR Main end cap.
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
