package dev.hibari.client;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record StationCodeDisplay(String line, String number, String prefix) {
	private static final Pattern COMBINED = Pattern.compile("([^|｜-]+)[|｜-]([^|｜-]+)");

	public static StationCodeDisplay parse(String lineCode, String stationNumber) {
		final String line = lineCode.strip();
		final String number = stationNumber.strip();
		final Matcher match = COMBINED.matcher(number);
		if (match.matches()) {
			final String prefix = match.group(1).strip();
			final String suffix = match.group(2).strip();
			return new StationCodeDisplay(line.isEmpty() ? prefix : line, suffix, prefix);
		}
		final int lastDash = number.lastIndexOf('-');
		if (lastDash > 0 && lastDash < number.length() - 1 && !number.contains("|") && !number.contains("｜")) {
			return new StationCodeDisplay(line, number.substring(lastDash + 1).strip(), "");
		}
		return new StationCodeDisplay(line, number, "");
	}

	public boolean conflict() {
		return !prefix.isEmpty() && !prefix.equals(line);
	}
}
