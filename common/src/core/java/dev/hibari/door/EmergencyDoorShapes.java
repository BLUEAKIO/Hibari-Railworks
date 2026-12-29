package dev.hibari.door;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.concurrent.ConcurrentHashMap;

/** Each cell owns just its slice of the two rotating leaves, including the shared middle cell. */
public final class EmergencyDoorShapes {
	static final double APG_TOP = 9 / 16d;
	public static final int STEPS = 10;
	public static final EmergencyDoorShapes INSET_4 = new EmergencyDoorShapes(4);
	public static final EmergencyDoorShapes INSET_3 = new EmergencyDoorShapes(3);
	public static final int PIVOT = 1;
	private final ConcurrentHashMap<Integer, VoxelShape> cache = new ConcurrentHashMap<>();

	public final int inset;

	private EmergencyDoorShapes(int inset) {
		this.inset = inset;
	}

	/** Only the outline rotates. Both directions cross the same collision boundary, even on reversal. */
	static int collisionStep(int step) {
		return step * 2 >= STEPS ? STEPS : 0;
	}

	public VoxelShape slice(EmergencyDoorPart part, Direction facing, int step, boolean front) {
		return slice(part, facing, step, front, false);
	}

	VoxelShape slice(EmergencyDoorPart part, Direction facing, int step, boolean front, boolean shortTop) {
		int key = ((part.ordinal() * 4 + facing.get2DDataValue()) * (STEPS + 1) + step) * 2 + (front ? 1 : 0);
		key = key * 2 + (shortTop ? 1 : 0);
		VoxelShape shape = cache.get(key);
		if (shape != null) return shape;
		return cache.computeIfAbsent(key, ignored -> {
			if (!shortTop) return build(part, facing, step, front);
			return Shapes.join(build(part, facing, step, front), Shapes.box(0, 0, 0, 1, APG_TOP, 1), BooleanOp.AND);
		});
	}

	private VoxelShape build(EmergencyDoorPart part, Direction facing, int step, boolean front) {
		double angle = Math.PI * step / (2 * STEPS);
		double sin = Math.sin(angle), cos = Math.cos(angle);
		VoxelShape result = Shapes.empty();
		// Rasterise in closed north-facing model coordinates; +X is right, +Z is the platform.
		for (int z = 0; z < 16; z++) {
			int start = -1;
			for (int x = 0; x <= 16; x++) {
				double across = part.column * 16 + x + 0.5;
				double depth = (front ? 16 : 0) + z + 0.5 - inset;
				boolean hit = x < 16 && ((part != EmergencyDoorPart.END_RIGHT &&
						inside(across, depth, part.leafWidth(), sin, cos)) || (part != EmergencyDoorPart.END_LEFT &&
						inside(part.width * 16 - across, depth, part.leafWidth(), sin, cos)));
				if (hit && start < 0) start = x;
				if (!hit && start >= 0) {
					result = Shapes.joinUnoptimized(result, row(facing, start, x, z), BooleanOp.OR);
					start = -1;
				}
			}
		}
		return result.optimize();
	}

	private static boolean inside(double x, double z, int width, double sin, double cos) {
		double along = (x - PIVOT) * cos + z * sin + PIVOT;
		return along >= 0 && along < width && Math.abs(z * cos - (x - PIVOT) * sin) <= 1;
	}

	private static VoxelShape row(Direction facing, int a, int b, int z) {
		return switch (facing) {
			case NORTH -> Shapes.box(a/16d, 0, z/16d, b/16d, 1, (z+1)/16d);
			case SOUTH -> Shapes.box(1-b/16d, 0, 1-(z+1)/16d, 1-a/16d, 1, 1-z/16d);
			case EAST -> Shapes.box(1-(z+1)/16d, 0, a/16d, 1-z/16d, 1, b/16d);
			case WEST -> Shapes.box(z/16d, 0, 1-b/16d, (z+1)/16d, 1, 1-a/16d);
			default -> throw new IllegalArgumentException("Vertical hinge facing");
		};
	}
}
