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

/** YMTR-controlled Lanzhou door with a separate animated leaf renderer. */
public final class LanzhouPsdDoorBlock extends BlockPSDDoor {

	public LanzhouPsdDoorBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.LANZHOU_PSD_DOOR;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new LanzhouPsdDoorBlockEntity(pos, state);
	}

	@Override
	public BlockEntityType<? extends BlockEntityMapper> getType() {
		return HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK_ENTITY_TYPE;
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		// Exported models occupy z=12..14 when facing south.
		return IBlock.getVoxelShapeByDirection(0, 0, 2, 16, 16, 4, state.getValue(FACING));
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (level instanceof ServerLevel serverLevel && RedstoneDoorSupport.shouldUpdate(serverLevel, pos, blockEntity.getBlockState())) {
			RedstoneDoorSupport.update(serverLevel, pos);
		}
	}
}
