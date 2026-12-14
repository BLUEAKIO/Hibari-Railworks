package dev.hibari.door.waist;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import dev.hibari.door.waist.GuangzhouDoorWaist.Artwork;
import dev.hibari.door.waist.GuangzhouDoorWaist.Mode;
import dev.hibari.door.waist.GuangzhouDoorWaist.ModeContents;

/** A pair shares its mode; each mode keeps independently configured, distinct content. */
public final class GuangzhouWaistRegression {
	public static void run() {
		int assertions = 0;
		BlockPos left = new BlockPos(-17, 80, 31);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			BlockPos right = left.relative(facing.getClockWise());
			if (!GuangzhouDoorWaist.groupAnchor(left, facing, false)
					.equals(GuangzhouDoorWaist.groupAnchor(right, facing, true))) {
				throw new AssertionError("Different waist group keys for facing " + facing);
			}
			assertions++;
		}
		System.out.println("Guangzhou waist pair regressions passed: " + assertions + " orientations");

		ModeContents defaults = GuangzhouDoorWaist.DEFAULT_CONTENTS;
		check(defaults.styleFor(Mode.MODE_1).equals(GuangzhouDoorWaist.DEFAULT_STYLE), "Default mode changed");
		check(defaults.styleFor(Mode.MODE_2).mode() == Mode.MODE_2, "Mode 2 lost its selection");
		check(defaults.styleFor(Mode.MODE_1).artwork() != defaults.styleFor(Mode.MODE_2).artwork(),
				"Both modes use the same content");
		ModeContents custom = new ModeContents(Artwork.RAIL_LIVE, Artwork.GAP);
		check(custom.styleFor(Mode.MODE_1).artwork() == Artwork.RAIL_LIVE, "Mode 1 ignored its content");
		check(custom.styleFor(Mode.MODE_2).artwork() == Artwork.GAP, "Mode 2 reused mode 1 content");
		expect(IllegalArgumentException.class, () -> new ModeContents(Artwork.GAP, Artwork.GAP));
		expect(NullPointerException.class, () -> new ModeContents(null, Artwork.GAP));
		expect(NullPointerException.class, () -> new ModeContents(Artwork.GAP, null));
		expect(NullPointerException.class, () -> defaults.styleFor(null));
		System.out.println("Guangzhou waist mode regressions passed: independent content, selection and invalid configuration");
	}

	private static void check(boolean valid, String message) {
		if (!valid) throw new AssertionError(message);
	}

	private static void expect(Class<? extends RuntimeException> type, Runnable action) {
		try { action.run(); } catch (RuntimeException failure) {
			if (type.isInstance(failure)) return;
			throw failure;
		}
		throw new AssertionError("Expected " + type.getSimpleName());
	}
}
