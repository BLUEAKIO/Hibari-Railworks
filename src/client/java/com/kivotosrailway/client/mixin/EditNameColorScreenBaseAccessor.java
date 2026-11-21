package com.kivotosrailway.client.mixin;

import mtr.data.NameColorDataBase;
import mtr.screen.EditNameColorScreenBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EditNameColorScreenBase.class)
public interface EditNameColorScreenBaseAccessor {
	@Accessor(value = "data", remap = false)
	NameColorDataBase kivotosrailway$getData();
}
