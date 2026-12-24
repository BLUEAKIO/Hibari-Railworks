package dev.hibari.client.mixin;

import org.mtr.core.data.NameColorDataBase;
import org.mtr.mod.screen.EditNameColorScreenBase;
import org.mtr.mod.screen.WidgetColorSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = EditNameColorScreenBase.class, remap = false)
public interface TransitEditNameColorScreenBaseAccessor {
	@Accessor(value = "data", remap = false)
	NameColorDataBase hibarirail$data();

	@Accessor(value = "colorSelector", remap = false)
	WidgetColorSelector hibarirail$colorSelector();
}
