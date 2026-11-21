package com.kivotosrailway;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import pers.solid.extshape.util.HorizontalCornerDirection;

/**
 * Preserve the states saved by KR before its shape blocks started using Extshape.
 * These adapters contain only mappings between KR's saved states and Extshape's API.
 */
final class KrExtshapeCompatBlocks {
	private static final EnumProperty<HorizontalCornerDirection> CORNER =
			EnumProperty.create("corner", HorizontalCornerDirection.class);

	private KrExtshapeCompatBlocks() {
	}

	static final class VerticalSlab extends pers.solid.extshape.block.VerticalSlabBlock {
		VerticalSlab(Properties properties) {
			super(properties);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context)
					.setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
		}

		@SuppressWarnings("deprecation")
		@Override
		public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			// KR's facing=north occupied the south half; Extshape's occupies the north half.
			Direction physicalFacing = state.getValue(HORIZONTAL_FACING).getOpposite();
			return super.getShape(state.setValue(HORIZONTAL_FACING, physicalFacing), level, pos, context);
		}
	}

	static final class QuarterPiece extends pers.solid.extshape.block.QuarterPieceBlock {
		QuarterPiece(Properties properties) {
			super(properties);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context)
					.setValue(FACING, context.getHorizontalDirection().getOpposite());
		}

		@SuppressWarnings("deprecation")
		@Override
		public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			Direction physicalFacing = state.getValue(FACING).getOpposite();
			return super.getShape(state.setValue(FACING, physicalFacing), level, pos, context);
		}
	}

	static final class VerticalQuarterPiece extends pers.solid.extshape.block.VerticalQuarterPieceBlock {
		VerticalQuarterPiece(Properties properties) {
			super(properties);
			registerDefaultState(defaultBlockState().setValue(CORNER, HorizontalCornerDirection.SOUTH_EAST));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(CORNER);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			BlockState state = super.getStateForPlacement(context);
			return state.setValue(CORNER, state.getValue(FACING));
		}

		@SuppressWarnings("deprecation")
		@Override
		public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return super.getShape(state.setValue(FACING, state.getValue(CORNER)), level, pos, context);
		}

		@Override
		public BlockState rotate(BlockState state, Rotation rotation) {
			BlockState rotated = super.rotate(state.setValue(FACING, state.getValue(CORNER)), rotation);
			return rotated.setValue(CORNER, rotated.getValue(FACING));
		}

		@Override
		public BlockState mirror(BlockState state, Mirror mirror) {
			BlockState mirrored = super.mirror(state.setValue(FACING, state.getValue(CORNER)), mirror);
			return mirrored.setValue(CORNER, mirrored.getValue(FACING));
		}
	}

	static final class VerticalStairs extends pers.solid.extshape.block.VerticalStairsBlock {
		VerticalStairs(Properties properties) {
			super(properties);
			registerDefaultState(defaultBlockState().setValue(CORNER, HorizontalCornerDirection.SOUTH_WEST));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(CORNER);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			BlockState state = super.getStateForPlacement(context);
			return state.setValue(CORNER, state.getValue(FACING));
		}

		@SuppressWarnings("deprecation")
		@Override
		public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return super.getShape(state.setValue(FACING, state.getValue(CORNER)), level, pos, context);
		}

		@Override
		public BlockState rotate(BlockState state, Rotation rotation) {
			BlockState rotated = super.rotate(state.setValue(FACING, state.getValue(CORNER)), rotation);
			return rotated.setValue(CORNER, rotated.getValue(FACING));
		}

		@Override
		public BlockState mirror(BlockState state, Mirror mirror) {
			BlockState mirrored = super.mirror(state.setValue(FACING, state.getValue(CORNER)), mirror);
			return mirrored.setValue(CORNER, mirrored.getValue(FACING));
		}
	}
}
