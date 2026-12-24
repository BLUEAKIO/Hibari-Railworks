package dev.hibari.client.screen;

import org.mtr.core.data.Platform;
import org.mtr.core.data.Route;
import org.mtr.core.data.RoutePlatformData;
import org.mtr.core.data.Station;
import org.mtr.mod.client.MinecraftClientData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

/** Read-only MTR 4 client lookups shared by the station-code editing screens. */
public final class TransitStationData {
	private TransitStationData() { }

	public static Station station(Platform platform) {
		if (platform == null) return null;
		if (platform.area != null) return platform.area;
		for (final Station station : MinecraftClientData.getInstance().stations) {
			if (station.savedRails.contains(platform)) return station;
		}
		return null;
	}

	public static Station stationForPlatform(long platformId) {
		return station(MinecraftClientData.getInstance().platformIdMap.get(platformId));
	}

	public static long platformId(RoutePlatformData entry) {
		final Platform platform = entry.getPlatform();
		return platform == null ? 0 : platform.getId();
	}

	public static Station stationAt(RoutePlatformData entry, Map<Long, Station> stations) {
		final Platform platform = entry.getPlatform();
		if (platform == null) return null;
		final Station station = stations.get(platform.getId());
		return station != null ? station : platform.area;
	}

	public static List<Route> routes() {
		final List<Route> result = new ArrayList<>();
		for (final Route route : MinecraftClientData.getInstance().routes) result.add(route);
		return result;
	}

	public static Map<Long, Station> platformStations() {
		final Map<Long, Station> result = new LinkedHashMap<>();
		for (final Platform platform : MinecraftClientData.getInstance().platforms) {
			final Station station = station(platform);
			if (station != null) result.put(platform.getId(), station);
		}
		return result;
	}

	public static Map<Long, Station> stationsById() {
		final Map<Long, Station> result = new LinkedHashMap<>();
		for (final Station station : MinecraftClientData.getInstance().stations) {
			result.put(station.getId(), station);
		}
		return result;
	}

	public static Map<Long, String> routeStations(Route route) {
		final Map<Long, String> result = new LinkedHashMap<>();
		for (final RoutePlatformData entry : route.getRoutePlatforms()) {
			final Station station = station(entry.getPlatform());
			if (station != null) result.putIfAbsent(station.getId(), station.getName());
		}
		return result;
	}

	public static Map<Integer, String> stationLines(Station target) {
		final Map<Integer, Route> routes = new LinkedHashMap<>();
		final List<Route> sorted = new ArrayList<>();
		for (final Route route : MinecraftClientData.getInstance().routes) {
			if (!route.getHidden()) sorted.add(route);
		}
		sorted.sort(Comparator.comparingLong(Route::getId));
		for (final Route route : sorted) {
			for (final RoutePlatformData entry : route.getRoutePlatforms()) {
				final Station station = station(entry.getPlatform());
				if (station != null && station.getId() == target.getId()) {
					routes.putIfAbsent(route.getColor(), route);
					break;
				}
			}
		}
		final Map<Integer, String> result = new LinkedHashMap<>();
		routes.forEach((color, route) -> result.put(color, route.getName()));
		return result;
	}

	public static boolean usedByAnotherRoute(Route route, int color) {
		for (final Route candidate : MinecraftClientData.getInstance().routes) {
			if (candidate.getId() != route.getId() && candidate.getColor() == color) return true;
		}
		return false;
	}
}
