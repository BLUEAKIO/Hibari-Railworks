package dev.hibari.client.mixin;

import dev.hibari.client.render.PsdRenderBatch;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In 1.18.2 debug rendering temporarily reapplies the camera transform. Flush our
 * camera-relative vertices after it is popped and before glass writes depth.
 */
@Mixin(LevelRenderer.class)
abstract class DoorBatchMixin {
	@Inject(method = "renderLevel", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/Sheets;translucentCullBlockSheet()Lnet/minecraft/client/renderer/RenderType;"))
	private void hibarirail$drawBeforeGlass(CallbackInfo ci) {
		PsdRenderBatch.finish();
	}
}
