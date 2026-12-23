package dev.hibari.door;

import mtr.block.BlockAPGGlass;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;

/** Default Hibari half-height platform-door glass. */
public final class MainApgGlassBlock extends BlockAPGGlass {

	@Override
	public Item asItem() {
		return HibariRailworksFacilities.MAIN_APG_GLASS;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new MainApgGlassBlockEntity(pos, state);
	}
}
