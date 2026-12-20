package dev.hibari.door;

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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/** YMTR-compatible two-leaf Hoshino platform screen door. */
public final class HoshinoPsdDoorBlock extends BlockPSDDoor {

	public HoshinoPsdDoorBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.HOSHINO_PSD_DOOR;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new HoshinoPsdDoorBlockEntity(pos, state);
	}

	@Override
	public BlockEntityType<? extends BlockEntityMapper> getType() {
		return HibariRailworksFacilities.typeFor(this, HibariRailworksFacilities.HOSHINO_PSD_DOOR_BLOCK_ENTITY_TYPE);
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		// Both two-block-high leaves occupy z=13..15 in the south-facing model.
		return IBlock.getVoxelShapeByDirection(0, 0, 1, 16, 16, 3, state.getValue(FACING));
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (level instanceof ServerLevel serverLevel && RedstoneDoorSupport.shouldUpdate(serverLevel, pos, blockEntity.getBlockState())) {
			RedstoneDoorSupport.update(serverLevel, pos);
		}
	}
}
