package dev.hibari.door;

import org.mtr.mapping.holder.ActionResult;
import org.mtr.mapping.holder.BlockHitResult;
import org.mtr.mapping.holder.BlockPos;
import org.mtr.mapping.holder.BlockState;
import org.mtr.mapping.holder.BlockView;
import org.mtr.mapping.holder.BooleanProperty;
import org.mtr.mapping.holder.Direction;
import org.mtr.mapping.holder.Hand;
import org.mtr.mapping.holder.ItemStack;
import org.mtr.mapping.holder.PlayerEntity;
import org.mtr.mapping.holder.Property;
import org.mtr.mapping.holder.ShapeContext;
import org.mtr.mapping.holder.VoxelShape;
import org.mtr.mapping.holder.World;
import org.mtr.mapping.holder.WorldAccess;
import org.mtr.mapping.mapper.BlockEntityExtension;
import org.mtr.mapping.tool.HolderBase;
import org.mtr.mod.block.BlockPSDDoor;
import org.mtr.mod.block.BlockPSDTop;
import org.mtr.mod.block.IBlock;

import java.util.List;

class PlatformCover extends BlockPSDTop {
	@Override
	public ActionResult onUse2(BlockState state, World level, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		var below = level.getBlockState(pos.down()).data.getBlock();
		PlatformDesign design = below instanceof SwingEmergencyDoorBlock
				? HibariRailworksFacilities.emergencyDesign(below) : HibariRailworksFacilities.design(below);
		if (design == PlatformDesign.DEFAULT || design == PlatformDesign.LANZHOU && below instanceof org.mtr.mod.block.BlockPSDGlassEnd) {
			return ActionResult.PASS;
		}
		return IBlock.checkHoldingBrush(level, player, () -> {
			Direction facing = IBlock.getStatePropertySafe(state, FACING);
			Property<Integer> arrow = new Property<>(ARROW_DIRECTION.data);
			BlockState next = design == PlatformDesign.HOSHINO
					? new BlockState(state.data.setValue(ARROW_DIRECTION.data, state.data.getValue(ARROW_DIRECTION.data) == 1 ? 2 : 1))
					: state.cycle(arrow);
			level.setBlockState(pos, next);
			propagate(level, pos, facing.rotateYClockwise(), arrow, 1);
			propagate(level, pos, facing.rotateYCounterclockwise(), arrow, 1);
		});
	}

	@Override
	public BlockEntityExtension createBlockEntity(BlockPos pos, BlockState state) {
		return new HibariRailworksFacilities.CoverEntity(pos.data, state.data);
	}

	@Override
	public ItemStack getPickStack2(BlockView level, BlockPos pos, BlockState state) {
		BlockState below = level.getBlockState(pos.down());
		if (SwingEmergencyDoorBlock.supports(below.data, state.data)) {
			//? if >=1.20.4 {
			/*
			return new ItemStack(new net.minecraft.world.item.ItemStack(((SwingEmergencyDoorBlock) below.data.getBlock()).doors.item(below.data.getValue(SwingEmergencyDoorBlock.PART))));
			*/
			//? } else {
			return new ItemStack(below.data.getBlock().getCloneItemStack(level.data, pos.down().data, below.data));
			//? }
		}
		if (HibariRailworksFacilities.coverFor(below.data.getBlock()) != this) return new ItemStack(net.minecraft.world.item.ItemStack.EMPTY);
		return new ItemStack(new net.minecraft.world.item.ItemStack(below.data.getBlock().asItem()));
	}

	BlockState supportedState(WorldAccess level, BlockPos pos) {
		BlockState below = level.getBlockState(pos.down());
		if (HibariRailworksFacilities.coverFor(below.data.getBlock()) != this
				|| below.data.getValue(HALF.data) != DoubleBlockHalf.UPPER) {
			return org.mtr.mapping.holder.Blocks.getAirMapped().getDefaultState();
		}
		return new BlockState(withPropertiesOf(BlockPSDTop.getActualState(level, pos).data));
	}

	@Override
	public BlockState getStateForNeighborUpdate2(BlockState state, Direction direction, BlockState neighbor,
			WorldAccess level, BlockPos pos, BlockPos other) {
		if (SwingEmergencyDoorBlock.supports(level.getBlockState(pos.down()).data, state.data)) return state;
		return supportedState(level, pos);
	}

	@Override
	public VoxelShape getOutlineShape2(BlockState state, BlockView level, BlockPos pos, ShapeContext context) {
		if (state.data.getValue(AIR_LEFT.data) && state.data.getValue(AIR_RIGHT.data)) {
			return IBlock.getVoxelShapeByDirection(0, 0, 0, 16, 16, 6, IBlock.getStatePropertySafe(state, FACING));
		}
		return super.getOutlineShape2(state, level, pos, context);
	}

	static final class Tokyu extends PlatformCover {
		private static final BooleanProperty ABOVE_DOOR = BooleanProperty.of("above_door");

		@Override public void addBlockProperties(List<HolderBase<?>> properties) {
			super.addBlockProperties(properties);
			properties.add(ABOVE_DOOR);
		}

		@Override BlockState supportedState(WorldAccess level, BlockPos pos) {
			BlockState result = super.supportedState(level, pos);
			if (!result.data.is(this)) return result;
			return new BlockState(result.data.setValue(ABOVE_DOOR.data, level.getBlockState(pos.down()).data.getBlock() instanceof BlockPSDDoor));
		}
	}
}
