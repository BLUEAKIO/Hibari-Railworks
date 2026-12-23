package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Hibari door's own block-entity type.  A distinct type is required because
 * Minecraft only renders a block entity when its type accepts that block.
 */
public final class PsdDoorBlockEntity extends RedstoneDoorBlockEntity {
	public PsdDoorBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), HibariRailworksFacilities.MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE), pos, state);
	}
}
