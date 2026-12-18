package dev.hibari.client.render;

import mtr.data.Route;
import mtr.data.Station;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Build once per client snapshot, instead of scanning every service for each stop. */
final class PsdRouteIndex {
	private final Map<Long, List<Route>> byStation = new HashMap<>();

	PsdRouteIndex(Collection<Route> routes, Map<Long, Station> stations) {
		for (Route route : routes) {
			if (route.isHidden) continue;
			for (Route.RoutePlatform platform : route.platformIds) {
				Station station = stations.get(platform.platformId);
				if (station == null) continue;
				List<Route> serving = byStation.computeIfAbsent(station.id, ignored -> new ArrayList<>());
				// Multiple platforms or a loop at a station still count as one service.
				if (serving.isEmpty() || serving.get(serving.size() - 1) != route) serving.add(route);
			}
		}
		byStation.replaceAll((id, routesAtStation) -> List.copyOf(routesAtStation));
	}

	List<Route> atStation(long stationId) {
		return byStation.getOrDefault(stationId, List.of());
	}
}
