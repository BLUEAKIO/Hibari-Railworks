package com.kivotosrailway;

import mtr.block.BlockPSDGlass;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

/** Uses the existing KR glass geometry and YMTR connection behavior. */
public final class KrGuangzhouPsdGlassBlock extends BlockPSDGlass {
	public KrGuangzhouPsdGlassBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.GUANGZHOU_PSD_GLASS;
	}
}
