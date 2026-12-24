package dev.hibari.mixin;

import dev.hibari.door.HibariRailworksFacilities.DoorEntity;
import dev.hibari.door.number.DoorNumbering;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.mapping.holder.World;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.BlockPSDAPGDoorBase;
import org.mtr.mod.block.BlockPSDTop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlockPSDAPGDoorBase.BlockEntityBase.class, remap = false)
abstract class TransitDoorRedstoneMixin {
	@Inject(method = "receivedRedstonePower", at = @At("RETURN"), cancellable = true)
	private static void hibarirail$filterRedstone(World world, org.mtr.mapping.holder.BlockPos pos,
			org.mtr.mapping.holder.BlockState state, CallbackInfoReturnable<Boolean> result) {
		final Level level = world.data;
		final BlockPos lower = pos.data;
		final BlockPos anchor = DoorNumbering.anchor(level, lower);
		if (anchor == null || !(level.getBlockEntity(anchor) instanceof DoorEntity door)) return;
		final BlockState anchorState = level.getBlockState(anchor);
		final Direction facing = anchorState.getValue(BlockPSDAPGBase.FACING.data);
		final BlockPos paired = anchor.relative(facing.getClockWise());
		final BlockState pairedState = level.getBlockState(paired);
		final boolean validPair = pairedState.getBlock() == anchorState.getBlock()
				&& pairedState.getValue(BlockPSDAPGBase.FACING.data) == facing;
		final boolean ignore = door.settings().ignoreRedstone();
		final boolean powered = !ignore
				&& (hasRedstonePower(level, anchor) || validPair && hasRedstonePower(level, paired))
				&& areDoorPartsUnlocked(level, anchor)
				&& (!validPair || areDoorPartsUnlocked(level, paired));
		result.setReturnValue(powered);
	}

	private static boolean hasRedstonePower(Level level, BlockPos pos) {
		for (int height = -1; height <= 2; height++) {
			final BlockPos target = pos.above(height);
			final BlockState state = level.getBlockState(target);
			if (state.getBlock() instanceof RedStoneWireBlock && state.getValue(RedStoneWireBlock.POWER) > 0) return true;
			if (level.hasNeighborSignal(target)) return true;
		}
		if (level.getBlockState(pos.above(2)).getBlock() instanceof BlockPSDTop) {
			final BlockState roof = level.getBlockState(pos.above(3));
			return roof.getBlock() instanceof RedStoneWireBlock && roof.getValue(RedStoneWireBlock.POWER) > 0;
		}
		return false;
	}

	private static boolean areDoorPartsUnlocked(Level level, BlockPos lower) {
		return isUnlocked(level.getBlockState(lower)) && isUnlocked(level.getBlockState(lower.above()));
	}

	private static boolean isUnlocked(BlockState state) {
		return state.hasProperty(BlockPSDAPGDoorBase.UNLOCKED.data) && state.getValue(BlockPSDAPGDoorBase.UNLOCKED.data);
	}
}
