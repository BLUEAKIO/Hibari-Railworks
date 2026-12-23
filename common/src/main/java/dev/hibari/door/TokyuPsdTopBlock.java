package dev.hibari.door;

import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/** Internal cover shared by Tokyu doors, route glass, direction glass and end glass. */
public final class TokyuPsdTopBlock extends DirectionalCoverBlock {
	// YMTR also gives the two ends of a glass run side=left/right.
	static final BooleanProperty ABOVE_DOOR = BooleanProperty.create("above_door");

	public TokyuPsdTopBlock() {
		registerDefaultState(defaultBlockState().setValue(ABOVE_DOOR, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(ABOVE_DOOR);
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		// Doors and isolated end panels use a straight cover, even with two exposed sides.
		if (state.getValue(ABOVE_DOOR) || state.getValue(AIR_LEFT) && state.getValue(AIR_RIGHT)) {
			return IBlock.getVoxelShapeByDirection(0, 0, 0, 16, 16, 6, state.getValue(FACING));
		}
		return super.getShape(state, level, pos, context);
	}

	@Override
	public @NotNull BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
			LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
		if (SwingEmergencyDoorBlock.supports(direction == Direction.DOWN ? neighbor : level.getBlockState(pos.below()), state)) {
			return state.setValue(ABOVE_DOOR, false);
		}
		BlockState updated = super.updateShape(state, direction, neighbor, level, pos, neighborPos);
		if (direction != Direction.DOWN || !updated.is(this)) return updated;
		return updated.setValue(ABOVE_DOOR, neighbor.getBlock() instanceof TokyuPsdDoorBlock
				&& neighbor.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.UPPER);
	}

	// Old saves have no above_door flag. Resolve once when the supporting door starts ticking.
	static void restoreDoorCover(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof TokyuPsdTopBlock && !state.getValue(ABOVE_DOOR)) {
			level.setBlock(pos, BlockPSDTop.getActualState(level, pos).setValue(ABOVE_DOOR, true), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.TOKYU_PSD_GLASS;
	}

	@Override
	public @NotNull ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
		final var support = level.getBlockState(pos.below());
		if (SwingEmergencyDoorBlock.supports(support, state)) return support.getBlock().getCloneItemStack(level, pos.below(), support);
		final var below = support.getBlock();
		return new ItemStack(below instanceof TokyuPsdDoorBlock ? HibariRailworksFacilities.TOKYU_PSD_DOOR :
				below instanceof TokyuPsdGlassEndBlock ? HibariRailworksFacilities.TOKYU_PSD_GLASS_END :
				below instanceof TokyuPsdGlassColorStripBlock ? HibariRailworksFacilities.TOKYU_PSD_GLASS_COLOR_STRIP :
				HibariRailworksFacilities.TOKYU_PSD_GLASS);
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new TokyuPsdTopBlockEntity(pos, state);
	}
}
