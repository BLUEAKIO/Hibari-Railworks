package com.kivotosrailway;

import mtr.block.BlockPSDAPGDoorBase;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** Records manual redstone control without overriding YMTR train integration. */
public final class KrGuangzhouPsdDoorBlockEntity extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase implements RedstoneControllableDoor {
	private boolean openedByRedstone;
	private int doorOpenValue;

	public KrGuangzhouPsdDoorBlockEntity(BlockPos pos, BlockState state) {
		super(KivotosRailwayFacilities.GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE, pos, state);
	}

	@Override
	public void setRedstoneOpen(boolean powered) {
		if (openedByRedstone == powered) return;
		openedByRedstone = powered;
		setOpen(powered ? BlockPSDAPGDoorBase.MAX_OPEN_VALUE : 0);
	}

	@Override
	public void setOpen(int open) {
		doorOpenValue = openedByRedstone ? BlockPSDAPGDoorBase.MAX_OPEN_VALUE : open;
		super.setOpen(doorOpenValue);
	}

	public int getDoorOpenValue() {
		return doorOpenValue;
	}

	@Override
	public void readCompoundTag(CompoundTag tag) {
		super.readCompoundTag(tag);
		openedByRedstone = tag.getBoolean("redstone_open");
		doorOpenValue = tag.getInt("open");
	}

	@Override
	public void writeCompoundTag(CompoundTag tag) {
		super.writeCompoundTag(tag);
		tag.putBoolean("redstone_open", openedByRedstone);
	}
}
