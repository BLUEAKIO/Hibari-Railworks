package dev.hibari.door;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class GuangzhouPsdTopBlockEntity extends BlockPSDTop.TileEntityRouteBase {
	public GuangzhouPsdTopBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE, pos, state);
	}
}
