package dev.hibari.common;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Door label rules shared by every loader; this class has no Minecraft dependencies. */
public final class DoorNumberLabels {
	public static final int MAX_GROUPS = 128;

	private DoorNumberLabels() {
	}

	public static List<String> labels(String start, int count) {
		if (start == null || start.length() > 24 || count < 1 || count > MAX_GROUPS) return List.of();
		int end = start.length();
		while (end > 0 && !Character.isDigit(start.charAt(end - 1))) end--;
		int begin = end;
		while (begin > 0 && Character.isDigit(start.charAt(begin - 1))) begin--;
		if (begin == end || end - begin > 6) return List.of();
		final long first;
		try {
			first = Long.parseLong(start.substring(begin, end));
		} catch (NumberFormatException ignored) {
			return List.of();
		}
		if (first + count - 1 > 999999) return List.of();
		final String prefix = start.substring(0, begin);
		final String suffix = start.substring(end);
		final int width = end - begin;
		final List<String> result = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			final String label = prefix + String.format(Locale.ROOT, "%0" + width + "d", first + i) + suffix;
			if (label.length() > 24) return List.of();
			result.add(label);
		}
		return List.copyOf(result);
	}

	public static List<String> labels(String start, int count, boolean reverse) {
		final List<String> labels = labels(start, count);
		if (!reverse || labels.isEmpty()) return labels;
		final List<String> reversed = new ArrayList<>(labels);
		Collections.reverse(reversed);
		return List.copyOf(reversed);
	}

	public static List<String> outsideLabels(int firstCar, int firstDoor, int doorsPerCar,
			boolean doorAscending, boolean reverse, int count) {
		if (firstCar < 1 || firstCar > 999 || doorsPerCar < 1 || doorsPerCar > 32
				|| firstDoor < 1 || firstDoor > doorsPerCar || count < 1 || count > MAX_GROUPS) return List.of();
		final List<String> result = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			final int offset = doorAscending ? firstDoor - 1 + i : doorsPerCar - firstDoor + i;
			final int car = firstCar + offset / doorsPerCar;
			if (car > 999) return List.of();
			final int door = doorAscending ? offset % doorsPerCar + 1 : doorsPerCar - offset % doorsPerCar;
			result.add(car + "车" + door + "门");
		}
		if (reverse) Collections.reverse(result);
		return List.copyOf(result);
	}

	public static String guangzhouDisplayNumber(String label) {
		if (label == null || label.isEmpty()) return "";
		int end = label.length();
		while (end > 0 && !Character.isDigit(label.charAt(end - 1))) end--;
		int begin = end;
		while (begin > 0 && Character.isDigit(label.charAt(begin - 1))) begin--;
		if (begin == end) return label;
		int significant = begin;
		while (significant < end - 1 && label.charAt(significant) == '0') significant++;
		return label.substring(0, begin) + label.substring(significant);
	}

	public static boolean validLabel(String label, boolean optional) {
		if (label == null || label.length() > 24 || (!optional && label.isBlank())) return false;
		for (int i = 0; i < label.length(); i++) {
			if (Character.isISOControl(label.charAt(i))) return false;
		}
		return true;
	}
}
