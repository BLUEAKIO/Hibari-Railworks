package dev.hibari.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class LegacyIdentifiers {
	private static final String NAMESPACE = "hibarirail:";
	private static final String OLD_DATA_OWNER_SHA256 = "fa7f5914b2630e3e10d23bdfdb16541dcdcf6e73be642ee52b575685371c7080";
	private static final String OLD_SHORT_PREFIX_SHA256 = "d5647005d31dcbb66ff531c5e097544a03558bc538b9c65ee2539594886ffbc0";

	private LegacyIdentifiers() { }

	public static String doorId(String id) {
		if (!id.startsWith(NAMESPACE) || !id.startsWith("_main_", NAMESPACE.length() + 2)) return id;
		String part = id.substring(NAMESPACE.length() + 8);
		return switch (part) {
			case "psd_door", "psd_glass", "psd_glass_end", "psd_glass_end_top", "psd_glass_color_strip",
					"psd_glass_color_strip_top", "apg_door", "apg_glass", "apg_glass_end" ->
					matches(id.substring(NAMESPACE.length(), NAMESPACE.length() + 2), OLD_SHORT_PREFIX_SHA256)
							? NAMESPACE + "legacy_main_" + part : id;
			default -> id;
		};
	}

	public static boolean waistKey(String key) {
		return key.length() == 8 && key.endsWith("_waist") && matches(key.substring(0, 2), OLD_SHORT_PREFIX_SHA256);
	}

	static boolean dataFile(String name, String suffix) {
		return name.endsWith(suffix) && matches(name.substring(0, name.length() - suffix.length()), OLD_DATA_OWNER_SHA256);
	}

	private static boolean matches(String value, String fingerprint) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest).equals(fingerprint);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}
}
