package dev.hibari.door;

import mtr.block.BlockPSDDoor;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/** KR-owned normal PSD door; YMTR still supplies the train integration. */
public final class PsdDoorBlock extends BlockPSDDoor {

	public PsdDoorBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.MAIN_PSD_DOOR;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new PsdDoorBlockEntity(pos, state);
	}

	@Override
	public BlockEntityType<? extends BlockEntityMapper> getType() {
		return HibariRailworksFacilities.typeFor(this, HibariRailworksFacilities.MAIN_PSD_DOOR_BLOCK_ENTITY_TYPE);
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (level instanceof ServerLevel serverLevel && RedstoneDoorSupport.shouldUpdate(serverLevel, pos, blockEntity.getBlockState())) {
			RedstoneDoorSupport.update(serverLevel, pos);
		}
	}
}
