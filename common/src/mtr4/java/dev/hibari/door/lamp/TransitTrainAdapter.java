package dev.hibari.door.lamp;

import org.mtr.core.data.PathData;
import org.mtr.core.data.Position;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TransitTrainAdapter {
	private record Rail(Position first, Position second) { }
	private final Map<Rail, Long> platforms = new HashMap<>();
	private final PlatformWarningTracker tracker = new PlatformWarningTracker();
	private final List<PlatformWarningTracker.Observation> observations = new ArrayList<>();

	public void clearPlatforms() { platforms.clear(); }

	public void platform(long id, Position start, Position end) {
		platforms.put(start.compareTo(end) <= 0 ? new Rail(start, end) : new Rail(end, start), id);
	}

	public void observe(long trainId, long departure, double head, double length, double metersPerMillisecond,
			boolean manual, List<PathData> path) {
		if (!Double.isFinite(head) || !Double.isFinite(length) || length <= 0 || !Double.isFinite(metersPerMillisecond)) return;
		double tail = head - length;
		double speed = metersPerMillisecond * 50;
		for (int index = 0; index < path.size(); index++) {
			PathData segment = path.get(index);
			double entry = segment.getStartDistance();
			if (!Double.isFinite(entry) || entry > head + 200) continue;
			Long platformId = platformId(segment);
			if (platformId == null) continue;
			double stop = Double.NEGATIVE_INFINITY;
			while (true) {
				if (segment.getDwellTime() > 0 && segment.getSavedRailBaseId() == platformId) stop = segment.getEndDistance();
				if (index + 1 >= path.size() || !platformId.equals(platformId(path.get(index + 1)))) break;
				segment = path.get(++index);
			}
			double exit = segment.getEndDistance();
			if (!Double.isFinite(exit) || exit <= entry || tail > exit + 200) continue;
			boolean planned = Double.isFinite(stop);
			boolean stopped = planned && Math.abs(head - stop) <= (manual ? 1 : 0.05);
			boolean departed = planned && head > stop + 0.05;
			var visit = new PlatformWarningTracker.Visit(trainId, 31 * departure + platformId, Double.hashCode(entry));
			observations.add(new PlatformWarningTracker.Observation(visit, platformId, entry, exit, head, tail, speed, planned, stopped, departed));
		}
	}

	private Long platformId(PathData segment) {
		return platforms.get(new Rail(segment.getOrderedPosition1(), segment.getOrderedPosition2()));
	}

	public Map<Long, Integer> update(long tick) {
		var warnings = tracker.update(observations, tick);
		observations.clear();
		return warnings;
	}

	public void clear() {
		platforms.clear();
		observations.clear();
		tracker.clear();
	}
}
