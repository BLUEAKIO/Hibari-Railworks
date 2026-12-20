package dev.hibari.door;

import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/** Internal cover shared by Guangzhou doors, route glass, direction glass and end glass. */
public final class GuangzhouPsdTopBlock extends EmergencyCompatibleTopBlock {
	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.GUANGZHOU_PSD_GLASS;
	}

	@Override
	protected @NotNull ItemStack ordinaryStack(BlockState support) {
		final var below = support.getBlock();
		return new ItemStack(below instanceof GuangzhouPsdDoorBlock ? HibariRailworksFacilities.GUANGZHOU_PSD_DOOR :
				below instanceof GuangzhouPsdGlassEndBlock ? HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_END :
				below instanceof GuangzhouPsdGlassColorStripBlock ? HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP :
				HibariRailworksFacilities.GUANGZHOU_PSD_GLASS);
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new GuangzhouPsdTopBlockEntity(pos, state);
	}
}
