package dev.hibari.door;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Supplies platform data for the end cap's dynamic line-color strip. */
public final class LanzhouPsdEndTopBlockEntity extends BlockPSDTop.TileEntityRouteBase {

	public LanzhouPsdEndTopBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.LANZHOU_PSD_END_TOP_BLOCK_ENTITY_TYPE, pos, state);
	}
}
