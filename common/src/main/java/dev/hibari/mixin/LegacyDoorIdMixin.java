package dev.hibari.mixin;

import dev.hibari.common.LegacyIdentifiers;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ResourceLocation.class)
public abstract class LegacyDoorIdMixin {
	@ModifyVariable(method = "decompose", at = @At("HEAD"), argsOnly = true)
	private static String hibarirail$readPreviousDoorId(String id) {
		return LegacyIdentifiers.doorId(id);
	}
}
