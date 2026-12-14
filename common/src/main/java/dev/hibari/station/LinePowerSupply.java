package dev.hibari.station;

import java.util.Optional;

/** Display metadata only; does not change YMTR traction or track electrification. */
public enum LinePowerSupply {
	THIRD_RAIL("third_rail"),
	OVERHEAD("overhead");

	/** New routes and old worlds without a saved override use overhead catenary. */
	public static final LinePowerSupply DEFAULT = OVERHEAD;
	public static final int MAX_ID_LENGTH = 16;
	private final String id;

	LinePowerSupply(String id) { this.id = id; }

	public String id() { return id; }

	public String translationKey() { return "gui.hibarirail.power_supply." + id; }

	public static Optional<LinePowerSupply> byId(String id) {
		// The earlier placeholder now resolves to the agreed default, never a third selectable mode.
		if ("unset".equals(id)) return Optional.of(DEFAULT);
		for (LinePowerSupply supply : values()) {
			if (supply.id.equals(id)) return Optional.of(supply);
		}
		return Optional.empty();
	}
}
