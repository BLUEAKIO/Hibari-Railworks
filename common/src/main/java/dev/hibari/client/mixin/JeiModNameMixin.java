package dev.hibari.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the shared namespace display name consistent in both loader versions. */
@Pseudo
@Mixin(targets = "mezz.jei.library.helpers.ModIdHelper", remap = false)
public abstract class JeiModNameMixin {
	@Inject(method = "getModNameForModId(Ljava/lang/String;)Ljava/lang/String;",
			at = @At("HEAD"), cancellable = true, remap = false)
	private void hibarirail$publicModName(String modId, CallbackInfoReturnable<String> callback) {
		if ("hibarirail".equals(modId)) callback.setReturnValue("Hibari Railworks");
	}
}
