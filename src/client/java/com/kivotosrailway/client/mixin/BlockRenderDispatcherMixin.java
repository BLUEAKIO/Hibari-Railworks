package com.kivotosrailway.client.mixin;

import com.kivotosrailway.client.KrPlatformArrowVisibility;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Suppresses only YMTR's platform-arrow model where a KR door supplies its own guide. */
@Mixin(BlockRenderDispatcher.class)
public abstract class BlockRenderDispatcherMixin {

	@ModifyVariable(method = "renderBatched", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private BlockState kivotosrailway$hidePlatformArrow(BlockState state, BlockState originalState,
			BlockPos pos, BlockAndTintGetter level, PoseStack poseStack, VertexConsumer vertices,
			boolean checkSides, RandomSource random) {
		return KrPlatformArrowVisibility.withoutNativeArrow(state, pos, level);
	}
}
