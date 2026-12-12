package dev.hibari.client.render;

import dev.hibari.door.HibariRailworksFacilities;
import mtr.block.BlockPSDTop;
import mtr.client.ClientData;
import mtr.data.Route;
import net.minecraft.world.level.block.Block;

import java.util.HashMap;
import java.util.Map;

/** A KR sign has no dynamic content until its platform belongs to a usable route. */
public final class PsdRouteVisibility {
	private static final Map<Long, Boolean> ROUTES = new HashMap<>();
	private static long checkedAt;

	private PsdRouteVisibility() {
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
