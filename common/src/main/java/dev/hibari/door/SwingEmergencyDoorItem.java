package dev.hibari.door;

//? if mtr4 {
/*
import org.mtr.mod.block.BlockPSDTop;
import org.mtr.mod.block.IBlock.EnumSide;
*/
//? } else {
import mtr.block.BlockPSDTop;
import mtr.block.IBlock.EnumSide;
//? }
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF;

/** One item places the complete frame, its two moving rows and the stationary covers. */
public final class SwingEmergencyDoorItem extends Item {
	private final EmergencyDoorSet doors;
	private final EmergencyDoorPart first;

	SwingEmergencyDoorItem(EmergencyDoorSet doors, EmergencyDoorPart first) {
		super(new Properties());
		this.doors = doors;
		this.first = first;
	}


	@Override
	public InteractionResult useOn(UseOnContext context) {
		BlockPos start = context.getClickedPos().relative(context.getClickedFace());
		Direction facing = context.getHorizontalDirection();
		EmergencyDoorPart layout = first.width == 1 ? EmergencyDoorPart.endAt(start, facing, context.getClickLocation()) : first;
		if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
		if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer user)) {
			return InteractionResult.FAIL;
		}
		int height = doors.cover == null ? 2 : 3;
		int count = layout.width * height;
		BlockPos[] cells = new BlockPos[count];
		BlockState[] before = new BlockState[count];
		BlockState[] after = new BlockState[count];
		for (int i = 0; i < count; i++) {
			int column = i / height, y = i % height;
			BlockPos pos = start.relative(facing.getClockWise(), column).above(y);
			if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos) || !level.mayInteract(user, pos)
					//? if <1.19 {
					/*
					|| !level.getWorldBorder().isWithinBounds(pos) || !level.getBlockState(pos).getMaterial().isReplaceable()
					*/
					//? } else {
					|| !level.getWorldBorder().isWithinBounds(pos) || !level.getBlockState(pos).canBeReplaced()
					//? }
					|| !user.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) return InteractionResult.FAIL;
			cells[i] = pos;
			before[i] = level.getBlockState(pos);
			after[i] = y == 2 ? doors.cover.defaultBlockState()
					//? if mtr4 {
					/*
					.setValue(BlockPSDTop.FACING.data, facing).setValue(BlockPSDTop.SIDE_EXTENDED.data, EnumSide.SINGLE)
					.setValue(BlockPSDTop.PERSISTENT.data, BlockPSDTop.EnumPersistent.NONE)
					.setValue(BlockPSDTop.AIR_LEFT.data, false).setValue(BlockPSDTop.AIR_RIGHT.data, false)
					*/
					//? } else {
					.setValue(BlockPSDTop.FACING, facing).setValue(BlockPSDTop.SIDE_EXTENDED, EnumSide.SINGLE)
					.setValue(BlockPSDTop.PERSISTENT, BlockPSDTop.EnumPersistent.NONE)
					.setValue(BlockPSDTop.AIR_LEFT, false).setValue(BlockPSDTop.AIR_RIGHT, false)
					//? }
					: doors.body.defaultBlockState()
					.setValue(SwingEmergencyDoorBlock.FACING, facing).setValue(SwingEmergencyDoorBlock.PART, layout.at(column))
					.setValue(DOUBLE_BLOCK_HALF, y == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
			if (!level.isUnobstructed(after[i], pos, CollisionContext.empty())) return InteractionResult.FAIL;
		}
		// Publish neighbors only when the paired columns and covers all exist.
		int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
		for (int i = 0; i < count; i++) {
			if (!level.setBlock(cells[i], after[i], flags)) {
				for (int j = i - 1; j >= 0; j--) level.setBlock(cells[j], before[j], flags);
				return InteractionResult.FAIL;
			}
		}
		for (int i = 0; i < count; i++) {
			level.blockUpdated(cells[i], before[i].getBlock());
			after[i].updateNeighbourShapes(level, cells[i], Block.UPDATE_ALL);
		}
		if (!user.getAbilities().instabuild) context.getItemInHand().shrink(1);
		return InteractionResult.CONSUME;
	}
}
