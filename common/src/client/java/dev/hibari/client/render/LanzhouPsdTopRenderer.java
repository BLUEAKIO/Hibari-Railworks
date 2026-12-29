package dev.hibari.client.render;

import dev.hibari.client.network.DoorLampClient;

import dev.hibari.door.LanzhouPsdDoorBlock;
import dev.hibari.door.SwingEmergencyDoorBlock;
import dev.hibari.door.LanzhouPsdDoorBlockEntity;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Figma Lanzhou signs on doors and a live route diagram on glass. */
public final class LanzhouPsdTopRenderer extends BlockEntityRendererMapper<LanzhouPsdTopBlockEntity> {
	private static final java.util.regex.Pattern LINE_NUMBER = java.util.regex.Pattern.compile("(?<!\\d)(\\d{1,3})号线|(?:^|\\|)\\s*(\\d{1,3})\\b");
	private static final LanzhouGlassRuns GLASS = new LanzhouGlassRuns();
	private record DoorKey(long platformId, boolean nextMode) { }
	private record DiagramKey(long platformId, boolean flip, int blocks) { }
	private static final PsdDisplayCache<DoorKey, LanzhouPsdSignTextureCache.SignSpec> SIGNS =
			new PsdDisplayCache<>(256, key -> signForPlatform(key.platformId(), key.nextMode()));
	private static final PsdDisplayCache<Long, List<LanzhouPsdRouteTextureCache.Stop>> ROUTE_STOPS =
			new PsdDisplayCache<>(128, LanzhouPsdTopRenderer::buildStopsForPlatform);
	private static final PsdDisplayCache<DiagramKey, LanzhouPsdRouteTextureCache.RouteSpec> DIAGRAMS =
			new PsdDisplayCache<>(256, key -> new LanzhouPsdRouteTextureCache.RouteSpec(
					key.blocks() == 1 ? List.of() : ROUTE_STOPS.get(key.platformId()), key.flip(), key.blocks()));

	public LanzhouPsdTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		super(dispatcher);
	}

	@Override
	public void render(LanzhouPsdTopBlockEntity entity, float tickDelta, PoseStack matrices,
			MultiBufferSource buffers, int light, int overlay) {
		final Level level = entity.getLevel();
		final BlockPos pos = entity.getBlockPos();
		if (level == null) return;
		final BlockState state = entity.getBlockState();
		final BlockState support = level.getBlockState(pos.below());
		final boolean emergency = SwingEmergencyDoorBlock.supports(support, state);
		if (emergency) SwingEmergencyRenderer.LANZHOU.draw(entity, support, level, tickDelta, matrices, buffers, overlay);
		if (RenderTrains.shouldNotRender(pos, RenderTrains.maxTrainRenderDistance, null)) return;
		if (state.getValue(BlockPSDTop.PERSISTENT) != BlockPSDTop.EnumPersistent.NONE) return;
		final Block below = support.getBlock();
		final boolean door = below instanceof LanzhouPsdDoorBlock;
		if (door ? state.getValue(IBlock.SIDE_EXTENDED) != IBlock.EnumSide.LEFT : !emergency && !(below instanceof LanzhouPsdGlassBlock)) return;
		final Direction facing = state.getValue(BlockPSDTop.FACING);
		if (!PsdRenderBatch.visible(buffers, PsdRenderBounds.cover(pos, facing, door))) return;
		final long platformId = entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
		final boolean hasRoute = PsdRouteVisibility.hasRoute(platformId);
		if (door) {
			boolean lit = hasRoute && level.getBlockEntity(pos.below()) instanceof LanzhouPsdDoorBlockEntity leaf
					//? if <1.20 {
					/*
					&& DoorLampClient.lit(level, pos.below(2), PsdLampRenderer.lit(((dev.hibari.mixin.mtr.DoorAccessor) (Object) leaf).hibarirail$open()));
					*/
					//? } else {
					&& DoorLampClient.lit(level, pos.below(2), PsdLampRenderer.lit(leaf.getOpenValue()));
					//? }
			PsdLampRenderer.LANZHOU.render(facing, lit, matrices, buffers, light, overlay);
		}
		if (!hasRoute) return;

		final int arrow = state.getValue(BlockPSDTop.ARROW_DIRECTION);
		final ResourceLocation texture;
		final float u0, u1;
		if (door) {
			texture = LanzhouPsdSignTextureCache.get(SIGNS.get(new DoorKey(platformId, (arrow & 1) != 0)));
			u0 = 0;
			u1 = 1;
		} else {
			final int left, count;
			if (emergency) {
				var part = support.getValue(SwingEmergencyDoorBlock.PART);
				left = part.column;
				count = part.width;
			} else {
				final LanzhouGlassRuns.Run run = GLASS.get(pos, facing, state.getValue(IBlock.SIDE_EXTENDED), cursor -> {
					if (!level.hasChunkAt(cursor)) return null;
					BlockState neighbor = level.getBlockState(cursor);
					return neighbor.getBlock() == state.getBlock() && neighbor.getValue(BlockPSDTop.FACING) == facing
							? neighbor.getValue(IBlock.SIDE_EXTENDED) : null;
				});
				left = run.index(pos);
				count = run.count();
			}
			texture = LanzhouPsdRouteTextureCache.get(DIAGRAMS.get(new DiagramKey(platformId, arrow == 2, count)));
			u0 = (float) left / count;
			u1 = (float) (left + 1) / count;
		}

		if (texture == PsdRenderBatch.TRANSPARENT) return;

		// YMTR's train queue can replay a released ID after reload. Keep its exterior layer and
		// RenderRouteBase transform, but submit to this frame's camera-relative block entity buffer.
		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		UtilitiesClient.rotateYDegrees(matrices, -facing.toYRot());
		UtilitiesClient.rotateZDegrees(matrices, 180);
		matrices.translate(-0.5, 0, (2 - IGui.SMALL_OFFSET_16) / 16F);
		IDrawing.drawTexture(matrices, PsdRenderBatch.buffer(buffers, MoreRenderLayers.getExterior(texture)),
				0, 0, 0, door ? 2 : 1, 1, 0, u0, 0, u1, 1, facing.getOpposite(), IGui.ARGB_WHITE, light);
		matrices.popPose();
	}

	static void clearRuns() {
		GLASS.clear();
	}

	@Override
	public boolean shouldRenderOffScreen(LanzhouPsdTopBlockEntity entity) {
		return true;
	}

	private static LanzhouPsdSignTextureCache.SignSpec signForPlatform(long platformId, boolean nextMode) {
		final Station currentStation = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		final PsdRouteIndex.Call call = PsdRouteVisibility.index().forLanzhou(platformId);
		final Route route = call == null ? null : call.route();
		final int index = call == null ? -1 : call.index();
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
		final PsdRouteIndex routes = PsdRouteVisibility.index();
		final PsdRouteIndex.Call call = routes.forLanzhou(platformId);
		if (call == null) return List.of();
		final Route route = call.route();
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
		final String primaryLine = routeLineKey(route, lineNumber(route));
		for (int index = 0; index < stations.size(); index++) {
			final Station station = stations.get(index);
			final List<LanzhouPsdRouteTextureCache.Transfer> transfers = new ArrayList<>();
			final Set<String> seenLines = new HashSet<>();
			for (Route candidate : routes.atStation(station.id)) {
				if (candidate.id == route.id) continue;
				String number = lineNumber(candidate);
				String lineKey = routeLineKey(candidate, number);
				if (lineKey.equals(primaryLine) || !seenLines.add(lineKey)) continue;
				String label = number;
				if (number.isBlank()) {
					var name = splitName(candidate.name.split("\\|\\|", 2)[0]);
					label = name.cjk().isBlank() ? name.latin() : name.cjk();
				}
				transfers.add(new LanzhouPsdRouteTextureCache.Transfer(label, candidate.color, !number.isBlank()));
			}
			allStops.add(new LanzhouPsdRouteTextureCache.Stop(splitName(station.name), index == currentIndex,
					List.copyOf(transfers)));
		}
		return List.copyOf(allStops);
	}

	private static String routeLineKey(Route route, String number) {
		return number.isBlank() ? route.color + ":" + route.name.split("\\|\\|", 2)[0].trim() :
				"number:" + number + ":" + route.color;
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
		final java.util.regex.Matcher matcher = LINE_NUMBER.matcher(route.name);
		return matcher.find() ? matcher.group(1) == null ? matcher.group(2) : matcher.group(1) : "";
	}
}
