package dev.hibari.door;

import mtr.block.BlockPSDGlassEnd;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

/** KR-style square end glass with a private Tokyu cover above it. */
public final class TokyuPsdGlassEndBlock extends BlockPSDGlassEnd {
	public TokyuPsdGlassEndBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.TOKYU_PSD_GLASS_END;
	}
}
