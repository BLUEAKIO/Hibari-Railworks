package com.kivotosrailway;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Tokyu door leaf using KR opening rules and YMTR's train bridge. */
public final class KrTokyuPsdDoorBlockEntity extends KrYmtrPsdDoorBlockEntity {
	public KrTokyuPsdDoorBlockEntity(BlockPos pos, BlockState state) {
		super(KivotosRailwayFacilities.TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE, pos, state);
	}

	public int getDoorOpenValue() {
		return getCommandedOpen();
	}
}
