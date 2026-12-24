package dev.hibari.door.number;

import org.mtr.mod.block.BlockPSDAPGDoorBase;
import dev.hibari.common.DoorNumberLabels;
import org.mtr.mod.block.IBlock.EnumSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.mod.block.IBlock.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.List;

/** Treats the left lower half of each supported two-column door as its group anchor. */
public final class DoorNumbering {
	public static final int MAX_GROUPS = DoorNumberLabels.MAX_GROUPS;
	private static final int MAX_SPAN = 512;

	private DoorNumbering() {
	}

	public static boolean canEdit(net.minecraft.server.level.ServerPlayer player) {
		return DoorNumberTarget.canEdit(player);
	}

	public static BlockPos anchor(Level level, BlockPos clicked) {
		if (!level.hasChunkAt(clicked)) return null;
		final BlockState state = level.getBlockState(clicked);
		if (!DoorNumberTarget.supportsNumbering(state.getBlock())) return null;
		BlockPos lower = state.getValue(BlockPSDAPGDoorBase.HALF.data) == DoubleBlockHalf.UPPER
				? clicked.below() : clicked;
		final Direction facing = state.getValue(BlockPSDAPGDoorBase.FACING.data);
		if (state.getValue(BlockPSDAPGDoorBase.SIDE.data) == EnumSide.RIGHT) {
			lower = lower.relative(facing.getCounterClockWise());
		}
		return validGroup(level, lower, state.getBlock(), facing) ? lower : null;
	}

	public static List<BlockPos> groups(Level level, BlockPos first, BlockPos last) {
		if (!level.hasChunkAt(first) || !level.hasChunkAt(last)) return List.of();
		final BlockState firstState = level.getBlockState(first);
		final BlockState lastState = level.getBlockState(last);
		if (!DoorNumberTarget.supportsNumbering(firstState.getBlock()) || firstState.getBlock() != lastState.getBlock()
				|| first.getY() != last.getY()) return List.of();
		final Direction facing = firstState.getValue(BlockPSDAPGDoorBase.FACING.data);
		if (!validGroup(level, first, firstState.getBlock(), facing)
				|| !validGroup(level, last, firstState.getBlock(), facing)) return List.of();
		final Direction across = facing.getClockWise();
		final int dx = last.getX() - first.getX();
		final int dz = last.getZ() - first.getZ();
		final int span = dx * across.getStepX() + dz * across.getStepZ();
		if (Math.abs(span) > MAX_SPAN || dx != span * across.getStepX()
				|| dz != span * across.getStepZ()) return List.of();
		final Direction step = span < 0 ? across.getOpposite() : across;
		final List<BlockPos> result = new ArrayList<>();
		for (int i = 0; i <= Math.abs(span); i++) {
			final BlockPos pos = first.relative(step, i);
			if (!level.hasChunkAt(pos) || !level.hasChunkAt(pos.relative(facing.getClockWise()))) return List.of();
			if (validGroup(level, pos, firstState.getBlock(), facing)) {
				result.add(pos.immutable());
				if (result.size() > MAX_GROUPS) return List.of();
			}
		}
		return !result.isEmpty() && result.get(0).equals(first) && result.get(result.size() - 1).equals(last)
				? List.copyOf(result) : List.of();
	}

	public static List<String> labels(String start, int count) {
		return DoorNumberLabels.labels(start, count);
	}

	public static List<String> labels(String start, int count, boolean reverse) {
		return DoorNumberLabels.labels(start, count, reverse);
	}

	public static List<String> outsideLabels(int firstCar, int firstDoor, int doorsPerCar,
			boolean doorAscending, boolean reverse, int count) {
		return DoorNumberLabels.outsideLabels(firstCar, firstDoor, doorsPerCar, doorAscending, reverse, count);
	}

	public static String guangzhouDisplayNumber(String label) {
		return DoorNumberLabels.guangzhouDisplayNumber(label);
	}

	public static boolean validLabel(String label, boolean optional) {
		return DoorNumberLabels.validLabel(label, optional);
	}

	private static boolean validGroup(Level level, BlockPos left, Block block, Direction facing) {
		if (!level.hasChunkAt(left) || !level.hasChunkAt(left.relative(facing.getClockWise()))) return false;
		final BlockState leftState = level.getBlockState(left);
		final BlockState rightState = level.getBlockState(left.relative(facing.getClockWise()));
		return leftState.is(block) && rightState.is(block)
				&& leftState.getValue(BlockPSDAPGDoorBase.HALF.data) == DoubleBlockHalf.LOWER
				&& rightState.getValue(BlockPSDAPGDoorBase.HALF.data) == DoubleBlockHalf.LOWER
				&& leftState.getValue(BlockPSDAPGDoorBase.FACING.data) == facing
				&& rightState.getValue(BlockPSDAPGDoorBase.FACING.data) == facing
				&& leftState.getValue(BlockPSDAPGDoorBase.SIDE.data) == EnumSide.LEFT
				&& rightState.getValue(BlockPSDAPGDoorBase.SIDE.data) == EnumSide.RIGHT;
	}
}
