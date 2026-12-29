package dev.hibari.client.render;

import dev.hibari.door.waist.GlassWaistRun;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
//? if mtr4 {
/*
import org.mtr.mod.block.IBlock.EnumSide;
*/
//? } else {
import mtr.block.IBlock.EnumSide;
//? }
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/** A loaded row is sampled once, then split into sign spans and independent waist runs. */
final class PsdGlassRows {
	private static final int MAX_POSITIONS = 4096;
	private final Long2ObjectOpenHashMap<Panel> positions = new Long2ObjectOpenHashMap<>();

	enum Column {
		GAP, UNLOADED, DOOR, SPACER, GLASS,
		LEFT(EnumSide.LEFT), MIDDLE(EnumSide.MIDDLE), RIGHT(EnumSide.RIGHT), SINGLE(EnumSide.SINGLE);

		private final EnumSide side;

		Column() { this(null); }
		Column(EnumSide side) { this.side = side; }

		static Column glass(EnumSide side) {
			return switch (side) {
				case LEFT -> LEFT;
				case MIDDLE -> MIDDLE;
				case RIGHT -> RIGHT;
				case SINGLE -> SINGLE;
			};
		}

		boolean glass() { return this == GLASS || side != null; }
	}

	// Only incomplete rows retain their columns. All panels share the same retry clock.
	private static final class Snapshot {
		final Direction facing;
		final long scanned;
		long lastUse, nextCheck;
		int interval = 1;
		boolean valid = true;
		boolean leftKnown, rightKnown;
		List<Column> columns;
		BlockPos first;

		Snapshot(Direction facing, long tick) {
			this.facing = facing;
			scanned = lastUse = tick;
		}

		boolean current(Direction direction, long now) {
			if (!valid || facing != direction || now < lastUse || now - scanned >= 10) return false;
			lastUse = now;
			return true;
		}
	}

	record Panel(Snapshot snapshot, Column column, int index, int count, int doorsToLeft,
			int waistIndex, int waistCount) { }

	void clear() { positions.clear(); }

	Panel get(BlockPos pos, Direction facing, long tick, Column origin, Function<BlockPos, Column> probe) {
		Panel cached = positions.get(pos.asLong());
		if (cached != null) {
			Snapshot snapshot = cached.snapshot;
			if (cached.column == origin && snapshot.current(facing, tick)) {
				if (snapshot.columns == null || tick < snapshot.nextCheck) return cached;
				return retry(cached, pos, tick, probe);
			}
			snapshot.valid = false;
		}

		Direction right = facing.getClockWise();
		BlockPos.MutableBlockPos cursor = pos.mutable();
		List<Column> row = new ArrayList<>();
		boolean leftKnown = extend(row, cursor, right.getOpposite(), probe);
		Collections.reverse(row);
		int offset = row.size();
		row.add(origin);
		boolean rightKnown = extend(row, cursor.set(pos), right, probe);
		return index(new Snapshot(facing, tick), pos, offset, row, leftKnown, rightKnown);
	}

	private Panel retry(Panel cached, BlockPos pos, long tick, Function<BlockPos, Column> probe) {
		Snapshot snapshot = cached.snapshot;
		Direction right = snapshot.facing.getClockWise();
		List<Column> row = snapshot.columns;
		int size = row.size();
		BlockPos first = snapshot.first;
		boolean leftKnown = snapshot.leftKnown, rightKnown = snapshot.rightKnown;
		if (!rightKnown) {
			rightKnown = extend(row, first.mutable().move(right, size - 1), right, probe);
		}
		if (!leftKnown) {
			List<Column> prefix = new ArrayList<>();
			leftKnown = extend(prefix, first.mutable(), right.getOpposite(), probe);
			if (!prefix.isEmpty()) {
				Collections.reverse(prefix);
				row.addAll(0, prefix);
				first = first.relative(right, -prefix.size());
			}
		}
		if (size == row.size() && leftKnown == snapshot.leftKnown && rightKnown == snapshot.rightKnown) {
			snapshot.interval = Math.min(4, snapshot.interval * 2);
			snapshot.nextCheck = tick + snapshot.interval;
			return cached;
		}
		int offset = (pos.getX() - first.getX()) * right.getStepX() + (pos.getZ() - first.getZ()) * right.getStepZ();
		return index(snapshot, pos, offset, row, leftKnown, rightKnown);
	}

	private Panel index(Snapshot snapshot, BlockPos pos, int offset, List<Column> row,
			boolean leftKnown, boolean rightKnown) {
		Direction right = snapshot.facing.getClockWise();
		BlockPos.MutableBlockPos cursor = pos.mutable();
		snapshot.leftKnown = leftKnown;
		snapshot.rightKnown = rightKnown;
		snapshot.columns = null;
		if ((!leftKnown || !rightKnown) && row.size() <= MAX_POSITIONS) {
			snapshot.columns = row;
			snapshot.first = pos.relative(right, -offset).immutable();
			snapshot.interval = 1;
			snapshot.nextCheck = snapshot.lastUse + 1;
		}
		// Limit retained positions, never the extent used to calculate slices or door parity.
		if (positions.size() + row.size() > MAX_POSITIONS) clear();
		int cacheStart = Math.max(0, Math.min(offset - MAX_POSITIONS / 2, row.size() - MAX_POSITIONS));
		int groups = 0;
		for (int i = 0; i < row.size();) {
			Column column = row.get(i);
			if (!column.glass()) {
				if (column == Column.DOOR && (i == 0 || row.get(i - 1) != Column.DOOR)) groups++;
				i++;
				continue;
			}
			int start = i;
			while (i < row.size() && row.get(i).glass()) i++;
			// An unknown left edge also makes the Tokyu door prefix unknown. Never guess its parity.
			boolean complete = leftKnown && (i < row.size() || rightKnown);
			int waistEnd = start, waistCount = 0;
			for (int j = start; j < i; j++) {
				Column panel = row.get(j);
				if (panel == Column.LEFT || panel == Column.SINGLE) {
					waistCount = waistLength(row, j);
					waistEnd = j + waistCount;
				}
				if (j < cacheStart || j - cacheStart >= MAX_POSITIONS) continue;
				cursor.set(pos).move(right, j - offset);
				Panel old = positions.put(cursor.asLong(), new Panel(snapshot, panel,
						complete ? j - start : 0, complete ? i - start : 0, groups,
						j < waistEnd ? waistEnd - 1 - j : 0, j < waistEnd ? waistCount : 0));
				if (old != null && old.snapshot != snapshot) old.snapshot.valid = false;
			}
		}
		return positions.get(pos.asLong());
	}

	// The model's +X runs opposite the sign. Only start at a closed left edge, never in the middle.
	private static int waistLength(List<Column> row, int start) {
		if (row.get(start) == Column.SINGLE) return 1;
		int available = row.size() - start;
		GlassWaistRun run = GlassWaistRun.scan(offset -> row.get(start - offset).side, available);
		return run.complete() ? run.panels() : 0;
	}

	private static boolean extend(List<Column> row, BlockPos.MutableBlockPos cursor, Direction step,
			Function<BlockPos, Column> probe) {
		while (true) {
			Column next = probe.apply(cursor.move(step));
			if (next == Column.GAP || next == Column.UNLOADED) return next == Column.GAP;
			row.add(next);
		}
	}
}
