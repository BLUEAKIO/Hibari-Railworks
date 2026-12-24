package dev.hibari.door.lamp;

import org.mtr.core.data.PathData;
import org.mtr.core.data.Position;
import org.mtr.core.tool.Angle;

import java.util.List;
import java.util.Map;

public final class TransitTrainRegression {
	private static final Position START = new Position(0, 63, -70);
	private static final Position END = new Position(0, 63, 30);
	private static final long PLATFORM = 71;
	private static final List<PathData> STOP = List.of(segment(START, END, 300, PLATFORM, 6000));
	private static final List<PathData> PASS = List.of(segment(END, START, 300, 0, 0));

	private TransitTrainRegression() { }

	private static PathData segment(Position start, Position end, double entry, long id, long dwell) {
		return new PathData(null, id, dwell, 0, entry, entry + 100, start, Angle.S, end, Angle.N);
	}

	private static void check(TransitTrainAdapter trains, long tick, int flags) {
		var actual = trains.update(tick);
		if (!actual.equals(flags == 0 ? Map.of() : Map.of(PLATFORM, flags))) {
			throw new AssertionError("Wrong MTR 4 platform warning at tick " + tick + ": " + actual);
		}
	}

	public static void run() {
		var trains = new TransitTrainAdapter();
		trains.platform(PLATFORM, END, START);
		trains.observe(1, 0, 199, 80, 0.02, false, STOP);
		check(trains, 0, 0);
		trains.observe(1, 0, 200, 80, 0.02, false, STOP);
		check(trains, 2, DoorLampRules.APPROACH);
		trains.observe(1, 0, 400, 80, 0, false, STOP);
		check(trains, 4, DoorLampRules.APPROACH);
		trains.observe(1, 0, 400, 80, 0, false, STOP);
		check(trains, 8, 0);
		trains.observe(1, 0, 410, 80, 0.01, false, STOP);
		check(trains, 10, 0);
		trains.observe(2, 0, 350, 80, 0, false, PASS);
		check(trains, 12, DoorLampRules.PASSING);
		trains.observe(2, 0, 470, 80, 0.03, false, PASS);
		check(trains, 18, DoorLampRules.PASSING);
		trains.observe(2, 0, 483, 80, 0.03, false, PASS);
		check(trains, 20, DoorLampRules.PASSING);
		trains.observe(2, 0, 490, 80, 0.03, false, PASS);
		check(trains, 24, 0);
		trains.observe(3, 0, 320, 80, 0.02, false, List.of(segment(START, new Position(2, 63, 30), 300, 0, 0)));
		check(trains, 26, 0);
		trains.observe(4, 0, 430, 80, 0.01, false, List.of(STOP.get(0), segment(END, START, 400, 0, 0)));
		check(trains, 28, 0);
		trains.observe(5, 0, 320, 80, 0.01, false, PASS);
		trains.observe(1, 1, 320, 80, 0.01, false, STOP);
		check(trains, 30, DoorLampRules.APPROACH | DoorLampRules.PASSING);
		check(trains, 32, 0);
		trains.clear();
		trains.observe(1, 1, 320, 80, 0.01, false, STOP);
		check(trains, 34, 0);
		System.out.println("MTR 4 warning profiles and paths: approach, dwell, departure, passing, clearance, turnback and adjacent rails OK");
	}
}
