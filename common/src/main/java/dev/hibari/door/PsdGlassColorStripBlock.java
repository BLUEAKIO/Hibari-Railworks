package dev.hibari.door;

import mtr.block.BlockPSDGlass;
import net.minecraft.world.item.Item;

/** Full-height platform-screen-door glass whose top renders only the line color strip. */
public final class PsdGlassColorStripBlock extends BlockPSDGlass {

	public PsdGlassColorStripBlock() {
		super(0);
	}

	@Override
	public Item asItem() {
		return HibariRailworksFacilities.MAIN_PSD_GLASS_COLOR_STRIP;
	}
}
