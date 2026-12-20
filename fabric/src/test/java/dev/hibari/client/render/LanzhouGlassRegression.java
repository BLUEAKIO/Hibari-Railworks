package dev.hibari.client.render;

import mtr.block.IBlock.EnumSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public final class LanzhouGlassRegression {
	private LanzhouGlassRegression() { }

	public static void run() {
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			checkRun(facing);
		}
		System.out.println("Lanzhou: 64 panels, 63 neighbor reads per run in all four directions; boundaries passed");
	}

	private static void checkRun(Direction facing) {
		LanzhouGlassRuns runs = new LanzhouGlassRuns();
		BlockPos start = new BlockPos(-15, 64, -17);
		Direction right = facing.getClockWise();
		Map<BlockPos, EnumSide> sides = new HashMap<>();
		for (int i = 0; i < 64; i++) {
			sides.put(start.relative(right, i), i == 0 ? EnumSide.LEFT : i == 63 ? EnumSide.RIGHT : EnumSide.MIDDLE);
		}
		int[] reads = {0};
		Function<BlockPos, EnumSide> read = pos -> {
			reads[0]++;
			return sides.get(pos);
		};
		// Begin in the middle and visit each position twice in a non-spatial order.
		for (int i = 0; i < 128; i++) {
			int index = (31 + i * 17) % 64;
			BlockPos pos = start.relative(right, index);
			var run = runs.get(pos, facing, sides.get(pos), read);
			if (run.index(pos) != index || run.count() != 64) throw new AssertionError("Wrong slice: " + facing);
		}
		if (reads[0] != 63) throw new AssertionError("Repeated scans: " + reads[0]);

		// Next tick: a door's right leaf on the left, then an unavailable section on the right.
		runs.clear();
		sides.put(start.relative(right, 7), EnumSide.RIGHT);
		sides.remove(start.relative(right, 16));
		BlockPos center = start.relative(right, 10);
		var cut = runs.get(center, facing, EnumSide.MIDDLE, read);
		if (cut.count() != 8 || cut.index(center) != 2) throw new AssertionError("Door or unloaded boundary");
		runs.clear();
		sides.put(start.relative(right, 16), EnumSide.MIDDLE);
		sides.put(start.relative(right, 20), EnumSide.LEFT);
		if (runs.get(center, facing, EnumSide.MIDDLE, read).count() != 12) throw new AssertionError("Restored section");
		runs.clear();
		if (runs.get(center, facing, EnumSide.SINGLE, read).count() != 1) throw new AssertionError("Single cover");
	}
}
