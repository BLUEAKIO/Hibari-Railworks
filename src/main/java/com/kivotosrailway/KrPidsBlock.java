package com.kivotosrailway;

import mtr.block.BlockPIDSBaseHorizontal;
import mtr.block.IBlock;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A two-block, double-sided hanging PIDS using YMTR's platform configuration. */
public final class KrPidsBlock extends BlockPIDSBaseHorizontal {
    @SuppressWarnings("deprecation") // Minecraft 1.20.1 still uses this block-shape override.
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return IBlock.getVoxelShapeByDirection(1, 0, 0, 15, 16, 16,
                IBlock.getStatePropertySafe(state, FACING));
    }

    @Override
    public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
        return new KrPidsBlockEntity(pos, state);
    }
}
