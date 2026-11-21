package com.kivotosrailway.client;

import com.kivotosrailway.KrStationCodes;

import java.awt.Color;

/** Uses the player's line-color lettering choice on line-colored signs. */
final class KrSignTextContrast {
	private KrSignTextContrast() {
	}

	static Color on(Color background) {
		return KrStationCodeClient.lineTextColor(background.getRGB() & 0xFFFFFF) == KrStationCodes.TEXT_COLOR_BLACK
				? Color.BLACK : Color.WHITE;
	}
}
