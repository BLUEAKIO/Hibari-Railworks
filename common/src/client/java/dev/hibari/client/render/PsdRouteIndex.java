package dev.hibari.client.render;

import mtr.data.Route;
import mtr.data.Station;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Client-thread lookup for a single YMTR data snapshot. */
final class PsdRouteIndex {
	record Call(Route route, int index) {
		boolean terminal() { return index == route.platformIds.size() - 1; }

		Station nextStation(Map<Long, Station> stations) {
			if (index < 0 || index >= route.platformIds.size()) return null;
			Station current = stations.get(route.platformIds.get(index).platformId);
			for (int i = index + 1; i < route.platformIds.size(); i++) {
				Station next = stations.get(route.platformIds.get(i).platformId);
				if (next != null && (current == null || next.id != current.id)) return next;
			}
			return null;
		}
	}

	record GuangzhouCall(Call call, Station next) { }

	private final Map<Long, List<Route>> byStation = new HashMap<>();
	private final Map<Long, List<Call>> byPlatform = new HashMap<>();
	private final Map<Long, Call> singleStops = new HashMap<>();
	private final Map<Integer, List<Route>> byColor = new HashMap<>();

	PsdRouteIndex(Collection<Route> routes, Map<Long, Station> stations) {
		// Transfer badges use the lowest route ID for each style's line key.
		for (Route route : routes.stream().filter(r -> !r.isHidden)
				.sorted(Comparator.comparingLong(r -> r.id)).toList()) {
			byColor.computeIfAbsent(route.color, ignored -> new ArrayList<>()).add(route);
			for (int i = 0; i < route.platformIds.size(); i++) {
				long platformId = route.platformIds.get(i).platformId;
				if (route.platformIds.size() == 1) {
					singleStops.putIfAbsent(platformId, new Call(route, i));
				} else {
					List<Call> calls = byPlatform.computeIfAbsent(platformId, ignored -> new ArrayList<>());
					// Match YMTR getPlatformIdIndex: keep only the first visit on a loop.
					if (calls.isEmpty() || calls.get(calls.size() - 1).route() != route) calls.add(new Call(route, i));
				}
				Station station = stations.get(platformId);
				if (station == null) continue;
				List<Route> serving = byStation.computeIfAbsent(station.id, ignored -> new ArrayList<>());
				// A loop or multiple platforms at one station still count as a single service.
				if (serving.isEmpty() || serving.get(serving.size() - 1) != route) serving.add(route);
			}
		}
		byStation.replaceAll((id, serving) -> List.copyOf(serving));
		byColor.replaceAll((color, serving) -> List.copyOf(serving));
		byPlatform.replaceAll((id, calls) -> {
			// Stable sort: through services first, route ID within each group.
			if (calls.size() > 1) calls.sort(Comparator.comparing(Call::terminal));
			return List.copyOf(calls);
		});
	}

	List<Call> atPlatform(long platformId) {
		return byPlatform.getOrDefault(platformId, List.of());
	}

	Call forLanzhou(long platformId) {
		List<Call> calls = atPlatform(platformId);
		if (calls.isEmpty()) return null;
		Call first = calls.get(0);
		// A single-stop route cannot activate a sign, but historically participates in terminal ties.
		Call single = singleStops.get(platformId);
		return first.terminal() && single != null && single.route().id < first.route().id ? single : first;
	}

	static GuangzhouCall forGuangzhou(List<Call> calls, Map<Long, Station> stations) {
		// Only a different station counts. Through calls already come in route ID order.
		Call terminal = null;
		for (Call call : calls) {
			Station next = call.nextStation(stations);
			if (next != null) return new GuangzhouCall(call, next);
			if (terminal == null || call.route().id < terminal.route().id) terminal = call;
		}
		return terminal == null ? null : new GuangzhouCall(terminal, null);
	}

	List<Route> ofColor(int color) {
		return byColor.getOrDefault(color, List.of());
	}

	List<Route> atStation(long stationId) {
		return byStation.getOrDefault(stationId, List.of());
	}
}
