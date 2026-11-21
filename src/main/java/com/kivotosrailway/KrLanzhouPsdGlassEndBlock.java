package com.kivotosrailway;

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

/** Lanzhou end panel; exposed-side collision follows its perpendicular return. */
public final class KrLanzhouPsdGlassEndBlock extends BlockPSDGlassEnd {

	public KrLanzhouPsdGlassEndBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.LANZHOU_PSD_GLASS_END;
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		final boolean leftAir = state.getValue(TOUCHING_LEFT) == EnumPSDAPGGlassEndSide.AIR;
		final boolean rightAir = state.getValue(TOUCHING_RIGHT) == EnumPSDAPGGlassEndSide.AIR;
		final var facing = state.getValue(FACING);
		if (leftAir && !rightAir) {
			return Shapes.or(
					IBlock.getVoxelShapeByDirection(2, 0, 2, 16, 16, 4, facing),
					IBlock.getVoxelShapeByDirection(2, 0, 4, 4, 16, 16, facing));
		}
		if (rightAir && !leftAir) {
			return Shapes.or(
					IBlock.getVoxelShapeByDirection(0, 0, 2, 14, 16, 4, facing),
					IBlock.getVoxelShapeByDirection(12, 0, 4, 14, 16, 16, facing));
		}
		return IBlock.getVoxelShapeByDirection(0, 0, 2, 16, 16, 4, facing);
	}
}
