package com.kivotosrailway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A minimal KR platform barrier usable with no railway mod installed. */
public final class KrStandalonePsd {
	public static final DoorBlock DOOR = new IronPlatformDoor();
	public static final Block GLASS = new PlatformGlass();
	public static final Item DOOR_ITEM = new DoubleHighBlockItem(DOOR, new Item.Properties());
	public static final Item GLASS_ITEM = new BlockItem(GLASS, new Item.Properties());

	private KrStandalonePsd() { }

	public static void registerAll() {
		register("kr_standalone_apg_door", DOOR, DOOR_ITEM);
		register("kr_standalone_apg_glass", GLASS, GLASS_ITEM);
	}

	private static void register(String id, Block block, Item item) {
		final ResourceLocation key = new ResourceLocation(KivotosRailwayMod.MOD_ID, id);
		Registry.register(BuiltInRegistries.BLOCK, key, block);
		Registry.register(BuiltInRegistries.ITEM, key, item);
	}

	static void appendItems(net.minecraft.world.item.CreativeModeTab.Output output) {
		output.accept(DOOR_ITEM);
		output.accept(GLASS_ITEM);
	}

	/** Iron door semantics provide redstone control, paired heights, breaking and drops. */
	private static final class IronPlatformDoor extends DoorBlock {
		private IronPlatformDoor() {
			super(BlockBehaviour.Properties.copy(Blocks.IRON_DOOR), BlockSetType.IRON);
		}
	}

	private static final class PlatformGlass extends Block {
		private static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
		private static final VoxelShape NS = Block.box(0, 0, 7, 16, 16, 9);
		private static final VoxelShape EW = Block.box(7, 0, 0, 9, 16, 16);

		private PlatformGlass() {
			super(BlockBehaviour.Properties.copy(Blocks.GLASS).noOcclusion());
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING);
		}

		@Override
		public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
			return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
		}

		@Override
		public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return state.getValue(FACING).getAxis() == Direction.Axis.X ? EW : NS;
		}
	}
}
