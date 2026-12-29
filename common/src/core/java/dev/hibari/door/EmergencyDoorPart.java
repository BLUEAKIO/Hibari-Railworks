package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/** Viewed from the platform. Column 0 is always the group anchor, including right-hinged ends. */
public enum EmergencyDoorPart implements StringRepresentable {
	LEFT(2, 0), RIGHT(2, 1), WIDE_LEFT(3, 0), MIDDLE(3, 1), WIDE_RIGHT(3, 2),
	END_LEFT(1, 0), END_RIGHT(1, 0);

	public final int width;
	public final int column;

	EmergencyDoorPart(int width, int column) {
		this.width = width;
		this.column = column;
	}

	public boolean right() { return this == RIGHT || this == WIDE_RIGHT || this == END_RIGHT; }

	public int leafWidth() { return width == 3 ? 24 : 16; }

	public EmergencyDoorPart at(int index) {
		if (index < 0 || index >= width) throw new IndexOutOfBoundsException(index);
		return switch (width) {
			case 1 -> this;
			case 2 -> index == 0 ? LEFT : RIGHT;
			default -> index == 0 ? WIDE_LEFT : index == 1 ? MIDDLE : WIDE_RIGHT;
		};
	}

	public BlockPos anchor(BlockPos lower, Direction facing) {
		return lower.relative(facing.getCounterClockWise(), column);
	}

	public static EmergencyDoorPart endAt(BlockPos pos, Direction facing, Vec3 hit) {
		Direction across = facing.getClockWise();
		double offset = (hit.x - pos.getX() - 0.5) * across.getStepX() + (hit.z - pos.getZ() - 0.5) * across.getStepZ();
		return offset > 0 ? END_RIGHT : END_LEFT;
	}

	@Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
}
