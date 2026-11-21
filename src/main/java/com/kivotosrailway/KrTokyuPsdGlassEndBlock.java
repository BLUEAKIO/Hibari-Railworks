package com.kivotosrailway;

import mtr.block.BlockPSDGlassEnd;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

/** KR-style square end glass with a private Tokyu cover above it. */
public final class KrTokyuPsdGlassEndBlock extends BlockPSDGlassEnd {
	public KrTokyuPsdGlassEndBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.TOKYU_PSD_GLASS_END;
	}
}
