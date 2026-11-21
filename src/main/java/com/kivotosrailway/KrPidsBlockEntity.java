package com.kivotosrailway;

import mtr.block.BlockPIDSBaseHorizontal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Stores the same platform selection and messages as a two-row YMTR PIDS. */
public final class KrPidsBlockEntity extends BlockPIDSBaseHorizontal.TileEntityBlockPIDSBaseHorizontal {
    public KrPidsBlockEntity(BlockPos pos, BlockState state) {
        super(KivotosRailwayFacilities.KR_PIDS_BLOCK_ENTITY_TYPE, pos, state);
    }

    @Override
    public int getMaxArrivals() {
        return 2;
    }
}
