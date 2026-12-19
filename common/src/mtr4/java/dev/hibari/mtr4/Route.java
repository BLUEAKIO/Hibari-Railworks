package dev.hibari.mtr4;

import java.util.ArrayList;
import java.util.List;
import org.mtr.core.data.SimplifiedRoute;

public final class Route {
	public final long id;
	public int color;
	public String name, lightRailRouteNumber;
	public boolean isHidden;
	public final org.mtr.core.data.Route.CircularState circularState;
	public final List<RoutePlatform> platformIds = new ArrayList<>();

	public Route(long id) {
		this.id = id;
		name = lightRailRouteNumber = "";
		circularState = org.mtr.core.data.Route.CircularState.NONE;
	}

	public Route(org.mtr.core.data.Route route) {
		id = route.getId(); color = route.getColor(); name = route.getName();
		isHidden = route.getHidden(); lightRailRouteNumber = route.getRouteNumber();
		circularState = route.getCircularState();
		int index = 0;
		for (var stop : route.getRoutePlatforms()) {
			if (stop.platform != null) platformIds.add(new RoutePlatform(stop.platform.getId(), route.getDestination(index)));
			index++;
		}
	}

	Route(SimplifiedRoute route) {
		id = route.getId(); color = route.getColor(); name = route.getName();
		isHidden = false; lightRailRouteNumber = "";
		circularState = route.getCircularState();
		for (var stop : route.getPlatforms()) platformIds.add(new RoutePlatform(stop.getPlatformId(), stop.getDestination()));
	}
	public boolean containsPlatformId(long id) { return getPlatformIdIndex(id) >= 0; }
	public int getPlatformIdIndex(long id) {
		for (int i=0; i<platformIds.size(); i++) if (platformIds.get(i).platformId == id) return i;
		return -1;
	}
	public static final class RoutePlatform {
		public final long platformId;
		final String destination;
		public RoutePlatform(long id, String destination) { platformId = id; this.destination = destination; }
	}
}
