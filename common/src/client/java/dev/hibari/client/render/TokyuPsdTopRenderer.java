package dev.hibari.client.render;

import dev.hibari.client.network.StationCodeClient;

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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Automatically alternates route glass / door / direction glass / door across one Tokyu run. */
public final class TokyuPsdTopRenderer extends BlockEntityRendererMapper<TokyuPsdTopBlockEntity> {
	private record Display(long platformId, Kind kind, int panels, int routePanels, int segmentStart, boolean leftward) { }
	private static final PsdDisplayCache<Display, SignSpec> SIGNS =
			new PsdDisplayCache<>(512, TokyuPsdTopRenderer::sign);
	private static final PsdDisplayCache<Long, List<Stop>> STOPS =
			new PsdDisplayCache<>(128, TokyuPsdTopRenderer::stops);
	private static final PsdDisplayCache<Boolean, PsdRouteIndex> ROUTE_INDEX = new PsdDisplayCache<>(1,
			ignored -> new PsdRouteIndex(ClientData.ROUTES, ClientData.DATA_CACHE.platformIdToStation));
	private static final Pattern TRANSFER_NUMBER = Pattern.compile(
			"(?i)(?:line\\s*|\\p{IsHan}*(?:地铁|地鐵|轨道交通|軌道交通)\\s*)?([0-9０-９]+)(?:\\s*[号號]?[线線])?");
	private static final float SIGN_Z = 2F / 16 - IGui.SMALL_OFFSET;
	private static final int MAX_SCAN = 128;
	private static final Map<Level, Map<BlockPos, CachedRun>> RUNS = new WeakHashMap<>();
	private record CachedRun(Direction facing, long checkedAt, int glassLeft, int glassRight, int doorGroupsToLeft) { }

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
		final boolean glass = block instanceof TokyuPsdGlassBlock;
		final boolean end = block instanceof TokyuPsdGlassEndBlock;
		final boolean colorStripOnly = block instanceof TokyuPsdGlassColorStripBlock;
		if (!door && !glass && !end && !colorStripOnly) return;
		if (door && below.getValue(BlockPSDAPGDoorBase.SIDE) != IBlock.EnumSide.LEFT) return;
		final long platformId = entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
		if (platformId == 0) return;

		final Direction facing = top.getValue(BlockPSDTop.FACING);
		final Direction left = facing.getCounterClockWise();
		final CachedRun run = glass ? run(level, pos, facing, left) : null;
		final int glassLeft = run == null ? 0 : run.glassLeft();
		final int glassRight = run == null ? 0 : run.glassRight();
		final int segmentStart = glassLeft / 8 * 8;
		final int glassPanels = glassLeft + glassRight + 1;
		final int panels = door ? 2 : glass ? Math.min(8, glassPanels - segmentStart) : 1;
		final int doorGroupsToLeft = run == null ? 0 : run.doorGroupsToLeft();
		final Kind kind = door ? Kind.DOOR : end || colorStripOnly || glassPanels == 1 ? Kind.END
				: doorGroupsToLeft % 2 == 0 ? Kind.ROUTE : Kind.DIRECTION;
		final boolean leftward = kind != Kind.END && (top.getValue(BlockPSDTop.ARROW_DIRECTION) & 1) != 0;
		final SignSpec spec = SIGNS.get(new Display(platformId, kind, panels, kind == Kind.ROUTE ? glassPanels : 0,
				kind == Kind.ROUTE ? segmentStart : 0, leftward));
		if (spec == null) return;
		final int open = door && level.getBlockEntity(pos.below()) instanceof TokyuPsdDoorBlockEntity leaf
				? leaf.getDoorOpenValue() : 0;
		final boolean lampOn = open >= BlockPSDAPGDoorBase.MAX_OPEN_VALUE ||
				open > 0 && (System.currentTimeMillis() / 500) % 2 == 0;
		final ResourceLocation texture = TokyuPsdTextureCache.get(spec);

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
		if (door && lampOn) {
			// Use the shared independent yellow face in the existing 50 x 13 px lamp.
			final float lampZ = SIGN_Z - 0.001F;
			IDrawing.drawTexture(matrices, buffers.getBuffer(RenderType.entityCutout(PsdLampTexture.lit())),
					359F / 384, 371F / 384, lampZ, 409F / 384, 1, lampZ,
					0, 0, 1, 1,
					Direction.NORTH, 0xFFFFFFFF, IGui.MAX_LIGHT_GLOWING);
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
		return state.getBlock() instanceof TokyuPsdTopBlock && state.getValue(BlockPSDTop.FACING) == facing
				&& level.getBlockState(pos.below()).getBlock() instanceof TokyuPsdGlassBlock;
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
		final int groups = doorGroupsToLeft(level, pos.relative(left, glassLeft), left, facing);
		final Direction right = left.getOpposite();
		final int first = glassLeft == MAX_SCAN ? 0 : -glassLeft;
		final int last = glassRight == MAX_SCAN ? 0 : Math.min(glassRight, MAX_SCAN - glassLeft);
		if (world.size() + last - first + 1 > 4096) world.clear();
		for (int offset = first; offset <= last; offset++) {
			world.put(pos.relative(right, offset).immutable(), new CachedRun(facing, now,
					glassLeft + offset, Math.min(MAX_SCAN, glassRight - offset), groups));
		}
		return world.get(pos);
	}

	/** Count complete door groups, not individual leaves; stop at a break in the Tokyu run. */
	private static int doorGroupsToLeft(Level level, BlockPos glassStart, Direction left, Direction facing) {
		int groups = 0;
		boolean previousDoor = false;
		for (int distance = 1; distance <= MAX_SCAN; distance++) {
			final BlockPos cursor = glassStart.relative(left, distance);
			final BlockState top = level.getBlockState(cursor);
			if (!(top.getBlock() instanceof TokyuPsdTopBlock) || top.getValue(BlockPSDTop.FACING) != facing) break;
			final Block below = level.getBlockState(cursor.below()).getBlock();
			final boolean isDoor = below instanceof TokyuPsdDoorBlock;
			if (!isDoor && !(below instanceof TokyuPsdGlassBlock)
					&& !(below instanceof TokyuPsdGlassColorStripBlock)
					&& !(below instanceof TokyuPsdGlassEndBlock)) break;
			if (isDoor && !previousDoor) groups++;
			previousDoor = isDoor;
		}
		return groups;
	}

	private static SignSpec sign(Display display) {
		final long platformId = display.platformId();
		final List<Route> routes = PsdRouteVisibility.routes(platformId);
		if (routes.isEmpty()) return null;
		final Route route = routes.get(0);
		final int color = 0xFF000000 | route.color;
		if (display.kind() == Kind.END) {
			return new SignSpec(Kind.END, 1, 0, 0, color, "", "", "", "", "",
					TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, List.of(), false);
		}
		final int routeIndex = route.getPlatformIdIndex(platformId);
		if (routeIndex < 0) return null;
		final Platform platform = ClientData.DATA_CACHE.platformIdMap.get(platformId);
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		final String code = station == null ? "" : StationCodeClient.stationNumber(station.id, route.color);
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
		return StationCodeClient.lineCode(route.color);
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
		return station == null ? "" : stationSuffix(StationCodeClient.stationNumber(station.id, route.color));
	}

	private static List<Stop> stops(long platformId) {
		final List<Route> routes = PsdRouteVisibility.routes(platformId);
		if (routes.isEmpty()) return List.of();
		final Route route = routes.get(0);
		final int currentIndex = route.getPlatformIdIndex(platformId);
		if (currentIndex < 0) return List.of();
		final PsdRouteIndex index = ROUTE_INDEX.get(true);
		final List<Stop> stations = new ArrayList<>();
		long previousStationId = -1;
		int currentStationIndex = -1;
		for (int i = 0; i < route.platformIds.size(); i++) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(i).platformId);
			if (station == null) continue;
			if (station.id != previousStationId) {
				stations.add(new Stop(splitName(station.name),
						stationSuffix(StationCodeClient.stationNumber(station.id, route.color)), false,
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
			final String code = previous == null ? StationCodeClient.lineCode(route.color) : previous.code();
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
