package dev.hibari.door;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Supplies platform data to the full-height color-strip-only glass renderer. */
public final class PsdGlassColorStripTopBlockEntity extends BlockPSDTop.TileEntityRouteBase {

	public PsdGlassColorStripTopBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), HibariRailworksFacilities.MAIN_PSD_GLASS_COLOR_STRIP_TOP_BLOCK_ENTITY_TYPE), pos, state);
	}
}
