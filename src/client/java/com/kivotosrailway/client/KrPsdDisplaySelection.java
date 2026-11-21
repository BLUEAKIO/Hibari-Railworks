package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdDisplayData;
import com.kivotosrailway.KrPsdDisplayStyle;
import com.kivotosrailway.KrPsdServiceResolver;
import com.kivotosrailway.KrPsdServiceResolver.ResolvedService;
import mtr.client.ClientData;
import mtr.data.Route;
import mtr.data.Station;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import java.util.List;

/** Resolves the saved service whitelist for a style and platform face. */
final class KrPsdDisplaySelection {
	private KrPsdDisplaySelection() {
	}

	static List<Route> manualRoutes(KrPsdDisplayStyle style, long platformId, Direction front) {
		return manualRoutes(style, platformId, front, null);
	}

	static List<Route> manualRoutes(KrPsdDisplayStyle style, long platformId, Direction front, BlockPos displayPos) {
		final KrPsdDisplayData.Config config = config(style, platformId, front, displayPos);
		if (config == null || !config.manual()) return null;
		return config.routeIds().stream().filter(id -> config.meta(id).enabled())
				.map(ClientData.DATA_CACHE.routeIdMap::get)
				.filter(route -> route != null && KrPsdServiceResolver.boardingIndex(route, platformId,
						ClientData.DATA_CACHE) >= 0).toList();
	}

	static KrPsdDisplayData.Config config(KrPsdDisplayStyle style, long platformId, Direction front) {
		return config(style, platformId, front, null);
	}

	static KrPsdDisplayData.Config config(KrPsdDisplayStyle style, long platformId, Direction front, BlockPos displayPos) {
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		if (station == null) return null;
		final KrPsdDisplayData.Scope scope = new KrPsdDisplayData.Scope(style, station.id, platformId, front);
		return displayPos == null ? KrPsdDisplayClient.get(scope) : KrPsdDisplayClient.effective(scope, displayPos);
	}

	static boolean needsServiceBoard(List<Route> routes, KrPsdDisplayData.Config config) {
		return routes != null && config != null && (config.routeIds().stream()
				.filter(id -> config.meta(id).enabled()).count() > routes.size()
				|| routes.size() > 1 || routes.stream()
				.anyMatch(route -> !config.meta(route.id).equals(KrPsdDisplayData.ServiceMeta.DEFAULT)));
	}

	static Route primaryOrAuto(KrPsdDisplayStyle style, long platformId, Direction front, Route auto) {
		return primaryOrAuto(style, platformId, front, null, auto);
	}

	static Route primaryOrAuto(KrPsdDisplayStyle style, long platformId, Direction front,
			BlockPos displayPos, Route auto) {
		final List<Route> manual = manualRoutes(style, platformId, front, displayPos);
		return manual == null ? auto : manual.stream().findFirst().orElse(null);
	}

	/** Null means automatic mode; an empty list is an explicit manual blank. */
	static List<ResolvedService> manualServices(KrPsdDisplayStyle style, long platformId, Direction front) {
		final List<Route> routes = manualRoutes(style, platformId, front);
		return routes == null ? null : routes.stream()
				.map(route -> KrPsdServiceResolver.resolve(route, platformId, ClientData.DATA_CACHE))
				.filter(java.util.Objects::nonNull).toList();
	}
}
