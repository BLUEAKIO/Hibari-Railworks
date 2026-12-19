package dev.hibari.mtr4;

import dev.hibari.door.RedstoneDoorSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.mapping.mapper.BlockEntityExtension;
import org.mtr.mod.block.BlockPSDAPGDoorBase;

/** The simulator sets the train opening on the client. Only the redstone override is server owned. */
public abstract class DoorEntity extends BlockPSDAPGDoorBase.BlockEntityBase {
	public static final int FULL = 1000;
	private boolean powered;

	protected DoorEntity(BlockEntityType<? extends BlockEntityExtension> type, BlockPos pos, BlockState state) {
		super(new org.mtr.mapping.holder.BlockEntityType<>(type), new org.mtr.mapping.holder.BlockPos(pos), new org.mtr.mapping.holder.BlockState(state));
	}

	@Override public void blockEntityTick() {
		if (level instanceof ServerLevel server) {
			if (RedstoneDoorSupport.shouldUpdate(server, worldPosition, getBlockState())) {
				RedstoneDoorSupport.update(server, worldPosition);
			}
			redstoneTick();
		} else if (level != null && level.isClientSide) {
			// Advance even off camera and during reloads. MTR's step uses units of 20 ms.
			super.tick(50F / 20F);
		}
	}

	public void redstoneTick() {}
	public void setOpen(int value) {
		if (powered != (value > 0)) {
			powered = value > 0;
			setChanged();
			syncData();
		}
	}
	public final void syncData() {
		if (level instanceof ServerLevel server) server.getChunkSource().blockChanged(worldPosition);
	}
	@Override public double getDoorValue() {
		if (!getBlockState().getValue(BlockPSDAPGDoorBase.UNLOCKED.data)) return 0;
		return powered ? 1 : super.getDoorValue();
	}
	@Override public final void tick(float partialTick) {
		// MTR also calls tick from its renderer. The client world already advanced this door.
	}
	public final float getOpen() { return (float) getDoorValue(); }
	@Override public final void readCompoundTag(org.mtr.mapping.holder.CompoundTag tag) {
		super.readCompoundTag(tag);
		powered = tag.data.getBoolean("redstone_open");
		readCompoundTag(tag.data);
	}
	@Override public final void writeCompoundTag(org.mtr.mapping.holder.CompoundTag tag) {
		super.writeCompoundTag(tag);
		writeCompoundTag(tag.data);
	}
	public void readCompoundTag(CompoundTag tag) {}
	public void writeCompoundTag(CompoundTag tag) { tag.putInt("open", powered ? FULL : 0); }
}
