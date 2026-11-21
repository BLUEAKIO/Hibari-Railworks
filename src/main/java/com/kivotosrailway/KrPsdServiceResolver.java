package com.kivotosrailway;

import mtr.data.DataCache;
import mtr.data.Platform;
import mtr.data.Route;
import mtr.data.Station;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.function.LongFunction;

/** Boarding rules shared by the console and platform-door display. */
public final class KrPsdServiceResolver {
	private KrPsdServiceResolver() {
	}

	public static int boardingIndex(Route route, long platformId, DataCache cache) {
		final Platform platform = cache.platformIdMap.get(platformId);
		if (route.isHidden || platform == null || platform.getStopWithoutOpeningDoors()) return -1;
		int result = -1;
		for (int i = 0; i < route.platformIds.size(); i++) {
			final Route.RoutePlatform stop = route.platformIds.get(i);
			if (stop.platformId != platformId) continue;
			// A circular route may repeat the starting platform as its final, non-boarding stop.
			// Ignore that occurrence, but never guess between two valid departures.
			if (stop.stopWithoutOpeningDoors || nextBoardingIndex(route, i, cache) < 0) continue;
			if (result >= 0) return -1;
			result = i;
		}
		return result;
	}

	public static int nextBoardingIndex(Route route, int index, DataCache cache) {
		for (int i = index + 1; i < route.platformIds.size(); i++) {
			if (boardableStop(route, i, cache)) return i;
		}
		return -1;
	}

	public static int previousBoardingIndex(Route route, int index, DataCache cache) {
		for (int i = index - 1; i >= 0; i--) {
			if (boardableStop(route, i, cache)) return i;
		}
		return -1;
	}

	/** Keeps the stop sequence of each selected route separate, including skip-stop services. */
	public static ResolvedService resolve(Route route, long platformId, DataCache cache) {
		final int index = boardingIndex(route, platformId, cache);
		if (index < 0) return null;
		final List<Stop> remaining = new ArrayList<>();
		for (int i = index + 1; i < route.platformIds.size(); i++) {
			if (!boardableStop(route, i, cache)) continue;
			final long nextPlatformId = route.platformIds.get(i).platformId;
			final Station station = cache.platformIdToStation.get(nextPlatformId);
			remaining.add(new Stop(i, nextPlatformId, station.id, station.name));
		}
		return remaining.isEmpty() ? null : new ResolvedService(route, index, List.copyOf(remaining));
	}

	public record Stop(int routeIndex, long platformId, long stationId, String name) {
	}

	public record ResolvedService(Route route, int boardingIndex, List<Stop> remainingStops) {
		public Stop nextStop() {
			return remainingStops.get(0);
		}

		public Stop terminalStop() {
			return remainingStops.get(remainingStops.size() - 1);
		}
	}

	/** Return the first pair whose rendered service text would be indistinguishable. */
	public static List<Long> displayCollision(List<Route> routes, long platformId, DataCache cache,
			Map<Long, KrPsdDisplayData.ServiceMeta> metadata, LongFunction<String> customName) {
		final Map<List<String>, Long> seen = new HashMap<>();
		for (final Route route : routes) {
			final KrPsdDisplayData.ServiceMeta meta = metadata.getOrDefault(route.id, KrPsdDisplayData.ServiceMeta.DEFAULT);
			if (!meta.enabled()) continue;
			final ResolvedService resolved = resolve(route, platformId, cache);
			if (resolved == null) continue;
			final String custom = customName.apply(route.id);
			final String name = firstName(custom == null || custom.isBlank() ? route.name : custom);
			final String type = firstName(meta.typeZh().isBlank() ? meta.typeEn() : meta.typeZh());
			final String line = firstName(meta.lineGroupZh().isBlank() ? meta.lineGroupEn() : meta.lineGroupZh());
			final String branch = firstName(meta.branchZh().isBlank() ? meta.branchEn() : meta.branchZh());
			final String override = route.platformIds.get(resolved.boardingIndex()).customDestination;
			final String destination = meta.showDestination()
					? firstName(override == null || override.isBlank() ? resolved.terminalStop().name() : override) : "";
			final String stops = meta.showStops() ? resolved.remainingStops().stream()
					.map(stop -> firstName(stop.name())).distinct().reduce((a, b) -> a + " · " + b).orElse("") : "";
			final List<String> signature = List.of(name, type, line, branch, firstName(meta.marker()),
					destination, firstName(resolved.nextStop().name()), stops);
			final Long previous = seen.putIfAbsent(signature, route.id);
			if (previous != null) return List.of(previous, route.id);
		}
		return List.of();
	}

	private static String firstName(String value) {
		return value == null ? "" : value.split("\\|", 2)[0].trim();
	}

	private static boolean boardableStop(Route route, int index, DataCache cache) {
		final Route.RoutePlatform stop = route.platformIds.get(index);
		final Platform platform = cache.platformIdMap.get(stop.platformId);
		return !stop.stopWithoutOpeningDoors && platform != null && !platform.getStopWithoutOpeningDoors()
				&& cache.platformIdToStation.containsKey(stop.platformId);
	}
}
