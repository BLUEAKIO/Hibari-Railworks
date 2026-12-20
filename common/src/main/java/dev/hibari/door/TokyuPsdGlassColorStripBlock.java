package dev.hibari.door;

import mtr.block.BlockPSDGlass;
import mtr.block.IBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/** Tokyu full-height glass with a blank cover and the route color strip. */
public final class TokyuPsdGlassColorStripBlock extends BlockPSDGlass {
	public TokyuPsdGlassColorStripBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.TOKYU_PSD_GLASS_COLOR_STRIP;
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		// The south-facing model occupies z=11..13; YMTR's shape helper takes north-facing coordinates.
		return IBlock.getVoxelShapeByDirection(0, 0, 3, 16, 16, 5, state.getValue(FACING));
	}
}
