package com.kivotosrailway;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class KrTokyuPsdTopBlockEntity extends BlockPSDTop.TileEntityRouteBase {
	public KrTokyuPsdTopBlockEntity(BlockPos pos, BlockState state) {
		super(KivotosRailwayFacilities.TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE, pos, state);
	}
}
