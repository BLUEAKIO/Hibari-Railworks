package dev.hibari.door.number;

import dev.hibari.door.HibariRailworksFacilities;

import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.IBlock.EnumSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Treats the left lower half of each two-column KR door as its group anchor. */
public final class DoorNumbering {
	public static final int MAX_GROUPS = 128;
	private static final int MAX_SPAN = 512;

	private DoorNumbering() {
	}

	public static BlockPos anchor(Level level, BlockPos clicked) {
		if (!level.hasChunkAt(clicked)) return null;
		final BlockState state = level.getBlockState(clicked);
		if (!isKrDoor(state.getBlock())) return null;
		BlockPos lower = state.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.UPPER
				? clicked.below() : clicked;
		final Direction facing = state.getValue(BlockPSDAPGDoorBase.FACING);
		if (state.getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.RIGHT) {
			lower = lower.relative(facing.getCounterClockWise());
		}
		return validGroup(level, lower, state.getBlock(), facing) ? lower : null;
	}

	public static List<BlockPos> groups(Level level, BlockPos first, BlockPos last) {
		if (!level.hasChunkAt(first) || !level.hasChunkAt(last)) return List.of();
		final BlockState firstState = level.getBlockState(first);
		final BlockState lastState = level.getBlockState(last);
		if (!isKrDoor(firstState.getBlock()) || firstState.getBlock() != lastState.getBlock()
				|| first.getY() != last.getY()) return List.of();
		final Direction facing = firstState.getValue(BlockPSDAPGDoorBase.FACING);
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
		if (start == null || start.length() > 24 || count < 1 || count > MAX_GROUPS) return List.of();
		int end = start.length();
		while (end > 0 && !Character.isDigit(start.charAt(end - 1))) end--;
		int begin = end;
		while (begin > 0 && Character.isDigit(start.charAt(begin - 1))) begin--;
		if (begin == end || end - begin > 6) return List.of();
		final long first;
		try {
			first = Long.parseLong(start.substring(begin, end));
		} catch (NumberFormatException ignored) {
			return List.of();
		}
		if (first + count - 1 > 999999) return List.of();
		final String prefix = start.substring(0, begin);
		final String suffix = start.substring(end);
		final int width = end - begin;
		final List<String> result = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			final String label = prefix + String.format(Locale.ROOT, "%0" + width + "d", first + i) + suffix;
			if (label.length() > 24) return List.of();
			result.add(label);
		}
		return List.copyOf(result);
	}

	/** Assign the starting label to the last selected group when numbering in reverse. */
	public static List<String> labels(String start, int count, boolean reverse) {
		final List<String> labels = labels(start, count);
		if (!reverse || labels.isEmpty()) return labels;
		final List<String> reversed = new ArrayList<>(labels);
		java.util.Collections.reverse(reversed);
		return List.copyOf(reversed);
	}

	/** Fill car/door codes in selection order; a reverse order starts at the last selected group. */
	public static List<String> outsideLabels(int firstCar, int firstDoor, int doorsPerCar,
			boolean doorAscending, boolean reverse, int count) {
		if (firstCar < 1 || firstCar > 999 || doorsPerCar < 1 || doorsPerCar > 32
				|| firstDoor < 1 || firstDoor > doorsPerCar || count < 1 || count > MAX_GROUPS) return List.of();
		final List<String> result = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			final int offset = doorAscending ? firstDoor - 1 + i : doorsPerCar - firstDoor + i;
			final int car = firstCar + offset / doorsPerCar;
			if (car > 999) return List.of();
			final int door = doorAscending ? offset % doorsPerCar + 1 : doorsPerCar - offset % doorsPerCar;
			result.add(car + "车" + door + "门");
		}
		if (reverse) java.util.Collections.reverse(result);
		return List.copyOf(result);
	}

	/** Remove padding only from the final numeric segment used by the numbering tool. */
	public static String guangzhouDisplayNumber(String label) {
		if (label == null || label.isEmpty()) return "";
		int end = label.length();
		while (end > 0 && !Character.isDigit(label.charAt(end - 1))) end--;
		int begin = end;
		while (begin > 0 && Character.isDigit(label.charAt(begin - 1))) begin--;
		if (begin == end) return label;
		int significant = begin;
		while (significant < end - 1 && label.charAt(significant) == '0') significant++;
		return label.substring(0, begin) + label.substring(significant);
	}

	public static boolean validLabel(String label, boolean optional) {
		if (label == null || label.length() > 24 || (!optional && label.isBlank())) return false;
		for (int i = 0; i < label.length(); i++) {
			if (Character.isISOControl(label.charAt(i))) return false;
		}
		return true;
	}

	private static boolean validGroup(Level level, BlockPos left, Block block, Direction facing) {
		if (!level.hasChunkAt(left) || !level.hasChunkAt(left.relative(facing.getClockWise()))) return false;
		final BlockState leftState = level.getBlockState(left);
		final BlockState rightState = level.getBlockState(left.relative(facing.getClockWise()));
		return leftState.is(block) && rightState.is(block)
				&& leftState.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.LOWER
				&& rightState.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.LOWER
				&& leftState.getValue(BlockPSDAPGDoorBase.FACING) == facing
				&& rightState.getValue(BlockPSDAPGDoorBase.FACING) == facing
				&& leftState.getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.LEFT
				&& rightState.getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.RIGHT;
	}

	private static boolean isKrDoor(Block block) {
		return HibariRailworksFacilities.matches(block, HibariRailworksFacilities.PSD_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.APG_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(block, HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK);
	}
}
