package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Supplies nearby platform data to the Hoshino top-cover renderer. */
public final class HoshinoPsdTopBlockEntity extends EmergencyDoorTopBlockEntity {

	public HoshinoPsdTopBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), HibariRailworksFacilities.HOSHINO_PSD_TOP_BLOCK_ENTITY_TYPE), pos, state);
	}
}
