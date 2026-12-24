package dev.hibari.client.mixin;

import dev.hibari.client.render.PsdClientResources;
import org.mtr.mod.client.MinecraftClientData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MinecraftClientData.class, remap = false)
abstract class TransitClientDataMixin {
	@Inject(method = "sync", at = @At("TAIL"))
	private void hibarirail$dataChanged(CallbackInfo ci) {
		PsdClientResources.dataChanged();
	}
}
