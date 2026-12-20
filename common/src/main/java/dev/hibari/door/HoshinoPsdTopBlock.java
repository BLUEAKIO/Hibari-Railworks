package dev.hibari.door;

import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.mappings.BlockEntityMapper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/** Shared third block for Hoshino's full-height PSD glass and door. */
public final class HoshinoPsdTopBlock extends BlockPSDTop {

	@Override
	public @NotNull Item asItem() {
		return HibariRailworksFacilities.HOSHINO_PSD_GLASS;
	}

	@Override
	public @NotNull ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
		final var below = level.getBlockState(pos.below());
		final var blockBelow = below.getBlock();
		if (SwingEmergencyDoorBlock.supports(below, state)) return below.getBlock().getCloneItemStack(level, pos.below(), below);
		if (blockBelow instanceof HoshinoPsdDoorBlock) {
			return new ItemStack(HibariRailworksFacilities.HOSHINO_PSD_DOOR);
		}
		if (blockBelow instanceof HoshinoPsdGlassEndBlock) {
			return new ItemStack(HibariRailworksFacilities.HOSHINO_PSD_GLASS_END);
		}
		return new ItemStack(HibariRailworksFacilities.HOSHINO_PSD_GLASS);
	}

	@Override
	public @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (level.getBlockState(pos.below()).getBlock() instanceof HoshinoPsdGlassEndBlock
				&& state.getValue(AIR_LEFT) && state.getValue(AIR_RIGHT)) {
			// The both-exposed state still uses the straight single cover model.
			return IBlock.getVoxelShapeByDirection(0, 0, 0, 16, 16, 6, state.getValue(FACING));
		}
		// YMTR's one-sided end outline has the same six-pixel return as the Hoshino cover.
		return super.getShape(state, level, pos, context);
	}

	@Override
	public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
			BlockPos pos, BlockPos other) {
		// YMTR only recognizes its own glass/door subclasses below a cover.
		if (SwingEmergencyDoorBlock.supports(side == Direction.DOWN ? neighbor : level.getBlockState(pos.below()), state)) {
			return state;
		}
		return super.updateShape(state, side, neighbor, level, pos, other);
	}

	@Override
	public BlockEntityMapper createBlockEntity(BlockPos pos, BlockState state) {
		return new HoshinoPsdTopBlockEntity(pos, state);
	}

	@Override
	public @NotNull InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
		return IBlock.checkHoldingBrush(level, player, () -> {
			// Keep YMTR's propagated cover property, but expose only the two
			// directional layouts: 1 = left and 2 = right.
			final int direction = state.getValue(ARROW_DIRECTION) == 1 ? 2 : 1;
			level.setBlockAndUpdate(pos, state.setValue(ARROW_DIRECTION, direction));
			propagate(level, pos, state.getValue(FACING).getClockWise(), ARROW_DIRECTION, 1);
			propagate(level, pos, state.getValue(FACING).getCounterClockWise(), ARROW_DIRECTION, 1);
		});
	}
}
