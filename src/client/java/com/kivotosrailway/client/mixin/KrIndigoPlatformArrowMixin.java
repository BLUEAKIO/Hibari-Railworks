package com.kivotosrailway.client.mixin;

import com.kivotosrailway.client.KrPlatformArrowVisibility;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.ChunkRenderInfo;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.TerrainRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Indigo bypasses BlockRenderDispatcher.renderBatched for its default block renderer. */
@Mixin(value = TerrainRenderContext.class, remap = false)
public abstract class KrIndigoPlatformArrowMixin {
	@Shadow @Final private ChunkRenderInfo chunkInfo;

	@Inject(method = "tessellateBlock", at = @At("HEAD"), cancellable = true)
	private void kivotosrailway$hidePlatformArrow(BlockState state, BlockPos pos,
			BakedModel model, PoseStack poseStack, CallbackInfo ci) {
		final BlockAndTintGetter level = ((KrChunkRenderInfoAccessor) chunkInfo).kivotosrailway$getBlockView();
		if (level == null) return;
		final BlockState withoutArrow = KrPlatformArrowVisibility.withoutNativeArrow(state, pos, level);
		if (withoutArrow == state) return;
		final BakedModel cleanModel = Minecraft.getInstance().getBlockRenderer().getBlockModel(withoutArrow);
		((TerrainRenderContext) (Object) this).tessellateBlock(withoutArrow, pos, cleanModel, poseStack);
		ci.cancel();
	}
}
