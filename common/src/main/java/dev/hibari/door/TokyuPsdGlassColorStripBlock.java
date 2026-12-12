package dev.hibari.door;

import mtr.block.BlockPSDGlass;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

/** Tokyu full-height glass with a blank cover and the route color strip. */
public final class TokyuPsdGlassColorStripBlock extends BlockPSDGlass {
	public TokyuPsdGlassColorStripBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.TOKYU_PSD_GLASS_COLOR_STRIP;
	}
}
