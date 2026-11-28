package com.kivotosrailway;

import mtr.block.BlockPSDGlass;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

/** Guangzhou full-height glass with a blank cover and the route color strip. */
public final class KrGuangzhouPsdGlassColorStripBlock extends BlockPSDGlass {
	public KrGuangzhouPsdGlassColorStripBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP;
	}
}
