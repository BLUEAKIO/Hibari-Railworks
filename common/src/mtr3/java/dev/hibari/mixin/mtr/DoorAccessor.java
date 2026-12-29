package dev.hibari.mixin.mtr;

import mtr.block.BlockPSDAPGDoorBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** MTR 3.2.2 exposes the interpolated animation, but not the raw lamp state. */
@Mixin(value = BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase.class, remap = false)
public interface DoorAccessor {
	@Accessor("open")
	int hibarirail$open();
}
