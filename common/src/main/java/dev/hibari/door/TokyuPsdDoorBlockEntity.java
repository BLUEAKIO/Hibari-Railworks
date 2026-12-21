package dev.hibari.door;

import mtr.block.BlockPSDAPGDoorBase;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Records manual redstone control without overriding YMTR train integration. */
public final class TokyuPsdDoorBlockEntity extends RedstoneDoorBlockEntity {
	private boolean coverChecked;

	public TokyuPsdDoorBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK_ENTITY_TYPE), pos, state);
	}

	@Override
	public void redstoneTick() {
		super.redstoneTick();
		if (coverChecked || !(getLevel() instanceof ServerLevel server)) return;
		coverChecked = true;
		if (getBlockState().getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.UPPER) {
			TokyuPsdTopBlock.restoreDoorCover(server, getBlockPos().above());
		}
	}
}
