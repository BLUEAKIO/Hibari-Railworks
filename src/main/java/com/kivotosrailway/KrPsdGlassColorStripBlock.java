package com.kivotosrailway;

import mtr.block.BlockPSDGlass;
import net.minecraft.world.item.Item;

/** Full-height platform-screen-door glass whose top renders only the line color strip. */
public final class KrPsdGlassColorStripBlock extends BlockPSDGlass {

	public KrPsdGlassColorStripBlock() {
		super(0);
	}

	@Override
	public Item asItem() {
		return KivotosRailwayFacilities.MAIN_PSD_GLASS_COLOR_STRIP;
	}
}
