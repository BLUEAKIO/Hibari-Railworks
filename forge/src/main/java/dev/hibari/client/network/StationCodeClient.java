package dev.hibari.client.network;

import net.minecraft.nbt.CompoundTag;
import java.util.HashMap;
import java.util.Map;

/** Forge client mirror of KR display codes stored in the world. */
public final class StationCodeClient {
	private static final Map<Integer, String> LINE_CODES = new HashMap<>();
	private static final Map<Long, Map<Integer, String>> STATION_NUMBERS = new HashMap<>();
	private static int revision;
	private static boolean ready;

	private StationCodeClient() { }

	public static String lineCode(int color) {
		return LINE_CODES.getOrDefault(color, "");
	}

	public static String stationNumber(long stationId, int color) {
		return STATION_NUMBERS.getOrDefault(stationId, Map.of()).getOrDefault(color, "");
	}

	public static int revision() { return revision; }
	public static boolean isReady() { return ready; }

	public static void clear() {
		LINE_CODES.clear();
		STATION_NUMBERS.clear();
		ready = false;
		revision++;
	}

	public static void apply(CompoundTag snapshot) {
		clear();
		if (snapshot == null) return;
		final CompoundTag lines = snapshot.getCompound("lines");
		for (String color : lines.getAllKeys()) {
			try { LINE_CODES.put(Integer.parseInt(color), lines.getString(color)); }
			catch (NumberFormatException ignored) { }
		}
		final CompoundTag stations = snapshot.getCompound("stations");
		for (String id : stations.getAllKeys()) {
			try {
				final Map<Integer, String> numbers = new HashMap<>();
				final CompoundTag entry = stations.getCompound(id);
				for (String color : entry.getAllKeys()) {
					try { numbers.put(Integer.parseInt(color), entry.getString(color)); }
					catch (NumberFormatException ignored) { }
				}
				STATION_NUMBERS.put(Long.parseLong(id), numbers);
			} catch (NumberFormatException ignored) { }
		}
		ready = true;
	}
}
