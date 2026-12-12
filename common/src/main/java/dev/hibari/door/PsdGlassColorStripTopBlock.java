package dev.hibari.door;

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

/** Internal top block for the full-height color-strip-only glass. */
public final class PsdGlassColorStripTopBlock extends BlockPSDTop {

	@Override
	public Item asItem() {
		return HibariRailworksFacilities.MAIN_PSD_GLASS_COLOR_STRIP;
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new PsdGlassColorStripTopBlockEntity(pos, state);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
