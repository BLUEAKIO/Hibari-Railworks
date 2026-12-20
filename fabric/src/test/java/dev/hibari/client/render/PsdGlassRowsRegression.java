package dev.hibari.client.render;

import dev.hibari.client.render.PsdGlassRows.Column;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Function;

/** Fake loaded columns; count each neighbor probe, including the two boundaries. */
public final class PsdGlassRowsRegression {
	private PsdGlassRowsRegression() { }

	public static void run() {
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			for (int length : new int[]{1, 2, 3, 128, 129, 257, 513, 1025}) guangzhou(facing, length);
			waistGroups(facing);
			tokyu(facing);
			reload(facing);
			partialRow(facing);
		}
		System.out.println("PSD rows: four facings, Guangzhou 513 panels / 514 probes; Tokyu 306 columns / 307 probes; 513 known panels / 6 boundary probes over 9 ticks, incremental recovery passed");
	}

	private static void guangzhou(Direction facing, int length) {
		Row row = new Row(facing, length);
		row.columns.set(0, length == 1 ? Column.SINGLE : Column.LEFT);
		if (length > 1) row.columns.set(length - 1, Column.RIGHT);
		List<Integer> indices = new ArrayList<>();
		for (int i = 0; i < length; i++) indices.add(i);
		Collections.shuffle(indices, new Random(19));
		row.get(length / 2, 10);
		for (int i : indices) {
			var panel = row.get(i, 19);
			check(panel.index() == i && panel.count() == length, "cover slice: " + facing + "/" + length);
			check(panel.waistIndex() == length - 1 - i && panel.waistCount() == length, "waist orientation");
		}
		check(row.probes == length + 1, "duplicate Guangzhou probes: " + row.probes);
	}

	private static void waistGroups(Direction facing) {
		Row row = new Row(facing, 0);
		row.columns.addAll(List.of(Column.SINGLE, Column.LEFT, Column.RIGHT, Column.LEFT, Column.MIDDLE,
				Column.RIGHT, Column.LEFT, Column.GLASS, Column.MIDDLE, Column.RIGHT, Column.SINGLE));
		int[] counts = {1, 2, 2, 3, 3, 3, 0, 0, 0, 0, 1};
		for (int i = 0; i < counts.length; i++) {
			var panel = row.get(i, 0);
			check(panel.count() == counts.length && panel.waistCount() == counts[i], "distinct waist closures");
		}
		row.columns.set(4, Column.GAP);
		check(row.get(3, 10).count() == 4 && row.get(3, 10).waistCount() == 0, "changed glass or corner");
		check(row.get(5, 10).index() == 0, "different block splits run");
	}

	private static void tokyu(Direction facing) {
		Row row = new Row(facing, 0);
		for (int group = 0; group < 51; group++) {
			row.columns.addAll(List.of(Column.GLASS, Column.GLASS, Column.GLASS, Column.DOOR, Column.DOOR, Column.SPACER));
		}
		for (int group = 50; group >= 0; group--) {
			for (int i = 2; i >= 0; i--) {
				var panel = row.get(group * 6 + i, 9);
				check(panel.index() == i && panel.count() == 3 && panel.doorsToLeft() == group, "door prefix: " + group);
			}
		}
		check(row.probes == row.columns.size() + 1, "repeated Tokyu row: " + row.probes);
		row.columns.set(4, Column.SPACER);
		row.columns.set(10, Column.GAP);
		check(row.get(6, 19).doorsToLeft() == 1 && row.get(12, 19).doorsToLeft() == 0, "single leaf or gap");
	}

	private static void reload(Direction facing) {
		Row row = new Row(facing, 5);
		row.columns.set(0, Column.LEFT);
		row.columns.set(4, Column.RIGHT);
		row.columns.set(2, Column.UNLOADED);
		check(row.get(0, 10).count() == 0 && row.get(1, 10).waistCount() == 0, "unknown right edge");
		check(row.get(3, 10).count() == 0 && row.get(4, 10).waistCount() == 0, "unknown left edge");
		row.columns.set(2, Column.MIDDLE);
		check(row.get(3, 11).count() == 5 && row.get(0, 11).waistCount() == 5, "retry on chunk arrival");
		row.columns.set(1, Column.DOOR);
		row.columns.set(0, Column.UNLOADED);
		check(row.get(2, 9).count() == 0, "unknown door prefix after clock rollback");
		row.columns.set(0, Column.GAP);
		check(row.get(2, 10).doorsToLeft() == 1 && row.get(2, 10).count() == 3, "recovered door prefix");
		row.cache.clear();
		row.columns.set(4, Column.GAP);
		check(row.get(2, 10).count() == 2, "world reset");
	}

	private static void partialRow(Direction facing) {
		Row row = new Row(facing, 515);
		row.columns.set(0, Column.UNLOADED);
		row.columns.set(514, Column.UNLOADED);
		check(row.get(20, 10).count() == 0 && row.probes == 514, "initial partial row");
		for (int tick = 11; tick <= 19; tick++) {
			for (int i = 513; i > 0; i--) check(row.get(i, tick).waistCount() == 0, "unknown waist");
		}
		check(row.probes == 520, "repeated interior or boundary probes: " + row.probes);
		row.columns.set(100, Column.GAP);
		check(row.get(101, 20).count() == 0 && row.probes == 934, "periodic structure check");
		row.columns.set(514, Column.RIGHT);
		check(row.get(300, 21).count() == 414 && row.probes == 936, "only extend right");

		row = new Row(facing, 515);
		row.columns.set(0, Column.UNLOADED);
		row.columns.set(514, Column.UNLOADED);
		row.get(101, 20);
		row.columns.set(0, Column.LEFT);
		check(row.get(513, 21).count() == 0 && row.probes == 517, "only extend left");
		row.columns.set(514, Column.RIGHT);
		var restored = row.get(5, 22);
		check(restored.count() == 515 && restored.index() == 5 && restored.waistIndex() == 509
				&& row.probes == 519, "joined row with both ends loaded");
		row.columns.set(20, Column.SINGLE);
		check(row.get(20, 22).waistCount() == 1 && row.get(5, 22).waistCount() == 0, "changed origin");
	}

	private static final class Row implements Function<BlockPos, Column> {
		final PsdGlassRows cache = new PsdGlassRows();
		final List<Column> columns = new ArrayList<>();
		final BlockPos start = new BlockPos(-15, 64, 17);
		final Direction facing, right;
		int probes;

		Row(Direction facing, int length) {
			this.facing = facing;
			right = facing.getClockWise();
			columns.addAll(Collections.nCopies(length, Column.MIDDLE));
		}

		PsdGlassRows.Panel get(int i, long tick) {
			return cache.get(start.relative(right, i), facing, tick, columns.get(i), this);
		}

		@Override public Column apply(BlockPos pos) {
			probes++;
			int i = (pos.getX() - start.getX()) * right.getStepX() + (pos.getZ() - start.getZ()) * right.getStepZ();
			return i < 0 || i >= columns.size() ? Column.GAP : columns.get(i);
		}
	}

	private static void check(boolean result, String message) {
		if (!result) throw new AssertionError(message);
	}
}
