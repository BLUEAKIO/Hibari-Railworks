package dev.hibari.door.lamp;

import dev.hibari.door.HoshinoPsdDoorBlockEntity;
import dev.hibari.door.RedstoneDoorBlockEntity;
import dev.hibari.door.settings.DoorSettings;
import mtr.block.BlockPSDAPGDoorBase;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Hoshino adapter shared by both client transports. No client classes and no animation side effects twice per frame. */
public final class HoshinoLampVisual {
	private HoshinoLampVisual() { }
	public static void subscribe(Level level, BlockPos anchor, DoorLampClientCache cache) {
		if (level.hasChunkAt(anchor) && level.getBlockEntity(anchor) instanceof RedstoneDoorBlockEntity first
				&& first.settings().enabled(first.warningByDefault())) cache.touch(anchor);
	}

	public static boolean lit(Level level, BlockPos anchor, DoorLampRules.Meaning meaning) {
		DoorSettings settings = meaning == DoorLampRules.Meaning.TRAIN_WARNING && level.getBlockEntity(anchor) instanceof HoshinoPsdDoorBlockEntity first
				? first.settings() : DoorSettings.DEFAULT;
		return DoorLampRules.lit(meaning, settings, level.getGameTime());
	}

	public static boolean lit(Level level, BlockPos anchor, DoorLampClientCache cache, boolean ordinary) {
		if (!level.hasChunkAt(anchor) || !(level.getBlockEntity(anchor) instanceof RedstoneDoorBlockEntity first)
				|| !first.settings().enabled(first.warningByDefault())) return ordinary;
		if (cache.meaning(anchor, 0, 0) != DoorLampRules.Meaning.TRAIN_WARNING
				|| HoshinoLampGroupAdapter.control(level, anchor) != DoorLampRules.Eligibility.ELIGIBLE) return ordinary;
		return DoorLampRules.lit(DoorLampRules.Meaning.TRAIN_WARNING, first.settings(), level.getGameTime());
	}

	public static DoorLampRules.Meaning meaning(Level level, BlockPos anchor, DoorLampClientCache cache, float elapsed) {
		if (!level.hasChunkAt(anchor) || !(level.getBlockEntity(anchor) instanceof HoshinoPsdDoorBlockEntity first)) return DoorLampRules.Meaning.OFF;
		BlockPos secondPos = anchor.relative(first.getBlockState().getValue(BlockPSDAPGDoorBase.FACING).getClockWise());
		float firstOpen = first.getOpenForRender(cache.frame(), elapsed);
		float secondOpen = level.hasChunkAt(secondPos) && level.getBlockEntity(secondPos) instanceof HoshinoPsdDoorBlockEntity second
				&& second.getBlockState().is(first.getBlockState().getBlock())
				? second.getOpenForRender(cache.frame(), elapsed) : firstOpen;
		if (!first.settings().enabled(first.warningByDefault())) return DoorLampRules.meaning(DoorLampRules.Eligibility.UNKNOWN, 0, firstOpen, secondOpen);
		DoorLampRules.Eligibility local = HoshinoLampGroupAdapter.control(level, anchor);
		return local == DoorLampRules.Eligibility.ELIGIBLE ? cache.meaning(anchor, firstOpen, secondOpen)
				: DoorLampRules.meaning(local, 0, firstOpen, secondOpen);
	}
}
