package com.kivotosrailway;

import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/** Internal Lanzhou cover shared by ordinary doors and glass panels. */
public final class KrLanzhouPsdTopBlock extends BlockPSDTop {
	@Override
	public @NotNull Item asItem() {
		return KivotosRailwayFacilities.LANZHOU_PSD_GLASS;
	}

	@Override
	public @NotNull ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
		return new ItemStack(level.getBlockState(pos.below()).getBlock() instanceof KrLanzhouPsdDoorBlock
				? KivotosRailwayFacilities.LANZHOU_PSD_DOOR : KivotosRailwayFacilities.LANZHOU_PSD_GLASS);
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		// The south-facing exported cover occupies z=10..16.
		return IBlock.getVoxelShapeByDirection(0, 0, 0, 16, 16, 6, state.getValue(FACING));
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new KrLanzhouPsdTopBlockEntity(pos, state);
	}
}
