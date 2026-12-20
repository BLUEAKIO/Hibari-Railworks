package dev.hibari.client.render;

import net.minecraft.core.Direction;

/** Local block coordinates. Four orientations for each of the two arrow halves and full PNGs. */
enum GroundGuideQuad {
	LEFT_OUTER(0, 0.5F, 0), LEFT_INNER(0.5F, 1, 0),
	RIGHT_INNER(1, 0.5F, 0), RIGHT_OUTER(0.5F, 0, 0),
	CELL(0, 1, 0), DOOR(0, 1, 30F / 128F);

	record Corner(float x, float z, float u, float v) { }
	record Quad(Corner a, Corner b, Corner c, Corner d) { }

	final float extraDepth;
	private final Quad[] rotated = new Quad[4];

	GroundGuideQuad(float u0, float u1, float extra) {
		extraDepth = extra;
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			Direction right = facing.getClockWise(), platform = facing.getOpposite();
			float ax = right.getStepX() * 0.5F, az = right.getStepZ() * 0.5F;
			float dx = platform.getStepX(), dz = platform.getStepZ();
			float far = 0.5F + extra;
			rotated[facing.get2DDataValue()] = new Quad(
					new Corner(0.5F - ax - dx * 0.5F, 0.5F - az - dz * 0.5F, u0, 0),
					new Corner(0.5F - ax + dx * far, 0.5F - az + dz * far, u0, 1),
					new Corner(0.5F + ax + dx * far, 0.5F + az + dz * far, u1, 1),
					new Corner(0.5F + ax - dx * 0.5F, 0.5F + az - dz * 0.5F, u1, 0));
		}
	}

	Quad facing(Direction facing) { return rotated[facing.get2DDataValue()]; }
}
