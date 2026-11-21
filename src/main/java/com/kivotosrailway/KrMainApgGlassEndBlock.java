package com.kivotosrailway;

import mtr.block.BlockAPGGlassEnd;
import net.minecraft.world.item.Item;

/** Default KR half-height platform-door end glass. */
public final class KrMainApgGlassEndBlock extends BlockAPGGlassEnd {

	@Override
	public Item asItem() {
		return KivotosRailwayFacilities.MAIN_APG_GLASS_END;
	}
}
