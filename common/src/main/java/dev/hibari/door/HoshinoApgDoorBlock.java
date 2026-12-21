package dev.hibari.door;

import mtr.block.BlockAPGDoor;
import mtr.block.IBlock;
import mtr.block.IBlock.EnumSide;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** YMTR-compatible leaves. Both halves and both leaves store the same track in the block state. */
public final class HoshinoApgDoorBlock extends BlockAPGDoor {
	public static final BooleanProperty REAR_TRACK = BooleanProperty.create("rear_track");

	public HoshinoApgDoorBlock() {
		registerDefaultState(defaultBlockState().setValue(UNLOCKED, true).setValue(REAR_TRACK, false));
	}

	@Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(REAR_TRACK);
	}

	// YMTR keeps the opening target in the block entity, not the block state.
	// A cached collision shape would keep reporting a closed leaf while open.
	@Override public boolean hasDynamicShape() { return true; }

	@Override public Item asItem() { return HibariRailworksFacilities.HOSHINO_APG_DOOR; }

	@Override public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new HoshinoPsdDoorBlockEntity(pos, state);
	}

	@Override public BlockEntityType<? extends BlockEntityMapper> getType() {
		return HibariRailworksFacilities.typeFor(this, HibariRailworksFacilities.HOSHINO_APG_DOOR_BLOCK_ENTITY_TYPE);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		boolean lower = state.getValue(HALF) == DoubleBlockHalf.LOWER;
		double inset = 4 - HoshinoApgTracks.offset(state.getValue(REAR_TRACK));
		return IBlock.getVoxelShapeByDirection(0, lower ? 2 : 0, inset - 0.75, 16, lower ? 16 : 4,
				inset + 0.75, state.getValue(FACING));
	}

	@Override
	public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos from) {
		BlockState updated = super.updateShape(state, direction, neighbor, level, pos, from);
		// A cabinet updates the nearest leaf, whose change also notifies its mate.
		return !level.isClientSide() && updated.is(this) && direction.getAxis() == state.getValue(FACING).getClockWise().getAxis()
				? selectTrack(updated, level, pos) : updated;
	}

	static BlockState selectTrack(BlockState state, LevelAccessor level, BlockPos pos) {
		Direction facing = state.getValue(FACING);
		BlockPos left = HoshinoApgTracks.leftLeaf(pos, facing, state.getValue(SIDE) == EnumSide.LEFT);
		BlockPos first = left.relative(facing.getCounterClockWise());
		BlockPos last = left.relative(facing.getClockWise(), 2);
		boolean shared = shared(level, first, state) || shared(level, last, state);
		// Missing chunks aren't proof that a saved connection was removed.
		if (!shared && (!level.hasChunkAt(first) || !level.hasChunkAt(last))) return state;
		return state.setValue(REAR_TRACK, HoshinoApgTracks.rear(left, facing, shared));
	}

	private static boolean shared(LevelAccessor level, BlockPos pos, BlockState door) {
		if (!level.hasChunkAt(pos)) return false;
		BlockState cabinet = level.getBlockState(pos);
		return cabinet.getBlock() instanceof HoshinoApgGlassBlock && cabinet.getValue(FACING) == door.getValue(FACING)
				&& cabinet.getValue(HALF) == door.getValue(HALF) && cabinet.getValue(SIDE_EXTENDED) == EnumSide.MIDDLE;
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (blockEntity instanceof RedstoneControllableDoor door) door.redstoneTick();
	}
}
