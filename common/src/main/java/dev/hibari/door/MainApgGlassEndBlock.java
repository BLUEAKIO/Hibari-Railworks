package dev.hibari.door;

import mtr.block.BlockAPGGlassEnd;
import net.minecraft.world.item.Item;

/** Default Hibari half-height platform-door end glass. */
public final class MainApgGlassEndBlock extends BlockAPGGlassEnd {

	@Override
	public Item asItem() {
		return HibariRailworksFacilities.MAIN_APG_GLASS_END;
	}
}
