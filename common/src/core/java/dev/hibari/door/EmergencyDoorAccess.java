package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Closed leaf plane, measured in model pixels from the rear edge of the block. */
public record EmergencyDoorAccess(double rearInset) {
	public enum Action { OPEN, CLOSE, KEY_REQUIRED }

	public EmergencyDoorAccess {
		if (!(rearInset >= 0 && rearInset <= 16)) throw new IllegalArgumentException("Invalid door plane");
	}

	/**
	 * FACING points away from the platform. An end door uses its own closed facing,
	 * not the direction of the row. Never use the hit face or the animated leaf angle.
	 * The target stays true while opening and false while closing.
	 */
	public Action decide(BlockPos pos, Direction closedFacing, boolean targetOpen, Vec3 player, boolean hasKey) {
		if (targetOpen) return Action.CLOSE;
		if (hasKey) return Action.OPEN;
		if (!closedFacing.getAxis().isHorizontal()) return Action.KEY_REQUIRED;

		double along = (player.x - (pos.getX() + 0.5)) * closedFacing.getStepX()
				+ (player.z - (pos.getZ() + 0.5)) * closedFacing.getStepZ();
		// Exactly on the plane is not evidence that the player is on the evacuation side.
		return along > (8 - rearInset) / 16 ? Action.OPEN : Action.KEY_REQUIRED;
	}
}
