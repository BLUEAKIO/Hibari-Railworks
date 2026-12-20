package dev.hibari.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/** World coordinates. Include the whole sweep rather than just the block owning the renderer. */
final class PsdRenderBounds {
	private static final double PAD = 0.125; // lamp housings, corner returns and decal offsets

	private PsdRenderBounds() { }

	static AABB leaf(BlockPos pos, Direction facing, boolean left, int height) {
		return span(pos, left ? facing.getCounterClockWise() : facing.getClockWise(), 1, 0, height);
	}

	static AABB cover(BlockPos pos, Direction facing, boolean pair) {
		return span(pos, facing.getClockWise(), pair ? 1 : 0, 0, 1);
	}

	static AABB waist(BlockPos top) {
		return span(top, Direction.NORTH, 0, -2, 0);
	}

	static AABB guide(BlockPos pos, Direction step, double extra) {
		// The floor can be recessed, a full block, or a raised collision shape.
		return span(pos, step, extra, -1, 1);
	}

	private static AABB span(BlockPos pos, Direction step, double extra, int bottom, int top) {
		double dx = step.getStepX() * extra, dz = step.getStepZ() * extra;
		return new AABB(pos.getX() + Math.min(0, dx) - PAD, pos.getY() + bottom - PAD, pos.getZ() + Math.min(0, dz) - PAD,
				pos.getX() + 1 + Math.max(0, dx) + PAD, pos.getY() + top + PAD, pos.getZ() + 1 + Math.max(0, dz) + PAD);
	}
}
