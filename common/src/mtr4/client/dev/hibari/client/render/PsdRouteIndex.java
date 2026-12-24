package dev.hibari.client.render;

import dev.hibari.client.screen.TransitStationData;
import dev.hibari.station.BranchTopology;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Route;
import org.mtr.core.data.RoutePlatformData;
import org.mtr.core.data.Station;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongPredicate;

/** Client-thread lookup for a single MTR 4 data snapshot. */
final class PsdRouteIndex {
	record Call(Route route, int index) {
		boolean terminal() { return index == route.getRoutePlatforms().size() - 1; }

		Station nextStation(Map<Long, Station> stations) {
			final var platforms = route.getRoutePlatforms();
			if (index < 0 || index >= platforms.size()) return null;
			final Station current = stationAt(platforms.get(index), stations);
			for (int i = index + 1; i < platforms.size(); i++) {
				final Station next = stationAt(platforms.get(i), stations);
				if (next != null && (current == null || next.getId() != current.getId())) return next;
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
		final List<Route> sorted = new ArrayList<>();
		for (final Route route : routes) if (!route.getHidden()) sorted.add(route);
		sorted.sort(Comparator.comparingLong(Route::getId));
		for (final Route route : sorted) {
			byColor.computeIfAbsent(route.getColor(), ignored -> new ArrayList<>()).add(route);
			final var platforms = route.getRoutePlatforms();
			for (int i = 0; i < platforms.size(); i++) {
				final RoutePlatformData entry = platforms.get(i);
				final Platform platform = entry.getPlatform();
				if (platform == null) continue;
				final long platformId = platform.getId();
				if (platforms.size() == 1) {
					singleStops.putIfAbsent(platformId, new Call(route, i));
				} else {
					final List<Call> calls = byPlatform.computeIfAbsent(platformId, ignored -> new ArrayList<>());
					// Match MTR 4 getPlatformIdIndex: keep only the first visit on a loop.
					if (calls.isEmpty() || calls.get(calls.size() - 1).route() != route) calls.add(new Call(route, i));
				}
				final Station station = stationAt(entry, stations);
				if (station == null) continue;
				final List<Route> serving = byStation.computeIfAbsent(station.getId(), ignored -> new ArrayList<>());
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

	private static Station stationAt(RoutePlatformData entry, Map<Long, Station> stations) {
		final Platform platform = entry.getPlatform();
		if (platform == null) return null;
		final Station station = stations.get(platform.getId());
		return station != null ? station : platform.area;
	}

	List<Call> atPlatform(long platformId) {
		return byPlatform.getOrDefault(platformId, List.of());
	}

	Call forLanzhou(long platformId) {
		final List<Call> calls = atPlatform(platformId);
		if (calls.isEmpty()) return null;
		final Call first = calls.get(0);
		// A single-stop route cannot activate a sign, but historically participates in terminal ties.
		final Call single = singleStops.get(platformId);
		return first.terminal() && single != null && single.route().getId() < first.route().getId() ? single : first;
	}

	static GuangzhouCall forGuangzhou(List<Call> calls, Map<Long, Station> stations, LongPredicate express) {
		GuangzhouCall selected = firstService(calls, stations);
		if (selected == null || !express.test(selected.call().route().getId())) return selected;
		// An express with an earlier ID must not replace its local's complete map on a shared platform.
		final Route fast = selected.call().route();
		final List<Long> stops = BranchTopology.stationIds(fast, stations);
		int longest = 0;
		for (final Call call : calls) {
			if (call.route().getColor() != fast.getColor() || express.test(call.route().getId())) continue;
			final List<Long> path = BranchTopology.stationIds(call.route(), stations);
			if (path.size() <= longest || !covers(path, stops)) continue;
			final Station next = call.nextStation(stations);
			if (next == null && selected.next() != null) continue;
			selected = new GuangzhouCall(call, next);
			longest = path.size();
		}
		return selected;
	}

	private static GuangzhouCall firstService(List<Call> calls, Map<Long, Station> stations) {
		// Only a different station counts. Through calls already come in route ID order.
		Call terminal = null;
		for (final Call call : calls) {
			final Station next = call.nextStation(stations);
			if (next != null) return new GuangzhouCall(call, next);
			if (terminal == null || call.route().getId() < terminal.route().getId()) terminal = call;
		}
		return terminal == null ? null : new GuangzhouCall(terminal, null);
	}

	Set<Long> expressStops(Route route, Map<Long, Station> stations, LongPredicate express) {
		final Set<Long> result = new HashSet<>();
		List<Long> path = null;
		for (final Route candidate : ofColor(route.getColor())) {
			if (!express.test(candidate.getId())) continue;
			if (path == null) path = BranchTopology.stationIds(route, stations);
			final List<Long> stops = BranchTopology.stationIds(candidate, stations);
			if (covers(path, stops)) result.addAll(stops);
		}
		return result;
	}

	// Match the whole ordered stop sequence, not just a shared station or a line color.
	private static boolean covers(List<Long> path, List<Long> stops) {
		if (stops.size() < 2 || stops.size() > path.size()) return false;
		int next = 0;
		for (final long id : path) {
			if (id == stops.get(next) && ++next == stops.size()) return true;
		}
		return false;
	}

	List<Route> ofColor(int color) {
		return byColor.getOrDefault(color, List.of());
	}

	List<Route> atStation(long stationId) {
		return byStation.getOrDefault(stationId, List.of());
	}
}
