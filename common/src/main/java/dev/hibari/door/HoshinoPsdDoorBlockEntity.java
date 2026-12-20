package dev.hibari.door;

import mtr.block.BlockPSDAPGDoorBase;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Stores the YMTR opening state for a Hoshino door leaf. */
public final class HoshinoPsdDoorBlockEntity extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase implements RedstoneControllableDoor {
	private static final String KEY_REDSTONE_OPEN = "redstone_open";
	private static final String KEY_YMTR_OPEN = "open";
	private boolean openedByRedstone;
	private int doorOpenValue;
	private long renderFrame = Long.MIN_VALUE;
	private float renderOpen;

	public HoshinoPsdDoorBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), state.getBlock() instanceof HoshinoApgDoorBlock
				? HibariRailworksFacilities.HOSHINO_APG_DOOR_BLOCK_ENTITY_TYPE
				: HibariRailworksFacilities.HOSHINO_PSD_DOOR_BLOCK_ENTITY_TYPE), pos, state);
	}

	@Override
	public void redstoneTick() {
		// YMTR's current ticker calls the entity directly, bypassing the block's tick hook.
		// Keep Hibari's paired, lock-aware control instead of running two redstone controllers.
		if (level instanceof ServerLevel serverLevel && RedstoneDoorSupport.shouldUpdate(serverLevel, worldPosition, getBlockState())) {
			RedstoneDoorSupport.update(serverLevel, worldPosition);
		}
	}

	@Override
	public void setRedstoneOpen(boolean powered) {
		if (openedByRedstone == powered) return;
		openedByRedstone = powered;
		setOpen(powered ? BlockPSDAPGDoorBase.MAX_OPEN_VALUE : 0);
		// Ownership may change while the opening target stays the same.
		setChanged();
		syncData();
	}

	@Override
	public void setOpen(int open) {
		doorOpenValue = openedByRedstone ? BlockPSDAPGDoorBase.MAX_OPEN_VALUE : open;
		super.setOpen(doorOpenValue);
	}

	public int getDoorOpenValue() {
		return doorOpenValue;
	}

	/** Authoritative control ownership; an open target is not evidence of redstone control. */
	public boolean isOpenedByRedstone() { return openedByRedstone; }

	/** YMTR getOpen advances animation. Both renderers must share this one sample per frame. */
	public float getOpenForRender(long frame, float elapsed) {
		if (renderFrame != frame) {
			renderFrame = frame;
			renderOpen = Math.max(0, Math.min(getOpen(elapsed), 1));
		}
		return renderOpen;
	}

	@Override
	public void readCompoundTag(CompoundTag compoundTag) {
		super.readCompoundTag(compoundTag);
		// YMTR stores its private opening value under this key.
		doorOpenValue = compoundTag.getInt(KEY_YMTR_OPEN);
		openedByRedstone = compoundTag.getBoolean(KEY_REDSTONE_OPEN);
	}

	@Override
	public void writeCompoundTag(CompoundTag compoundTag) {
		super.writeCompoundTag(compoundTag);
		compoundTag.putBoolean(KEY_REDSTONE_OPEN, openedByRedstone);
	}
}
