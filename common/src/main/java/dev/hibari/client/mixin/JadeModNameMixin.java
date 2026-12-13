package dev.hibari.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Keeps Jade's inventory and block tooltips consistent with the shared public namespace. */
@Pseudo
@Mixin(targets = "snownee.jade.util.ModIdentification", remap = false)
public abstract class JadeModNameMixin {
	@Inject(method = "getModName(Ljava/lang/String;)Ljava/util/Optional;",
			at = @At("HEAD"), cancellable = true, remap = false)
	private static void hibarirail$publicModName(String namespace, CallbackInfoReturnable<Optional<String>> callback) {
		if ("hibarirail".equals(namespace)) callback.setReturnValue(Optional.of("Hibari Railworks"));
	}
}
