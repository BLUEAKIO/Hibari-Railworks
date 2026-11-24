package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdDisplayData;
import java.util.List;

/** Source-neutral values consumed by KR platform-door artwork. No YMTR objects cross this boundary. */
record KrPsdDisplaySnapshot(long platformId, String platformName, long stationId, String stationName,
		KrPsdDisplayData.Config config, List<RouteView> routes, List<RouteView> allRoutes) {
	KrPsdDisplaySnapshot {
		routes = List.copyOf(routes);
		allRoutes = List.copyOf(allRoutes);
	}

	boolean manual() {
		return config != null && config.manual();
	}

	RouteView primary() {
		return routes.isEmpty() ? null : routes.get(0);
	}

	boolean needsServiceBoard() {
		return manual() && (config.routeIds().stream().filter(id -> config.meta(id).enabled()).count() > routes.size()
				|| routes.size() > 1 || routes.stream().anyMatch(route ->
						!config.meta(route.id()).equals(KrPsdDisplayData.ServiceMeta.DEFAULT)));
	}

	record Stop(long platformId, long stationId, String name, String code) {
	}

	record RouteView(long id, String name, String sourceName, String serviceName, int color, String lineNumber,
			List<Stop> stops, List<String> destinations, int platformIndex, int boardingIndex,
			List<Integer> previousBoarding, List<Integer> nextBoarding) {
		RouteView {
			stops = List.copyOf(stops);
			destinations = List.copyOf(destinations);
			previousBoarding = List.copyOf(previousBoarding);
			nextBoarding = List.copyOf(nextBoarding);
		}

		int currentIndex(boolean manual) {
			return manual ? boardingIndex : platformIndex;
		}

		int previousIndex(int index, boolean manual) {
			return manual ? index < 0 || index >= previousBoarding.size() ? -1 : previousBoarding.get(index) : index - 1;
		}

		int nextIndex(int index, boolean manual) {
			return manual ? index < 0 || index >= nextBoarding.size() ? -1 : nextBoarding.get(index) : index + 1;
		}

		Stop stop(int index) {
			return index < 0 || index >= stops.size() ? null : stops.get(index);
		}

		String destination(int index) {
			return index < 0 || index >= destinations.size() ? "" : destinations.get(index);
		}

		boolean containsStation(long id) {
			return stops.stream().anyMatch(stop -> stop.stationId() == id);
		}
	}
}
