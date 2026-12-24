package dev.hibari.door;

import java.util.ArrayList;
import java.util.List;

public enum PlatformDesign {
	DEFAULT("mtr_psd", true),
	HOSHINO("hoshino_psd", true),
	LANZHOU("lanzhou_psd", true),
	TOKYU("tokyu_psd", true),
	GUANGZHOU("guangzhou_psd", true),
	DEFAULT_APG("mtr_apg", false),
	HOSHINO_APG("hoshino_apg", false);

	public enum Part { DOOR, GLASS, GLASS_END, GLASS_COLOR_STRIP }

	private final String prefix;
	final boolean fullHeight;

	PlatformDesign(String prefix, boolean fullHeight) {
		this.prefix = prefix;
		this.fullHeight = fullHeight;
	}

	public boolean warningByDefault() {
		return this == HOSHINO || this == HOSHINO_APG;
	}

	List<Part> parts() {
		return switch (this) {
			case DEFAULT, TOKYU, GUANGZHOU -> List.of(Part.values());
			default -> List.of(Part.DOOR, Part.GLASS, Part.GLASS_END);
		};
	}

	String path(Part part) {
		return prefix + "_" + part.name().toLowerCase(java.util.Locale.ROOT) + suffix();
	}

	static List<String> itemOrder() {
		List<String> paths = new ArrayList<>(List.of("door_number_tool", "utility_key"));
		for (PlatformDesign design : values()) {
			for (Part part : design.parts()) paths.add(design.path(part));
			if (design.emergency("") != null) {
				for (String variant : List.of("", "_wide", "_end")) paths.add(design.emergency(variant));
			}
		}
		return List.copyOf(paths);
	}

	String emergency(String variant) {
		String base = switch (this) {
			case DEFAULT -> "mtr_emergency_full";
			case DEFAULT_APG -> "mtr_emergency_half";
			case HOSHINO_APG -> null;
			default -> prefix.replace("_psd", "_emergency");
		};
		return base == null ? null : base + variant + suffix();
	}

	String cover(Part part) {
		return switch (this) {
			case DEFAULT_APG, HOSHINO_APG -> null;
			case DEFAULT -> part == Part.DOOR || part == Part.GLASS ? null : path(part) + "_top";
			case LANZHOU -> part == Part.GLASS_END ? "lanzhou_psd_glass_end_top" : "lanzhou_psd_top";
			default -> prefix + "_top" + suffix();
		};
	}

	private String suffix() {
		return this == GUANGZHOU ? "_2017" : "";
	}
}
