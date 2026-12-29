package dev.hibari.testing;

import dev.hibari.forge.network.MtrRouteEdits;

import dev.hibari.station.StationCodeEdit;
import dev.hibari.station.StationCodeService;
import dev.hibari.station.StationCodes;
import mtr.data.Route;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

/** Force the Hibari edits to arrive before MTR changes the route in the isolated test world. */
public final class MtrRecolorChecks {
	public static void run(ServerPlayer player, Route route, long station, int otherColor) {
		var queue = new MtrRouteEdits();
		var service = new StationCodeService();
		var codes = StationCodes.get(player.getLevel());
		int original = route.color;
		String line = codes.lineCode(original);
		String number = codes.stationNumber(station, original);
		try {
			route.color = otherColor;
			queue.update(service, player, new StationCodeEdit(false, route.id, original, "QA"));
			queue.updateBatch(service, player, new StationCodeEdit.Batch(route.id, original, Map.of(station, "42")));
			queue.flush();
			if (!codes.lineCode(original).equals(line) || !codes.stationNumber(station, original).equals(number))
				throw new AssertionError("Saved before MTR confirmed the new color");
			route.color = original;
			queue.flush();
			if (!codes.lineCode(original).equals("QA") || !codes.stationNumber(station, original).equals("42"))
				throw new AssertionError("Lost edits that arrived before MTR recoloring");
		} finally {
			route.color = original;
			codes.setLineCode(original, line);
			codes.setStationNumber(station, original, number);
		}
	}
}
