package dev.hibari.client.render;

import dev.hibari.door.HibariRailworksFacilities;
import mtr.block.BlockPSDTop;
import mtr.client.ClientData;
import mtr.data.Route;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A Hibari sign has no dynamic content until its platform belongs to a usable route. */
public final class PsdRouteVisibility {
	private static final PsdDisplayCache<Long, List<Route>> ROUTES =
			new PsdDisplayCache<>(1024, PsdRouteVisibility::findRoutes);

	private PsdRouteVisibility() {
	}

	public static void invalidate() {
		PsdDisplayCache.invalidate();
	}

	public static boolean hasRoute(long platformId) {
		return !routes(platformId).isEmpty();
	}

	static List<Route> routes(long platformId) {
		return platformId == 0 ? List.of() : ROUTES.get(platformId);
	}

	private static List<Route> findRoutes(long platformId) {
		if (!ClientData.DATA_CACHE.platformIdMap.containsKey(platformId)) return List.of();
		List<Route> routes = new ArrayList<>();
		for (Route route : ClientData.ROUTES) {
			if (!route.isHidden && route.platformIds.size() > 1 && route.containsPlatformId(platformId)) {
				routes.add(route);
			}
		}
		routes.sort(Comparator.<Route, Boolean>comparing(route ->
				route.getPlatformIdIndex(platformId) == route.platformIds.size() - 1).thenComparingLong(route -> route.id));
		return List.copyOf(routes);
	}

	public static boolean isKrTop(BlockPSDTop.TileEntityRouteBase entity) {
		if (entity.getLevel() == null) return false;
		final Block below = entity.getLevel().getBlockState(entity.getBlockPos().below()).getBlock();
		return HibariRailworksFacilities.matches(below, HibariRailworksFacilities.PSD_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(below, HibariRailworksFacilities.PSD_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(below, HibariRailworksFacilities.PSD_GLASS_END_BLOCK)
				|| HibariRailworksFacilities.matches(below, HibariRailworksFacilities.PSD_GLASS_COLOR_STRIP_BLOCK)
				|| HibariRailworksFacilities.matches(below, HibariRailworksFacilities.APG_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(below, HibariRailworksFacilities.APG_GLASS_END_BLOCK)
				|| HibariRailworksFacilities.matches(below, HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(below, HibariRailworksFacilities.LANZHOU_PSD_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(below, HibariRailworksFacilities.LANZHOU_PSD_GLASS_END_BLOCK);
	}
}
