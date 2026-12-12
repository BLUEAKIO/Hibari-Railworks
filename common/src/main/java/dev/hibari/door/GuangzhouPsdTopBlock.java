package dev.hibari.door;

import mtr.block.BlockPSDTop;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/** Internal cover shared by Guangzhou doors, route glass, direction glass and end glass. */
public final class GuangzhouPsdTopBlock extends BlockPSDTop {
	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.GUANGZHOU_PSD_GLASS;
	}

	@Override
	public @NotNull ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
		final var below = level.getBlockState(pos.below()).getBlock();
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
