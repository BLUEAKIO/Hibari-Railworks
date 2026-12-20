package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class GuangzhouPsdTopBlockEntity extends EmergencyDoorTopBlockEntity {
	public GuangzhouPsdTopBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), HibariRailworksFacilities.GUANGZHOU_PSD_TOP_BLOCK_ENTITY_TYPE), pos, state, 3);
	}
}
