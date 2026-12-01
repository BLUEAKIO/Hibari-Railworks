package com.kivotosrailway;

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
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/** KR-layout Guangzhou full-height door; YMTR continues to control train opening. */
public final class KrGuangzhouPsdDoorBlock extends BlockPSDDoor {
	public KrGuangzhouPsdDoorBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.GUANGZHOU_PSD_DOOR;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new KrGuangzhouPsdDoorBlockEntity(pos, state);
	}

	@Override
	public BlockEntityType<? extends BlockEntityMapper> getType() {
		return KivotosRailwayFacilities.GUANGZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE;
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return IBlock.getVoxelShapeByDirection(0, 0, 1, 16, 16, 3, state.getValue(FACING));
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (level instanceof ServerLevel serverLevel && level.getGameTime() % 4 == 0
				&& level.getBlockState(pos).getValue(HALF) == DoubleBlockHalf.LOWER) {
			KrRedstoneDoorSupport.update(serverLevel, pos);
		}
	}
}
