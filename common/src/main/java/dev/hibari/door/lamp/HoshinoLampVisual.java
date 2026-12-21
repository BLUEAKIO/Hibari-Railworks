package dev.hibari.door.lamp;

import dev.hibari.door.HoshinoPsdDoorBlockEntity;
import mtr.block.BlockPSDAPGDoorBase;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Hoshino adapter shared by both client transports. No client classes and no animation side effects twice per frame. */
public final class HoshinoLampVisual {
	private HoshinoLampVisual() { }
	public static DoorLampRules.Meaning meaning(Level level, BlockPos anchor, DoorLampClientCache cache, float elapsed) {
		if (!level.hasChunkAt(anchor) || !(level.getBlockEntity(anchor) instanceof HoshinoPsdDoorBlockEntity first)) return DoorLampRules.Meaning.OFF;
		BlockPos secondPos = anchor.relative(first.getBlockState().getValue(BlockPSDAPGDoorBase.FACING).getClockWise());
		float firstOpen = first.getOpenForRender(cache.frame(), elapsed);
		float secondOpen = level.hasChunkAt(secondPos) && level.getBlockEntity(secondPos) instanceof HoshinoPsdDoorBlockEntity second
				&& second.getBlockState().is(first.getBlockState().getBlock())
				? second.getOpenForRender(cache.frame(), elapsed) : firstOpen;
		DoorLampRules.Eligibility local = HoshinoLampGroupAdapter.control(level, anchor);
		return local == DoorLampRules.Eligibility.ELIGIBLE ? cache.meaning(anchor, firstOpen, secondOpen)
				: DoorLampRules.meaning(local, 0, firstOpen, secondOpen);
	}
}
