package com.kivotosrailway;

import mtr.block.BlockAPGDoor;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.NotNull;

/** Default KR half-height platform door. */
public final class KrMainApgDoorBlock extends BlockAPGDoor {

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.MAIN_APG_DOOR;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new KrMainApgDoorBlockEntity(pos, state);
	}

	@Override
	public BlockEntityType<? extends BlockEntityMapper> getType() {
		return KivotosRailwayFacilities.MAIN_APG_DOOR_BLOCK_ENTITY_TYPE;
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (!level.isClientSide() && level.getGameTime() % 4 == 0 && level.getBlockState(pos).getValue(HALF) == DoubleBlockHalf.LOWER) {
			KrRedstoneDoorSupport.update((ServerLevel) level, pos);
		}
	}
}
