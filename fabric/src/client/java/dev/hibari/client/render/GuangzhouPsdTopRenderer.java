package dev.hibari.client.render;

import dev.hibari.client.network.DoorNumberClient;
import dev.hibari.client.network.StationCodeClient;
import dev.hibari.door.PsdDoorBlock;
import dev.hibari.door.PsdDoorBlockEntity;
import dev.hibari.door.PsdGlassBlock;
import dev.hibari.door.PsdGlassColorStripBlock;
import dev.hibari.door.PsdGlassEndBlock;

import dev.hibari.door.GuangzhouPsdDoorBlock;
import dev.hibari.door.GuangzhouPsdDoorBlockEntity;
import dev.hibari.door.number.DoorNumbering;
import dev.hibari.door.GuangzhouPsdGlassBlock;
import dev.hibari.door.GuangzhouPsdGlassColorStripBlock;
import dev.hibari.door.GuangzhouPsdGlassEndBlock;
import dev.hibari.door.GuangzhouPsdTopBlock;
import dev.hibari.door.GuangzhouPsdTopBlockEntity;
import dev.hibari.client.render.GuangzhouPsdTextureCache.Kind;
import dev.hibari.client.render.GuangzhouPsdTextureCache.BranchNext;
import dev.hibari.client.render.GuangzhouPsdTextureCache.BranchSpec;
import dev.hibari.client.render.GuangzhouPsdTextureCache.SignSpec;
import dev.hibari.client.render.GuangzhouPsdTextureCache.Stop;
import dev.hibari.client.render.GuangzhouPsdTextureCache.TextPair;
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
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.WeakHashMap;

/** Draws Guangzhou's Figma sign variants over the YMTR-controlled door covers. */
public final class GuangzhouPsdTopRenderer extends BlockEntityRendererMapper<GuangzhouPsdTopBlockEntity> {
	// Match the Hoshino cover face and its proven front-face clearance.
	private static final float FACE_OFFSET = 0.01F;
	private static final float SIGN_Z = 2F / 16 - FACE_OFFSET;
	private static final int MAX_SCAN = 128;
	private static final Map<Level, Map<BlockPos, CachedRun>> RUNS = new WeakHashMap<>();
	private static final Map<Long, CachedRoute> ROUTES = new HashMap<>();
	private static final Map<StopKey, CachedStops> STOPS = new HashMap<>();
	private static final Map<BranchKey, CachedBranch> BRANCHES = new HashMap<>();
	private static Map<Long, List<Route>> stationRoutes = Map.of();
	private static long stationRoutesCheckedAt;
	private record CachedRun(Direction facing, long checkedAt, int glassLeft, int glassRight) { }
	private record CachedRoute(Route route, long checkedAt) { }
	private record StopKey(long routeId, int currentIndex, int codeRevision) { }
	private record CachedStops(Route route, long checkedAt, List<Stop> stops) { }
	private record BranchKey(long routeId, boolean leftward) { }
	private record CachedBranch(Route route, long checkedAt, BranchMatch match) { }
	private record BranchMatch(Route main, Route branch, int mainUnique, int branchUnique,
			int shared, boolean leftSide) { }

	public GuangzhouPsdTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		super(dispatcher);
	}

	@Override
	public void render(GuangzhouPsdTopBlockEntity entity, float tickDelta, PoseStack matrices,
			MultiBufferSource buffers, int light, int overlay) {
		final Level level = entity.getLevel();
		if (level == null) return;
		final BlockPos pos = entity.getBlockPos();
		final BlockState top = entity.getBlockState();
		final BlockState below = level.getBlockState(pos.below());
		final Block block = below.getBlock();
		final boolean door = block instanceof GuangzhouPsdDoorBlock;
		final boolean glass = block instanceof GuangzhouPsdGlassBlock;
		final boolean end = block instanceof GuangzhouPsdGlassEndBlock;
		final boolean colorStripOnly = block instanceof GuangzhouPsdGlassColorStripBlock;
		if (!door && !glass && !end && !colorStripOnly) return;
		if (door && below.getValue(BlockPSDAPGDoorBase.SIDE) != IBlock.EnumSide.LEFT) return;
		final Direction facing = top.getValue(BlockPSDTop.FACING);
		final BlockPos signFront = pos.relative(facing.getOpposite());
		final int signLight = LightTexture.pack(level.getBrightness(LightLayer.BLOCK, signFront),
				level.getBrightness(LightLayer.SKY, signFront));
		final Direction left = facing.getCounterClockWise();
		final CachedRun run = glass ? run(level, pos, facing, left) : null;
		final int glassLeft = run == null ? 0 : run.glassLeft();
		final int glassRight = run == null ? 0 : run.glassRight();
		final long platformId = entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
		if (!PsdRouteVisibility.hasRoute(platformId)) return;
		final Route route = routeForPlatform(platformId);
		if (route == null) return;
		final int routeIndex = route.getPlatformIdIndex(platformId);
		if (routeIndex < 0) return;

		// Two-times texture density must keep every uploaded segment below the 8192 px atlas limit.
		final int segmentStart = glassLeft / 6 * 6;
		final int glassPanels = glassLeft + glassRight + 1;
		final int panels = door ? 2 : glass ? Math.min(6, glassPanels - segmentStart) : 1;
		final int color = 0xFF000000 | route.color;
		final Platform platform = ClientData.DATA_CACHE.platformIdMap.get(platformId);
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		if (station == null) return;
		final String code = StationCodeClient.stationNumber(station.id, route.color);
		final String stationCode = stationSuffix(code);
		final String lineCode = lineCode(route);
		final boolean leftward = (top.getValue(BlockPSDTop.ARROW_DIRECTION) & 1) != 0;
		final BranchMatch branchMatch = branchFor(route, leftward);
		final Kind kind = door ? Kind.DOOR : end || colorStripOnly || glassPanels == 1 ? Kind.BLANK
				: route.circularState == Route.CircularState.NONE && !hasNextStation(route, routeIndex)
				? Kind.TERMINAL : Kind.ROUTE;
		final BranchSpec branch = glass && kind == Kind.ROUTE && branchMatch != null
				? branchSpec(branchMatch, station.id, leftward) : null;
		final List<Stop> mapStops = glass && kind == Kind.ROUTE
				? branch == null ? stops(route, routeIndex)
				: branchMainStops(branchMatch, station.id, leftward) : List.of();
		final List<BranchNext> branchNext = door ? branchNext(branchMatch, station.id, leftward) : List.of();
		final int open = door && level.getBlockEntity(pos.below()) instanceof GuangzhouPsdDoorBlockEntity leaf
				? leaf.getDoorOpenValue() : 0;
		final boolean lampOn = open >= BlockPSDAPGDoorBase.MAX_OPEN_VALUE ||
				open > 0 && (System.currentTimeMillis() / 500) % 2 == 0;
		final String doorNumber = door && level instanceof ClientLevel clientLevel
				? DoorNumbering.guangzhouDisplayNumber(DoorNumberClient.numberAt(clientLevel, pos.below(2))) : "";
		final SignSpec spec = new SignSpec(kind, panels, glass ? glassPanels : 0,
				glass ? segmentStart : 0, color, lineCode, stationCode,
				platform == null ? "" : platform.name.split("\\|", 2)[0],
				splitName(route.name.split("\\|\\|", 2)[0]),
				splitName(ClientData.DATA_CACHE.getFormattedRouteDestination(route, routeIndex, "")),
				splitName(station.name), nextStation(route, routeIndex),
				mapStops, leftward, branch, branchNext);
		if (kind == Kind.ROUTE && spec.stops().isEmpty()) return;
		final int panelIndex = glass ? glassLeft - segmentStart : 0;
		final ResourceLocation texture = GuangzhouPsdTextureCache.get(spec, panelIndex);

		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		UtilitiesClient.rotateYDegrees(matrices, -facing.toYRot());
		UtilitiesClient.rotateZDegrees(matrices, 180);
		matrices.translate(-0.5, 0, 0);
		IDrawing.drawTexture(matrices, buffers.getBuffer(RenderType.entityCutout(texture)),
				0, 0, SIGN_Z, 1, 1, SIGN_Z, 0, 0, 1, 1,
				Direction.NORTH, 0xFFFFFFFF, signLight);
		if (door) {
			final ResourceLocation rightTexture = GuangzhouPsdTextureCache.get(spec, 1);
			IDrawing.drawTexture(matrices, buffers.getBuffer(RenderType.entityCutout(rightTexture)),
					1, 0, SIGN_Z, 2, 1, SIGN_Z, 0, 0, 1, 1,
					Direction.NORTH, 0xFFFFFFFF, signLight);
			final ResourceLocation lampTexture = GuangzhouPsdTextureCache.getLamp(lampOn);
			final float lampZ = SIGN_Z - IGui.SMALL_OFFSET;
			IDrawing.drawTexture(matrices, buffers.getBuffer(RenderType.entityCutout(lampTexture)),
					604F / 640, 563F / 640, lampZ, 676F / 640, 600F / 640, lampZ,
					0, 0, 1, 1, Direction.NORTH, 0xFFFFFFFF, lampOn ? IGui.MAX_LIGHT_GLOWING : signLight);
		}
		if (door && !doorNumber.isBlank()) {
			final ResourceLocation numberTexture = GuangzhouPsdTextureCache.getDoorNumber(doorNumber, color);
			final float stickerZ = SIGN_Z - IGui.SMALL_OFFSET;
			IDrawing.drawTexture(matrices, buffers.getBuffer(RenderType.entityCutout(numberTexture)),
					722F / 640, 544F / 640, stickerZ, 778F / 640, 600F / 640, stickerZ,
					0, 0, 1, 1, Direction.NORTH, 0xFFFFFFFF, signLight);
		}
		if (end && top.getValue(BlockPSDTop.AIR_LEFT) != top.getValue(BlockPSDTop.AIR_RIGHT)) {
			final boolean exposedLeft = top.getValue(BlockPSDTop.AIR_LEFT);
			final var vertices = buffers.getBuffer(RenderType.entityCutout(texture));
			final float outerZ = -0.5F - FACE_OFFSET;
			final float sideX = (exposedLeft ? 6F : 10F) / 16 + (exposedLeft ? FACE_OFFSET : -FACE_OFFSET);
			IDrawing.drawTexture(matrices, vertices,
					exposedLeft ? 0 : sideX, 0, outerZ,
					exposedLeft ? sideX : 1, 1, outerZ,
					0, 0, 1, 1, Direction.NORTH, 0xFFFFFFFF, signLight);
			IDrawing.drawTexture(matrices, vertices,
					sideX, 0, exposedLeft ? outerZ : SIGN_Z,
					sideX, 1, exposedLeft ? SIGN_Z : outerZ,
					0, 0, 1, 1,
						exposedLeft ? Direction.EAST : Direction.WEST, 0xFFFFFFFF, signLight);
		}
		matrices.popPose();
	}

	private static boolean isGlass(Level level, BlockPos pos, Direction facing) {
		final BlockState state = level.getBlockState(pos);
		final BlockState below = level.getBlockState(pos.below());
		return state.getBlock() instanceof GuangzhouPsdTopBlock && state.getValue(BlockPSDTop.FACING) == facing
				&& below.getBlock() instanceof GuangzhouPsdGlassBlock
				&& below.getValue(BlockPSDTop.FACING) == facing;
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

	static Route routeForPlatform(long platformId) {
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

	private static BranchMatch branchFor(Route route, boolean leftward) {
		if (route.circularState != Route.CircularState.NONE) return null;
		final BranchKey key = new BranchKey(route.id, leftward);
		final long now = System.currentTimeMillis();
		final CachedBranch cached = BRANCHES.get(key);
		if (cached != null && cached.route() == route && now >= cached.checkedAt()
				&& now - cached.checkedAt() < 1000) return cached.match();
		final List<Long> routeStations = stationIds(route, leftward);
		BranchMatch best = null;
		for (final Route candidate : ClientData.ROUTES) {
			if (candidate == route || candidate.isHidden || candidate.color != route.color
					|| candidate.circularState != Route.CircularState.NONE) continue;
			final List<Long> candidateStations = stationIds(candidate, leftward);
			final int suffix = commonSuffix(routeStations, candidateStations);
			final int prefix = commonPrefix(routeStations, candidateStations);
			final boolean leftSide = suffix >= 2 && exclusiveArms(routeStations, candidateStations, suffix, true);
			final boolean rightSide = !leftSide && prefix >= 2
					&& exclusiveArms(routeStations, candidateStations, prefix, false);
			if (!leftSide && !rightSide) continue;
			final Route main = route.id <= candidate.id ? route : candidate;
			final Route branch = main == route ? candidate : route;
			final int shared = leftSide ? suffix : prefix;
			final BranchMatch match = new BranchMatch(main, branch,
					stationIds(main, leftward).size() - shared,
					stationIds(branch, leftward).size() - shared, shared, leftSide);
			if (best == null || leftSide && !best.leftSide()
					|| leftSide == best.leftSide() && (shared > best.shared()
					|| shared == best.shared() && candidate.id < (best.main() == route ? best.branch().id : best.main().id))) {
				best = match;
			}
		}
		if (BRANCHES.size() >= 256) BRANCHES.clear();
		BRANCHES.put(key, new CachedBranch(route, now, best));
		return best;
	}

	private static List<Long> stationIds(Route route, boolean leftward) {
		final List<Long> ids = new ArrayList<>();
		for (final Route.RoutePlatform platform : route.platformIds) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
			if (station != null && (ids.isEmpty() || ids.get(ids.size() - 1) != station.id)) ids.add(station.id);
		}
		if (leftward) Collections.reverse(ids);
		return ids;
	}

	private static int commonSuffix(List<Long> a, List<Long> b) {
		int count = 0;
		while (count < a.size() && count < b.size()
				&& a.get(a.size() - count - 1).equals(b.get(b.size() - count - 1))) count++;
		return count;
	}

	private static int commonPrefix(List<Long> a, List<Long> b) {
		int count = 0;
		while (count < a.size() && count < b.size() && a.get(count).equals(b.get(count))) count++;
		return count;
	}

	private static boolean exclusiveArms(List<Long> a, List<Long> b, int shared, boolean leftSide) {
		final List<Long> armA = leftSide ? a.subList(0, a.size() - shared) : a.subList(shared, a.size());
		final List<Long> armB = leftSide ? b.subList(0, b.size() - shared) : b.subList(shared, b.size());
		if (armA.isEmpty() || armB.isEmpty()) return false;
		final Set<Long> aSet = new HashSet<>(armA);
		final Set<Long> bSet = new HashSet<>(armB);
		return aSet.stream().noneMatch(bSet::contains);
	}

	private static int indexAtStation(Route route, long stationId) {
		for (int i = 0; i < route.platformIds.size(); i++) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(i).platformId);
			if (station != null && station.id == stationId) return i;
		}
		return -1;
	}

	private static TextPair destinationAt(Route route, long currentStationId, long junctionStationId) {
		final int current = indexAtStation(route, currentStationId);
		final int junction = indexAtStation(route, junctionStationId);
		return splitName(ClientData.DATA_CACHE.getFormattedRouteDestination(route,
				current >= 0 ? current : Math.max(0, junction), ""));
	}

	private static BranchSpec branchSpec(BranchMatch match, long currentStationId, boolean leftward) {
		final List<Long> mainIds = stationIds(match.main(), leftward);
		final int branchIndex = indexAtStation(match.branch(), currentStationId);
		final List<Stop> displayedBranch = new ArrayList<>(stops(match.branch(), branchIndex));
		if (leftward) Collections.reverse(displayedBranch);
		final int junctionIndex = match.leftSide() ? match.mainUnique() : match.shared() - 1;
		final long junctionId = mainIds.get(junctionIndex);
		final List<Stop> uniqueArm = match.leftSide()
				? displayedBranch.subList(0, match.branchUnique())
				: displayedBranch.subList(match.shared(), displayedBranch.size());
		final List<Stop> naturalArm = new ArrayList<>(uniqueArm);
		if (leftward) Collections.reverse(naturalArm);
		final List<Stop> displayedArm = branchIndex < 0
				? naturalArm.stream().map(GuangzhouPsdTopRenderer::muted).toList() : naturalArm;
		final boolean sharedCurrent = indexAtStation(match.main(), currentStationId) >= 0
				&& indexAtStation(match.branch(), currentStationId) >= 0;
		return new BranchSpec(displayedArm,
				junctionIndex, !match.leftSide(), sharedCurrent,
				destinationAt(match.main(), currentStationId, junctionId),
				destinationAt(match.branch(), currentStationId, junctionId));
	}

	private static List<Stop> branchMainStops(BranchMatch match, long currentStationId, boolean leftward) {
		final int mainIndex = indexAtStation(match.main(), currentStationId);
		if (mainIndex >= 0) return stops(match.main(), mainIndex);
		final int branchIndex = indexAtStation(match.branch(), currentStationId);
		final List<Stop> main = new ArrayList<>(stops(match.main(), -1));
		final List<Stop> active = new ArrayList<>(stops(match.branch(), branchIndex));
		if (leftward) {
			Collections.reverse(main);
			Collections.reverse(active);
		}
		for (int i = 0; i < main.size(); i++) {
			final Stop stop = main.get(i);
			final boolean unique = match.leftSide() ? i < match.mainUnique() : i >= match.shared();
			if (unique || branchIndex < 0) {
				main.set(i, muted(stop));
			} else {
				// Shared stations retain the progress of the route actually being used.
				final int sharedIndex = match.leftSide()
						? match.branchUnique() + i - match.mainUnique() : i;
				if (sharedIndex >= active.size()) {
					main.set(i, muted(stop));
					continue;
				}
				final Stop progress = active.get(sharedIndex);
				main.set(i, new Stop(stop.name(), stop.code(), progress.current(),
						progress.passed(), stop.express(), stop.transfers()));
			}
		}
		if (leftward) Collections.reverse(main);
		return List.copyOf(main);
	}

	private static Stop muted(Stop stop) {
		return new Stop(stop.name(), stop.code(), false, false,
				stop.express(), stop.transfers(), true);
	}

	private static List<BranchNext> branchNext(BranchMatch match, long stationId, boolean leftward) {
		if (match == null) return List.of();
		final int mainIndex = indexAtStation(match.main(), stationId);
		final int branchIndex = indexAtStation(match.branch(), stationId);
		if (mainIndex < 0 || branchIndex < 0) return List.of();
		final TextPair mainNext = nextStation(match.main(), mainIndex);
		final TextPair branchNext = nextStation(match.branch(), branchIndex);
		if (mainNext.equals(TextPair.EMPTY) || branchNext.equals(TextPair.EMPTY)
				|| mainNext.equals(branchNext)) return List.of();
		final long junctionId = stationId;
		final BranchNext main = new BranchNext(mainNext, destinationAt(match.main(), stationId, junctionId));
		final BranchNext branch = new BranchNext(branchNext, destinationAt(match.branch(), stationId, junctionId));
		return leftward ? List.of(branch, main) : List.of(main, branch);
	}

	private static String lineCode(Route route) {
		return StationCodeClient.lineCode(route.color);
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
		final StopKey key = new StopKey(route.id, currentIndex, StationCodeClient.revision());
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
						stationSuffix(StationCodeClient.stationNumber(station.id, route.color)),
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

	private static List<GuangzhouPsdTextureCache.Transfer> transfersAt(long stationId, Route current) {
		final Map<Integer, GuangzhouPsdTextureCache.Transfer> byColor = new LinkedHashMap<>();
		routesAtStation(stationId).stream()
				.filter(candidate -> candidate != current && !candidate.isHidden && candidate.color != current.color)
				.sorted(Comparator.comparingLong(candidate -> candidate.id))
				.forEach(candidate -> byColor.putIfAbsent(candidate.color,
						new GuangzhouPsdTextureCache.Transfer(StationCodeClient.lineCode(candidate.color),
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

	static TextPair splitName(String name) {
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
	public boolean shouldRenderOffScreen(GuangzhouPsdTopBlockEntity entity) {
		return true;
	}
}
