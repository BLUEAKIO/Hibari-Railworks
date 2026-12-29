package dev.hibari.door.waist;

//? if mtr4 {
/*
import org.mtr.mod.block.IBlock.EnumSide;
*/
//? } else {
import mtr.block.IBlock.EnumSide;
//? }

import java.util.function.IntFunction;

/** Local +X is facing.counterClockWise: RIGHT, MIDDLE..., LEFT in that order. */
public record GlassWaistRun(int negative, int positive, boolean complete) {

	public static final int MAX_PANELS = 1024;

	public int panels() { return negative + positive + 1; }
	public int index() { return negative; }
	public boolean visible() { return complete; }

	/** A null probe is an unloaded/missing/incompatible panel. Never center on a partial run. */
	public static GlassWaistRun scan(IntFunction<EnumSide> sideAt) {
		return scan(sideAt, MAX_PANELS);
	}

	/** A row already captured in memory has its own finite bound, even beyond MAX_PANELS. */
	public static GlassWaistRun scan(IntFunction<EnumSide> sideAt, int maxPanels) {
		EnumSide origin = sideAt.apply(0);
		if (origin == null) return new GlassWaistRun(0, 0, false);
		int negative = 0, positive = 0;
		EnumSide current = origin;
		while (opensNegative(current)) {
			if (negative + positive + 1 >= maxPanels) return new GlassWaistRun(negative, positive, false);
			EnumSide next = sideAt.apply(-negative - 1);
			if (!opensPositive(next)) return new GlassWaistRun(negative, positive, false);
			negative++;
			current = next;
		}
		current = origin;
		while (opensPositive(current)) {
			if (negative + positive + 1 >= maxPanels) return new GlassWaistRun(negative, positive, false);
			EnumSide next = sideAt.apply(positive + 1);
			if (!opensNegative(next)) return new GlassWaistRun(negative, positive, false);
			positive++;
			current = next;
		}
		return new GlassWaistRun(negative, positive, true);
	}

	private static boolean opensNegative(EnumSide side) { return side == EnumSide.LEFT || side == EnumSide.MIDDLE; }
	private static boolean opensPositive(EnumSide side) { return side == EnumSide.RIGHT || side == EnumSide.MIDDLE; }
}
