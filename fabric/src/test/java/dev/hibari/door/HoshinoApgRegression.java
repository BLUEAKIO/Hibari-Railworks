package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Check physical travel into a common one-block cabinet in world coordinates. */
public final class HoshinoApgRegression {
	private HoshinoApgRegression() { }

	public static void run() {
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			Direction along = facing.getClockWise();
			for (int i = -33; i <= 33; i++) {
				BlockPos first = new BlockPos(i, 64, -i);
				BlockPos second = first.relative(along);
				BlockPos cabinet = second.relative(along);
				BlockPos next = cabinet.relative(along);
				BlockPos fromRight = HoshinoApgTracks.leftLeaf(second, facing, false);
				check(fromRight.equals(HoshinoApgTracks.leftLeaf(first, facing, true)), "pair anchor");
				check(!HoshinoApgTracks.rear(first, facing, false), "isolated door");
				double a = 12 + HoshinoApgTracks.offset(HoshinoApgTracks.rear(fromRight, facing, true));
				double b = 12 + HoshinoApgTracks.offset(HoshinoApgTracks.rear(next, facing, true));
				check(Math.min(a, b) - 0.75 > 11.125 && Math.min(a, b) + 0.75 < 12.875, "front clearance");
				check(Math.max(a, b) - 0.75 > 13.125 && Math.max(a, b) + 0.75 < 14.875, "rear clearance");
				// Check both leading edges against the two mouths of the shared pocket.
				int sign = along.getAxisDirection().getStep();
				int center = cabinet.get(along.getAxis());
				for (float open : new float[]{31.9F / 32, 1}) {
					float right = second.get(along.getAxis()) - sign * HoshinoApgTracks.slide(false, open);
					float left = next.get(along.getAxis()) - sign * HoshinoApgTracks.slide(true, open);
					check((center - right) * sign == 1F / 16, "right gasket exposed");
					check((left - center) * sign == 1F / 16, "left gasket exposed");
				}
			}
		}
		for (float target : new float[]{0, 0.25F, 0.75F, 0.5F, 1, 0.75F, 0}) {
			float left = HoshinoApgTracks.slide(true, target);
			float right = HoshinoApgTracks.slide(false, target);
			check(left + right == 0 && left - right == target * 30 / 16, "symmetric travel after reversal");
		}
		System.out.println("Hoshino APG: four facings, shared cabinet, track clearance and travel passed");
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
