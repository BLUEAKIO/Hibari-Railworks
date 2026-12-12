package dev.hibari.door;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps YMTR's nearby-platform lookup for the Lanzhou cover. */
public final class LanzhouPsdTopBlockEntity extends BlockPSDTop.TileEntityRouteBase {
	public LanzhouPsdTopBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.LANZHOU_PSD_TOP_BLOCK_ENTITY_TYPE, pos, state);
	}
}
