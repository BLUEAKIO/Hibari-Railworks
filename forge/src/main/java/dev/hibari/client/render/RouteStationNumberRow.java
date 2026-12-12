package dev.hibari.client.render;

import net.minecraft.client.gui.components.EditBox;

/** A route-editor row kept outside the Mixin so its state survives screen reinitialization. */
public final class RouteStationNumberRow {
	public final long stationId;
	public final String name;
	public String initialValue = "";
	public EditBox field;

	public RouteStationNumberRow(long stationId, String name) {
		this.stationId = stationId;
		this.name = name;
	}
}
