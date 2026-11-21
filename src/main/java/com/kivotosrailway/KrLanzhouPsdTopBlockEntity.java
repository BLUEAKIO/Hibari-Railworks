package com.kivotosrailway;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps YMTR's nearby-platform lookup for the Lanzhou cover. */
public final class KrLanzhouPsdTopBlockEntity extends BlockPSDTop.TileEntityRouteBase {
	public KrLanzhouPsdTopBlockEntity(BlockPos pos, BlockState state) {
		super(KivotosRailwayFacilities.LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE, pos, state);
	}
}
