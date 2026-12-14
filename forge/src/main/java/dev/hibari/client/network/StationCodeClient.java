package dev.hibari.client.network;

import dev.hibari.forge.network.ForgeDisplayNetwork;
import dev.hibari.station.LinePowerSupply;
import net.minecraft.nbt.CompoundTag;
import java.util.HashMap;
import java.util.Map;

/** Forge client mirror of KR display codes stored in the world. */
public final class StationCodeClient {
	private static final Map<Integer, String> LINE_CODES = new HashMap<>();
	private static final Map<Long, Map<Integer, String>> STATION_NUMBERS = new HashMap<>();
	private static final Map<Long, LinePowerSupply> POWER_SUPPLIES = new HashMap<>();
	private static int revision;
	private static boolean ready;

	private StationCodeClient() { }

	public static String lineCode(int color) {
		return LINE_CODES.getOrDefault(color, "");
	}

	public static String stationNumber(long stationId, int color) {
		return STATION_NUMBERS.getOrDefault(stationId, Map.of()).getOrDefault(color, "");
	}

	public static LinePowerSupply powerSupply(long routeId) {
		return POWER_SUPPLIES.getOrDefault(routeId, LinePowerSupply.DEFAULT);
	}

	public static boolean canEditPowerSupply() { return ready; }
	public static void request() { ForgeDisplayNetwork.requestStationCodes(); }
	public static void updatePowerSupply(long routeId, LinePowerSupply supply) {
		if (canEditPowerSupply()) ForgeDisplayNetwork.updatePowerSupply(routeId, supply);
	}

	public static int revision() { return revision; }
	public static boolean isReady() { return ready; }

	public static void clear() {
		LINE_CODES.clear();
		STATION_NUMBERS.clear();
		POWER_SUPPLIES.clear();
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
		final CompoundTag supplies = snapshot.getCompound("power_supplies");
		for (String id : supplies.getAllKeys()) {
			try {
				LinePowerSupply.byId(supplies.getString(id))
						.ifPresent(supply -> POWER_SUPPLIES.put(Long.parseLong(id), supply));
			} catch (NumberFormatException ignored) { }
		}
		ready = true;
	}
}
