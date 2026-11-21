package com.kivotosrailway.client;

import com.kivotosrailway.KrLanzhouPsdDoorBlock;
import com.kivotosrailway.KrLanzhouPsdGlassBlock;
import com.kivotosrailway.KrLanzhouPsdTopBlockEntity;
import com.kivotosrailway.KrPsdDisplayStyle;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.client.ClientData;
import mtr.client.IDrawing;
import mtr.data.IGui;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Figma Lanzhou signs on doors and a live route diagram on glass. */
public final class KrLanzhouPsdTopRenderer extends RenderRouteBase<KrLanzhouPsdTopBlockEntity> {
	private static final Map<RouteStopKey, List<KrLanzhouPsdRouteTextureCache.Stop>> ROUTE_STOPS = new HashMap<>();
	private static long routeStopsRefreshTime;
	private boolean renderingDoor;
	private boolean renderingGlass;
	private BlockPos renderingPos;

	public KrLanzhouPsdTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		// The south-facing model starts at z=10/16, two pixels in front of
		// RenderRouteBase's central origin.
		super(dispatcher, 2 - SMALL_OFFSET_16, 7.5F, 1.5F, 0.125F, true, BlockPSDTop.ARROW_DIRECTION);
	}

	@Override
	protected RenderType getRenderType(BlockGetter level, BlockPos pos, BlockState state) {
		renderingPos = pos;
		final Block below = level.getBlockState(pos.below()).getBlock();
		renderingDoor = below instanceof KrLanzhouPsdDoorBlock;
		renderingGlass = below instanceof KrLanzhouPsdGlassBlock;
		// The generic YMTR map would be drawn over the Lanzhou artwork.
		return RenderType.NONE;
	}

	@Override
	protected void renderAdditional(StoredMatrixTransformations transformations, long platformId, BlockState state,
			int leftBlocks, int rightBlocks, Direction facing, int color, int light) {
		if (IBlock.getStatePropertySafe(state, BlockPSDTop.PERSISTENT) != BlockPSDTop.EnumPersistent.NONE) return;
		final KrPsdDisplaySnapshot display = KrPsdDisplaySources.read(KrPsdDisplayStyle.LANZHOU,
				platformId, facing, renderingPos);
		final KrPsdDisplaySnapshot.RouteView route = display.primary();
		if (renderingDoor) {
			// One composed 768 x 384 face covers both halves without a seam.
			if (IBlock.getStatePropertySafe(state, IBlock.SIDE_EXTENDED) != IBlock.EnumSide.LEFT) return;
			final boolean nextMode = (IBlock.getStatePropertySafe(state, BlockPSDTop.ARROW_DIRECTION) & 1) != 0;
			final ResourceLocation texture = display.needsServiceBoard()
					? KrPsdMultiServiceTextureCache.get(KrPsdDisplayStyle.LANZHOU,
						display, 768, 384)
					: KrLanzhouPsdSignTextureCache.get(signForPlatform(display, route, nextMode));
			RenderTrains.scheduleRender(texture, false, RenderTrains.QueuedRenderLayer.EXTERIOR, (matrices, vertices) -> {
				transformations.transform(matrices);
				IDrawing.drawTexture(matrices, vertices, 0, 0, 0, 2, 1, 0, facing, IGui.ARGB_WHITE, light);
				matrices.popPose();
			});
		} else if (renderingGlass) {
			// One route map spans the entire connected glass run, with every stop.
			final int totalBlocks = leftBlocks + rightBlocks + 1;
			final boolean flip = IBlock.getStatePropertySafe(state, BlockPSDTop.ARROW_DIRECTION) == 2;
			final ResourceLocation diagram = display.needsServiceBoard()
					? KrPsdMultiServiceTextureCache.get(KrPsdDisplayStyle.LANZHOU,
						display, totalBlocks * 384, 384)
					: KrLanzhouPsdRouteTextureCache.get(routeSpecForPlatform(display, route, flip, totalBlocks));
			RenderTrains.scheduleRender(diagram, false, RenderTrains.QueuedRenderLayer.EXTERIOR, (matrices, vertices) -> {
				transformations.transform(matrices);
				IDrawing.drawTexture(matrices, vertices, 0, 0, 0, 1, 1, 0,
						(float) leftBlocks / totalBlocks, 0, (float) (leftBlocks + 1) / totalBlocks, 1,
						facing, IGui.ARGB_WHITE, light);
				matrices.popPose();
			});
		}
	}

	private static KrLanzhouPsdSignTextureCache.SignSpec signForPlatform(KrPsdDisplaySnapshot display,
			KrPsdDisplaySnapshot.RouteView route, boolean nextMode) {
		final int index = route == null ? -1 : route.platformIndex();
		final KrLanzhouPsdSignTextureCache.TextPair current = splitName(display.stationName());
		final KrLanzhouPsdSignTextureCache.TextPair next = route == null || index + 1 >= route.stops().size() ?
				KrLanzhouPsdSignTextureCache.TextPair.EMPTY :
				splitName(route.stop(index + 1).name());
		KrLanzhouPsdSignTextureCache.TextPair destination = route == null ?
				KrLanzhouPsdSignTextureCache.TextPair.EMPTY :
				splitName(route.destination(index));
		if (destination.equals(KrLanzhouPsdSignTextureCache.TextPair.EMPTY) && route != null) {
			destination = splitName(route.stop(route.stops().size() - 1).name());
		}
		return new KrLanzhouPsdSignTextureCache.SignSpec(nextMode, current, destination, next,
				route == null ? "" : route.lineNumber());
	}

	private static KrLanzhouPsdRouteTextureCache.RouteSpec routeSpecForPlatform(KrPsdDisplaySnapshot display,
			KrPsdDisplaySnapshot.RouteView route, boolean flip, int totalBlocks) {
		if (KrPsdDisplaySources.needsRefresh(routeStopsRefreshTime)) {
			ROUTE_STOPS.clear();
			routeStopsRefreshTime = System.currentTimeMillis();
		}
		return new KrLanzhouPsdRouteTextureCache.RouteSpec(route == null ? List.of() :
				ROUTE_STOPS.computeIfAbsent(new RouteStopKey(display.platformId(), route.id()),
						key -> buildStopsForPlatform(KrPsdDisplaySources.withAllRoutes(display), route)),
				flip, totalBlocks);
	}

	private static List<KrLanzhouPsdRouteTextureCache.Stop> buildStopsForPlatform(KrPsdDisplaySnapshot display,
			KrPsdDisplaySnapshot.RouteView route) {
		final long platformId = display.platformId();
		final List<KrPsdDisplaySnapshot.Stop> stations = new ArrayList<>();
		int currentIndex = -1;
		for (final KrPsdDisplaySnapshot.Stop station : route.stops()) {
			if (station.stationId() < 0) continue;
			if (stations.isEmpty() || stations.get(stations.size() - 1).stationId() != station.stationId()) stations.add(station);
			if (station.platformId() == platformId) currentIndex = stations.size() - 1;
		}
		if (currentIndex < 0) return List.of();
		final List<KrLanzhouPsdRouteTextureCache.Stop> allStops = new ArrayList<>(stations.size());
		final String primaryLine = routeLineKey(route);
		for (int index = 0; index < stations.size(); index++) {
			final KrPsdDisplaySnapshot.Stop station = stations.get(index);
			final List<KrLanzhouPsdRouteTextureCache.Transfer> transfers = new ArrayList<>();
			final Set<String> seenLines = new HashSet<>();
			display.allRoutes().stream().filter(candidate -> candidate.id() != route.id())
					.sorted(java.util.Comparator.comparingLong(KrPsdDisplaySnapshot.RouteView::id)).forEach(candidate -> {
						final String lineKey = routeLineKey(candidate);
						if (lineKey.equals(primaryLine) || !seenLines.add(lineKey)) return;
						final boolean servesStation = candidate.containsStation(station.stationId());
						if (!servesStation) {
							seenLines.remove(lineKey);
							return;
						}
						final String number = candidate.lineNumber();
						final KrLanzhouPsdSignTextureCache.TextPair name = splitName(candidate.name().split("\\|\\|", 2)[0]);
						transfers.add(new KrLanzhouPsdRouteTextureCache.Transfer(
								number.isBlank() ? name.cjk().isBlank() ? name.latin() : name.cjk() : number,
								candidate.color(), !number.isBlank()));
					});
			allStops.add(new KrLanzhouPsdRouteTextureCache.Stop(splitName(station.name()), index == currentIndex,
					List.copyOf(transfers)));
		}
		return List.copyOf(allStops);
	}

	private static String routeLineKey(KrPsdDisplaySnapshot.RouteView route) {
		final String number = route.lineNumber();
		return number.isBlank() ? route.color() + ":" + route.name().split("\\|\\|", 2)[0].trim() :
				"number:" + number + ":" + route.color();
	}

	private static KrLanzhouPsdSignTextureCache.TextPair splitName(String name) {
		if (name == null || name.isBlank()) return KrLanzhouPsdSignTextureCache.TextPair.EMPTY;
		String cjk = "";
		String latin = "";
		for (final String part : name.split("\\|")) {
			if (IGui.isCjk(part)) {
				if (cjk.isEmpty()) cjk = part.trim();
			} else if (latin.isEmpty()) {
				latin = part.trim();
			}
		}
		return new KrLanzhouPsdSignTextureCache.TextPair(cjk, latin);
	}

	private record RouteStopKey(long platformId, long routeId) {
	}
}
