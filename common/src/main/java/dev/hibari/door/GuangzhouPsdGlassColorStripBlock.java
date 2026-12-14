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

/** Guangzhou fixed glass with a colour-strip-only cover; its waist matches ordinary glass. */
public final class GuangzhouPsdGlassColorStripBlock extends BlockPSDGlass {
	public GuangzhouPsdGlassColorStripBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP;
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return IBlock.getVoxelShapeByDirection(0, 0, 3, 16, 16, 5, state.getValue(FACING));
	}
}
