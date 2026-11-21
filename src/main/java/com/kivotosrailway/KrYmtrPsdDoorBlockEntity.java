package com.kivotosrailway;

import mtr.block.BlockPSDAPGDoorBase;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Adapts YMTR's setOpen and saved-data hooks to KR's source-independent door state. */
public abstract class KrYmtrPsdDoorBlockEntity extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase implements KrDoorCommandTarget {
	private static final String KEY_REDSTONE_OPEN = "redstone_open";
	private static final String KEY_YMTR_OPEN = "open";
	private final KrDoorOpeningState opening = new KrDoorOpeningState(BlockPSDAPGDoorBase.MAX_OPEN_VALUE);

	protected KrYmtrPsdDoorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public final void setOpen(int open) {
		submit(KrYmtrDoorSignalAdapter.translate(open));
	}

	@Override
	public final void setExternalOpen(int open) {
		submit(new KrDoorOpenCommand(open));
	}

	@Override
	public final void submit(KrDoorOpenCommand command) {
		super.setOpen(opening.accept(command));
	}

	@Override
	public final void setRedstoneOpen(boolean powered) {
		if (opening.setRedstoneOpen(powered)) super.setOpen(opening.getOpenValue());
	}

	@Override
	public final int getCommandedOpen() {
		return opening.getOpenValue();
	}

	@Override
	public void readCompoundTag(CompoundTag tag) {
		super.readCompoundTag(tag);
		opening.restore(tag.getBoolean(KEY_REDSTONE_OPEN), tag.getInt(KEY_YMTR_OPEN));
	}

	@Override
	public void writeCompoundTag(CompoundTag tag) {
		super.writeCompoundTag(tag);
		tag.putBoolean(KEY_REDSTONE_OPEN, opening.isRedstoneOpen());
	}
}
