package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import static dev.hibari.door.EmergencyDoorAccess.Action.*;

/** Permission tests without a running client or a particular door model. */
public final class EmergencyDoorRegression {
	private EmergencyDoorRegression() { }

	public static void run() {
		verifyCollision();
		verifySwing(EmergencyDoorShapes.INSET_4);
		verifySwing(EmergencyDoorShapes.INSET_3);
		BlockPos pos = new BlockPos(-17, 64, 29);
		Vec3 center = Vec3.atCenterOf(pos);
		EmergencyDoorAccess glass = new EmergencyDoorAccess(4);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			Vec3 platform = offset(center, facing, -1);
			Vec3 rear = offset(center, facing, 1);
			Vec3 plane = offset(center, facing, 0.25);
			check(glass.decide(pos, facing, false, platform, false) == KEY_REQUIRED, "unkeyed front");
			check(glass.decide(pos, facing, false, platform, true) == OPEN, "keyed front");
			check(glass.decide(pos, facing, false, rear, false) == OPEN, "unkeyed rear");
			check(glass.decide(pos, facing, false, rear, true) == OPEN, "keyed rear");
			check(glass.decide(pos, facing, false, plane, false) == KEY_REQUIRED, "on the pane");
			check(glass.decide(pos.above(), facing, false, offset(plane, facing, -0.01), false) == KEY_REQUIRED,
					"upper half must use the pane, not the block center");
			check(glass.decide(pos, facing, false, offset(plane, facing, 0.01), false) == OPEN, "just behind pane");
			check(glass.decide(pos, facing, true, rear, false) == CLOSE, "close from rear");
			check(glass.decide(pos, facing, true, platform, false) == CLOSE, "close without retaining a key");
			check(glass.decide(pos, facing, true, platform, true) == CLOSE, "key cannot latch door open");
		}
		// The same player is on the platform side of an east-facing row but behind its south-facing end.
		Vec3 corner = center.add(-0.8, 0, 0.35);
		check(glass.decide(pos, Direction.EAST, false, corner, false) == KEY_REQUIRED, "row front");
		check(glass.decide(pos, Direction.SOUTH, false, corner, false) == OPEN, "perpendicular end rear");
		check(new EmergencyDoorAccess(2).decide(pos, Direction.SOUTH, false, corner, false) == KEY_REQUIRED,
				"end leaf with a different physical offset");
		System.out.println("Emergency door access regressions passed");
	}

	private static void verifySwing(EmergencyDoorShapes shapes) {
		BlockPos anchor = new BlockPos(15, 82, -17);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			Direction across = facing.getClockWise();
			Vec3 center = Vec3.atCenterOf(anchor);
			check(EmergencyDoorPart.endAt(anchor, facing, offset(center, across, 0.25)) == EmergencyDoorPart.END_RIGHT, "right hinge");
			check(EmergencyDoorPart.endAt(anchor, facing, offset(center, across, -0.25)) == EmergencyDoorPart.END_LEFT, "left hinge");
			for (EmergencyDoorPart first : EmergencyDoorPart.values()) {
				if (first.column != 0) continue;
				for (int column = 0; column < first.width; column++) {
					var part = first.at(column);
					check(part.anchor(anchor.relative(across, column), facing).equals(anchor), "group across chunk boundary");
					var closed = shapes.slice(part, facing, 0, false);
					var plane = offset(Vec3.atCenterOf(BlockPos.ZERO), facing, (8 - shapes.inset) / 16d);
					for (double offset : new double[] {-0.49, 0, 0.49}) {
						check(closed.bounds().contains(offset(plane, across, offset)), "no hole at the closed seam");
					}
					check(shapes.slice(part, facing, 0, true).isEmpty(), "no closed footprint on platform");
					if (shapes.inset == 3) {
						for (int step = 0; step <= EmergencyDoorShapes.STEPS; step++) {
							for (boolean front : new boolean[]{false, true}) {
								var upper = shapes.slice(part, facing, step, front, true);
								var full = shapes.slice(part, facing, step, front);
								check(upper.isEmpty() == full.isEmpty(), "APG upper row follows both leaves");
								if (!upper.isEmpty()) {
									check(upper.max(Direction.Axis.Y) == 9 / 16d, "no invisible block above the sloped cap");
									check(full.max(Direction.Axis.Y) == 1, "APG height must not shorten full-height gates");
								}
							}
						}
					}
					var opened = shapes.slice(part, facing, EmergencyDoorShapes.STEPS, false);
					var tip = shapes.slice(part, facing, EmergencyDoorShapes.STEPS, true);
					if (part == EmergencyDoorPart.MIDDLE) {
						check(opened.isEmpty() && tip.isEmpty(), "wide doorway clears completely");
						continue;
					}
					Vec3 edge = offset(Vec3.atCenterOf(BlockPos.ZERO), across, part.right() ? 0.45 : -0.45);
					check(opened.bounds().contains(edge), "correct hinge");
					check(!opened.bounds().contains(Vec3.atCenterOf(BlockPos.ZERO)), "passage is open");
					check(!tip.isEmpty(), "open leaf projects onto platform");
					double span = facing.getAxis() == Direction.Axis.X ? tip.bounds().getXsize() : tip.bounds().getZsize();
					check(span == (part.leafWidth() - EmergencyDoorShapes.PIVOT + shapes.inset - 16) / 16d, "projected leaf length");
				}
			}
		}
	}

	private static void verifyCollision() {
		int switches = 0;
		int previous = 0;
		for (int step = 0; step <= EmergencyDoorShapes.STEPS; step++) {
			int pose = EmergencyDoorShapes.collisionStep(step);
			check(pose == 0 || pose == EmergencyDoorShapes.STEPS, "no swept collision during rotation");
			if (pose != previous) switches++;
			previous = pose;
		}
		check(switches == 1 && previous == EmergencyDoorShapes.STEPS, "one shared collision switch per swing");
	}

	private static void check(boolean allowed, String description) {
		if (!allowed) throw new AssertionError(description);
	}

	private static Vec3 offset(Vec3 point, Direction direction, double distance) {
		return point.add(direction.getStepX() * distance, direction.getStepY() * distance, direction.getStepZ() * distance);
	}
}
