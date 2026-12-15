package dev.hibari.client.render;

import dev.hibari.door.LanzhouPsdDoorBlock;
import dev.hibari.door.LanzhouPsdGlassBlock;
import dev.hibari.door.LanzhouPsdTopBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.client.ClientData;
import mtr.client.IDrawing;
import mtr.data.IGui;
import mtr.data.Route;
import mtr.data.Station;
import mtr.mappings.BlockEntityRendererMapper;
import mtr.mappings.UtilitiesClient;
import mtr.render.MoreRenderLayers;
import mtr.render.RenderTrains;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Figma Lanzhou signs on doors and a live route diagram on glass. */
public final class LanzhouPsdTopRenderer extends BlockEntityRendererMapper<LanzhouPsdTopBlockEntity> {
	private record DoorKey(long platformId, boolean nextMode) { }
	private record DiagramKey(long platformId, boolean flip, int blocks) { }
	private static final PsdDisplayCache<DoorKey, LanzhouPsdSignTextureCache.SignSpec> SIGNS =
			new PsdDisplayCache<>(256, key -> signForPlatform(key.platformId(), key.nextMode()));
	private static final PsdDisplayCache<Long, List<LanzhouPsdRouteTextureCache.Stop>> ROUTE_STOPS =
			new PsdDisplayCache<>(128, Long.MAX_VALUE, LanzhouPsdTopRenderer::buildStopsForPlatform);
	private static final PsdDisplayCache<DiagramKey, LanzhouPsdRouteTextureCache.RouteSpec> DIAGRAMS =
			new PsdDisplayCache<>(256, Long.MAX_VALUE, key -> new LanzhouPsdRouteTextureCache.RouteSpec(
					key.blocks() == 1 ? List.of() : ROUTE_STOPS.get(key.platformId()), key.flip(), key.blocks()));

	public LanzhouPsdTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		super(dispatcher);
	}

	@Override
	public void render(LanzhouPsdTopBlockEntity entity, float tickDelta, PoseStack matrices,
			MultiBufferSource buffers, int light, int overlay) {
		final Level level = entity.getLevel();
		final BlockPos pos = entity.getBlockPos();
		if (level == null || RenderTrains.shouldNotRender(pos, RenderTrains.maxTrainRenderDistance, null)) return;
		final BlockState state = entity.getBlockState();
		if (state.getValue(BlockPSDTop.PERSISTENT) != BlockPSDTop.EnumPersistent.NONE) return;
		final Block below = level.getBlockState(pos.below()).getBlock();
		final boolean door = below instanceof LanzhouPsdDoorBlock;
		if (door ? state.getValue(IBlock.SIDE_EXTENDED) != IBlock.EnumSide.LEFT : !(below instanceof LanzhouPsdGlassBlock)) return;
		final long platformId = entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
		if (!PsdRouteVisibility.hasRoute(platformId)) return;

		final Direction facing = state.getValue(BlockPSDTop.FACING);
		final int arrow = state.getValue(BlockPSDTop.ARROW_DIRECTION);
		final ResourceLocation texture;
		final float u0, u1;
		if (door) {
			texture = LanzhouPsdSignTextureCache.get(SIGNS.get(new DoorKey(platformId, (arrow & 1) != 0)));
			u0 = 0;
			u1 = 1;
		} else {
			final int left = span(level, pos, state, facing.getCounterClockWise(), IBlock.EnumSide.LEFT);
			final int count = left + 1 + span(level, pos, state, facing.getClockWise(), IBlock.EnumSide.RIGHT);
			texture = LanzhouPsdRouteTextureCache.get(DIAGRAMS.get(new DiagramKey(platformId, arrow == 2, count)));
			u0 = (float) left / count;
			u1 = (float) (left + 1) / count;
		}

		// YMTR's train queue can replay a released ID after reload. Keep its exterior layer and
		// RenderRouteBase transform, but submit to this frame's camera-relative block entity buffer.
		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		UtilitiesClient.rotateYDegrees(matrices, -facing.toYRot());
		UtilitiesClient.rotateZDegrees(matrices, 180);
		matrices.translate(-0.5, 0, (2 - IGui.SMALL_OFFSET_16) / 16F);
		IDrawing.drawTexture(matrices, buffers.getBuffer(MoreRenderLayers.getExterior(texture)),
				0, 0, 0, door ? 2 : 1, 1, 0, u0, 0, u1, 1, facing.getOpposite(), IGui.ARGB_WHITE, light);
		matrices.popPose();
	}

	// Respect YMTR's LEFT/RIGHT boundaries, including the adjacent door's opposite edge.
	private static int span(Level level, BlockPos pos, BlockState top, Direction step, IBlock.EnumSide end) {
		final IBlock.EnumSide start = end == IBlock.EnumSide.LEFT ? IBlock.EnumSide.RIGHT : IBlock.EnumSide.LEFT;
		final BlockPos.MutableBlockPos cursor = pos.mutable();
		int length = 0;
		BlockState current = top;
		while (current.getValue(IBlock.SIDE_EXTENDED) != end) {
			current = level.getBlockState(cursor.move(step));
			if (current.getBlock() != top.getBlock() || current.getValue(IBlock.SIDE_EXTENDED) == start) break;
			length++;
		}
		return length;
	}

	@Override
	public boolean shouldRenderOffScreen(LanzhouPsdTopBlockEntity entity) {
		return true;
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
