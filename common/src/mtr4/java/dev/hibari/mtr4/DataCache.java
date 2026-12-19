package dev.hibari.mtr4;

import java.util.*;
import net.minecraft.core.BlockPos;
import org.mtr.core.data.ClientData;
import org.mtr.core.data.Position;

/** Project one simulator response, including named stops outside the client's loaded area. */
public final class DataCache {
	public final Map<Long, Station> platformIdToStation = new HashMap<>();
	public final Map<Long, Platform> platformIdMap = new LinkedHashMap<>();
	public final Map<Long, Station> stationIds = new LinkedHashMap<>();
	public final List<Route> routes = new ArrayList<>();
	final Object identity = new Object();
	private final ClientData source;
	private final long created = System.currentTimeMillis();

	public DataCache(ClientData data) {
		source = data;
		for (var s : data.stations) stationIds.put(s.getId(), new Station(s.getId(),s.getName()));
		for (var s : data.stations) {
			var station = stationIds.get(s.getId());
			for (var other : s.connectedStations) {
				var peer = stationIds.get(other.getId());
				if (peer != null) station.connected.add(peer);
			}
		}
		for (var p : data.platforms) {
			platformIdMap.put(p.getId(), new Platform(p));
			if (p.area != null) platformIdToStation.put(p.getId(), stationIds.get(p.area.getId()));
		}
		var seen = new HashSet<Long>();
		for (var r : data.routes) {
			routes.add(new Route(r));
			seen.add(r.getId());
		}
		for (var r : data.simplifiedRoutes) {
			if (seen.add(r.getId())) routes.add(new Route(r));
			for (var p : r.getPlatforms()) {
				if (p.getStationId() != 0) platformIdToStation.putIfAbsent(p.getPlatformId(),
					stationIds.computeIfAbsent(p.getStationId(), id -> new Station(id,p.getStationName())));
			}
		}
	}
	public boolean needsRefresh(long when) { return when < created; }
	public Set<Station> getConnectingStationsIncludingThisOne(Station s) { return s.connected; }
	public String getFormattedRouteDestination(Route route, int index, String fallback) {
		if (index < 0 || index >= route.platformIds.size()) return fallback;
		String value = route.platformIds.get(index).destination;
		if (value != null && !value.isBlank()) return value;
		Station end = platformIdToStation.get(route.platformIds.get(route.platformIds.size()-1).platformId);
		return end == null ? fallback : end.name;
	}
	long nearest(BlockPos pos) {
		var p = new Position(pos.getX(),pos.getY(),pos.getZ());
		double distance = Double.POSITIVE_INFINITY;
		long id = 0;
		for (var platform : platformIdMap.values()) {
			if (!platform.source.closeTo(p,5)) continue;
			double d = platform.source.getApproximateClosestDistance(p,source);
			if (d < distance) { distance = d; id = platform.id; }
		}
		return id;
	}
}
