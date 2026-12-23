package dev.hibari.door;

import dev.hibari.door.settings.DoorSettings;
import mtr.block.BlockPSDAPGDoorBase;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** One controller for our paired doors. Native MTR doors keep their own ticker. */
public abstract class RedstoneDoorBlockEntity extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase implements RedstoneControllableDoor, DoorSettings.Target {
	private DoorSettings settings = DoorSettings.DEFAULT;
	private boolean openedByRedstone;
	private int doorOpenValue;

	protected RedstoneDoorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public void redstoneTick() {
		if (level instanceof ServerLevel server && RedstoneDoorSupport.shouldUpdate(server, worldPosition, getBlockState())) {
			RedstoneDoorSupport.update(server, worldPosition);
		}
	}

	@Override
	public final void setRedstoneOpen(boolean powered) {
		if (openedByRedstone == powered) return;
		openedByRedstone = powered;
		int previous = doorOpenValue;
		setOpen(powered ? BlockPSDAPGDoorBase.MAX_OPEN_VALUE : 0);
		// MTR only syncs changed targets. Ownership can change at the same opening.
		if (previous == doorOpenValue) {
			setChanged();
			syncData();
		}
	}

	@Override
	public final void setOpen(int open) {
		doorOpenValue = openedByRedstone ? BlockPSDAPGDoorBase.MAX_OPEN_VALUE : open;
		super.setOpen(doorOpenValue);
	}

	public final int getDoorOpenValue() { return doorOpenValue; }
	public final boolean isOpenedByRedstone() { return openedByRedstone; }
	@Override public final DoorSettings settings() { return settings; }
	@Override public final boolean warningByDefault() { return this instanceof HoshinoPsdDoorBlockEntity; }
	@Override public final void setSettings(DoorSettings value) {
		if (settings.equals(value)) return;
		boolean redstoneChanged = settings.ignoreRedstone() != value.ignoreRedstone();
		settings = value;
		if (redstoneChanged && level instanceof ServerLevel server) RedstoneDoorSupport.update(server, worldPosition);
		setChanged();
		syncData();
	}

	@Override
	public void readCompoundTag(CompoundTag tag) {
		super.readCompoundTag(tag);
		settings = DoorSettings.load(tag);
		openedByRedstone = tag.getBoolean("redstone_open");
		doorOpenValue = tag.getInt("open");
	}

	@Override
	public void writeCompoundTag(CompoundTag tag) {
		super.writeCompoundTag(tag);
		settings.save(tag);
		tag.putBoolean("redstone_open", openedByRedstone);
	}
}
