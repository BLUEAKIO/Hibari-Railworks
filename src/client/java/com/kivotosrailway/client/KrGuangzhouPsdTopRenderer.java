package com.kivotosrailway.client;

import com.kivotosrailway.KrGuangzhouPsdDoorBlock;
import com.kivotosrailway.KrGuangzhouPsdDoorBlockEntity;
import com.kivotosrailway.KrDoorNumbering;
import com.kivotosrailway.KrGuangzhouPsdGlassBlock;
import com.kivotosrailway.KrGuangzhouPsdGlassColorStripBlock;
import com.kivotosrailway.KrGuangzhouPsdGlassEndBlock;
import com.kivotosrailway.KrGuangzhouPsdTopBlock;
import com.kivotosrailway.KrGuangzhouPsdTopBlockEntity;
import com.kivotosrailway.client.KrGuangzhouPsdTextureCache.Kind;
import com.kivotosrailway.client.KrGuangzhouPsdTextureCache.SignSpec;
import com.kivotosrailway.client.KrGuangzhouPsdTextureCache.Stop;
import com.kivotosrailway.client.KrGuangzhouPsdTextureCache.TextPair;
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
import net.minecraft.client.multiplayer.ClientLevel;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Draws Guangzhou's Figma sign variants over the YMTR-controlled door covers. */
public final class KrGuangzhouPsdTopRenderer extends BlockEntityRendererMapper<KrGuangzhouPsdTopBlockEntity> {
	private static final float SIGN_Z = 2F / 16 - IGui.SMALL_OFFSET;
	private static final int MAX_SCAN = 128;
	private static final Map<Level, Map<BlockPos, CachedRun>> RUNS = new WeakHashMap<>();
	private static final Map<Long, CachedRoute> ROUTES = new HashMap<>();
	private static final Map<StopKey, CachedStops> STOPS = new HashMap<>();
	private static Map<Long, List<Route>> stationRoutes = Map.of();
	private static long stationRoutesCheckedAt;
	private record CachedRun(Direction facing, long checkedAt, int glassLeft, int glassRight) { }
	private record CachedRoute(Route route, long checkedAt) { }
	private record StopKey(long routeId, int currentIndex, int codeRevision) { }
	private record CachedStops(Route route, long checkedAt, List<Stop> stops) { }

	public KrGuangzhouPsdTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		super(dispatcher);
	}

	@Override
	public void render(KrGuangzhouPsdTopBlockEntity entity, float tickDelta, PoseStack matrices,
			MultiBufferSource buffers, int light, int overlay) {
		final Level level = entity.getLevel();
		if (level == null) return;
		final BlockPos pos = entity.getBlockPos();
		final BlockState top = entity.getBlockState();
		final BlockState below = level.getBlockState(pos.below());
		final Block block = below.getBlock();
		final boolean door = block instanceof KrGuangzhouPsdDoorBlock;
		final boolean glass = block instanceof KrGuangzhouPsdGlassBlock;
		final boolean end = block instanceof KrGuangzhouPsdGlassEndBlock;
		final boolean colorStripOnly = block instanceof KrGuangzhouPsdGlassColorStripBlock;
		if (!door && !glass && !end && !colorStripOnly) return;
		if (door && below.getValue(BlockPSDAPGDoorBase.SIDE) != IBlock.EnumSide.LEFT) return;
		final long platformId = entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
		if (!KrPsdRouteVisibility.hasRoute(platformId)) return;
		final Route route = routeForPlatform(platformId);
		if (route == null) return;
		final int routeIndex = route.getPlatformIdIndex(platformId);
		if (routeIndex < 0) return;

		final Direction facing = top.getValue(BlockPSDTop.FACING);
		final Direction left = facing.getCounterClockWise();
		final CachedRun run = glass ? run(level, pos, facing, left) : null;
		final int glassLeft = run == null ? 0 : run.glassLeft();
		final int glassRight = run == null ? 0 : run.glassRight();
		// Two-times texture density must keep every uploaded segment below the 8192 px atlas limit.
		final int segmentStart = glassLeft / 6 * 6;
		final int glassPanels = glassLeft + glassRight + 1;
		final int panels = door ? 2 : glass ? Math.min(6, glassPanels - segmentStart) : 1;
		final Kind kind = door ? Kind.DOOR : end || colorStripOnly ? Kind.BLANK
				: route.circularState == Route.CircularState.NONE && !hasNextStation(route, routeIndex)
				? Kind.TERMINAL : Kind.ROUTE;
		final int color = 0xFF000000 | route.color;
		final Platform platform = ClientData.DATA_CACHE.platformIdMap.get(platformId);
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		if (station == null) return;
		final String code = KrStationCodeClient.stationNumber(station.id, route.color);
		final String stationCode = stationSuffix(code);
		final String lineCode = lineCode(route);
		final boolean leftward = (top.getValue(BlockPSDTop.ARROW_DIRECTION) & 1) != 0;
		final int open = door && level.getBlockEntity(pos.below()) instanceof KrGuangzhouPsdDoorBlockEntity leaf
				? leaf.getDoorOpenValue() : 0;
		final boolean lampOn = open >= BlockPSDAPGDoorBase.MAX_OPEN_VALUE ||
				open > 0 && (System.currentTimeMillis() / 500) % 2 == 0;
		final String doorNumber = door && level instanceof ClientLevel clientLevel
				? KrDoorNumbering.guangzhouDisplayNumber(KrDoorNumberClient.numberAt(clientLevel, pos.below(2))) : "";
		final SignSpec spec = new SignSpec(kind, panels, glass ? glassPanels : 0,
				glass ? segmentStart : 0, color, lineCode, stationCode,
				platform == null ? "" : platform.name.split("\\|", 2)[0],
				splitName(route.name.split("\\|\\|", 2)[0]),
				splitName(ClientData.DATA_CACHE.getFormattedRouteDestination(route, routeIndex, "")),
				splitName(station.name), nextStation(route, routeIndex),
				glass && kind == Kind.ROUTE ? stops(route, routeIndex) : List.of(), leftward, lampOn);
		if (kind == Kind.ROUTE && spec.stops().isEmpty()) return;
		final ResourceLocation texture = KrGuangzhouPsdTextureCache.get(spec);

		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		UtilitiesClient.rotateYDegrees(matrices, -facing.toYRot());
		UtilitiesClient.rotateZDegrees(matrices, 180);
		matrices.translate(-0.5, 0, 0);
		final float width = door ? 2 : 1;
		final float u0 = glass ? (float) (glassLeft - segmentStart) / panels : 0;
		final float u1 = glass ? (float) (glassLeft - segmentStart + 1) / panels : 1;
		IDrawing.drawTexture(matrices, buffers.getBuffer(RenderType.entityCutout(texture)),
				0, 0, SIGN_Z, width, 1, SIGN_Z, u0, 0, u1, 1,
				Direction.NORTH, 0xFFFFFFFF, light);
		if (door && !doorNumber.isBlank()) {
			final ResourceLocation numberTexture = KrGuangzhouPsdTextureCache.getDoorNumber(doorNumber, color);
			final float stickerZ = SIGN_Z - IGui.SMALL_OFFSET;
			IDrawing.drawTexture(matrices, buffers.getBuffer(RenderType.entityCutout(numberTexture)),
					722F / 640, 544F / 640, stickerZ, 778F / 640, 600F / 640, stickerZ,
					0, 0, 1, 1, Direction.NORTH, 0xFFFFFFFF, light);
		}
		if (end && top.getValue(BlockPSDTop.AIR_LEFT) != top.getValue(BlockPSDTop.AIR_RIGHT)) {
			final boolean exposedLeft = top.getValue(BlockPSDTop.AIR_LEFT);
			final var vertices = buffers.getBuffer(RenderType.entityCutout(texture));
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

	private static boolean isGlass(Level level, BlockPos pos, Direction facing) {
		final BlockState state = level.getBlockState(pos);
		return state.getBlock() instanceof KrGuangzhouPsdTopBlock && state.getValue(BlockPSDTop.FACING) == facing
				&& level.getBlockState(pos.below()).getBlock() instanceof KrGuangzhouPsdGlassBlock;
	}

	private static CachedRun run(Level level, BlockPos pos, Direction facing, Direction left) {
		final Map<BlockPos, CachedRun> world = RUNS.computeIfAbsent(level, ignored -> new HashMap<>());
		final long now = level.getGameTime();
		final CachedRun cached = world.get(pos);
		if (cached != null && cached.facing() == facing && now >= cached.checkedAt()
				&& now - cached.checkedAt() < 10) return cached;
		int glassLeft = 0;
		int glassRight = 0;
		while (glassLeft < MAX_SCAN && isGlass(level, pos.relative(left, glassLeft + 1), facing)) glassLeft++;
		while (glassRight < MAX_SCAN && isGlass(level, pos.relative(left.getOpposite(), glassRight + 1), facing)) glassRight++;
		if (world.size() >= 4096) world.clear();
		final Direction right = left.getOpposite();
		for (int offset = -glassLeft; offset <= glassRight; offset++) {
			world.put(pos.relative(right, offset).immutable(),
					new CachedRun(facing, now, glassLeft + offset, glassRight - offset));
		}
		return world.get(pos);
	}

	private static Route routeForPlatform(long platformId) {
		final long now = System.currentTimeMillis();
		final CachedRoute cached = ROUTES.get(platformId);
		if (cached != null && now >= cached.checkedAt() && now - cached.checkedAt() < 1000) return cached.route();
		final Route route = ClientData.ROUTES.stream()
				.filter(candidate -> !candidate.isHidden && candidate.platformIds.size() > 1 && candidate.containsPlatformId(platformId))
				.min(Comparator.<Route, Boolean>comparing(candidate ->
						!hasNextStation(candidate, candidate.getPlatformIdIndex(platformId)))
						.thenComparingLong(candidate -> candidate.id)).orElse(null);
		if (ROUTES.size() >= 1024) ROUTES.clear();
		ROUTES.put(platformId, new CachedRoute(route, now));
		return route;
	}

	private static String lineCode(Route route) {
		return KrStationCodeClient.lineCode(route.color);
	}

	private static String stationSuffix(String code) {
		return code.contains("-") ? code.substring(code.lastIndexOf('-') + 1) : code;
	}

	private static TextPair nextStation(Route route, int index) {
		final Station current = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(index).platformId);
		for (int i = index + 1; i < route.platformIds.size(); i++) {
			final Station next = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(i).platformId);
			if (next != null && (current == null || next.id != current.id)) return splitName(next.name);
		}
		return TextPair.EMPTY;
	}

	private static boolean hasNextStation(Route route, int index) {
		if (index < 0 || index >= route.platformIds.size()) return false;
		final Station current = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(index).platformId);
		for (int i = index + 1; i < route.platformIds.size(); i++) {
			final Station next = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(i).platformId);
			if (next != null && (current == null || next.id != current.id)) return true;
		}
		return false;
	}

	private static List<Stop> stops(Route route, int currentIndex) {
		final StopKey key = new StopKey(route.id, currentIndex, KrStationCodeClient.revision());
		final CachedStops cached = STOPS.get(key);
		final long now = System.currentTimeMillis();
		if (cached != null && cached.route() == route && now >= cached.checkedAt()
				&& now - cached.checkedAt() < 1000) return cached.stops();
		final List<Stop> stations = new ArrayList<>();
		long previousStationId = -1;
		int currentStop = -1;
		for (int i = 0; i < route.platformIds.size(); i++) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(i).platformId);
			if (station == null) continue;
			if (station.id != previousStationId) {
				stations.add(new Stop(splitName(station.name),
						stationSuffix(KrStationCodeClient.stationNumber(station.id, route.color)),
						false, false, false, transfersAt(station.id, route)));
				previousStationId = station.id;
			}
			if (i == currentIndex) currentStop = stations.size() - 1;
		}
		if (currentStop >= 0) {
			for (int i = 0; i < stations.size(); i++) {
				final Stop stop = stations.get(i);
				// Express-stop flags remain false until an explicit line-level source is added.
				stations.set(i, new Stop(stop.name(), stop.code(), i == currentStop, i < currentStop,
						stop.express(), stop.transfers()));
			}
		}
		final List<Stop> result = List.copyOf(stations);
		if (STOPS.size() >= 128) STOPS.clear();
		STOPS.put(key, new CachedStops(route, now, result));
		return result;
	}

	private static List<KrGuangzhouPsdTextureCache.Transfer> transfersAt(long stationId, Route current) {
		final Map<Integer, KrGuangzhouPsdTextureCache.Transfer> byColor = new LinkedHashMap<>();
		routesAtStation(stationId).stream()
				.filter(candidate -> candidate != current && !candidate.isHidden && candidate.color != current.color)
				.sorted(Comparator.comparingLong(candidate -> candidate.id))
				.forEach(candidate -> byColor.putIfAbsent(candidate.color,
						new KrGuangzhouPsdTextureCache.Transfer(KrStationCodeClient.lineCode(candidate.color),
								splitName(candidate.name.split("\\|\\|", 2)[0]), 0xFF000000 | candidate.color)));
		return List.copyOf(byColor.values());
	}

	private static List<Route> routesAtStation(long stationId) {
		final long now = System.currentTimeMillis();
		if (stationRoutesCheckedAt == 0 || now < stationRoutesCheckedAt || now - stationRoutesCheckedAt >= 5000) {
			final Map<Long, List<Route>> index = new HashMap<>();
			for (final Route route : ClientData.ROUTES) {
				for (final Route.RoutePlatform platform : route.platformIds) {
					final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
					if (station != null) index.computeIfAbsent(station.id, ignored -> new ArrayList<>()).add(route);
				}
			}
			stationRoutes = index;
			stationRoutesCheckedAt = now;
		}
		return stationRoutes.getOrDefault(stationId, List.of());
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
	public boolean shouldRenderOffScreen(KrGuangzhouPsdTopBlockEntity entity) {
		return true;
	}
}
