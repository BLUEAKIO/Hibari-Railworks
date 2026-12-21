package dev.hibari.door.lamp;

import mtr.data.Platform;
import mtr.data.RailwayData;
import mtr.data.Siding;
import mtr.data.TrainServer;
import mtr.path.PathData;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** YMTR 3.6.7.1 adapter. All coordinates below are distances along a directed train path. */
public final class YmtrPlatformTrainAdapter {
	private record Run(long platformId, int first, int last, double entry, double exit) { }
	private static final class Plan {
		List<PathData> path;
		int size;
		long fingerprint;
		long generation;
		long topology;
		long refreshAt;
		double previousHead = Double.NaN;
		List<Run> runs = List.of();
	}
	private final Map<Long, Plan> plans = new HashMap<>();
	private long nextGeneration;

	public List<PlatformWarningTracker.Observation> collect(RailwayData railway, Set<Long> watched, long tick) {
		final Map<UUID, Long> platforms = new HashMap<>();
		for (long id : watched) {
			Platform platform = railway.dataCache.platformIdMap.get(id);
			if (platform == null) continue;
			List<BlockPos> ends = platform.getOrderedPositions(BlockPos.ZERO, false);
			platforms.put(PathData.getRailProduct(ends.get(0), ends.get(1)), id);
		}
		long topology = platforms.hashCode();
		final Set<Long> seen = new HashSet<>();
		final List<PlatformWarningTracker.Observation> observations = new ArrayList<>();
		for (Siding siding : railway.sidings) for (TrainServer train : siding.getTrains()) {
			if (!seen.add(train.id) || (!train.getIsOnRoute() && !train.isShunting())
					|| train.path == null || train.path.isEmpty()) continue;
			double head = train.getRailProgress();
			double length = (double) train.trainCars * train.spacing;
			if (!Double.isFinite(head) || length <= 0 || !Float.isFinite(train.getSpeed())) continue;
			// An asynchronously regenerated/unfinished path must not break the server tick.
			try {
				if (!Double.isFinite(train.getDistance(train.path.size() - 1))) continue;
			} catch (IndexOutOfBoundsException unavailableDistances) { plans.remove(train.id); continue; }
			Plan plan = plans.computeIfAbsent(train.id, ignored -> new Plan());
			boolean newPath = plan.path != train.path || plan.size != train.path.size();
			if (newPath || plan.topology != topology || tick >= plan.refreshAt) {
				// Only rebuild path matches periodically; never scan the full path once per door or frame.
				long fingerprint = fingerprint(train);
				if (newPath || plan.fingerprint != fingerprint) plan.generation = ++nextGeneration;
				plan.path = train.path; plan.size = train.path.size(); plan.fingerprint = fingerprint;
				plan.topology = topology; plan.refreshAt = tick + 40;
				plan.runs = runs(train, platforms);
			}
			// YMTR reverses physical direction by appending reversed rails; progress still increases.
			// A backwards jump on an unchanged path is its loop/reset, not a negative train length.
			if (head < plan.previousHead - 1) plan.generation = ++nextGeneration;
			plan.previousHead = head;
			for (Run run : plan.runs) {
				if (head < run.entry - 200 || head - length > run.exit + 200) continue;
				boolean plannedStop = false;
				boolean atStop = false;
				double lastStop = Double.NEGATIVE_INFINITY;
				for (int i = run.first; i <= run.last; i++) {
					PathData segment = train.path.get(i);
					// PathFinder also uses dwellTime=1 for a reversal with no saved platform ID.
					// That is not a scheduled platform stop, including in manual driving.
					if (segment.dwellTime <= 0 || segment.savedRailBaseId != run.platformId || train.isShunting()) continue;
					plannedStop = true; // includes stopWithoutOpeningDoors, independently of door state
					double stop = train.getDistance(i);
					lastStop = stop;
					atStop |= Math.abs(head - stop) <= (train.isCurrentlyManual() ? 1 : 0.05)
							&& (train.isCurrentlyManual() || train.getNextStopId() == run.platformId && train.isAtScheduledStop());
				}
				boolean departed = plannedStop && head > lastStop + 0.05;
				observations.add(new PlatformWarningTracker.Observation(
						new PlatformWarningTracker.Visit(train.id, plan.generation, run.first), run.platformId,
						run.entry, run.exit, head, head - length, train.getSpeed(), plannedStop, atStop, departed));
			}
		}
		plans.keySet().retainAll(seen);
		return observations;
	}

	private static List<Run> runs(TrainServer train, Map<UUID, Long> platforms) {
		List<Run> result = new ArrayList<>();
		for (int i = 0; i < train.path.size(); i++) {
			PathData path = train.path.get(i);
			Long id = platforms.get(path.getRailProduct()); // also matches intermediate savedRailBaseId == 0
			if (id == null) continue;
			double entry = train.getDistance(i - 1), exit = train.getDistance(i);
			if (!Double.isFinite(entry) || !Double.isFinite(exit) || exit <= entry) continue;
			int lastIndex = result.size() - 1;
			if (lastIndex >= 0) {
				Run last = result.get(lastIndex);
				if (last.platformId == id && last.last == i - 1) {
					// A turnback is one visit: departing along the same rail must not begin a passing warning.
					result.set(lastIndex, new Run(id, last.first, i, last.entry, exit));
					continue;
				}
			}
			result.add(new Run(id, i, i, entry, exit));
		}
		return List.copyOf(result);
	}

	private static long fingerprint(TrainServer train) {
		long hash = 1;
		for (int i = 0; i < train.path.size(); i++) {
			PathData segment = train.path.get(i);
			hash = 31 * hash + segment.startingPos.asLong();
			hash = 31 * hash + segment.getEndingPos().asLong();
			hash = 31 * hash + Double.doubleToLongBits(train.getDistance(i));
			hash = 31 * hash + segment.dwellTime;
			hash = 31 * hash + (segment.stopWithoutOpeningDoors ? 1 : 0);
		}
		return hash;
	}

	public void clear() { plans.clear(); }
}
