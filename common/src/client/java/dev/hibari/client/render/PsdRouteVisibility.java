package dev.hibari.client.render;

import dev.hibari.door.HibariRailworksFacilities;
import mtr.block.BlockPSDTop;
import mtr.client.ClientData;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** A Hibari sign has no dynamic content until its platform belongs to a usable route. */
public final class PsdRouteVisibility {
	private static final PsdDisplayCache<Boolean, PsdRouteIndex> INDEX = new PsdDisplayCache<>(PsdDisplayCache.Scope.ROUTES, 1,
			ignored -> new PsdRouteIndex(ClientData.ROUTES, ClientData.DATA_CACHE.platformIdToStation));

	private PsdRouteVisibility() {
	}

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
		if (platformId == 0 || !ClientData.DATA_CACHE.platformIdMap.containsKey(platformId)) return List.of();
		return index().atPlatform(platformId);
	}

	public static boolean isHibariTop(BlockPSDTop.TileEntityRouteBase entity) {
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
