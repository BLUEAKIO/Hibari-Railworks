package dev.hibari.door;

import dev.hibari.door.PlatformDesign.Part;
import dev.hibari.door.lamp.DoorSettingsRegression;
import dev.hibari.door.lamp.TransitTrainRegression;
import dev.hibari.door.number.DoorNumberRoundTrip;
import dev.hibari.door.settings.DoorSettings;
import dev.hibari.station.StationCodeRoundTrip;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class PlatformDesignRegression {
	public static void main(String[] args) throws Exception {
		Set<String> expected = new HashSet<>();
		for (Path directory : List.of(Path.of(args[0]), Path.of(args[1]))) {
			try (var files = Files.newDirectoryStream(directory, "*.json")) {
				for (Path entry : files) {
					String path = entry.getFileName().toString().replaceFirst("\\.json$", "");
					if (path.contains("_psd_") || path.contains("_apg_") || path.contains("_emergency")
							|| path.equals("door_number_tool") || path.equals("utility_key")) expected.add(path);
				}
			}
		}
		List<String> items = PlatformDesign.itemOrder();
		if (new HashSet<>(items).size() != items.size() || !expected.containsAll(items)) throw new AssertionError(items);
		Set<String> covers = new HashSet<>();
		Set<String> swings = new HashSet<>();
		for (PlatformDesign design : PlatformDesign.values()) {
			boolean expectedWarning = design == PlatformDesign.HOSHINO || design == PlatformDesign.HOSHINO_APG;
			if (DoorSettings.DEFAULT.enabled(design.warningByDefault()) != expectedWarning
					|| !DoorSettings.DEFAULT.withWarning(DoorSettings.Warning.ON).enabled(design.warningByDefault())
					|| DoorSettings.DEFAULT.withWarning(DoorSettings.Warning.OFF).enabled(design.warningByDefault())) {
				throw new AssertionError("Wrong warning profile: " + design);
			}
			for (Part part : design.parts()) {
				String path = design.path(part);
				if (!items.contains(path)) throw new AssertionError(path);
				String cover = design.cover(part);
				boolean nativeTop = design == PlatformDesign.DEFAULT && (part == Part.DOOR || part == Part.GLASS);
				if (design.fullHeight == path.contains("_apg_") || (cover == null) != (nativeTop || !design.fullHeight)) {
					throw new AssertionError("Wrong height or top: " + path);
				}
				if (cover != null) {
					if (!expected.contains(cover) || !cover.startsWith(path.substring(0, path.indexOf("_psd_")))) throw new AssertionError(cover);
					covers.add(cover);
				}
			}
			if (design == PlatformDesign.HOSHINO_APG) continue;
			swings.add(design.emergency("_swing"));
		}
		if (items.size() != 44 || covers.size() != 7 || swings.size() != 6 || !expected.containsAll(swings)
				|| !expected.removeAll(items) || !expected.removeAll(covers) || !expected.removeAll(swings) || !expected.isEmpty()) {
			throw new AssertionError("Unexpected platform inventory: " + expected);
		}
		for (PlatformDesign design : List.of(PlatformDesign.GUANGZHOU, PlatformDesign.TOKYU)) {
			if (!design.cover(Part.DOOR).equals(design.cover(Part.GLASS_COLOR_STRIP))) throw new AssertionError(design);
		}
		if (!"lanzhou_psd_glass_end_top".equals(PlatformDesign.LANZHOU.cover(Part.GLASS_END))) throw new AssertionError();
		List<String> original = originalItems(Files.readString(Path.of(args[2])));
		List<String> tabOrder = items.stream().filter(path -> !path.startsWith("lanzhou_")).toList();
		if (!tabOrder.equals(original)) throw new AssertionError("YMTR tab mismatch: " + original);
		EmergencyDoorRegression.run();
		DoorNumberRoundTrip.run();
		StationCodeRoundTrip.run();
		DoorSettingsRegression.run();
		TransitTrainRegression.run();
		System.out.println("MTR 4: all 44 items in YMTR order, 7 tops, 6 swing spaces, emergency access, collisions and numbering OK");
	}

	private static List<String> originalItems(String source) {
		var byField = new HashMap<String, String>();
		var registration = Pattern.compile("BuiltInRegistries[.]ITEM, (?:new ResourceLocation\\([^,]+, )?\"([a-z0-9_]+)\"\\)?, ([A-Z0-9_]+)[)]").matcher(source);
		while (registration.find()) byField.put(registration.group(2), registration.group(1));
		var tab = Pattern.compile("output[.]accept[(]([A-Z0-9_]+)[)]").matcher(source);
		List<String> paths = new ArrayList<>();
		while (tab.find()) paths.add(byField.get(tab.group(1)));
		return paths;
	}
}
