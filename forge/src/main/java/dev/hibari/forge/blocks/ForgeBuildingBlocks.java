package dev.hibari.forge.blocks;

import dev.hibari.forge.shape.ExtshapeForgeShapeBlocks;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ForgeBuildingBlocks {
	private static final DeferredRegister<Block> PUBLIC_BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "hibarirail");
	private static final DeferredRegister<Item> PUBLIC_ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "hibarirail");
	private static final Map<String, Supplier<Block>> BLOCKS = new LinkedHashMap<>();
	private static final Map<String, RegisteredBlock> REGISTERED_BLOCKS = new LinkedHashMap<>();

	private record RegisteredBlock(Supplier<Block> block, CreativeTabType tab) {
	}

	private enum CreativeTabType {
		BUILDING
	}

	static { registerRailConcreteSet(); }

	private ForgeBuildingBlocks() {
	}

	public static void register(IEventBus bus) {
		PUBLIC_BLOCKS.register(bus);
		PUBLIC_ITEMS.register(bus);
	}

	public static void appendBuildingItems(net.minecraft.world.item.CreativeModeTab.Output output) {
		appendItems(output, CreativeTabType.BUILDING);
	}

	private static void appendItems(net.minecraft.world.item.CreativeModeTab.Output output, CreativeTabType tabType) {
		REGISTERED_BLOCKS.forEach((id, registeredBlock) -> {
			if (registeredBlock.tab() == tabType) output.accept(registeredBlock.block().get());
		});
	}

	private static void register(String id, CreativeTabType tabType, Supplier<Block> factory) {
		var block = PUBLIC_BLOCKS.register(id, factory);
		BLOCKS.put(id, block);
		REGISTERED_BLOCKS.put(id, new RegisteredBlock(block, tabType));
		PUBLIC_ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
	}

	private static void registerAdditionalShapes(String idPrefix, CreativeTabType tab) {
		register(idPrefix + "_vertical_stairs", tab, ForgeBuildingBlocks::createVerticalStairsBlock);
		register(idPrefix + "_fence", tab, ForgeBuildingBlocks::createFenceBlock);
		register(idPrefix + "_fence_gate", tab, ForgeBuildingBlocks::createFenceGateBlock);
		register(idPrefix + "_wall", tab, ForgeBuildingBlocks::createWallBlock);
		register(idPrefix + "_button", tab, ForgeBuildingBlocks::createButtonBlock);
		register(idPrefix + "_pressure_plate", tab, ForgeBuildingBlocks::createPressurePlateBlock);
	}

	/** Registers the tunnel-concrete shapes in building-tab display order. */
	private static void registerRailConcreteSet() {
		register("rail_concrete_block", CreativeTabType.BUILDING, ForgeBuildingBlocks::createTunnelConcreteBlock);
		register("rail_concrete_stairs", CreativeTabType.BUILDING, ForgeBuildingBlocks::createTunnelConcreteStairs);
		register("rail_concrete_slab", CreativeTabType.BUILDING, ForgeBuildingBlocks::createTunnelConcreteSlab);
		register("rail_concrete_vertical_slab", CreativeTabType.BUILDING, ForgeBuildingBlocks::createVerticalSlabBlock);
		register("rail_concrete_quarter_piece", CreativeTabType.BUILDING, ForgeBuildingBlocks::createQuarterPieceBlock);
		register("rail_concrete_vertical_quarter_piece", CreativeTabType.BUILDING, ForgeBuildingBlocks::createVerticalQuarterPieceBlock);
		registerAdditionalShapes("rail_concrete", CreativeTabType.BUILDING);
	}

	public static Block buildingBlocksIconBlock() {
		return BLOCKS.get("rail_concrete_block").get();
	}

	private static Block createTunnelConcreteBlock() {
		return new Block(BlockBehaviour.Properties.copy(Blocks.STONE).strength(1.8F, 6.0F).isValidSpawn(ForgeBuildingBlocks::neverAllowSpawning));
	}

	private static Block createTunnelConcreteSlab() {
		return new SlabBlock(BlockBehaviour.Properties.copy(Blocks.STONE).strength(1.8F, 6.0F).isValidSpawn(ForgeBuildingBlocks::neverAllowSpawning));
	}

	private static Block createTunnelConcreteStairs() {
		return new StairBlock(Blocks.STONE.defaultBlockState(), BlockBehaviour.Properties.copy(Blocks.STONE).strength(1.8F, 6.0F).isValidSpawn(ForgeBuildingBlocks::neverAllowSpawning));
	}

	private static Block createVerticalSlabBlock() {
		return new ExtshapeForgeShapeBlocks.VerticalSlab(BlockBehaviour.Properties.copy(Blocks.STONE).strength(1.8F, 6.0F).noOcclusion().isValidSpawn(ForgeBuildingBlocks::neverAllowSpawning));
	}

	private static Block createQuarterPieceBlock() {
		return new ExtshapeForgeShapeBlocks.QuarterPiece(BlockBehaviour.Properties.copy(Blocks.STONE).strength(1.8F, 6.0F).noOcclusion().isValidSpawn(ForgeBuildingBlocks::neverAllowSpawning));
	}

	private static Block createVerticalQuarterPieceBlock() {
		return new ExtshapeForgeShapeBlocks.VerticalQuarterPiece(BlockBehaviour.Properties.copy(Blocks.STONE).strength(1.8F, 6.0F).noOcclusion().isValidSpawn(ForgeBuildingBlocks::neverAllowSpawning));
	}

	private static Block createVerticalStairsBlock() {
		return new ExtshapeForgeShapeBlocks.VerticalStairs(shapeProperties());
	}

	private static Block createFenceBlock() {
		return new FenceBlock(shapeProperties());
	}

	private static Block createFenceGateBlock() {
		return new WaterloggedFenceGateBlock(shapeProperties(), WoodType.OAK);
	}

	private static Block createWallBlock() {
		return new WallBlock(shapeProperties());
	}

	private static Block createButtonBlock() {
		return new WaterloggedButtonBlock(controlProperties(Blocks.STONE_BUTTON), BlockSetType.STONE, 20, false);
	}

	private static Block createPressurePlateBlock() {
		return new WaterloggedPressurePlateBlock(PressurePlateBlock.Sensitivity.MOBS, controlProperties(Blocks.STONE_PRESSURE_PLATE), BlockSetType.STONE);
	}

	private static BlockBehaviour.Properties shapeProperties() {
		return BlockBehaviour.Properties.copy(Blocks.STONE).strength(1.8F, 6.0F).noOcclusion().isValidSpawn(ForgeBuildingBlocks::neverAllowSpawning);
	}

	private static BlockBehaviour.Properties controlProperties(Block vanillaBlock) {
		return BlockBehaviour.Properties.copy(vanillaBlock).strength(1.8F, 6.0F).isValidSpawn(ForgeBuildingBlocks::neverAllowSpawning);
	}

	private static boolean neverAllowSpawning(BlockState state, BlockGetter world, net.minecraft.core.BlockPos pos, EntityType<?> type) {
		return false;
	}

	private static boolean hasWater(BlockPlaceContext context) {
		return context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER;
	}

	private static void scheduleWater(BlockState state, LevelAccessor world, BlockPos pos) {
		if (state.getValue(BlockStateProperties.WATERLOGGED)) {
			world.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(world));
		}
	}

	private static FluidState fluidState(BlockState state) {
		return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : Fluids.EMPTY.defaultFluidState();
	}

	private static class WaterloggedFenceGateBlock extends FenceGateBlock implements SimpleWaterloggedBlock {
		private WaterloggedFenceGateBlock(Properties properties, WoodType woodType) {
			super(properties, woodType);
			registerDefaultState(defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false));
		}

		@Override
		public @NotNull BlockState getStateForPlacement(BlockPlaceContext context) {
			return super.getStateForPlacement(context).setValue(BlockStateProperties.WATERLOGGED, hasWater(context));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(BlockStateProperties.WATERLOGGED);
		}

		@Override
		public @NotNull BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor world, BlockPos pos, BlockPos neighborPos) {
			scheduleWater(state, world, pos);
			return super.updateShape(state, direction, neighborState, world, pos, neighborPos);
		}

		@SuppressWarnings("deprecation")
		@Override
		public @NotNull FluidState getFluidState(BlockState state) {
			return fluidState(state);
		}
	}

	private static class WaterloggedButtonBlock extends ButtonBlock implements SimpleWaterloggedBlock {
		private WaterloggedButtonBlock(Properties properties, BlockSetType type, int ticksToStayPressed, boolean arrowsCanPress) {
			super(properties, type, ticksToStayPressed, arrowsCanPress);
			registerDefaultState(defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false));
		}

		@Override
		public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
			BlockState state = super.getStateForPlacement(context);
			return state == null ? null : state.setValue(BlockStateProperties.WATERLOGGED, hasWater(context));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(BlockStateProperties.WATERLOGGED);
		}

		@Override
		public @NotNull BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor world, BlockPos pos, BlockPos neighborPos) {
			scheduleWater(state, world, pos);
			return super.updateShape(state, direction, neighborState, world, pos, neighborPos);
		}

		@SuppressWarnings("deprecation")
		@Override
		public @NotNull FluidState getFluidState(BlockState state) {
			return fluidState(state);
		}
	}

	private static class WaterloggedPressurePlateBlock extends PressurePlateBlock implements SimpleWaterloggedBlock {
		private WaterloggedPressurePlateBlock(Sensitivity sensitivity, Properties properties, BlockSetType type) {
			super(sensitivity, properties, type);
			registerDefaultState(defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false));
		}

		@Override
		public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
			BlockState state = super.getStateForPlacement(context);
			return state == null ? null : state.setValue(BlockStateProperties.WATERLOGGED, hasWater(context));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			super.createBlockStateDefinition(builder);
			builder.add(BlockStateProperties.WATERLOGGED);
		}

		@Override
		public @NotNull BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor world, BlockPos pos, BlockPos neighborPos) {
			scheduleWater(state, world, pos);
			return super.updateShape(state, direction, neighborState, world, pos, neighborPos);
		}

		@SuppressWarnings("deprecation")
		@Override
		public @NotNull FluidState getFluidState(BlockState state) {
			return fluidState(state);
		}
	}
}
