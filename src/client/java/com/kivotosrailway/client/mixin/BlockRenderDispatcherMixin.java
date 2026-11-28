package com.kivotosrailway.client.mixin;

import com.kivotosrailway.KivotosRailwayFacilities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mtr.block.BlockPlatform;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Suppresses only YMTR's platform-arrow model where a KR door supplies its own guide. */
@Mixin(BlockRenderDispatcher.class)
public abstract class BlockRenderDispatcherMixin {

	@ModifyVariable(method = "renderBatched", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private BlockState kivotosrailway$hidePlatformArrow(BlockState state, BlockState originalState,
			BlockPos pos, BlockAndTintGetter level, PoseStack poseStack, VertexConsumer vertices,
			boolean checkSides, RandomSource random) {
		if (!(state.getBlock() instanceof BlockPlatform) || !state.hasProperty(BlockPlatform.SIDE)
				|| state.getValue(BlockPlatform.SIDE) == 0) return state;

		final BlockPos above = pos.above();
		if (kivotosrailway$isKrDoor(level.getBlockState(above).getBlock())) {
			return state.setValue(BlockPlatform.SIDE, 0);
		}

		final Direction facing = state.getValue(BlockPlatform.FACING);
		final int side = state.getValue(BlockPlatform.SIDE);
		final BlockPos source = switch (side) {
			case 1 -> above.relative(facing.getClockWise());
			case 4 -> above.relative(facing.getCounterClockWise());
			default -> null;
		};
		return source != null && kivotosrailway$isKrDoor(level.getBlockState(source).getBlock())
				? state.setValue(BlockPlatform.SIDE, 0) : state;
	}

	@Unique
	private static boolean kivotosrailway$isKrDoor(Block block) {
		return block == KivotosRailwayFacilities.PSD_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.APG_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.TOKYU_PSD_DOOR_BLOCK
				|| block == KivotosRailwayFacilities.GUANGZHOU_PSD_DOOR_BLOCK;
	}
}
