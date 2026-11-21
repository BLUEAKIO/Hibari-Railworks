package com.kivotosrailway;

import mtr.block.BlockPSDTop;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Internal YMTR-style top for the full-height PSD glass end. */
public final class KrPsdGlassEndTopBlock extends BlockPSDTop {

	@Override
	public Item asItem() {
		return KivotosRailwayFacilities.MAIN_PSD_GLASS_END;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new KrPsdGlassEndTopBlockEntity(pos, state);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
