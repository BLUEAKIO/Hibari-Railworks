package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class TokyuPsdTopBlockEntity extends EmergencyDoorTopBlockEntity {
	public TokyuPsdTopBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), HibariRailworksFacilities.TOKYU_PSD_TOP_BLOCK_ENTITY_TYPE), pos, state);
	}
}
