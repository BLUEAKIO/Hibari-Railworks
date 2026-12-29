package dev.hibari.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shared adaptation of the four Extshape 3.1.0 shapes used by Hibari Railworks.
 * Original code: SolidBlock, Extshape 1.20.1 branch at
 * https://github.com/SolidBlock-cn/extshape/tree/2a7704b7f878da1dd7f9f0c159e5749007aa7ea8
 * License: LGPL v3; see LICENSES/third-party/Extshape-LGPL-3.0.txt and Extshape-NOTICE.md.
 * Adapted to Mojang mappings and Hibari's existing saved-state conventions.
 */
public final class ExtendedShapeBlocks {
	private static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

	private ExtendedShapeBlocks() {
	}

	private static FluidState fluid(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : Fluids.EMPTY.defaultFluidState();
	}

	private static BlockState updateWater(BlockState state, LevelAccessor level, BlockPos pos) {
		//? if <1.18 {
		/*
		if (state.getValue(WATERLOGGED)) level.getLiquidTicks().scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		*/
		//? } else {
		if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		//? }
		return state;
	}

	/** Extshape's placement side, before the historical facing reversal. */
	private static Direction physicalSide(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		Direction.Axis axis = context.getHorizontalDirection().getAxis();
		double offset = axis == Direction.Axis.X
				? context.getClickLocation().x - pos.getX()
				: context.getClickLocation().z - pos.getZ();
		return axis == Direction.Axis.X
				? (offset < 0.5 ? Direction.WEST : Direction.EAST)
				: (offset < 0.5 ? Direction.NORTH : Direction.SOUTH);
	}

	private static VoxelShape halfShape(Direction direction, double minY, double maxY) {
		return switch (direction) {
			case NORTH -> Block.box(0, minY, 0, 16, maxY, 8);
			case SOUTH -> Block.box(0, minY, 8, 16, maxY, 16);
			case EAST -> Block.box(8, minY, 0, 16, maxY, 16);
			case WEST -> Block.box(0, minY, 0, 8, maxY, 16);
			default -> Shapes.block();
		};
	}

	private static CornerDirection clickedCorner(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		double x = context.getClickLocation().x - pos.getX();
		double z = context.getClickLocation().z - pos.getZ();
		if (x < 0.5) return z < 0.5 ? CornerDirection.NORTH_WEST : CornerDirection.SOUTH_WEST;
		return z < 0.5 ? CornerDirection.NORTH_EAST : CornerDirection.SOUTH_EAST;
	}

	private static VoxelShape cornerShape(CornerDirection corner) {
		return switch (corner) {
			case NORTH_WEST -> Block.box(0, 0, 0, 8, 16, 8);
			case NORTH_EAST -> Block.box(8, 0, 0, 16, 16, 8);
			case SOUTH_WEST -> Block.box(0, 0, 8, 8, 16, 16);
			case SOUTH_EAST -> Block.box(8, 0, 8, 16, 16, 16);
		};
	}

	public static class VerticalSlab extends HorizontalDirectionalBlock implements SimpleWaterloggedBlock {
		//? if >=1.20.4 {
		/*
		@Override protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() { return com.mojang.serialization.MapCodec.unit(this); }
		*/
		//? }
		public VerticalSlab(Properties properties) {
			super(properties);
			registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING, WATERLOGGED);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			return defaultBlockState().setValue(FACING, physicalSide(context).getOpposite())
					.setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
		}

		@Override
		public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return halfShape(state.getValue(FACING).getOpposite(), 0, 16);
		}

		@Override
		public FluidState getFluidState(BlockState state) {
			return state.getValue(WATERLOGGED) ? fluid(state) : super.getFluidState(state);
		}

		@Override
		public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
				LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
			return super.updateShape(updateWater(state, level, pos), direction, neighborState, level, pos, neighborPos);
		}

		@Override
		public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
			return false;
		}
	}

	public static class QuarterPiece extends HorizontalDirectionalBlock implements SimpleWaterloggedBlock {
		//? if >=1.20.4 {
		/*
		@Override protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() { return com.mojang.serialization.MapCodec.unit(this); }
		*/
		//? }
		public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;

		public QuarterPiece(Properties properties) {
			super(properties);
			registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)
					.setValue(HALF, Half.BOTTOM).setValue(WATERLOGGED, false));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING, HALF, WATERLOGGED);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			BlockPos pos = context.getClickedPos();
			Direction clicked = context.getClickedFace();
			boolean bottom = clicked != Direction.DOWN && (clicked == Direction.UP
					|| context.getClickLocation().y - pos.getY() <= 0.5);
			return defaultBlockState().setValue(FACING, physicalSide(context).getOpposite())
					.setValue(HALF, bottom ? Half.BOTTOM : Half.TOP)
					.setValue(WATERLOGGED, context.getLevel().getFluidState(pos).getType() == Fluids.WATER);
		}

		@Override
		public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return halfShape(state.getValue(FACING).getOpposite(),
					state.getValue(HALF) == Half.TOP ? 8 : 0,
					state.getValue(HALF) == Half.TOP ? 16 : 8);
		}

		@Override
		public FluidState getFluidState(BlockState state) {
			return state.getValue(WATERLOGGED) ? fluid(state) : super.getFluidState(state);
		}

		@Override
		public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
				LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
			return super.updateShape(updateWater(state, level, pos), direction, neighborState, level, pos, neighborPos);
		}

		@Override
		public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
			return type == PathComputationType.WATER && state.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
		}
	}

	private abstract static class CornerBlock extends Block implements SimpleWaterloggedBlock {
		static final EnumProperty<CornerDirection> FACING = EnumProperty.create("facing", CornerDirection.class);
		static final EnumProperty<CornerDirection> CORNER = EnumProperty.create("corner", CornerDirection.class);

		CornerBlock(Properties properties, CornerDirection defaultCorner) {
			super(properties);
			registerDefaultState(defaultBlockState().setValue(FACING, CornerDirection.SOUTH_WEST)
					.setValue(CORNER, defaultCorner).setValue(WATERLOGGED, false));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING, CORNER, WATERLOGGED);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext context) {
			CornerDirection corner = clickedCorner(context);
			return defaultBlockState().setValue(FACING, corner).setValue(CORNER, corner)
					.setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
		}

		@Override
		public BlockState rotate(BlockState state, Rotation rotation) {
			CornerDirection corner = state.getValue(CORNER).rotate(rotation);
			return state.setValue(FACING, corner).setValue(CORNER, corner);
		}

		@Override
		public BlockState mirror(BlockState state, Mirror mirror) {
			CornerDirection corner = state.getValue(CORNER).mirror(mirror);
			return state.setValue(FACING, corner).setValue(CORNER, corner);
		}

		@Override
		public FluidState getFluidState(BlockState state) {
			return state.getValue(WATERLOGGED) ? fluid(state) : super.getFluidState(state);
		}

		@Override
		public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
				LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
			return super.updateShape(updateWater(state, level, pos), direction, neighborState, level, pos, neighborPos);
		}

		@Override
		public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
			return false;
		}
	}

	public static final class VerticalQuarterPiece extends CornerBlock {
		public VerticalQuarterPiece(Properties properties) {
			super(properties, CornerDirection.SOUTH_EAST);
		}

		@Override
		public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return cornerShape(state.getValue(CORNER));
		}
	}

	public static final class VerticalStairs extends CornerBlock {
		public VerticalStairs(Properties properties) {
			super(properties, CornerDirection.SOUTH_WEST);
		}

		@Override
		public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return Shapes.join(Shapes.block(), cornerShape(state.getValue(CORNER).opposite()), BooleanOp.ONLY_FIRST);
		}
	}

	/** Extshape's saved string values, kept byte-for-byte for existing block states. */
	public enum CornerDirection implements StringRepresentable {
		SOUTH_WEST("south_west"), NORTH_WEST("north_west"), NORTH_EAST("north_east"), SOUTH_EAST("south_east");

		private final String name;

		CornerDirection(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}

		public CornerDirection opposite() {
			return values()[(ordinal() + 2) % 4];
		}

		public CornerDirection rotate(Rotation rotation) {
			return switch (rotation) {
				case CLOCKWISE_90 -> values()[(ordinal() + 1) % 4];
				case CLOCKWISE_180 -> opposite();
				case COUNTERCLOCKWISE_90 -> values()[(ordinal() + 3) % 4];
				default -> this;
			};
		}

		public CornerDirection mirror(Mirror mirror) {
			return switch (mirror) {
				case FRONT_BACK -> switch (this) {
					case NORTH_EAST -> NORTH_WEST;
					case NORTH_WEST -> NORTH_EAST;
					case SOUTH_EAST -> SOUTH_WEST;
					case SOUTH_WEST -> SOUTH_EAST;
				};
				case LEFT_RIGHT -> switch (this) {
					case NORTH_EAST -> SOUTH_EAST;
					case NORTH_WEST -> SOUTH_WEST;
					case SOUTH_EAST -> NORTH_EAST;
					case SOUTH_WEST -> NORTH_WEST;
				};
				default -> this;
			};
		}
	}
}
