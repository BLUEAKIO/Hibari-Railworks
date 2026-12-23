package dev.hibari.door;

import mtr.block.BlockAPGDoor;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/** Default Hibari half-height platform door. */
public final class MainApgDoorBlock extends BlockAPGDoor {

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.MAIN_APG_DOOR;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new MainApgDoorBlockEntity(pos, state);
	}

	@Override
	public BlockEntityType<? extends BlockEntityMapper> getType() {
		return HibariRailworksFacilities.typeFor(this, HibariRailworksFacilities.MAIN_APG_DOOR_BLOCK_ENTITY_TYPE);
	}

	@Override
	public <T extends BlockEntityMapper> void tick(Level level, BlockPos pos, T blockEntity) {
		super.tick(level, pos, blockEntity);
		if (blockEntity instanceof RedstoneControllableDoor door) door.redstoneTick();
	}
}
