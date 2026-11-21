package com.kivotosrailway;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Block entity for route and arrow rendering on the default KR APG glass. */
public final class KrMainApgGlassBlockEntity extends BlockPSDTop.TileEntityRouteBase {

	public KrMainApgGlassBlockEntity(BlockPos pos, BlockState state) {
		super(KivotosRailwayFacilities.MAIN_APG_GLASS_BLOCK_ENTITY_TYPE, pos, state);
	}
}
