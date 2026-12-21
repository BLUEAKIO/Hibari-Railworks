package dev.hibari.door.lamp;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A visit is consumed once, even while the same train is still departing over the platform rail. */
public final class PlatformWarningTracker {
	public record Visit(long trainId, long generation, int occurrence) { }
	public record Observation(Visit visit, long platformId, double entry, double exit,
			double head, double tail, double speed, boolean plannedStop, boolean stoppedAtPlatform, boolean alreadyDeparted) { }
	private static final class State {
		boolean triggered;
		boolean consumed;
		long stoppedSince = Long.MIN_VALUE;
		long clearSince = Long.MIN_VALUE;
	}
	private final Map<Visit, State> visits = new HashMap<>();

	public Map<Long, Integer> update(List<Observation> observations, long tick) {
		final Set<Visit> seen = new HashSet<>();
		final Map<Long, Integer> warnings = new HashMap<>();
		for (Observation observation : observations) {
			seen.add(observation.visit());
			State state = visits.computeIfAbsent(observation.visit(), ignored -> {
				State initial = new State();
				// A first snapshot taken after a scheduled departure must not replay its approach.
				initial.consumed = observation.alreadyDeparted();
				return initial;
			});
			if (state.consumed) continue;
			boolean stopped = observation.plannedStop() && observation.stoppedAtPlatform()
					&& Math.abs(observation.speed()) <= DoorLampRules.STOP_SPEED;
			if (stopped) {
				if (state.stoppedSince == Long.MIN_VALUE) state.stoppedSince = tick;
				if (tick - state.stoppedSince >= DoorLampRules.CONFIRM_TICKS) state.consumed = true;
			} else state.stoppedSince = Long.MIN_VALUE;
			boolean clear = observation.tail() > observation.exit() + DoorLampRules.CLEARANCE
					|| observation.head() < observation.entry() - DoorLampRules.CLEARANCE;
			// Before the first entry, being on the approach is not a completed passage.
			if (state.triggered && clear && (observation.tail() > observation.exit() + DoorLampRules.CLEARANCE
					|| observation.speed() < 0)) {
				if (state.clearSince == Long.MIN_VALUE) state.clearSince = tick;
				if (tick - state.clearSince >= DoorLampRules.CONFIRM_TICKS) state.consumed = true;
			} else state.clearSince = Long.MIN_VALUE;
			if (state.consumed) continue;
			if (!state.triggered && observation.head() >= observation.entry() - DoorLampRules.approachDistance(observation.speed())
					&& observation.tail() <= observation.exit() + DoorLampRules.CLEARANCE) state.triggered = true;
			if (state.triggered) warnings.merge(observation.platformId(),
					observation.plannedStop() ? DoorLampRules.APPROACH : DoorLampRules.PASSING, (a, b) -> a | b);
		}
		visits.keySet().retainAll(seen); // deleted trains, reroutes and previous loop generations
		return Map.copyOf(warnings);
	}

	public void clear() { visits.clear(); }
}
