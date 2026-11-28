package com.kivotosrailway;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class KrGuangzhouPsdTopBlockEntity extends BlockPSDTop.TileEntityRouteBase {
	public KrGuangzhouPsdTopBlockEntity(BlockPos pos, BlockState state) {
		super(KivotosRailwayFacilities.GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE, pos, state);
	}
}
