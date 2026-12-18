package dev.hibari.client.render;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.station.StationCodes;
import mtr.data.Route;
import mtr.data.Station;
import mtr.data.TransportMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Check Tokyu transfers with YMTR route objects without starting a world. */
public final class PsdRouteIndexRegression {
	private PsdRouteIndexRegression() { }

	public static void run() {
		Station stop = new Station(101), connected = new Station(102), other = new Station(103);
		var services = new ArrayList<Route>();
		String[] names = {"1号线", "02", "市区线|Line 3||快车", "广州地铁4号线", "S1", "机场2号航站楼||5", "6号线支线", "環線"};
		for (int i = 0; i < names.length; i++) {
			Route service = route(i + 1, i + 1, i == 3 ? 2 : 1, 3);
			service.name = names[i];
			services.add(service);
		}
		Route reverse = route(20, 8, 3, 2, 1);
		reverse.name = "8號線";
		services.add(reverse);
		Route hidden = route(21, 9, 1, 2);
		hidden.isHidden = true;
		services.add(hidden);
		var index = new PsdRouteIndex(services, Map.of(1L, stop, 2L, connected, 3L, other));
		var stations = Set.of(connected, stop);
		var data = new StationCodes();
		data.setLineCode(2, "S1");
		StationCodeClient.apply(data.displaySnapshot());
		var transfers = TokyuPsdTopRenderer.transfersAt(index, stations, 1);
		check(transfers.stream().map(TokyuPsdTextureCache.Transfer::color).toList().equals(List.of(2, 3, 4, 5, 6, 7, 8)),
				"Tokyu connected station, direction deduplication, hidden and current lines");
		check(transfers.stream().map(TokyuPsdTextureCache.Transfer::code).toList().equals(List.of("S1", "3", "4", "", "", "", "8")),
				"Tokyu numeric names, explicit override and distinct empty markers");
		check(StationCodeClient.lineCode(3).isEmpty(), "Tokyu inferred code leaked into other signs");
		data.setLineCode(2, "");
		data.setLineCode(5, "EXP");
		StationCodeClient.apply(data.displaySnapshot());
		var updated = TokyuPsdTopRenderer.transfersAt(index, stations, 1);
		check(updated.get(0).code().equals("02") && updated.get(3).code().equals("EXP"), "Tokyu edit and removal");
		StationCodeClient.apply(null);
		System.out.println("Tokyu transfer markers: connected stations, filtering, line codes and edits passed");
	}

	private static Route route(long id, int color, long... platforms) {
		Route route = new Route(id, TransportMode.TRAIN);
		route.color = color;
		for (long platform : platforms) route.platformIds.add(new Route.RoutePlatform(platform));
		return route;
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
