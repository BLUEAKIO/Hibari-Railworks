package com.kivotosrailway;

/** KR platform-door families with independently editable display settings. */
public enum KrPsdDisplayStyle {
	MAIN_PSD("main_psd"),
	LANZHOU("lanzhou"),
	TOKYU("tokyu"),
	MAIN_APG("main_apg");

	private final String id;

	KrPsdDisplayStyle(String id) {
		this.id = id;
	}

	public String id() {
		return id;
	}

	public static KrPsdDisplayStyle byId(String id) {
		for (final KrPsdDisplayStyle style : values()) {
			if (style.id.equals(id)) return style;
		}
		return null;
	}
}
