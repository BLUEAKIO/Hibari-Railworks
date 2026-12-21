package dev.hibari.door.lamp;

import mtr.data.Siding;
import mtr.data.TrainServer;
import mtr.path.PathData;

final class TrainApi {
	private TrainApi() { }

	static Iterable<TrainServer> trains(Siding siding) { return siding.getTrains(); }
	static double distance(TrainServer train, int index) { return train.getDistance(index); }
	static boolean shunting(TrainServer train) { return train.isShunting(); }
	static boolean stopped(TrainServer train, long platform) {
		return train.getNextStopId() == platform && train.isAtScheduledStop();
	}
	static long pathKey(PathData segment) {
		return 31 * segment.getEndingPos().asLong() + (segment.stopWithoutOpeningDoors ? 1 : 0);
	}
}
