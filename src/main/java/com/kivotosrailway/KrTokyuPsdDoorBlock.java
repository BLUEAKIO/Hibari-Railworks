package com.kivotosrailway;

import mtr.block.BlockPSDDoor;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/** KR-layout Tokyu full-height door; YMTR continues to control train opening. */
public final class KrTokyuPsdDoorBlock extends BlockPSDDoor {
	public KrTokyuPsdDoorBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.TOKYU_PSD_DOOR;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new KrTokyuPsdDoorBlockEntity(pos, state);
	}

	@Override
	public BlockEntityType<? extends BlockEntityMapper> getType() {
		return KivotosRailwayFacilities.TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE;
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (level instanceof ServerLevel serverLevel && KrRedstoneDoorSupport.shouldUpdate(serverLevel, pos, blockEntity.getBlockState())) {
			KrRedstoneDoorSupport.update(serverLevel, pos);
		}
	}
}
