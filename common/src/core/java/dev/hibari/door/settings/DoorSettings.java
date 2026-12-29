package dev.hibari.door.settings;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

public record DoorSettings(Warning warning, Rate rate, boolean ignoreRedstone) {
	private static final String KEY = "hibarirail_door_settings";
	public static final DoorSettings DEFAULT = new DoorSettings(Warning.DEFAULT, Rate.DEFAULT, false);

	public interface Target {
		DoorSettings settings();
		boolean warningByDefault();
		void setSettings(DoorSettings settings);
	}

	public enum Warning { DEFAULT, ON, OFF }

	public enum Rate {
		DEFAULT(20), SLOW(40), FAST(10);

		private final int period;

		Rate(int period) { this.period = period; }

		public boolean lit(long tick) { return Math.floorMod(tick, period) < period / 2; }
	}

	public boolean enabled(boolean byDefault) {
		return warning == Warning.DEFAULT ? byDefault : warning == Warning.ON;
	}

	public DoorSettings withWarning(Warning value) { return new DoorSettings(value, rate, ignoreRedstone); }
	public DoorSettings withRate(Rate value) { return new DoorSettings(warning, value, ignoreRedstone); }
	public DoorSettings withIgnoreRedstone(boolean value) { return new DoorSettings(warning, rate, value); }

	public static DoorSettings load(CompoundTag tag) {
		if (!tag.contains(KEY)) return DEFAULT;
		CompoundTag settings = tag.getCompound(KEY);
		Warning warning = switch (settings.getString("train_warning")) {
			case "on" -> Warning.ON;
			case "off" -> Warning.OFF;
			default -> Warning.DEFAULT;
		};
		Rate rate = switch (settings.getInt("warning_period")) {
			case 40 -> Rate.SLOW;
			case 10 -> Rate.FAST;
			default -> Rate.DEFAULT;
		};
		return new DoorSettings(warning, rate, settings.getBoolean("ignore_redstone"));
	}

	public void save(CompoundTag tag) {
		save(tag, false);
	}

	public void save(CompoundTag tag, boolean sendReset) {
		if (equals(DEFAULT) && !sendReset) {
			tag.remove(KEY);
			return;
		}
		CompoundTag settings = new CompoundTag();
		if (warning != Warning.DEFAULT) settings.putString("train_warning", warning == Warning.ON ? "on" : "off");
		if (rate != Rate.DEFAULT) settings.putInt("warning_period", rate.period);
		if (ignoreRedstone) settings.putBoolean("ignore_redstone", true);
		tag.put(KEY, settings);
	}

	public void write(FriendlyByteBuf buffer) {
		buffer.writeEnum(warning);
		buffer.writeEnum(rate);
		buffer.writeBoolean(ignoreRedstone);
	}

	public static DoorSettings read(FriendlyByteBuf buffer) {
		return new DoorSettings(buffer.readEnum(Warning.class), buffer.readEnum(Rate.class), buffer.readBoolean());
	}
}
