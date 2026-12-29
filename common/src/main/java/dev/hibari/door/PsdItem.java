package dev.hibari.door;

import mtr.block.BlockPSDAPGBase;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock.EnumSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import java.util.function.UnaryOperator;

/**
 * A Hibari-namespaced item that uses YMTR's complete normal-PSD placement logic.
 */
public final class PsdItem extends Item {
	private final Block block;
	private final boolean door;
	private final boolean fullHeight;
	private final Block fullHeightTopBlock;

	static PsdItem halfHeight(BlockPSDAPGBase block) {
		return new PsdItem(block, block instanceof BlockPSDAPGDoorBase, false);
	}

	public PsdItem(Block block, boolean door, boolean fullHeight) {
		this(block, door, fullHeight, null);
	}

	public PsdItem(Block block, boolean door, boolean fullHeight, Block fullHeightTopBlock) {
		super(new Properties());
		this.block = block;
		this.door = door;
		this.fullHeight = fullHeight;
		this.fullHeightTopBlock = fullHeightTopBlock;
	}

	PsdItem legacyCopy(UnaryOperator<Block> blockAlias) {
		final Block oldBlock = blockAlias.apply(block);
		final Block oldTop = fullHeightTopBlock == null ? null : blockAlias.apply(fullHeightTopBlock);
		if (oldBlock == null || fullHeightTopBlock != null && oldTop == null) {
			throw new IllegalStateException("Missing old door block for item " + block);
		}
		return new PsdItem(oldBlock, door, fullHeight, oldTop);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		final Level level = context.getLevel();
		final Direction face = context.getClickedFace();
		Direction facing = context.getHorizontalDirection();
		BlockPos start = context.getClickedPos().relative(face);
		// A cabinet extends the row even when the player hits the upper half from an angle.
		if (block instanceof HoshinoApgGlassBlock && face.getAxis().isHorizontal()) {
			final BlockState neighbor = level.getBlockState(context.getClickedPos());
			if ((neighbor.getBlock() instanceof HoshinoApgDoorBlock || neighbor.getBlock() instanceof HoshinoApgGlassBlock)
					&& neighbor.getValue(BlockPSDAPGBase.FACING).getAxis() != face.getAxis()) {
				facing = neighbor.getValue(BlockPSDAPGBase.FACING);
				if (neighbor.getValue(BlockPSDAPGBase.HALF) == DoubleBlockHalf.UPPER) start = start.below();
			}
		}
		final int width = door ? 2 : 1;
		final int height = fullHeight ? 3 : 2;
		final ServerPlayer player;
		if (level.isClientSide) {
			player = null;
		} else if (context.getPlayer() instanceof ServerPlayer serverPlayer) {
			player = serverPlayer;
		} else {
			return InteractionResult.FAIL;
		}
		for (int x = 0; x < width; x++) {
			final BlockPos column = start.relative(facing.getClockWise(), x);
			for (int y = 0; y < height; y++) {
				final BlockPos target = column.above(y);
				if (!level.isInWorldBounds(target) || !level.getWorldBorder().isWithinBounds(target)
						//? if <1.19 {
						/*
						|| !level.getBlockState(target).getMaterial().isReplaceable()) return InteractionResult.FAIL;
						*/
						//? } else {
						|| !level.getBlockState(target).canBeReplaced()) return InteractionResult.FAIL;
						//? }
				if (player != null && (!((ServerLevel) level).mayInteract(player, target)
						|| !player.mayUseItemAt(target, context.getClickedFace(), context.getItemInHand()))) {
					return InteractionResult.FAIL;
				}
			}
		}
		if (!level.isClientSide) {
			for (int x = 0; x < width; x++) {
				final BlockPos column = start.relative(facing.getClockWise(), x);
				for (int y = 0; y < 2; y++) {
					BlockState state = block.defaultBlockState().setValue(BlockPSDAPGBase.FACING, facing)
							.setValue(BlockPSDAPGBase.HALF, y == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
					state = door ? state.setValue(BlockPSDAPGDoorBase.SIDE, x == 0 ? EnumSide.LEFT : EnumSide.RIGHT)
							: state.setValue(BlockPSDAPGBase.SIDE_EXTENDED, EnumSide.SINGLE);
					BlockPos target = column.above(y);
					if (block instanceof HoshinoApgGlassBlock cabinet) {
						if (cabinet instanceof HoshinoApgGlassEndBlock) {
							state = HoshinoApgGlassEndBlock.initialEnd(state, target, context.getClickLocation());
						}
						state = cabinet.connected(state, level, target);
					}
					if (block instanceof HoshinoApgDoorBlock) state = HoshinoApgDoorBlock.selectTrack(state, level, target);
					level.setBlockAndUpdate(target, state);
				}
			}
			if (fullHeight) {
				for (int x = 0; x < width; x++) {
					final BlockPos topPos = start.relative(facing.getClockWise(), x).above(2);
					final EnumSide side = door ? x == 0 ? EnumSide.LEFT : EnumSide.RIGHT : EnumSide.SINGLE;
					BlockState topState = fullHeightTopBlock == null ? BlockPSDTop.getActualState(level, topPos)
							: fullHeightTopBlock.defaultBlockState().setValue(BlockPSDAPGBase.FACING, facing).setValue(BlockPSDAPGBase.SIDE_EXTENDED, side);
					if (fullHeightTopBlock instanceof TokyuPsdTopBlock) {
						topState = topState.setValue(TokyuPsdTopBlock.ABOVE_DOOR, block instanceof TokyuPsdDoorBlock);
					}
					level.setBlockAndUpdate(topPos, topState);
					if (fullHeightTopBlock instanceof BlockPSDTop) {
						level.setBlockAndUpdate(topPos, BlockPSDTop.getActualState(level, topPos));
					}
				}
			}
			context.getItemInHand().shrink(1);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
