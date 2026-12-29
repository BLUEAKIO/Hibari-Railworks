package dev.hibari.client.mixin;

import dev.hibari.client.render.PlatformArrowVisibility;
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
//? if <1.19 {
/*
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*/
//? } else {
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? }

/** Indigo bypasses BlockRenderDispatcher.renderBatched for its default block renderer. */
@Mixin(value = TerrainRenderContext.class, remap = false)
public abstract class IndigoPlatformArrowMixin {
	@Shadow @Final private ChunkRenderInfo chunkInfo;

	//? if <1.18 {
	/*
	@Inject(method = "tesselateBlock", at = @At("HEAD"), cancellable = true)
	*/
	//? } else {
	@Inject(method = "tessellateBlock", at = @At("HEAD"), cancellable = true)
	//? }
	private void hibarirail$hidePlatformArrow(BlockState state, BlockPos pos,
			//? if <1.19 {
			/*
			BakedModel model, PoseStack poseStack, CallbackInfoReturnable<Boolean> ci) {
			*/
			//? } else {
			BakedModel model, PoseStack poseStack, CallbackInfo ci) {
			//? }
		final BlockAndTintGetter level = ((ChunkRenderInfoAccessor) chunkInfo).hibarirail$getBlockView();
		if (level == null) return;
		final BlockState withoutArrow = PlatformArrowVisibility.withoutNativeArrow(state, pos, level);
		if (withoutArrow == state) return;
		final BakedModel cleanModel = Minecraft.getInstance().getBlockRenderer().getBlockModel(withoutArrow);
		//? if <1.18 {
		/*
		ci.setReturnValue(((TerrainRenderContext) (Object) this).tesselateBlock(withoutArrow, pos, cleanModel, poseStack));
		*/
		//? } else if 1.18.2 {
		/*
		ci.setReturnValue(((TerrainRenderContext) (Object) this).tessellateBlock(withoutArrow, pos, cleanModel, poseStack));
		*/
		//? } else {
		((TerrainRenderContext) (Object) this).tessellateBlock(withoutArrow, pos, cleanModel, poseStack);
		ci.cancel();
		//? }
	}
}
