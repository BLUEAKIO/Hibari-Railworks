package dev.hibari.door;

import mtr.block.BlockPSDAPGBase;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock.EnumSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Handles redstone input for both blocks of a two-block platform door. */
public final class RedstoneDoorSupport {

	private RedstoneDoorSupport() {
	}

	public static boolean shouldUpdate(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.getValue(BlockPSDAPGDoorBase.HALF) != DoubleBlockHalf.LOWER) return false;
		final Direction facing = state.getValue(BlockPSDAPGBase.FACING);
		final BlockPos leftPos = state.getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.RIGHT
				? pos.relative(facing.getCounterClockWise()) : pos;
		// A whole pair shares a phase. Neighbouring pairs are spread across four
		// ticks instead of scanning the entire platform on the same tick.
		final int phase = leftPos.getX() * 31 + leftPos.getY() * 7 + leftPos.getZ() * 17;
		return (level.getGameTime() & 3) == (phase & 3);
	}

	public static void update(ServerLevel level, BlockPos lowerDoorPos) {
		final BlockPos pairedLowerDoorPos = getPairedLowerDoorPos(level, lowerDoorPos);
		// Both leaves tick in the same server tick. Scan a complete pair only from
		// its left leaf; an orphaned right leaf still needs its own redstone scan.
		if (!pairedLowerDoorPos.equals(lowerDoorPos)
				&& level.getBlockState(lowerDoorPos).getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.RIGHT) return;
		final BlockEntity first = level.getBlockEntity(lowerDoorPos);
		final boolean ignore = first instanceof RedstoneDoorBlockEntity door && door.settings().ignoreRedstone();
		final boolean powered = !ignore && (hasRedstonePower(level, lowerDoorPos)
				|| hasRedstonePower(level, pairedLowerDoorPos))
				&& areDoorPartsUnlocked(level, lowerDoorPos)
				&& areDoorPartsUnlocked(level, pairedLowerDoorPos);

		setRedstoneOpen(first, powered);
		setRedstoneOpen(level.getBlockEntity(lowerDoorPos.above()), powered);
		if (!pairedLowerDoorPos.equals(lowerDoorPos)) {
			setRedstoneOpen(level.getBlockEntity(pairedLowerDoorPos), powered);
			setRedstoneOpen(level.getBlockEntity(pairedLowerDoorPos.above()), powered);
		}
	}

	private static boolean hasRedstonePower(ServerLevel level, BlockPos pos) {
		for (int height = -1; height <= 2; height++) {
			if (hasRedstoneSignalAt(level, pos.above(height))) {
				return true;
			}
		}
		// A full-height PSD's top cover supports wire one block above the scanned parts.
		final BlockState roofWire = level.getBlockState(pos.above(3));
		return level.getBlockState(pos.above(2)).getBlock() instanceof BlockPSDTop
				&& roofWire.getBlock() instanceof RedStoneWireBlock
				&& roofWire.getValue(RedStoneWireBlock.POWER) > 0;
	}

	/** YMTR's brush sets UNLOCKED to false for a locked door, which must override manual redstone opening. */
	private static boolean areDoorPartsUnlocked(ServerLevel level, BlockPos lowerDoorPos) {
		return isUnlocked(level.getBlockState(lowerDoorPos))
				&& isUnlocked(level.getBlockState(lowerDoorPos.above()));
	}

	private static boolean isUnlocked(BlockState state) {
		return state.hasProperty(BlockPSDAPGDoorBase.UNLOCKED)
				&& state.getValue(BlockPSDAPGDoorBase.UNLOCKED);
	}

	private static BlockPos getPairedLowerDoorPos(ServerLevel level, BlockPos lowerDoorPos) {
		final BlockState state = level.getBlockState(lowerDoorPos);
		final EnumSide side = state.getValue(BlockPSDAPGDoorBase.SIDE);
		final Direction facing = state.getValue(BlockPSDAPGBase.FACING);
		final Direction pairDirection = side == EnumSide.LEFT ? facing.getClockWise() : facing.getCounterClockWise();
		final BlockPos pairedPos = lowerDoorPos.relative(pairDirection);
		final BlockState pairedState = level.getBlockState(pairedPos);

		return pairedState.getBlock() == state.getBlock()
				&& pairedState.getValue(BlockPSDAPGBase.HALF) == state.getValue(BlockPSDAPGBase.HALF)
				&& pairedState.getValue(BlockPSDAPGBase.FACING) == facing
				&& pairedState.getValue(BlockPSDAPGDoorBase.SIDE) != side ? pairedPos : lowerDoorPos;
	}

	private static boolean hasRedstoneSignalAt(ServerLevel level, BlockPos pos) {
		final BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof RedStoneWireBlock && state.getValue(RedStoneWireBlock.POWER) > 0) {
			return true;
		}

		if (level.hasNeighborSignal(pos)) {
			return true;
		}

		return false;
	}

	private static void setRedstoneOpen(BlockEntity blockEntity, boolean powered) {
		if (blockEntity instanceof RedstoneControllableDoor door) {
			door.setRedstoneOpen(powered);
		}
	}
}
