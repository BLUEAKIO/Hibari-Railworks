package dev.hibari.door;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class TokyuPsdTopBlockEntity extends BlockPSDTop.TileEntityRouteBase {
	public TokyuPsdTopBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE, pos, state);
	}
}
