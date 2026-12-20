package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Local coordinates of a pair, independent of which leaf was placed or loaded first. */
public final class HoshinoApgTracks {
	private static final double TRACK_SPACING = 2;

	private HoshinoApgTracks() { }

	static BlockPos leftLeaf(BlockPos pos, Direction facing, boolean left) {
		return left ? pos : pos.relative(facing.getCounterClockWise());
	}

	static boolean rear(BlockPos left, Direction facing, boolean shared) {
		// A shared pocket puts the next pair exactly three blocks away. That flips
		// parity, even at negative coordinates, without searching for a row end.
		int along = facing.getAxis() == Direction.Axis.Z ? left.getX() : left.getZ();
		return shared && (along & 1) != 0;
	}

	public static double offset(boolean rear) {
		return rear ? TRACK_SPACING : 0;
	}

	public static float slide(boolean left, float open) {
		// YMTR deliberately stops just short of 1. Seat the seal flush in the pocket.
		float travel = open >= 0.995F ? 1 : Math.max(0, open);
		return left ? travel : -travel;
	}
}
