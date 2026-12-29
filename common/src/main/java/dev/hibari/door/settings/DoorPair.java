package dev.hibari.door.settings;

import dev.hibari.door.number.DoorNumbering;
//? if mtr4 {
/*
import org.mtr.mod.block.BlockAPGDoor;
import org.mtr.mod.block.BlockPSDAPGDoorBase;
import org.mtr.mod.block.BlockPSDTop;
import org.mtr.mod.block.IBlock.EnumSide;
*/
//? } else {
import mtr.block.BlockAPGDoor;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock.EnumSide;
//? }
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
//? if mtr4 {
/*
import org.mtr.mod.block.IBlock.DoubleBlockHalf;
*/
//? } else {
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
//? }

public final class DoorPair {
	private DoorPair() { }

	public static DoorSettings.Target clicked(Level level, BlockPos pos) {
		if (!level.hasChunkAt(pos)) return null;
		BlockState clicked = level.getBlockState(pos);
		boolean half = clicked.getBlock() instanceof BlockAPGDoor;
		if (!half && !(clicked.getBlock() instanceof BlockPSDTop)) return null;
		BlockPos upper = half ? pos : pos.below();
		BlockPos anchor = DoorNumbering.anchor(level, upper);
		if (anchor == null || anchor.getY() != upper.getY() - 1) return null;
		BlockState first = level.getBlockState(anchor);
		if (half != (first.getBlock() instanceof BlockAPGDoor)) return null;
		//? if mtr4 {
		/*
		Direction facing = first.getValue(BlockPSDAPGDoorBase.FACING.data);
		*/
		//? } else {
		Direction facing = first.getValue(BlockPSDAPGDoorBase.FACING);
		//? }
		BlockPos second = anchor.relative(facing.getClockWise());
		if (!upper.equals(anchor.above()) && !upper.equals(second.above())) return null;
		if (!validUpper(level, anchor, first, EnumSide.LEFT) || !validUpper(level, second, first, EnumSide.RIGHT)) return null;
		if (!half && (level.getBlockState(anchor.above(2)).getBlock() != clicked.getBlock()
				|| level.getBlockState(second.above(2)).getBlock() != clicked.getBlock()
				//? if mtr4 {
				/*
				|| level.getBlockState(anchor.above(2)).getValue(BlockPSDTop.FACING.data) != facing
				|| level.getBlockState(second.above(2)).getValue(BlockPSDTop.FACING.data) != facing)) return null;
				*/
				//? } else {
				|| level.getBlockState(anchor.above(2)).getValue(BlockPSDTop.FACING) != facing
				|| level.getBlockState(second.above(2)).getValue(BlockPSDTop.FACING) != facing)) return null;
				//? }
		return level.getBlockEntity(anchor) instanceof DoorSettings.Target target ? target : null;
	}

	private static boolean validUpper(Level level, BlockPos lower, BlockState first, EnumSide side) {
		BlockState upper = level.getBlockState(lower.above());
		//? if mtr4 {
		/*
		return upper.is(first.getBlock()) && upper.getValue(BlockPSDAPGDoorBase.HALF.data) == DoubleBlockHalf.UPPER
				&& upper.getValue(BlockPSDAPGDoorBase.SIDE.data) == side
				&& upper.getValue(BlockPSDAPGDoorBase.FACING.data) == first.getValue(BlockPSDAPGDoorBase.FACING.data)
		*/
		//? } else {
		return upper.is(first.getBlock()) && upper.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.UPPER
				&& upper.getValue(BlockPSDAPGDoorBase.SIDE) == side
				&& upper.getValue(BlockPSDAPGDoorBase.FACING) == first.getValue(BlockPSDAPGDoorBase.FACING)
		//? }
				&& level.getBlockEntity(lower) instanceof DoorSettings.Target
				&& level.getBlockEntity(lower.above()) instanceof DoorSettings.Target;
	}
}
