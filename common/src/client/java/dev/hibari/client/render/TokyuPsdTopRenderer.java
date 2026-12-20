package dev.hibari.client.render;

import dev.hibari.client.render.PsdGlassRows.Column;

import dev.hibari.door.SwingEmergencyDoorBlock;
import dev.hibari.door.TokyuPsdDoorBlock;
import dev.hibari.door.TokyuPsdDoorBlockEntity;
import dev.hibari.door.TokyuPsdGlassBlock;
import dev.hibari.door.TokyuPsdGlassColorStripBlock;
import dev.hibari.door.TokyuPsdGlassEndBlock;
import dev.hibari.door.TokyuPsdTopBlock;
import dev.hibari.door.TokyuPsdTopBlockEntity;
import dev.hibari.client.render.TokyuPsdTextureCache.Kind;
import dev.hibari.client.render.TokyuPsdTextureCache.SignSpec;
import dev.hibari.client.render.TokyuPsdTextureCache.Stop;
import dev.hibari.client.render.TokyuPsdTextureCache.TextPair;
import dev.hibari.client.render.TokyuPsdTextureCache.Transfer;
import com.mojang.blaze3d.vertex.PoseStack;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.client.ClientData;
import mtr.client.IDrawing;
import mtr.data.IGui;
import mtr.data.Platform;
import mtr.data.Route;
import mtr.data.Station;
import mtr.mappings.BlockEntityRendererMapper;
import mtr.mappings.UtilitiesClient;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Automatically alternates route glass / door / direction glass / door across one Tokyu run. */
public final class TokyuPsdTopRenderer extends BlockEntityRendererMapper<TokyuPsdTopBlockEntity> {
	private record Display(long platformId, Kind kind, int panels, int routePanels, int segmentStart, boolean leftward) { }
	private static final PsdDisplayCache<Display, SignSpec> SIGNS =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 512, TokyuPsdTopRenderer::sign);
	private static final PsdDisplayCache<Long, List<Stop>> STOPS =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 128, TokyuPsdTopRenderer::stops);
	private static final Pattern TRANSFER_NUMBER = Pattern.compile(
			"(?i)(?:line\\s*|\\p{IsHan}*(?:地铁|地鐵|轨道交通|軌道交通)\\s*)?([0-9０-９]+)(?:\\s*[号號]?[线線])?");
	private static final float SIGN_Z = 2F / 16 - IGui.SMALL_OFFSET;
	private static final PsdGlassRows RUNS = new PsdGlassRows();

	static void clearRuns() { RUNS.clear(); }

	public TokyuPsdTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		super(dispatcher);
	}

	@Override
	public void render(TokyuPsdTopBlockEntity entity, float tickDelta, PoseStack matrices,
			MultiBufferSource buffers, int light, int overlay) {
		final Level level = entity.getLevel();
		if (level == null) return;
		final BlockPos pos = entity.getBlockPos();
		final BlockState top = entity.getBlockState();
		final BlockState below = level.getBlockState(pos.below());
		final Block block = below.getBlock();
		final boolean door = block instanceof TokyuPsdDoorBlock;
		final boolean emergency = SwingEmergencyDoorBlock.supports(below, top);
		if (emergency) SwingEmergencyRenderer.TOKYU.draw(entity, below, level, tickDelta, matrices, buffers, overlay);
		final boolean end = block instanceof TokyuPsdGlassEndBlock || emergency && isEnd(below);
		final boolean glass = block instanceof TokyuPsdGlassBlock || emergency && !end;
		final boolean colorStripOnly = block instanceof TokyuPsdGlassColorStripBlock;
		if (!door && !glass && !end && !colorStripOnly) return;
		if (door && below.getValue(BlockPSDAPGDoorBase.SIDE) != IBlock.EnumSide.LEFT) return;
		final Direction facing = top.getValue(BlockPSDTop.FACING);
		if (!PsdRenderBatch.visible(buffers, PsdRenderBounds.cover(pos, facing, door))) return;
		final long platformId = entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
		if (platformId == 0 && !door) return;

		final PsdGlassRows.Panel run = glass ? RUNS.get(pos, facing, level.getGameTime(), Column.GLASS,
				cursor -> neighbor(level, cursor, facing)) : null;
		final int glassLeft = run == null ? 0 : run.index();
		final int glassPanels = run == null ? 1 : Math.max(1, run.count());
		final int segmentStart = glassLeft / 8 * 8;
		final int panels = door ? 2 : Math.min(8, glassPanels - segmentStart);
		final Kind kind = door ? Kind.DOOR : glassPanels == 1 ? Kind.END
				: run.doorsToLeft() % 2 == 0 ? Kind.ROUTE : Kind.DIRECTION;
		final boolean leftward = kind != Kind.END && (top.getValue(BlockPSDTop.ARROW_DIRECTION) & 1) != 0;
		final SignSpec spec = platformId == 0 ? null : SIGNS.get(new Display(platformId, kind, panels, kind == Kind.ROUTE ? glassPanels : 0,
				kind == Kind.ROUTE ? segmentStart : 0, leftward));
		if (door) {
			// The fixture stays on a blank cover. Only the left half draws it, like the two-panel sign.
			final int open = spec != null && level.getBlockEntity(pos.below()) instanceof TokyuPsdDoorBlockEntity leaf
					? leaf.getDoorOpenValue() : 0;
			PsdLampRenderer.TOKYU.render(facing, PsdLampRenderer.lit(open), matrices, buffers, light, overlay);
		}
		if (spec == null) return;
		final ResourceLocation texture = TokyuPsdTextureCache.get(spec);

		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		UtilitiesClient.rotateYDegrees(matrices, -facing.toYRot());
		UtilitiesClient.rotateZDegrees(matrices, 180);
		matrices.translate(-0.5, 0, 0);
		final float width = door ? 2 : 1;
		final float u0 = glass ? (float) (glassLeft - segmentStart) / panels : 0;
		final float u1 = glass ? (float) (glassLeft - segmentStart + 1) / panels : 1;
		if (texture != PsdRenderBatch.TRANSPARENT) {
			IDrawing.drawTexture(matrices, PsdRenderBatch.buffer(buffers, RenderType.entityCutout(texture)),
					0, 0, SIGN_Z, width, 1, SIGN_Z, u0, 0, u1, 1,
					Direction.NORTH, 0xFFFFFFFF, light);
		}
		if (texture != PsdRenderBatch.TRANSPARENT && end && top.getValue(BlockPSDTop.AIR_LEFT) != top.getValue(BlockPSDTop.AIR_RIGHT)) {
			final boolean exposedLeft = top.getValue(BlockPSDTop.AIR_LEFT);
			final var vertices = PsdRenderBatch.buffer(buffers, RenderType.entityCutout(texture));
			final float outerZ = -0.5F - IGui.SMALL_OFFSET;
			final float sideX = (exposedLeft ? 6F : 10F) / 16 + (exposedLeft ? IGui.SMALL_OFFSET : -IGui.SMALL_OFFSET);
			IDrawing.drawTexture(matrices, vertices,
					exposedLeft ? 0 : sideX, 0, outerZ,
					exposedLeft ? sideX : 1, 1, outerZ,
					0, 0, 1, 1, Direction.NORTH, 0xFFFFFFFF, light);
			IDrawing.drawTexture(matrices, vertices,
					sideX, 0, exposedLeft ? outerZ : SIGN_Z,
					sideX, 1, exposedLeft ? SIGN_Z : outerZ,
					0, 0, 1, 1,
					exposedLeft ? Direction.EAST : Direction.WEST, 0xFFFFFFFF, light);
		}
		matrices.popPose();
	}

	private static boolean isEnd(BlockState emergency) {
		return emergency.getValue(SwingEmergencyDoorBlock.PART).width == 1;
	}

	private static Column neighbor(Level level, BlockPos pos, Direction facing) {
		if (!level.hasChunkAt(pos)) return Column.UNLOADED;
		BlockState top = level.getBlockState(pos);
		if (!(top.getBlock() instanceof TokyuPsdTopBlock) || top.getValue(BlockPSDTop.FACING) != facing) return Column.GAP;
		BlockState support = level.getBlockState(pos.below());
		if (SwingEmergencyDoorBlock.supports(support, top)) return isEnd(support) ? Column.SPACER : Column.GLASS;
		Block below = support.getBlock();
		if (below instanceof TokyuPsdGlassBlock) return Column.GLASS;
		if (below instanceof TokyuPsdDoorBlock) return Column.DOOR;
		if (below instanceof TokyuPsdGlassColorStripBlock || below instanceof TokyuPsdGlassEndBlock) return Column.SPACER;
		return Column.GAP;
	}

	private static SignSpec sign(Display display) {
		final long platformId = display.platformId();
		final List<PsdRouteIndex.Call> routes = PsdRouteVisibility.routes(platformId);
		if (routes.isEmpty()) return null;
		final Route route = routes.get(0).route();
		final int color = 0xFF000000 | route.color;
		if (display.kind() == Kind.END) {
			return new SignSpec(Kind.END, 1, 0, 0, color, "", "", "", "", "",
					TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, List.of(), false);
		}
		final int routeIndex = routes.get(0).index();
		final Platform platform = ClientData.DATA_CACHE.platformIdMap.get(platformId);
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		final String code = station == null ? "" : PsdDisplayCache.stationNumber(station.id, route.color);
		final String stationCode = stationSuffix(code);
		final String lineCode = lineCode(route);
		final String previousCode = numberAt(route, routeIndex - 1);
		final String nextCode = numberAt(route, routeIndex + 1);
		return new SignSpec(display.kind(), display.panels(), display.routePanels(), display.segmentStart(),
				color, lineCode, stationCode,
				previousCode, nextCode, platform == null ? "" : platform.name,
				splitName(route.name.split("\\|\\|", 2)[0]),
				splitName(ClientData.DATA_CACHE.getFormattedRouteDestination(route, routeIndex, "")),
				stationAt(route, routeIndex - 1), stationAt(route, routeIndex), stationAt(route, routeIndex + 1),
				display.kind() == Kind.ROUTE ? STOPS.get(platformId) : List.of(), display.leftward());
	}

	private static String lineCode(Route route) {
		return PsdDisplayCache.lineCode(route.color);
	}

	private static String stationSuffix(String code) {
		return code.contains("-") ? code.substring(code.lastIndexOf('-') + 1) : code;
	}

	private static TextPair stationAt(Route route, int index) {
		if (route == null || index < 0 || index >= route.platformIds.size()) return TextPair.EMPTY;
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(index).platformId);
		return station == null ? TextPair.EMPTY : splitName(station.name);
	}

	private static String numberAt(Route route, int index) {
		if (route == null || index < 0 || index >= route.platformIds.size()) return "";
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(index).platformId);
		return station == null ? "" : stationSuffix(PsdDisplayCache.stationNumber(station.id, route.color));
	}

	private static List<Stop> stops(long platformId) {
		final List<PsdRouteIndex.Call> routes = PsdRouteVisibility.routes(platformId);
		if (routes.isEmpty()) return List.of();
		final Route route = routes.get(0).route();
		final int currentIndex = routes.get(0).index();
		final PsdRouteIndex index = PsdRouteVisibility.index();
		final List<Stop> stations = new ArrayList<>();
		long previousStationId = -1;
		int currentStationIndex = -1;
		for (int i = 0; i < route.platformIds.size(); i++) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(i).platformId);
			if (station == null) continue;
			if (station.id != previousStationId) {
				stations.add(new Stop(splitName(station.name),
						stationSuffix(PsdDisplayCache.stationNumber(station.id, route.color)), false,
						transfersAt(index, ClientData.DATA_CACHE.getConnectingStationsIncludingThisOne(station), route.color)));
				previousStationId = station.id;
			}
			if (i == currentIndex) currentStationIndex = stations.size() - 1;
		}
		if (currentStationIndex < 0) return List.of();
		final Stop current = stations.get(currentStationIndex);
		stations.set(currentStationIndex, new Stop(current.name(), current.code(), true, current.transfers()));
		return List.copyOf(stations);
	}

	static List<Transfer> transfersAt(PsdRouteIndex index, Set<Station> stations, int currentColor) {
		// YMTR returns an unordered set of directly connected stations. Keep a stable order across reloads.
		final List<Route> candidates = stations.stream().flatMap(station -> index.atStation(station.id).stream())
				.filter(route -> route.color != currentColor).sorted(Comparator.comparingLong(route -> route.id)).toList();
		if (candidates.isEmpty()) return List.of();
		final Map<Integer, Transfer> byColor = new LinkedHashMap<>();
		for (final Route route : candidates) {
			final Transfer previous = byColor.get(route.color);
			if (previous != null && !previous.code().isBlank()) continue;
			final String code = previous == null ? PsdDisplayCache.lineCode(route.color) : previous.code();
			byColor.put(route.color, new Transfer(route.color, code.isBlank() ? transferNumber(route.name) : code));
		}
		return List.copyOf(byColor.values());
	}

	// Only transfer markers may infer a code. Ignore service notes after || and match entire translations.
	private static String transferNumber(String name) {
		if (name == null || name.isBlank()) return "";
		for (final String part : name.split("\\|\\|", 2)[0].split("\\|")) {
			final Matcher number = TRANSFER_NUMBER.matcher(part.strip());
			if (number.matches()) return number.group(1);
		}
		return "";
	}

	private static TextPair splitName(String name) {
		if (name == null || name.isBlank()) return TextPair.EMPTY;
		String cjk = "";
		String latin = "";
		for (final String part : name.split("\\|")) {
			if (IGui.isCjk(part)) {
				if (cjk.isBlank()) cjk = part.trim();
			} else if (latin.isBlank()) latin = part.trim();
		}
		return new TextPair(cjk, latin);
	}

	@Override
	public boolean shouldRenderOffScreen(TokyuPsdTopBlockEntity entity) {
		return true;
	}
}
