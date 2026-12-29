package dev.hibari.mixin.mtr;

import mtr.data.Train;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(value = Train.class, remap = false)
public interface TrainAccessor {
	@Accessor("distances")
	List<Double> hibarirail$distances();
}
