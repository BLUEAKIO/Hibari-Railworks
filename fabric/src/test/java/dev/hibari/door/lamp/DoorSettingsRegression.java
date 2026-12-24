package dev.hibari.door.lamp;

import dev.hibari.door.HoshinoApgTracks;
import dev.hibari.door.settings.DoorSettings;
import dev.hibari.door.settings.DoorAssemblyRegression;
import dev.hibari.door.settings.DoorSettingsService;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public final class DoorSettingsRegression {
	private DoorSettingsRegression() { }

	public static void run() {
		DoorAssemblyRegression.run();
		CompoundTag tag = new CompoundTag();
		tag.putBoolean("redstone_open", true);
		var defaults = DoorSettings.load(tag);
		check(defaults.enabled(true) && !defaults.enabled(false) && !defaults.ignoreRedstone(), "legacy fallback");
		var legacy = new CompoundTag();
		legacy.putString("train_warning", "off");
		legacy.putInt("warning_period", 40);
		tag.put("hibarirail_door_settings", legacy);
		check(DoorSettings.load(tag).equals(new DoorSettings(DoorSettings.Warning.OFF, DoorSettings.Rate.SLOW, false)), "old warning override");
		var buffer = new FriendlyByteBuf(Unpooled.buffer());
		try {
			for (var mode : DoorSettings.Warning.values()) for (var rate : DoorSettings.Rate.values()) for (boolean ignore : new boolean[]{true, false}) {
				var settings = new DoorSettings(mode, rate, ignore);
				check(defaults.withIgnoreRedstone(ignore).withWarning(mode).withRate(rate).equals(settings), "edits preserve redstone");
				check(settings.withIgnoreRedstone(!ignore).withIgnoreRedstone(ignore).equals(settings), "redstone preserves warning settings");
				settings.save(tag);
				check(tag.getCompound("hibarirail_door_settings").contains("ignore_redstone") == ignore, "sparse redstone setting");
				buffer.writeNbt(tag);
				check(DoorSettings.load(buffer.readNbt()).equals(settings), "persistence");
				check(settings.enabled(true) == (mode != DoorSettings.Warning.OFF), "default on");
				check(settings.enabled(false) == (mode == DoorSettings.Warning.ON), "default off");
				var open = new DoorSettingsService.Open(7, new ResourceLocation("minecraft", "overworld"), new BlockPos(-10, 78, 20), true, settings, 3, true);
				var edit = new DoorSettingsService.Edit(7, settings);
				open.write(buffer);
				edit.write(buffer);
				check(open.equals(DoorSettingsService.Open.read(buffer)) && edit.equals(DoorSettingsService.Edit.read(buffer)) && !buffer.isReadable(), "packets");
				int period = switch (rate) { case DEFAULT -> 20; case SLOW -> 40; case FAST -> 10; };
				for (int tick = -40; tick <= 80; tick++) {
					boolean lit = Math.floorMod(tick, period) < period / 2;
					check(DoorLampRules.lit(DoorLampRules.Meaning.TRAIN_WARNING, settings, tick) == lit, "warning phase");
					check(DoorLampRules.lit(DoorLampRules.Meaning.MOVING, settings, tick) == (Math.floorMod(tick, 20) < 10), "movement phase");
					check(DoorLampRules.lit(DoorLampRules.Meaning.OPEN, settings, tick), "open stays lit");
					check(!DoorLampRules.lit(DoorLampRules.Meaning.OFF, settings, tick), "closed stays off");
				}
			}
		} finally { buffer.release(); }
		var data = tag.getCompound("hibarirail_door_settings");
		data.putInt("warning_period", -1);
		data.putString("train_warning", "unexpected");
		check(DoorSettings.load(tag).equals(defaults), "invalid values");
		defaults.save(tag);
		check(tag.size() == 1 && tag.getBoolean("redstone_open"), "reset preserves other data");
		var reset = new CompoundTag();
		defaults.save(reset, true);
		check(!reset.isEmpty() && DoorSettings.load(reset).equals(defaults), "empty MTR 4 packet would drop reset");
		DoorSettings.load(reset).save(reset);
		check(reset.isEmpty(), "default has no permanent override");
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			Direction across = facing.getClockWise();
			BlockPos left = new BlockPos(-32, 74, 16);
			BlockPos right = left.relative(across);
			BlockPos shared = right.relative(across);
			check(HoshinoApgTracks.leftLeaf(right, facing, false).equals(left), "right uses left settings");
			check(!HoshinoApgTracks.leftLeaf(shared.relative(across), facing, true).equals(left), "shared cabinet independent");
		}
		System.out.println("Door settings: redstone, defaults, rates, movement, cabinets, NBT, reset and packets passed");
	}

	private static void check(boolean result, String label) {
		if (!result) throw new AssertionError(label);
	}
}
