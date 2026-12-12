package dev.hibari.door;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Supplies platform data to the end top's dynamic line-color strip. */
public final class PsdGlassEndTopBlockEntity extends BlockPSDTop.TileEntityRouteBase {

	public PsdGlassEndTopBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), HibariRailworksFacilities.MAIN_PSD_GLASS_END_TOP_BLOCK_ENTITY_TYPE), pos, state);
	}
}
