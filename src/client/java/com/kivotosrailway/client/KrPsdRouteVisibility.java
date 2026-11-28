package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayFacilities;
import mtr.block.BlockPSDTop;
import mtr.client.ClientData;
import mtr.data.Route;
import net.minecraft.world.level.block.Block;

import java.util.HashMap;
import java.util.Map;

/** A KR sign has no dynamic content until its platform belongs to a usable route. */
public final class KrPsdRouteVisibility {
	private static final Map<Long, Boolean> ROUTES = new HashMap<>();
	private static long checkedAt;

	private KrPsdRouteVisibility() {
	}

	public static void invalidate() {
		ROUTES.clear();
		checkedAt = 0;
	}

	public static boolean hasRoute(long platformId) {
		if (platformId == 0) return false;
		final long now = System.currentTimeMillis();
		if (now - checkedAt > 1000 || now < checkedAt) {
			ROUTES.clear();
			checkedAt = now;
		}
		return ROUTES.computeIfAbsent(platformId, id -> {
			if (!ClientData.DATA_CACHE.platformIdMap.containsKey(id)) return false;
			for (final Route route : ClientData.ROUTES) {
				if (!route.isHidden && route.platformIds.size() > 1 && route.containsPlatformId(id)) return true;
			}
			return false;
		});
	}

	public static boolean isKrTop(BlockPSDTop.TileEntityRouteBase entity) {
		if (entity.getLevel() == null) return false;
		final Block below = entity.getLevel().getBlockState(entity.getBlockPos().below()).getBlock();
		return below == KivotosRailwayFacilities.PSD_DOOR_BLOCK
				|| below == KivotosRailwayFacilities.PSD_GLASS_BLOCK
				|| below == KivotosRailwayFacilities.PSD_GLASS_END_BLOCK
				|| below == KivotosRailwayFacilities.PSD_GLASS_COLOR_STRIP_BLOCK
				|| below == KivotosRailwayFacilities.APG_GLASS_BLOCK
				|| below == KivotosRailwayFacilities.APG_GLASS_END_BLOCK
				|| below == KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK
				|| below == KivotosRailwayFacilities.LANZHOU_PSD_GLASS_BLOCK
				|| below == KivotosRailwayFacilities.LANZHOU_PSD_GLASS_END_BLOCK;
	}
}
