package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps YMTR train control while allowing redstone to hold the Lanzhou leaves open. */
public final class LanzhouPsdDoorBlockEntity extends RedstoneDoorBlockEntity {
	public LanzhouPsdDoorBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE, pos, state);
	}
}
