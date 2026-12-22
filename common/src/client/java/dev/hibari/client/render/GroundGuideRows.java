package dev.hibari.client.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.function.Function;

/** One topology snapshot per loaded line of Guangzhou glass, shared by doors and covers. */
final class GroundGuideRows {
	private static final int MAX_CELLS = 8192;
	private final Long2ObjectOpenHashMap<Row> cells = new Long2ObjectOpenHashMap<>();

	enum Cell { GLASS, LEFT_DOOR, RIGHT_DOOR, EMERGENCY, OTHER_DOOR, GAP, UNLOADED }

	record Segment(int from, int to, AABB bounds) { }

	static final class Row {
		final Direction facing;
		final BlockPos before, after;
		final Cell firstEdge, lastEdge;
		final BlockPos[] glass;
		final Segment[] segments;
		final BlockPos owner;
		final boolean left, betweenDoors, incomplete;
		private long checked, drawnFrame = Long.MIN_VALUE;
		private int sample;

		Row(Direction facing, BlockPos before, BlockPos after, Cell firstEdge, Cell lastEdge, long tick) {
			this.facing = facing;
			this.before = before;
			this.after = after;
			this.firstEdge = firstEdge;
			this.lastEdge = lastEdge;
			checked = tick;
			// In sign order (clockwise), the first glass touches a RIGHT leaf, the last a LEFT leaf.
			boolean start = firstEdge == Cell.RIGHT_DOOR, end = lastEdge == Cell.LEFT_DOOR;
			left = end && (!start || after.compareTo(before) < 0);
			owner = left ? after : start ? before : null;
			Cell far = left ? firstEdge : lastEdge;
			incomplete = far == Cell.UNLOADED;
			betweenDoors = !incomplete && far != Cell.GAP;
			Direction step = facing.getClockWise();
			glass = new BlockPos[before.distManhattan(after) - 1];
			var parts = new ArrayList<Segment>();
			int from = 0;
			for (int i = 0; i < glass.length; i++) {
				BlockPos pos = glass[i] = before.relative(step, i + 1);
				int coordinate = step.getAxis().choose(pos.getX(), pos.getY(), pos.getZ());
				int last = step.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 15 : 0;
				if ((coordinate & 15) == last || i == glass.length - 1) {
					parts.add(new Segment(from, i + 1, PsdRenderBounds.guide(glass[from], step, i - from)));
					from = i + 1;
				}
			}
			segments = parts.toArray(Segment[]::new);
		}

		boolean claim(long frame) {
			if (drawnFrame == frame) return false;
			// Glass next to an emergency exit can carry a plain stripe without a sliding door.
			if (owner == null && firstEdge != Cell.EMERGENCY && lastEdge != Cell.EMERGENCY) return false;
			drawnFrame = frame;
			return true;
		}

		// Continue to the next strip without a terminal gap or a boarding arrow at an exit.
		int materialLength() { return glass.length + (incomplete || (left ? firstEdge : lastEdge) == Cell.EMERGENCY ? 1 : 0); }
		int materialIndex(int i) { return left ? glass.length - 1 - i : i; }

		private boolean current(long tick, Function<BlockPos, Cell> probe) {
			if (checked == tick) return true;
			if (tick < checked || tick - checked > 8) return false;
			// Rotate the sample within each chunk, including short boundary slices. Even a
			// one-cell slice must detect an unloaded chunk on the next tick.
			if (probe.apply(before) != firstEdge || probe.apply(after) != lastEdge) return false;
			for (Segment segment : segments) {
				int offset = sample % Math.min(8, segment.to - segment.from);
				for (int i = segment.from + offset; i < segment.to; i += 8) {
					if (probe.apply(glass[i]) != Cell.GLASS) return false;
				}
			}
			sample = (sample + 1) % 8;
			checked = tick;
			return true;
		}
	}

	void clear() { cells.clear(); }

	// Never evict a row between its first and last renderer callbacks in the same pass.
	void beginFrame() {
		if (cells.size() > MAX_CELLS) clear();
	}

	Row get(BlockPos pos, Direction facing, long tick, Function<BlockPos, Cell> probe) {
		Row cached = cells.get(pos.asLong());
		if (cached != null && cached.facing == facing && cached.current(tick, probe)) return cached;
		if (cached != null) remove(cached);
		if (probe.apply(pos) != Cell.GLASS) return null;

		Direction right = facing.getClockWise();
		BlockPos.MutableBlockPos cursor = pos.mutable();
		Cell first, last;
		// Probe stops at the first unloaded chunk. Never turn an arbitrary length into an end.
		do first = probe.apply(cursor.move(right.getOpposite())); while (first == Cell.GLASS);
		BlockPos before = cursor.immutable();
		cursor.set(pos);
		do last = probe.apply(cursor.move(right)); while (last == Cell.GLASS);
		Row row = new Row(facing, before, cursor.immutable(), first, last, tick);
		for (BlockPos cell : row.glass) cells.put(cell.asLong(), row);
		return row;
	}

	private void remove(Row row) {
		for (BlockPos pos : row.glass) cells.remove(pos.asLong(), row);
	}
}
