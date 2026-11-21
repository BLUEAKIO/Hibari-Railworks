package com.kivotosrailway;

import mtr.block.BlockPSDDoor;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.NotNull;

/** KR-owned normal PSD door; YMTR still supplies the train integration. */
public final class KrPsdDoorBlock extends BlockPSDDoor {

	public KrPsdDoorBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.MAIN_PSD_DOOR;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new KrPsdDoorBlockEntity(pos, state);
	}

	@Override
	public BlockEntityType<? extends BlockEntityMapper> getType() {
		return KivotosRailwayFacilities.MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE;
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (!level.isClientSide() && level.getGameTime() % 4 == 0 && level.getBlockState(pos).getValue(HALF) == DoubleBlockHalf.LOWER) {
			KrRedstoneDoorSupport.update((ServerLevel) level, pos);
		}
	}
}
