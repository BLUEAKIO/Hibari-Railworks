package com.kivotosrailway;

import mtr.block.BlockPSDGlassEnd;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

/** KR-style square end glass with a private Guangzhou cover above it. */
public final class KrGuangzhouPsdGlassEndBlock extends BlockPSDGlassEnd {
	public KrGuangzhouPsdGlassEndBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.GUANGZHOU_PSD_GLASS_END;
	}
}
