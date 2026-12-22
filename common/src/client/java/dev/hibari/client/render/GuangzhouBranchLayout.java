package dev.hibari.client.render;

import java.util.ArrayList;
import java.util.List;

/** Station centres in display order on the whole glass run, before tiling. */
record GuangzhouBranchLayout(List<Point> main, List<Point> branch) {
	private static final double FORK_EXTRA = 0.25;
	// A 45 px bilingual label rotated by 45 degrees needs 45 * sqrt(2) between columns.
	private static final double FULL_SIZE_PITCH = 64;

	record Point(double x, double scale) { }

	static GuangzhouBranchLayout of(double start, double end, int mainCount, int junctionIndex,
			int branchCount, boolean right) {
		final int sharedIntervals = right ? junctionIndex : mainCount - 1 - junctionIndex;
		final int mainOnly = mainCount - 1 - sharedIntervals;
		if (sharedIntervals < 1 || mainOnly < 1 || branchCount < 1 || end <= start) {
			throw new IllegalArgumentException("Expected a shared section and two nonempty arms");
		}

		// Allocate spans before dividing them into intervals. Both arms start at the
		// junction, so a common section of N stations has N-1 intervals, not N.
		final double width = end - start;
		final boolean alignEnds = branchCount > mainOnly;
		final double armWeight = alignEnds ? (mainOnly + branchCount) / 2D : mainOnly + FORK_EXTRA;
		final double units = sharedIntervals + armWeight;
		// Only the aligned-column layout widens the interval before the junction.
		// In the aligned-end layout even the final shared interval has the same pitch.
		final double extra = alignEnds ? 0 : Math.min(48, 0.75 * width / (units + 0.75));
		final double armSpan = (width - extra) * armWeight / units;
		final double sharedPitch = (width - armSpan - extra) / sharedIntervals;
		final double mainPitch = armSpan / (alignEnds ? mainOnly : armWeight);
		final double branchPitch = alignEnds ? armSpan / branchCount : mainPitch;
		final int direction = right ? 1 : -1;
		final double outer = right ? end : start;
		final double sharedEnd = right ? start : end;
		final double junction = outer - direction * armSpan;
		final List<Point> main = new ArrayList<>(mainCount);
		for (int i = 0; i < mainCount; i++) {
			final int step = (i - junctionIndex) * direction;
			final double x = step > 0 ? outer - direction * (mainOnly - step) * mainPitch
					: step == 0 ? junction : sharedEnd + direction * (sharedIntervals + step) * sharedPitch;
			main.add(point(x, step > 0 ? mainPitch : sharedPitch));
		}
		final List<Point> branch = new ArrayList<>(branchCount);
		final int columns = alignEnds ? branchCount : mainOnly;
		for (int i = 0; i < branchCount; i++) {
			final int step = right ? i + 1 : branchCount - i;
			branch.add(point(outer - direction * (columns - step) * branchPitch, branchPitch));
		}
		return new GuangzhouBranchLayout(List.copyOf(main), List.copyOf(branch));
	}

	private static Point point(double x, double pitch) {
		return new Point(x, Math.min(1, pitch / FULL_SIZE_PITCH));
	}
}
