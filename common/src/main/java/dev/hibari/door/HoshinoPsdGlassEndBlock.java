package dev.hibari.door;

import mtr.block.BlockPSDGlassEnd;
import mtr.block.IBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/** The two-block-high Hoshino end panel, with a return on its exposed side. */
public final class HoshinoPsdGlassEndBlock extends BlockPSDGlassEnd {

	public HoshinoPsdGlassEndBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.HOSHINO_PSD_GLASS_END;
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		final boolean leftAir = state.getValue(TOUCHING_LEFT) == EnumPSDAPGGlassEndSide.AIR;
		final boolean rightAir = state.getValue(TOUCHING_RIGHT) == EnumPSDAPGGlassEndSide.AIR;
		final var facing = state.getValue(FACING);
		// The south-facing models have a z=11..13 pane and a z=0..13 perpendicular return.
		// The YMTR helper takes north-facing coordinates; the same shape applies to both halves.
		if (leftAir && !rightAir) {
			return Shapes.or(
					IBlock.getVoxelShapeByDirection(3, 0, 3, 16, 16, 5, facing),
					IBlock.getVoxelShapeByDirection(3, 0, 5, 5, 16, 16, facing));
		}
		if (rightAir && !leftAir) {
			return Shapes.or(
					IBlock.getVoxelShapeByDirection(0, 0, 3, 13, 16, 5, facing),
					IBlock.getVoxelShapeByDirection(11, 0, 5, 13, 16, 16, facing));
		}
		// The ordinary single model is currently used for both-connected and both-exposed cases.
		return IBlock.getVoxelShapeByDirection(0, 0, 3, 16, 16, 5, facing);
	}
}
