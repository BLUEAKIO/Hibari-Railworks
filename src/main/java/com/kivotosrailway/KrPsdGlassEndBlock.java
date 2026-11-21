package com.kivotosrailway;

import mtr.block.BlockPSDGlassEnd;
import net.minecraft.world.item.Item;

public final class KrPsdGlassEndBlock extends BlockPSDGlassEnd {

	public KrPsdGlassEndBlock() {
		super(0);
	}

	@Override
	public Item asItem() {
		return KivotosRailwayFacilities.MAIN_PSD_GLASS_END;
	}
}
