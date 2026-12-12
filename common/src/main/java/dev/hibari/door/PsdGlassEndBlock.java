package dev.hibari.door;

import mtr.block.BlockPSDGlassEnd;
import net.minecraft.world.item.Item;

public final class PsdGlassEndBlock extends BlockPSDGlassEnd {

	public PsdGlassEndBlock() {
		super(0);
	}

	@Override
	public Item asItem() {
		return HibariRailworksFacilities.MAIN_PSD_GLASS_END;
	}
}
