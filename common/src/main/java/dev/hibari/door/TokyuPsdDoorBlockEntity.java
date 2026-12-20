package dev.hibari.door;

import mtr.block.BlockPSDAPGDoorBase;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Records manual redstone control without overriding YMTR train integration. */
public final class TokyuPsdDoorBlockEntity extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase implements RedstoneControllableDoor {
	private boolean coverChecked;
	private boolean openedByRedstone;
	private int doorOpenValue;

	public TokyuPsdDoorBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE), pos, state);
	}

	@Override
	public void redstoneTick() {
		super.redstoneTick();
		if (coverChecked || !(getLevel() instanceof ServerLevel server)) return;
		coverChecked = true;
		if (getBlockState().getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.UPPER) {
			TokyuPsdTopBlock.restoreDoorCover(server, getBlockPos().above());
		}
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
