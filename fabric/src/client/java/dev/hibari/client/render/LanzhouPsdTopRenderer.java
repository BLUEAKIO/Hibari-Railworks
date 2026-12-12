package dev.hibari.client.render;

import dev.hibari.door.LanzhouPsdTopBlock;
import dev.hibari.door.PsdDoorBlock;
import dev.hibari.door.PsdGlassBlock;

import dev.hibari.door.LanzhouPsdDoorBlock;
import dev.hibari.door.LanzhouPsdGlassBlock;
import dev.hibari.door.LanzhouPsdTopBlockEntity;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.client.ClientData;
import mtr.client.IDrawing;
import mtr.data.IGui;
import mtr.data.Route;
import mtr.data.Station;
import mtr.render.RenderRouteBase;
import mtr.render.RenderTrains;
import mtr.render.StoredMatrixTransformations;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Figma Lanzhou signs on doors and a live route diagram on glass. */
public final class LanzhouPsdTopRenderer extends RenderRouteBase<LanzhouPsdTopBlockEntity> {
	private static final Map<Long, List<LanzhouPsdRouteTextureCache.Stop>> ROUTE_STOPS = new HashMap<>();
	private static long routeStopsRefreshTime;
	private boolean renderingDoor;
	private boolean renderingGlass;

	public LanzhouPsdTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		// The south-facing model starts at z=10/16, two pixels in front of
		// RenderRouteBase's central origin.
		super(dispatcher, 2 - SMALL_OFFSET_16, 7.5F, 1.5F, 0.125F, true, BlockPSDTop.ARROW_DIRECTION);
	}

	@Override
	protected RenderType getRenderType(BlockGetter level, BlockPos pos, BlockState state) {
		final Block below = level.getBlockState(pos.below()).getBlock();
		renderingDoor = below instanceof LanzhouPsdDoorBlock;
		renderingGlass = below instanceof LanzhouPsdGlassBlock;
		// The generic YMTR map would be drawn over the Lanzhou artwork.
		return RenderType.NONE;
	}

	@Override
	protected void renderAdditional(StoredMatrixTransformations transformations, long platformId, BlockState state,
			int leftBlocks, int rightBlocks, Direction facing, int color, int light) {
		if (IBlock.getStatePropertySafe(state, BlockPSDTop.PERSISTENT) != BlockPSDTop.EnumPersistent.NONE) return;
		if (renderingDoor) {
			// One composed 768 x 384 face covers both halves without a seam.
			if (IBlock.getStatePropertySafe(state, IBlock.SIDE_EXTENDED) != IBlock.EnumSide.LEFT) return;
			final boolean nextMode = (IBlock.getStatePropertySafe(state, BlockPSDTop.ARROW_DIRECTION) & 1) != 0;
			final ResourceLocation texture = LanzhouPsdSignTextureCache.get(signForPlatform(platformId, nextMode));
			RenderTrains.scheduleRender(texture, false, RenderTrains.QueuedRenderLayer.EXTERIOR, (matrices, vertices) -> {
				transformations.transform(matrices);
				IDrawing.drawTexture(matrices, vertices, 0, 0, 0, 2, 1, 0, facing, IGui.ARGB_WHITE, light);
				matrices.popPose();
			});
		} else if (renderingGlass) {
			// One route map spans the entire connected glass run, with every stop.
			final int totalBlocks = leftBlocks + rightBlocks + 1;
			final boolean flip = IBlock.getStatePropertySafe(state, BlockPSDTop.ARROW_DIRECTION) == 2;
			final ResourceLocation diagram = LanzhouPsdRouteTextureCache.get(routeSpecForPlatform(platformId, flip, totalBlocks));
			RenderTrains.scheduleRender(diagram, false, RenderTrains.QueuedRenderLayer.EXTERIOR, (matrices, vertices) -> {
				transformations.transform(matrices);
				IDrawing.drawTexture(matrices, vertices, 0, 0, 0, 1, 1, 0,
						(float) leftBlocks / totalBlocks, 0, (float) (leftBlocks + 1) / totalBlocks, 1,
						facing, IGui.ARGB_WHITE, light);
				matrices.popPose();
			});
		}
	}

	private static LanzhouPsdSignTextureCache.SignSpec signForPlatform(long platformId, boolean nextMode) {
		final Station currentStation = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		final Route route = routeForPlatform(platformId);
		final int index = route == null ? -1 : route.getPlatformIdIndex(platformId);
		final LanzhouPsdSignTextureCache.TextPair current = splitName(currentStation == null ? "" : currentStation.name);
		final LanzhouPsdSignTextureCache.TextPair next = route == null || index + 1 >= route.platformIds.size() ?
				LanzhouPsdSignTextureCache.TextPair.EMPTY :
				splitName(stationName(route.platformIds.get(index + 1).platformId));
		LanzhouPsdSignTextureCache.TextPair destination = route == null ?
				LanzhouPsdSignTextureCache.TextPair.EMPTY :
				splitName(ClientData.DATA_CACHE.getFormattedRouteDestination(route, index, ""));
		if (destination.equals(LanzhouPsdSignTextureCache.TextPair.EMPTY) && route != null) {
			destination = splitName(stationName(route.platformIds.get(route.platformIds.size() - 1).platformId));
		}
		return new LanzhouPsdSignTextureCache.SignSpec(nextMode, current, destination, next,
				route == null ? "" : lineNumber(route));
	}

	private static LanzhouPsdRouteTextureCache.RouteSpec routeSpecForPlatform(long platformId, boolean flip, int totalBlocks) {
		if (totalBlocks == 1) {
			return new LanzhouPsdRouteTextureCache.RouteSpec(List.of(), flip, 1);
		}
		if (ClientData.DATA_CACHE.needsRefresh(routeStopsRefreshTime)) {
			ROUTE_STOPS.clear();
			routeStopsRefreshTime = System.currentTimeMillis();
		}
		return new LanzhouPsdRouteTextureCache.RouteSpec(
				ROUTE_STOPS.computeIfAbsent(platformId, LanzhouPsdTopRenderer::buildStopsForPlatform), flip, totalBlocks);
	}

	private static List<LanzhouPsdRouteTextureCache.Stop> buildStopsForPlatform(long platformId) {
		final Route route = routeForPlatform(platformId);
		if (route == null) return List.of();
		final List<Station> stations = new ArrayList<>();
		int currentIndex = -1;
		for (final Route.RoutePlatform routePlatform : route.platformIds) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(routePlatform.platformId);
			if (station == null) continue;
			if (stations.isEmpty() || stations.get(stations.size() - 1).id != station.id) stations.add(station);
			if (routePlatform.platformId == platformId) currentIndex = stations.size() - 1;
		}
		if (currentIndex < 0) return List.of();
		final List<LanzhouPsdRouteTextureCache.Stop> allStops = new ArrayList<>(stations.size());
		final String primaryLine = routeLineKey(route);
		for (int index = 0; index < stations.size(); index++) {
			final Station station = stations.get(index);
			final List<LanzhouPsdRouteTextureCache.Transfer> transfers = new ArrayList<>();
			final Set<String> seenLines = new HashSet<>();
			ClientData.ROUTES.stream().filter(candidate -> !candidate.isHidden && candidate.id != route.id)
					.sorted(Comparator.comparingLong(candidate -> candidate.id)).forEach(candidate -> {
						final String lineKey = routeLineKey(candidate);
						if (lineKey.equals(primaryLine) || !seenLines.add(lineKey)) return;
						final boolean servesStation = candidate.platformIds.stream().anyMatch(candidatePlatform -> {
							final Station candidateStation = ClientData.DATA_CACHE.platformIdToStation.get(candidatePlatform.platformId);
							return candidateStation != null && candidateStation.id == station.id;
						});
						if (!servesStation) {
							seenLines.remove(lineKey);
							return;
						}
						final String number = lineNumber(candidate);
						final LanzhouPsdSignTextureCache.TextPair name = splitName(candidate.name.split("\\|\\|", 2)[0]);
						transfers.add(new LanzhouPsdRouteTextureCache.Transfer(
								number.isBlank() ? name.cjk().isBlank() ? name.latin() : name.cjk() : number,
								candidate.color, !number.isBlank()));
					});
			allStops.add(new LanzhouPsdRouteTextureCache.Stop(splitName(station.name), index == currentIndex,
					List.copyOf(transfers)));
		}
		return List.copyOf(allStops);
	}

	private static String routeLineKey(Route route) {
		final String number = lineNumber(route);
		return number.isBlank() ? route.color + ":" + route.name.split("\\|\\|", 2)[0].trim() :
				"number:" + number + ":" + route.color;
	}

	private static Route routeForPlatform(long platformId) {
		return ClientData.ROUTES.stream()
				.filter(candidate -> !candidate.isHidden && candidate.containsPlatformId(platformId) && !candidate.platformIds.isEmpty())
				.min(Comparator.<Route, Boolean>comparing(candidate ->
						candidate.getPlatformIdIndex(platformId) >= candidate.platformIds.size() - 1)
						.thenComparingLong(candidate -> candidate.id)).orElse(null);
	}

	private static String stationName(long platformId) {
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		return station == null ? "" : station.name;
	}

	private static LanzhouPsdSignTextureCache.TextPair splitName(String name) {
		if (name == null || name.isBlank()) return LanzhouPsdSignTextureCache.TextPair.EMPTY;
		String cjk = "";
		String latin = "";
		for (final String part : name.split("\\|")) {
			if (IGui.isCjk(part)) {
				if (cjk.isEmpty()) cjk = part.trim();
			} else if (latin.isEmpty()) {
				latin = part.trim();
			}
		}
		return new LanzhouPsdSignTextureCache.TextPair(cjk, latin);
	}

	private static String lineNumber(Route route) {
		if (route.lightRailRouteNumber != null && !route.lightRailRouteNumber.isBlank()) {
			return route.lightRailRouteNumber.trim();
		}
		// For example, "兰州轨道交通1号线|Line 1" supplies the badge.
		final java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(?<!\\d)(\\d{1,3})号线|(?:^|\\|)\\s*(\\d{1,3})\\b")
				.matcher(route.name);
		return matcher.find() ? matcher.group(1) == null ? matcher.group(2) : matcher.group(1) : "";
	}
}
