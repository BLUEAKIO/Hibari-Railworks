package dev.hibari.door.lamp;

import mtr.data.Siding;
import mtr.data.TrainServer;
import mtr.path.PathData;
import dev.hibari.mixin.mtr.SidingAccessor;
import dev.hibari.mixin.mtr.TrainAccessor;

final class TrainApi {
	private TrainApi() { }

	static Iterable<TrainServer> trains(Siding siding) {
		return ((SidingAccessor) siding).hibarirail$trains();
	}
	static double distance(TrainServer train, int index) {
		// MTR stores the cumulative length at the end of each rail.
		return index < 0 ? 0 : ((TrainAccessor) train).hibarirail$distances().get(index);
	}
	static boolean shunting(TrainServer train) { return false; }
	static boolean stopped(TrainServer train, long platform) {
		// The caller already checked the saved platform ID, dwell and stop position.
		return train.getSpeed() == 0;
	}
	static long pathKey(PathData segment) { return segment.getRailProduct().hashCode(); }
}
