package dev.hibari.door;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.mapping.holder.WorldAccess;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.BlockPSDAPGDoorBase;
import org.mtr.mod.block.BlockPSDTop;
import org.mtr.mod.block.IBlock;

final class PlatformItem extends Item {
	final Block block;
	final PlatformDesign design;
	final PlatformCover cover;

	PlatformItem(Block block, PlatformDesign design, PlatformCover cover) {
		super(new Properties());
		this.block = block;
		this.design = design;
		this.cover = cover;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		Player player = context.getPlayer();
		if (player == null) return InteractionResult.FAIL;
		Direction facing = context.getHorizontalDirection();
		Direction face = context.getClickedFace();
		BlockPos start = context.getClickedPos().relative(face);
		if (block instanceof HoshinoCabinet && face.getAxis().isHorizontal()) {
			BlockState neighbor = level.getBlockState(context.getClickedPos());
			if (HibariRailworksFacilities.design(neighbor.getBlock()) == design
					&& neighbor.getValue(BlockPSDAPGBase.FACING.data).getAxis() != face.getAxis()) {
				facing = neighbor.getValue(BlockPSDAPGBase.FACING.data);
				if (neighbor.getValue(IBlock.HALF.data) == IBlock.DoubleBlockHalf.UPPER) start = start.below();
			}
		}
		boolean door = block instanceof BlockPSDAPGDoorBase;
		int width = door ? 2 : 1;
		for (int index = 0; index < width; index++) {
			BlockPos column = start.relative(facing.getClockWise(), index);
			for (int row = 0; row < (design.fullHeight ? 3 : 2); row++) {
				BlockPos target = column.above(row);
				if (!level.isInWorldBounds(target) || !level.getWorldBorder().isWithinBounds(target)
						|| !level.getBlockState(target).canBeReplaced() || !level.mayInteract(player, target)
						|| !player.mayUseItemAt(target, face, context.getItemInHand())) return InteractionResult.FAIL;
			}
		}
		if (level.isClientSide) return InteractionResult.SUCCESS;
		for (int index = 0; index < width; index++) {
			BlockPos column = start.relative(facing.getClockWise(), index);
			BlockState state = block.defaultBlockState().setValue(BlockPSDAPGBase.FACING.data, facing);
			state = door ? state.setValue(IBlock.SIDE.data, index == 0 ? IBlock.EnumSide.LEFT : IBlock.EnumSide.RIGHT)
					: state.setValue(IBlock.SIDE_EXTENDED.data, IBlock.EnumSide.SINGLE);
			if (door) state = state.setValue(BlockPSDAPGDoorBase.UNLOCKED.data, true);
			for (int row = 0; row < 2; row++) {
				BlockPos target = column.above(row);
				BlockState part = state.setValue(IBlock.HALF.data, row == 0 ? IBlock.DoubleBlockHalf.LOWER : IBlock.DoubleBlockHalf.UPPER);
				if (block instanceof HoshinoCabinet cabinet) part = cabinet.initial(part, level, target, context.getClickLocation());
				if (block instanceof HoshinoGate) part = HoshinoGate.track(part, level, target);
				level.setBlockAndUpdate(target, part);
			}
		}
		if (design.fullHeight) {
			WorldAccess world = new WorldAccess(level);
			for (int index = 0; index < width; index++) {
				BlockPos top = start.relative(facing.getClockWise(), index).above(2);
				var pos = new org.mtr.mapping.holder.BlockPos(top);
				level.setBlockAndUpdate(top, (cover == null ? BlockPSDTop.getActualState(world, pos) : cover.supportedState(world, pos)).data);
			}
		}
		if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
		return InteractionResult.CONSUME;
	}
}
