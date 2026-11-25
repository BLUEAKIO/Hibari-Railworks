package com.kivotosrailway;

import mtr.data.Route;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/** Per-dimension, KR-owned display codes; YMTR's serialized objects stay untouched. */
public final class KrStationCodes extends SavedData {
	private static final String DATA_NAME = "kivotosrailway_station_codes";
	private final Map<Integer, String> lineCodes = new HashMap<>();
	private final Map<Long, Map<Integer, String>> stationNumbers = new HashMap<>();
	private final Map<Long, Integer> routeColors = new HashMap<>();

	public static KrStationCodes get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(KrStationCodes::load, KrStationCodes::new, DATA_NAME);
	}

	public String lineCode(int color) {
		return lineCodes.getOrDefault(color, "");
	}

	public String stationNumber(long stationId, int color) {
		return stationNumbers.getOrDefault(stationId, Map.of()).getOrDefault(color, "");
	}

	public void rememberRoutes(Collection<Route> routes) {
		for (final Route route : routes) {
			if (routeColors.putIfAbsent(route.id, route.color) == null) setDirty();
		}
	}

	public Integer previousRouteColor(long routeId) {
		return routeColors.get(routeId);
	}

	public void rememberRouteColor(long routeId, int color) {
		if (!Integer.valueOf(color).equals(routeColors.put(routeId, color))) setDirty();
	}

	public void setLineCode(int color, String value) {
		if (value.isEmpty()) lineCodes.remove(color);
		else lineCodes.put(color, value);
		setDirty();
	}

	public void setStationNumber(long stationId, int color, String value) {
		if (value.isEmpty()) {
			final Map<Integer, String> numbers = stationNumbers.get(stationId);
			if (numbers != null) {
				numbers.remove(color);
				if (numbers.isEmpty()) stationNumbers.remove(stationId);
			}
		} else {
			stationNumbers.computeIfAbsent(stationId, ignored -> new HashMap<>()).put(color, value);
		}
		setDirty();
	}

	public void moveColor(int oldColor, int newColor) {
		if (oldColor == newColor) return;
		final String lineCode = lineCodes.remove(oldColor);
		if (lineCode != null) lineCodes.putIfAbsent(newColor, lineCode);
		for (final Map<Integer, String> numbers : stationNumbers.values()) {
			final String number = numbers.remove(oldColor);
			if (number != null) numbers.putIfAbsent(newColor, number);
		}
		setDirty();
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		writeDisplayCodes(tag);
		final CompoundTag routes = new CompoundTag();
		routeColors.forEach((id, color) -> routes.putInt(Long.toString(id), color));
		tag.put("route_colors", routes);
		return tag;
	}

	public CompoundTag displaySnapshot() {
		return writeDisplayCodes(new CompoundTag());
	}

	private CompoundTag writeDisplayCodes(CompoundTag tag) {
		final CompoundTag lines = new CompoundTag();
		lineCodes.forEach((color, value) -> lines.putString(Integer.toString(color), value));
		tag.put("lines", lines);
		final CompoundTag stations = new CompoundTag();
		stationNumbers.forEach((id, numbers) -> {
			final CompoundTag entry = new CompoundTag();
			numbers.forEach((color, value) -> entry.putString(Integer.toString(color), value));
			stations.put(Long.toString(id), entry);
		});
		tag.put("stations", stations);
		return tag;
	}

	private static KrStationCodes load(CompoundTag tag) {
		final KrStationCodes data = new KrStationCodes();
		final CompoundTag lines = tag.getCompound("lines");
		for (final String color : lines.getAllKeys()) {
			try {
				data.lineCodes.put(Integer.parseInt(color), lines.getString(color));
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag stations = tag.getCompound("stations");
		for (final String id : stations.getAllKeys()) {
			try {
				final Map<Integer, String> numbers = new HashMap<>();
				final CompoundTag entry = stations.getCompound(id);
				for (final String color : entry.getAllKeys()) {
					try {
						numbers.put(Integer.parseInt(color), entry.getString(color));
					} catch (NumberFormatException ignored) {
					}
				}
				data.stationNumbers.put(Long.parseLong(id), numbers);
			} catch (NumberFormatException ignored) {
			}
		}
		final CompoundTag routes = tag.getCompound("route_colors");
		for (final String id : routes.getAllKeys()) {
			try {
				data.routeColors.put(Long.parseLong(id), routes.getInt(id));
			} catch (NumberFormatException ignored) {
			}
		}
		return data;
	}
}
