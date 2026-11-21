package com.kivotosrailway;

import mtr.block.BlockAPGGlass;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;

/** Default KR half-height platform-door glass. */
public final class KrMainApgGlassBlock extends BlockAPGGlass {

	@Override
	public Item asItem() {
		return KivotosRailwayFacilities.MAIN_APG_GLASS;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new KrMainApgGlassBlockEntity(pos, state);
	}
}
