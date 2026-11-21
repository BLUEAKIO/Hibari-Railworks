package com.kivotosrailway;

import mtr.block.BlockPSDGlass;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

/** Uses the existing KR glass geometry and YMTR connection behavior. */
public final class KrTokyuPsdGlassBlock extends BlockPSDGlass {
	public KrTokyuPsdGlassBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.TOKYU_PSD_GLASS;
	}
}
