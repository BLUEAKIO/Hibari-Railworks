package dev.hibari.door;

import mtr.block.BlockPSDDoor;
import mtr.block.IBlock;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/** KR-layout Guangzhou full-height door; YMTR continues to control train opening. */
public final class GuangzhouPsdDoorBlock extends BlockPSDDoor {
	@Override
	public void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
		super.onPlace(state, level, pos, previous, moving);
		if (previous.getBlock() != this || previous.getValue(FACING) != state.getValue(FACING)
				|| previous.getValue(SIDE) != state.getValue(SIDE) || previous.getValue(HALF) != state.getValue(HALF)) invalidateWaist(level, pos, state);
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
		if (next.getBlock() != this || next.getValue(FACING) != state.getValue(FACING)
				|| next.getValue(SIDE) != state.getValue(SIDE) || next.getValue(HALF) != state.getValue(HALF)) invalidateWaist(level, pos, state);
		super.onRemove(state, level, pos, next, moving);
	}

	private static void invalidateWaist(Level level, BlockPos pos, BlockState state) {
		if (level instanceof ServerLevel serverLevel) dev.hibari.door.waist.GuangzhouWaistLayouts.get(serverLevel)
				.invalidate(state.getValue(HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? pos.below() : pos, state.getValue(FACING));
	}
	public GuangzhouPsdDoorBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.GUANGZHOU_PSD_DOOR;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new GuangzhouPsdDoorBlockEntity(pos, state);
	}

	@Override
	public BlockEntityType<? extends BlockEntityMapper> getType() {
		return HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE;
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return IBlock.getVoxelShapeByDirection(0, 0, 1, 16, 16, 3, state.getValue(FACING));
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (level instanceof ServerLevel serverLevel && blockEntity instanceof GuangzhouPsdDoorBlockEntity door) door.tickWaist(serverLevel);
		if (level instanceof ServerLevel serverLevel && RedstoneDoorSupport.shouldUpdate(serverLevel, pos, blockEntity.getBlockState())) {
			RedstoneDoorSupport.update(serverLevel, pos);
		}
	}
}
