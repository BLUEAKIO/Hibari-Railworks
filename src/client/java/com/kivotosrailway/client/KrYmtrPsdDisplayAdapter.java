package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdDisplayData;
import com.kivotosrailway.KrPsdDisplayStyle;
import com.kivotosrailway.KrPsdServiceResolver;
import mtr.client.ClientData;
import mtr.data.Platform;
import mtr.data.Route;
import mtr.data.Station;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

/** Converts YMTR client route/cache data into KR-owned immutable display values. */
final class KrYmtrPsdDisplayAdapter implements KrPsdDisplaySource {
	private static final Map<RouteKey, KrPsdDisplaySnapshot.RouteView> ROUTE_CACHE = new HashMap<>();
	private static long cacheUntil;
	private record RouteKey(long routeId, long platformId) {
	}

	KrYmtrPsdDisplayAdapter() {
	}

	@Override
	public boolean needsRefresh(long lastRefreshTime) {
		return ClientData.DATA_CACHE.needsRefresh(lastRefreshTime);
	}

	@Override
	public KrPsdDisplaySnapshot read(KrPsdDisplayStyle style, long platformId, Direction front, BlockPos displayPos) {
		final Platform platform = ClientData.DATA_CACHE.platformIdMap.get(platformId);
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		final KrPsdDisplayData.Config selectedConfig = KrPsdDisplaySelection.config(style, platformId, front, displayPos);
		final KrPsdDisplayData.Config config = selectedConfig == null ? KrPsdDisplayData.AUTO : selectedConfig;
		final List<Route> sourceRoutes = ClientData.ROUTES.stream().filter(route -> !route.isHidden).toList();
		final List<Route> selected;
		if (config != null && config.manual()) {
			selected = KrPsdDisplaySelection.manualRoutes(style, platformId, front, displayPos);
		} else {
			final int minimumStops = style == KrPsdDisplayStyle.LANZHOU ? 1 : 2;
			selected = sourceRoutes.stream().filter(route -> route.containsPlatformId(platformId)
					&& route.platformIds.size() >= minimumStops)
					.sorted(Comparator.<Route, Boolean>comparing(route -> route.getPlatformIdIndex(platformId)
							>= route.platformIds.size() - 1).thenComparingLong(route -> route.id))
					.toList();
		}
		return new KrPsdDisplaySnapshot(platformId, platform == null ? "" : platform.name,
				station == null ? -1 : station.id, station == null ? "" : station.name, config,
				selected.stream().map(route -> convert(route, platformId)).toList(), List.of());
	}

	/** Transfers are only needed when a Lanzhou diagram is rebuilt, not every rendered frame. */
	@Override
	public KrPsdDisplaySnapshot withAllRoutes(KrPsdDisplaySnapshot display) {
		return new KrPsdDisplaySnapshot(display.platformId(), display.platformName(), display.stationId(),
				display.stationName(), display.config(), display.routes(), ClientData.ROUTES.stream()
						.filter(route -> !route.isHidden).map(route -> convert(route, display.platformId())).toList());
	}

	/** Preview and legacy PSD callers already have their selected YMTR routes. */
	static KrPsdDisplaySnapshot fromRoutes(long platformId, List<Route> routes, KrPsdDisplayData.Config config) {
		final Platform platform = ClientData.DATA_CACHE.platformIdMap.get(platformId);
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		return new KrPsdDisplaySnapshot(platformId, platform == null ? "" : platform.name,
				station == null ? -1 : station.id, station == null ? "" : station.name, config,
				routes.stream().map(route -> convert(route, platformId)).toList(), List.of());
	}

	private static KrPsdDisplaySnapshot.RouteView convert(Route route, long platformId) {
		final long now = System.currentTimeMillis();
		if (now >= cacheUntil || ClientData.DATA_CACHE.needsRefresh(cacheUntil - 250)) {
			ROUTE_CACHE.clear();
			cacheUntil = now + 250;
		}
		final RouteKey key = new RouteKey(route.id, platformId);
		final KrPsdDisplaySnapshot.RouteView cached = ROUTE_CACHE.get(key);
		if (cached != null) return cached;
		final KrPsdDisplaySnapshot.RouteView converted = convertUncached(route, platformId);
		ROUTE_CACHE.put(key, converted);
		return converted;
	}

	private static KrPsdDisplaySnapshot.RouteView convertUncached(Route route, long platformId) {
		final int platformIndex = route.getPlatformIdIndex(platformId);
		final int boardingIndex = KrPsdServiceResolver.boardingIndex(route, platformId, ClientData.DATA_CACHE);
		final List<KrPsdDisplaySnapshot.Stop> stops = new ArrayList<>();
		final List<String> destinations = new ArrayList<>();
		final List<Integer> previous = new ArrayList<>();
		final List<Integer> next = new ArrayList<>();
		for (int i = 0; i < route.platformIds.size(); i++) {
			final long stopPlatformId = route.platformIds.get(i).platformId;
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(stopPlatformId);
			stops.add(new KrPsdDisplaySnapshot.Stop(stopPlatformId, station == null ? -1 : station.id,
					station == null ? "" : station.name,
					station == null ? "" : KrStationCodeClient.stationNumber(station.id, route.id, route.color)));
			final String destination = i == platformIndex || i == boardingIndex
					? ClientData.DATA_CACHE.getFormattedRouteDestination(route, i, "") : "";
			destinations.add(destination == null ? "" : destination);
			previous.add(KrPsdServiceResolver.previousBoardingIndex(route, i, ClientData.DATA_CACHE));
			next.add(KrPsdServiceResolver.nextBoardingIndex(route, i, ClientData.DATA_CACHE));
		}
		return new KrPsdDisplaySnapshot.RouteView(route.id, KrLineIdentity.displayName(route), route.name,
				KrStationCodeClient.routeServiceName(route.id),
				route.color, lineNumber(route), stops, destinations, platformIndex,
				boardingIndex, previous, next);
	}

	private static String lineNumber(Route route) {
		final String official = KrStationCodeClient.lineCode(route.id, route.color);
		if (!official.isBlank()) return official;
		if (!KrStationCodeClient.importMtrLineInfo()) return "";
		if (route.lightRailRouteNumber != null && !route.lightRailRouteNumber.isBlank())
			return route.lightRailRouteNumber.trim();
		final java.util.regex.Matcher matcher = java.util.regex.Pattern
				.compile("(?<!\\d)(\\d{1,3})号线|(?:^|\\|)\\s*(\\d{1,3})\\b").matcher(route.name);
		return matcher.find() ? matcher.group(1) == null ? matcher.group(2) : matcher.group(1) : "";
	}
}
