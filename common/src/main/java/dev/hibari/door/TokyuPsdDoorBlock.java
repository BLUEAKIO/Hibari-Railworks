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

/** KR-layout Tokyu full-height door; YMTR continues to control train opening. */
public final class TokyuPsdDoorBlock extends BlockPSDDoor {
	public TokyuPsdDoorBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.TOKYU_PSD_DOOR;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new TokyuPsdDoorBlockEntity(pos, state);
	}

	@Override
	public BlockEntityType<? extends BlockEntityMapper> getType() {
		return HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE;
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (level instanceof ServerLevel serverLevel && RedstoneDoorSupport.shouldUpdate(serverLevel, pos, blockEntity.getBlockState())) {
			RedstoneDoorSupport.update(serverLevel, pos);
		}
	}
}
