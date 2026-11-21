package com.kivotosrailway;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Supplies platform data for the end cap's dynamic line-color strip. */
public final class KrLanzhouPsdEndTopBlockEntity extends BlockPSDTop.TileEntityRouteBase {

	public KrLanzhouPsdEndTopBlockEntity(BlockPos pos, BlockState state) {
		super(KivotosRailwayFacilities.LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE, pos, state);
	}
}
