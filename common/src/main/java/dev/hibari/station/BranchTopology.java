package dev.hibari.station;

import mtr.data.Route;
import mtr.data.Station;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.LongPredicate;

/** The editor, server and signs must agree on the same fork in both travel directions. */
public final class BranchTopology {
	private BranchTopology() { }

	// The sorted pair is independent of route IDs, direction and the screen's arrow.
	public record Key(int color, long junction, long sharedNeighbor, long low, long high) {
		public boolean valid() {
			return low < high && junction != sharedNeighbor && !contains(junction) && !contains(sharedNeighbor);
		}

		public boolean contains(long station) { return station == low || station == high; }
	}

	public record Arm(Route route, long neighbor, long terminal, int length) { }

	public record Fork(Key key, Arm current, Arm other, int shared, boolean commonAtEnd, boolean editable) {
		public Arm main(Long preference) {
			if (editable && preference != null && key.contains(preference)) {
				return current.neighbor == preference ? current : other;
			}
			return preferAsMain(current.length, current.route.id, other.length, other.route.id) ? current : other;
		}
	}

	public static boolean preferAsMain(int stops, long id, int otherStops, long otherId) {
		return stops == otherStops ? id < otherId : stops > otherStops;
	}

	public static List<Long> stationIds(Route route, Map<Long, Station> stations) {
		List<Long> ids = new ArrayList<>();
		for (var platform : route.platformIds) {
			Station station = stations.get(platform.platformId);
			if (station != null && (ids.isEmpty() || ids.get(ids.size() - 1) != station.id)) ids.add(station.id);
		}
		return ids;
	}

	/** Preserve automatic rendering for ambiguous matches, but don't offer a two-way override. */
	public static Fork find(Route route, Collection<Route> routes, Map<Long, Station> stations, boolean mirrored) {
		return find(route, routes, stations, mirrored, id -> false);
	}

	public static Fork find(Route route, Collection<Route> routes, Map<Long, Station> stations, boolean mirrored,
			LongPredicate express) {
		if (!visible(route) || express.test(route.id)) return null;
		List<Long> current = stationIds(route, stations);
		if (current.size() < 3) return null;
		Fork best = null;
		boolean ambiguous = false;
		List<List<Long>> paths = new ArrayList<>();
		for (Route candidate : routes) {
			if (candidate.id == route.id || candidate.color != route.color || !visible(candidate) || express.test(candidate.id)) continue;
			List<Long> other = stationIds(candidate, stations);
			paths.add(other);
			for (int side = 0; side < 2; side++) {
				boolean atEnd = side == 0 ? !mirrored : mirrored;
				Fork fork = match(route, current, candidate, other, atEnd);
				if (fork == null) continue;
				if (best != null && !best.key.equals(fork.key)) ambiguous = true;
				if (best == null || better(fork, best, mirrored)) best = fork;
			}
		}
		if (best == null) return null;
		Key key = best.key;
		// A third arm can also appear only in the opposite direction or on a shorter service.
		if (!ambiguous && key.valid() && paths.stream().noneMatch(path -> thirdArm(path, key))) return best;
		return new Fork(key, best.current, best.other, best.shared, best.commonAtEnd, false);
	}

	private static boolean visible(Route route) {
		return !route.isHidden && route.circularState == Route.CircularState.NONE;
	}

	private static boolean thirdArm(List<Long> path, Key key) {
		for (int i = 1; i + 1 < path.size(); i++) {
			if (path.get(i) != key.junction) continue;
			long before = path.get(i - 1), after = path.get(i + 1);
			if (before == key.sharedNeighbor && !key.contains(after)
					|| after == key.sharedNeighbor && !key.contains(before)) return true;
		}
		return false;
	}

	private static boolean better(Fork next, Fork best, boolean mirrored) {
		if (next.commonAtEnd != best.commonAtEnd) return next.commonAtEnd != mirrored;
		if (next.shared != best.shared) return next.shared > best.shared;
		return next.other.route.id < best.other.route.id;
	}

	private static Fork match(Route a, List<Long> first, Route b, List<Long> second, boolean atEnd) {
		int limit = Math.min(first.size(), second.size());
		int n = 0;
		while (n < limit && station(first, n, atEnd) == station(second, n, atEnd)) n++;
		if (n < 2 || n == limit) return null;
		// A short turn has no second arm; a skip-stop or rejoining service still shares stops.
		List<Long> armA = unique(first, n, atEnd), armB = unique(second, n, atEnd);
		if (!Collections.disjoint(new HashSet<>(armA), armB)) return null;
		long nextA = station(first, n, atEnd), nextB = station(second, n, atEnd);
		Key key = new Key(a.color, station(first, n - 1, atEnd), station(first, n - 2, atEnd),
				Math.min(nextA, nextB), Math.max(nextA, nextB));
		return new Fork(key, new Arm(a, nextA, station(first, 0, !atEnd), armA.size()),
				new Arm(b, nextB, station(second, 0, !atEnd), armB.size()), n, atEnd, true);
	}

	private static List<Long> unique(List<Long> path, int shared, boolean atEnd) {
		return atEnd ? path.subList(0, path.size() - shared) : path.subList(shared, path.size());
	}

	private static long station(List<Long> path, int offset, boolean atEnd) {
		return path.get(atEnd ? path.size() - 1 - offset : offset);
	}
}
