package com.kivotosrailway;

import mtr.block.BlockPSDAPGDoorBase;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps YMTR train control while allowing redstone to hold the Lanzhou leaves open. */
public final class KrLanzhouPsdDoorBlockEntity extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase implements RedstoneControllableDoor {
	private static final String KEY_REDSTONE_OPEN = "redstone_open";
	private boolean openedByRedstone;

	public KrLanzhouPsdDoorBlockEntity(BlockPos pos, BlockState state) {
		super(KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE, pos, state);
	}

	@Override
	public void setRedstoneOpen(boolean powered) {
		if (openedByRedstone == powered) return;
		openedByRedstone = powered;
		super.setOpen(powered ? BlockPSDAPGDoorBase.MAX_OPEN_VALUE : 0);
	}

	@Override
	public void setOpen(int open) {
		super.setOpen(openedByRedstone ? BlockPSDAPGDoorBase.MAX_OPEN_VALUE : open);
	}

	@Override
	public void readCompoundTag(CompoundTag compoundTag) {
		super.readCompoundTag(compoundTag);
		openedByRedstone = compoundTag.getBoolean(KEY_REDSTONE_OPEN);
	}

	@Override
	public void writeCompoundTag(CompoundTag compoundTag) {
		super.writeCompoundTag(compoundTag);
		compoundTag.putBoolean(KEY_REDSTONE_OPEN, openedByRedstone);
	}
}
