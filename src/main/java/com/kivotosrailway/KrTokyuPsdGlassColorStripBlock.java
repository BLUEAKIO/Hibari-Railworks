package com.kivotosrailway;

import mtr.block.BlockPSDGlass;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

/** Tokyu full-height glass with a blank cover and the route color strip. */
public final class KrTokyuPsdGlassColorStripBlock extends BlockPSDGlass {
	public KrTokyuPsdGlassColorStripBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.TOKYU_PSD_GLASS_COLOR_STRIP;
	}
}
