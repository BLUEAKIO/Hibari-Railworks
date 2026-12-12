package dev.hibari.door;

import mtr.block.BlockPSDGlass;
import net.minecraft.world.item.Item;

public final class PsdGlassBlock extends BlockPSDGlass {

	public PsdGlassBlock() {
		super(0);
	}

	@Override
	public Item asItem() {
		return HibariRailworksFacilities.MAIN_PSD_GLASS;
	}
}
