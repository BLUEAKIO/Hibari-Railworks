package com.kivotosrailway;

import mtr.block.BlockPSDGlass;
import mtr.block.IBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/** Lanzhou glass with YMTR's brush-driven connection state. */
public final class KrLanzhouPsdGlassBlock extends BlockPSDGlass {

	public KrLanzhouPsdGlassBlock() {
		super(0);
	}

	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.LANZHOU_PSD_GLASS;
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return IBlock.getVoxelShapeByDirection(0, 0, 2, 16, 16, 4, state.getValue(FACING));
	}
}
