package com.kivotosrailway;

import mtr.block.BlockPSDDoor;
import mtr.block.IBlock;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/** YMTR-controlled Lanzhou door with a separate animated leaf renderer. */
public final class KrLanzhouPsdDoorBlock extends BlockPSDDoor {

	public KrLanzhouPsdDoorBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.LANZHOU_PSD_DOOR;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new KrLanzhouPsdDoorBlockEntity(pos, state);
	}

	@Override
	public BlockEntityType<? extends BlockEntityMapper> getType() {
		return KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE;
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		// Exported models occupy z=12..14 when facing south.
		return IBlock.getVoxelShapeByDirection(0, 0, 2, 16, 16, 4, state.getValue(FACING));
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (!level.isClientSide() && level.getGameTime() % 4 == 0
				&& level.getBlockState(pos).getValue(HALF) == DoubleBlockHalf.LOWER) {
			KrRedstoneDoorSupport.update((ServerLevel) level, pos);
		}
	}
}
