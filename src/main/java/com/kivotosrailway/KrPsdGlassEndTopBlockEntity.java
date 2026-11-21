package com.kivotosrailway;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Supplies platform data to the end top's dynamic line-color strip. */
public final class KrPsdGlassEndTopBlockEntity extends BlockPSDTop.TileEntityRouteBase {

	public KrPsdGlassEndTopBlockEntity(BlockPos pos, BlockState state) {
		super(KivotosRailwayFacilities.MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE, pos, state);
	}
}
