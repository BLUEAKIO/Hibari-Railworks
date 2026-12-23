package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Block entity for the default Hibari half-height platform door. */
public final class MainApgDoorBlockEntity extends RedstoneDoorBlockEntity {
	public MainApgDoorBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), HibariRailworksFacilities.MAIN_APG_DOOR_BLOCK_ENTITY_TYPE), pos, state);
	}
}
