package dev.hibari.common;

import dev.hibari.door.lamp.DoorLampRules;
import dev.hibari.station.LinePowerSupply;

import java.util.List;

public final class CoreRegression {
	public static void main(String[] args) {
		if (!DoorNumberLabels.labels("A009门", 2, true).equals(List.of("A010门", "A009门")) ||
				!DoorNumberLabels.labels("999999", 2).isEmpty()) throw new AssertionError("Door label bounds");
		if (LinePowerSupply.byId("unset").orElseThrow() != LinePowerSupply.OVERHEAD ||
				LinePowerSupply.byId("invalid").isPresent()) throw new AssertionError("Power supply fallback");
		for (var supply : LinePowerSupply.values()) {
			if (LinePowerSupply.byId(supply.id()).orElseThrow() != supply) throw new AssertionError(supply);
		}
		var warning = DoorLampRules.hoshino(DoorLampRules.Meaning.TRAIN_WARNING);
		if (!warning.lit(0) || warning.lit(DoorLampRules.ON_TICKS) || !warning.lit(DoorLampRules.PERIOD_TICKS)) {
			throw new AssertionError("Lamp warning phase");
		}
	}
}
