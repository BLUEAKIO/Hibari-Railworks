package dev.hibari.client.render;

import dev.hibari.client.screen.TransitStationData;
import org.mtr.mod.client.MinecraftClientData;

import java.util.List;

/** A Hibari sign has no dynamic content until its platform belongs to a usable route. */
public final class PsdRouteVisibility {
	private static final PsdDisplayCache<Boolean, PsdRouteIndex> INDEX = new PsdDisplayCache<>(
			PsdDisplayCache.Scope.ROUTES, 1, ignored -> new PsdRouteIndex(
					TransitStationData.routes(), TransitStationData.platformStations()));

	private PsdRouteVisibility() { }

	public static void invalidate() {
		PsdDisplayCache.invalidate();
		INDEX.clear();
	}

	static PsdRouteIndex index() {
		return INDEX.get(true);
	}

	public static boolean hasRoute(long platformId) {
		return !routes(platformId).isEmpty();
	}

	static List<PsdRouteIndex.Call> routes(long platformId) {
		if (platformId == 0 || MinecraftClientData.getInstance().platformIdMap.get(platformId) == null) return List.of();
		return index().atPlatform(platformId);
	}
}
