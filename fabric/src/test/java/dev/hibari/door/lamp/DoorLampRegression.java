package dev.hibari.door.lamp;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

import static dev.hibari.door.lamp.DoorLampRules.*;

/** Timed scenarios rather than copies of the detector's implementation. Runs in the normal build. */
public final class DoorLampRegression {
	private static int assertions;
	private static final ResourceLocation DIMENSION = new ResourceLocation("minecraft", "overworld");
	private static final BlockPos ANCHOR = new BlockPos(0, 80, 0);
	private DoorLampRegression() { }

	public static void run() {
		DoorSettingsRegression.run();
		eligibilityAndDisplay(); stoppingAndDeparture(); passingAndReverse(); multiTrainAndLifecycle(); packetsAndCache();
		System.out.println("Hoshino lamp regressions passed: " + assertions + " assertions");
	}

	private static void eligibilityAndDisplay() {
		check(eligibility(false, true, true) == Eligibility.UNKNOWN, "incomplete group takes precedence");
		check(eligibility(true, true, true) == Eligibility.LOCKED, "lock overrides redstone");
		check(eligibility(true, false, true) == Eligibility.REDSTONE, "removing only lock still excludes group");
		check(eligibility(true, true, false) == Eligibility.LOCKED, "removing only power still excludes group");
		check(eligibility(true, false, false) == Eligibility.ELIGIBLE, "both exclusions removed");
		for (Eligibility excluded : List.of(Eligibility.UNKNOWN, Eligibility.REDSTONE, Eligibility.LOCKED)) {
			check(meaning(excluded, PASSING, 0, 0) == Meaning.OFF, "excluded closed pair ignores station");
			check(meaning(excluded, PASSING, 1, 1) == Meaning.OPEN, "excluded open pair keeps actual display");
			check(meaning(excluded, PASSING, 0.4F, 0) == Meaning.MOVING, "moving leaf controls whole pair");
		}
		check(meaning(Eligibility.ELIGIBLE, PASSING, 0, 0) == Meaning.TRAIN_WARNING, "closed eligible pair joins warning");
		check(meaning(Eligibility.ELIGIBLE, 0, 0.5F, 0.5F) == Meaning.MOVING, "closing animation still flashes");
		check(meaning(Eligibility.REDSTONE, APPROACH, 31.9F / 32, 31.9F / 32) == Meaning.OPEN, "YMTR settled open animation is steady");
		check(meaning(Eligibility.REDSTONE, APPROACH, 31.9F / 32, 0.98F) == Meaning.MOVING, "both leaves must finish opening");
		for (Meaning meaning : Meaning.values()) check(hoshino(meaning).colour() == Colour.YELLOW, "no active green mapping");
		check(hoshino(Meaning.TRAIN_WARNING).lit(9) && !hoshino(Meaning.TRAIN_WARNING).lit(10), "10 on and 10 off");
		check(hoshino(Meaning.TRAIN_WARNING).lit(20), "warning repeats in server ticks");
		check(!hoshino(meaning(Eligibility.ELIGIBLE, PASSING, 0, 0)).lit(15), "rejoining keeps current off phase");
		check(approachDistance(0.1) == 50 && approachDistance(5) == 200, "bounded warning distance");
	}

	private static void stoppingAndDeparture() {
		PlatformWarningTracker tracker = new PlatformWarningTracker();
		check(flags(tracker, observation(1, 1, 0, 40, 0.5, true, false, false), 0) == 0, "outside approach");
		check(flags(tracker, observation(1, 1, 0, 60, 0.5, true, false, false), 2) == APPROACH, "enter warning range");
		check(flags(tracker, observation(1, 1, 0, 60, 0.001, true, false, false), 4) == APPROACH, "deceleration does not unlatch");
		check(flags(tracker, observation(1, 1, 0, 180, 0, true, false, false), 6) == APPROACH, "signal stop is not arrival");
		for (long tick : List.of(8L, 10L)) check(flags(tracker, observation(1, 1, 0, 200, 0, true, true, false), tick) == APPROACH, "stop confirmation debounce");
		check(flags(tracker, observation(1, 1, 0, 200, 0, true, true, false), 12) == 0, "confirmed scheduled stop clears warning");
		check(flags(tracker, observation(1, 1, 0, 210, 0.5, true, false, true), 14) == 0, "departure cannot restart consumed visit");
		var shortStop = new PlatformWarningTracker();
		check(flags(shortStop, observation(1, 1, 0, 180, 0.5, true, false, false), 0) == APPROACH, "short dwell approach");
		check(flags(shortStop, observation(1, 1, 0, 210, 0.5, true, false, true), 2) == 0, "departure between samples ends approach");
		// Same stop result with doors kept shut: the train classifier never depends on door-open state.
		check(meaning(Eligibility.ELIGIBLE, 0, 0, 0) == Meaning.OFF, "stop without opening leaves lamps off");
		check(flags(new PlatformWarningTracker(), observation(1, 1, 0, 220, 0.5, true, false, true), 0) == 0, "late join on a departing scheduled train");
		check(flags(tracker, observation(1, 2, 0, 60, 0.5, true, false, false), 16) == APPROACH, "next loop generation can warn again");
	}

	private static void passingAndReverse() {
		PlatformWarningTracker tracker = new PlatformWarningTracker();
		check(flags(tracker, observation(2, 1, 0, 60, 1, false, false, false), 0) == PASSING, "passing approach");
		check(flags(tracker, observation(2, 1, 0, 210, 1, false, false, false), 2) == PASSING, "head clear but tail on platform");
		check(flags(tracker, observation(2, 1, 0, 210, 0, false, true, false), 4) == PASSING, "emergency stop never completes a passing visit");
		check(flags(tracker, observation(2, 1, 0, 282, 1, false, false, false), 6) == PASSING, "clearance margin includes equality");
		for (long tick : List.of(8L, 10L)) check(flags(tracker, observation(2, 1, 0, 283, 1, false, false, false), tick) == PASSING, "tail clear confirmation");
		check(flags(tracker, observation(2, 1, 0, 285, 1, false, false, false), 12) == 0, "entire 80-block train cleared");
		tracker.clear();
		flags(tracker, observation(2, 3, 0, 140, 0, false, false, false), 0);
		for (long tick : List.of(2L, 4L)) check(flags(tracker, observation(2, 3, 0, 97, -0.5, false, false, false), tick) == PASSING, "reverse withdrawal confirmation");
		check(flags(tracker, observation(2, 3, 0, 97, -0.5, false, false, false), 6) == 0, "withdrawn whole train clears from entry end");
	}

	private static void multiTrainAndLifecycle() {
		PlatformWarningTracker tracker = new PlatformWarningTracker();
		var stopping = observation(1, 1, 0, 200, 0, true, true, false);
		var passing = observation(2, 1, 0, 170, 0, false, false, false);
		check(tracker.update(List.of(stopping, passing), 0).get(9L) == (APPROACH | PASSING), "union of train types");
		check(tracker.update(List.of(stopping, passing), 4).get(9L) == PASSING, "one stop cannot clear another passing train");
		check(tracker.update(List.of(), 6).isEmpty(), "deleted or rerouted train is removed");
		check(tracker.update(List.of(observation(2, 1, 1, 60, 1, false, false, false)), 8).get(9L) == PASSING, "later physical rail occurrence is a new visit");
	}

	private static void packetsAndCache() {
		var group = new DoorLampPackets.Group(ANCHOR, 9, Eligibility.ELIGIBLE);
		var snapshot = snapshot(1, group, PASSING);
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		try { snapshot.write(buffer); check(DoorLampPackets.Snapshot.read(buffer).equals(snapshot), "snapshot wire roundtrip"); } finally { buffer.release(); }
		for (int count : new int[] {-1, 65, Integer.MAX_VALUE}) {
			buffer = new FriendlyByteBuf(Unpooled.buffer());
			try {
				buffer.writeResourceLocation(DIMENSION); buffer.writeVarInt(count);
				try { DoorLampPackets.Query.read(buffer); throw new AssertionError("unbounded query accepted"); }
				catch (DecoderException expected) { assertions++; }
			} finally { buffer.release(); }
		}
		DoorLampClientCache cache = new DoorLampClientCache();
		Object world = new Object(); cache.world(world, DIMENSION); cache.touch(ANCHOR); cache.receive(snapshot);
		check(cache.meaning(ANCHOR, 0, 0) == Meaning.TRAIN_WARNING, "late joining receives current warning");
		cache.receive(snapshot(2, new DoorLampPackets.Group(ANCHOR, 9, Eligibility.LOCKED), PASSING));
		cache.receive(snapshot);
		check(cache.meaning(ANCHOR, 0, 0) == Meaning.OFF, "old revision cannot undo group exclusion");
		cache.receive(snapshot(3, group, PASSING));
		cache.receive(new DoorLampPackets.Snapshot(DIMENSION, 4, 22, List.of(), List.of(new DoorLampPackets.Platform(9, PASSING))));
		check(cache.meaning(ANCHOR, 0, 0) == Meaning.OFF, "removed group cannot inherit platform warning");
		cache.receive(snapshot(5, group, PASSING));
		cache.receive(new DoorLampPackets.Snapshot(DIMENSION, 6, 24, List.of(group), List.of()));
		check(cache.meaning(ANCHOR, 0, 0) == Meaning.OFF, "missing platform clears old warning");
		cache.receive(snapshot(7, group, PASSING));
		for (int i = 0; i < 61; i++) { cache.touch(ANCHOR); cache.tick(); }
		check(cache.meaning(ANCHOR, 0, 0) == Meaning.OFF, "lost heartbeat falls back without warning");
		cache.world(new Object(), DIMENSION); cache.touch(ANCHOR);
		check(cache.meaning(ANCHOR, 0, 0) == Meaning.OFF, "same-dimension world replacement clears cache");
		cache.receive(new DoorLampPackets.Snapshot(new ResourceLocation("minecraft", "the_nether"), 99, 0, List.of(group), List.of(new DoorLampPackets.Platform(9, PASSING))));
		check(cache.meaning(ANCHOR, 0, 0) == Meaning.OFF, "different dimension snapshot rejected");
		cache.clear(); cache.world(world, DIMENSION);
		for (int i = 0; i < 1000; i++) cache.touch(new BlockPos(i, 80, 0));
		int requested = 0;
		for (int i = 0; i < 20; i++) {
			var query = cache.query();
			if (query != null) { check(query.anchors().size() <= 64, "bounded client batches"); requested += query.anchors().size(); }
			cache.tick();
		}
		check(requested == 256, "bounded subscriptions and no query flood");
	}

	private static DoorLampPackets.Snapshot snapshot(long revision, DoorLampPackets.Group group, int warnings) {
		return new DoorLampPackets.Snapshot(DIMENSION, revision, 20, List.of(group), List.of(new DoorLampPackets.Platform(9, warnings)));
	}
	private static PlatformWarningTracker.Observation observation(long train, long generation, int occurrence, double head,
			double speed, boolean planned, boolean stopped, boolean departed) {
		return new PlatformWarningTracker.Observation(new PlatformWarningTracker.Visit(train, generation, occurrence),
				9, 100, 200, head, head - 80, speed, planned, stopped, departed);
	}
	private static int flags(PlatformWarningTracker tracker, PlatformWarningTracker.Observation observation, long tick) {
		Map<Long, Integer> warnings = tracker.update(List.of(observation), tick);
		return warnings.getOrDefault(9L, 0);
	}
	private static void check(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
}
