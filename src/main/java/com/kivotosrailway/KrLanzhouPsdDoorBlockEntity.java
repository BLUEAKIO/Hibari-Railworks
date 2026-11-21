package com.kivotosrailway;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Lanzhou door leaf using KR opening rules and YMTR's train bridge. */
public final class KrLanzhouPsdDoorBlockEntity extends KrYmtrPsdDoorBlockEntity {
	public KrLanzhouPsdDoorBlockEntity(BlockPos pos, BlockState state) {
		super(KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE, pos, state);
	}
}
