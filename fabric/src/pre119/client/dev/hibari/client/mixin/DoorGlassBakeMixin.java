package dev.hibari.client.mixin;

import dev.hibari.client.render.DoorGlassModels;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ModelBakery.class)
abstract class DoorGlassBakeMixin {
	@Inject(method = "bake", at = @At("RETURN"), cancellable = true)
	private void hibarirail$wrapGlass(ResourceLocation id, ModelState state, CallbackInfoReturnable<BakedModel> cir) {
		BakedModel model = cir.getReturnValue();
		BakedModel wrapped = DoorGlassModels.wrap(id, model);
		if (wrapped != model) cir.setReturnValue(wrapped);
	}
}
