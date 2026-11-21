package com.kivotosrailway;

import mtr.block.BlockPSDGlass;
import net.minecraft.world.item.Item;

public final class KrPsdGlassBlock extends BlockPSDGlass {

	public KrPsdGlassBlock() {
		super(0);
	}

	@Override
	public Item asItem() {
		return KivotosRailwayFacilities.MAIN_PSD_GLASS;
	}
}
