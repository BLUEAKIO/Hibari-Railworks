package dev.hibari.door.settings;

import net.minecraft.core.BlockPos;

import java.lang.ref.WeakReference;
import java.util.List;

/** Offline checks for row classification and all-or-nothing settings snapshots. */
public final class DoorAssemblyRegression {
	private DoorAssemblyRegression() { }

	private static final class Target implements DoorSettings.Target {
		private DoorSettings value = DoorSettings.DEFAULT;
		@Override public DoorSettings settings() { return value; }
		@Override public boolean warningByDefault() { return true; }
		@Override public void setSettings(DoorSettings settings) { value = settings; }
	}

	public static void run() {
		String[] prefixes = {"mtr_psd_", "hoshino_psd_", "lanzhou_psd_", "tokyu_psd_",
				"guangzhou_psd_", "mtr_apg_", "hoshino_apg_"};
		for (int design = 0; design < prefixes.length; design++) {
			String suffix = design == 4 ? "_2017" : "";
			for (String part : new String[]{"door", "glass", "glass_end", "glass_color_strip"}) {
				var style = DoorAssembly.style("hibarirail", prefixes[design] + part + suffix);
				check(style != null && style.design() == design && style.half() == (design >= 5)
						&& style.door() == part.equals("door"), "public style " + design + part);
			}
		}
		check(DoorAssembly.style("hibarirail", "legacy_main_psd_door").design() == 0, "old default PSD alias");
		check(DoorAssembly.style("mtr", "psd_door") == null, "native door excluded");
		String[] emergencies = {"mtr_emergency_full", "hoshino_emergency", "lanzhou_emergency",
				"tokyu_emergency", "guangzhou_emergency_2017", "mtr_emergency_half"};
		for (int design = 0; design < emergencies.length; design++) {
			var style = DoorAssembly.style("hibarirail", emergencies[design]);
			check(style != null && style.emergency() && !style.door() && style.design() == design
					&& style.half() == (design >= 5), "emergency joins row " + emergencies[design]);
		}
		check(DoorAssembly.style("hibarirail", "hoshino_emergency_swing") == null, "swing is not a row column");

		Target first = new Target(), second = new Target(), third = new Target();
		DoorSettings other = DoorSettings.DEFAULT.withIgnoreRedstone(true);
		second.setSettings(other);
		var original = group(first, second, third);
		check(original.mixed() && original.doors().size() == 3, "mixed row");
		check(new DoorAssembly.Group(original.doors(), second.settings()).settings().equals(other), "clicked pair supplies initial values");
		check(original.unchanged(group(first, second, third)), "unchanged row accepted");
		check(!original.unchanged(group(first, third)), "missing door rejected");
		check(!original.unchanged(group(first, new Target(), third)), "replaced entity rejected");
		third.setSettings(other);
		check(!original.unchanged(group(first, second, third)), "concurrent edit rejected");
		DoorSettings unified = DoorSettings.DEFAULT.withWarning(DoorSettings.Warning.OFF);
		original.apply(unified);
		check(first.settings().equals(unified) && second.settings().equals(unified) && third.settings().equals(unified), "all doors saved");
		System.out.println("Door assembly: styles, aliases, mixed rows, stale snapshots and group save passed");
	}

	private static DoorAssembly.Group group(Target... targets) {
		var doors = new java.util.ArrayList<DoorAssembly.Door>();
		for (int i = 0; i < targets.length; i++) {
			doors.add(new DoorAssembly.Door(new BlockPos(i * 2, 70, 0), new WeakReference<>(targets[i]), targets[i].settings()));
		}
		return new DoorAssembly.Group(List.copyOf(doors));
	}

	private static void check(boolean value, String label) {
		if (!value) throw new AssertionError(label);
	}
}
