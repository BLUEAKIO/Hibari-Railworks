package dev.hibari.door;

import mtr.block.BlockPSDGlass;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

/** Uses the existing KR glass geometry and YMTR connection behavior. */
public final class TokyuPsdGlassBlock extends BlockPSDGlass {
	public TokyuPsdGlassBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.TOKYU_PSD_GLASS;
	}
}
