package dev.hibari.door;

import mtr.block.BlockPSDTop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Block entity for route and arrow rendering on the default Hibari APG glass. */
public final class MainApgGlassBlockEntity extends BlockPSDTop.TileEntityRouteBase {

	public MainApgGlassBlockEntity(BlockPos pos, BlockState state) {
		super(HibariRailworksFacilities.typeFor(state.getBlock(), HibariRailworksFacilities.MAIN_APG_GLASS_BLOCK_ENTITY_TYPE), pos, state);
	}
}
