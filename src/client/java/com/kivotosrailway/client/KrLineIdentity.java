package com.kivotosrailway.client;

import mtr.data.Route;

import java.util.Locale;

/** Resolves an official KR code, or a temporary MTR color/name while the code is absent. */
final class KrLineIdentity {
	private KrLineIdentity() { }

	static String displayName(Route route) {
		final String code = KrStationCodeClient.lineCode(route.id, route.color);
		if (!code.isBlank()) return code;
		if (KrStationCodeClient.importMtrLineInfo()) {
			final String first = route.name.split("\\|", 2)[0].trim();
			if (!first.isEmpty()) return first;
		}
		return String.format(Locale.ROOT, "#%06X", route.color & 0xFFFFFF);
	}
}
