package dev.hibari.client.render;

import dev.hibari.client.network.DoorNumberClient;

import dev.hibari.door.GuangzhouPsdDoorBlock;
import dev.hibari.door.SwingEmergencyDoorBlock;
import dev.hibari.door.GuangzhouPsdDoorBlockEntity;
import dev.hibari.door.number.DoorNumbering;
import dev.hibari.door.GuangzhouPsdGlassBlock;
import dev.hibari.door.GuangzhouPsdGlassColorStripBlock;
import dev.hibari.door.GuangzhouPsdGlassEndBlock;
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
import net.minecraft.client.Minecraft;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

/** Draws Guangzhou's Figma sign variants over the YMTR-controlled door covers. */
public final class GuangzhouPsdTopRenderer extends BlockEntityRendererMapper<GuangzhouPsdTopBlockEntity> {
	// Match the Hoshino cover face and its proven front-face clearance.
	private static final float FACE_OFFSET = 0.01F;
	private static final float SIGN_Z = 2F / 16 - FACE_OFFSET;
	private record Display(long platformId, int glassPanels, int segmentStart, boolean door, boolean leftward) { }
	private record StopKey(Route route, int currentIndex) { }
	private record BranchKey(Route route, boolean leftward) { }
	private static final PsdDisplayCache<Display, SignSpec> SIGNS =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 512, GuangzhouPsdTopRenderer::sign);
	private static final PsdDisplayCache<Long, PsdRouteIndex.GuangzhouCall> ROUTES =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.ROUTES, 1024, id -> PsdRouteIndex.forGuangzhou(
					PsdRouteVisibility.routes(id), ClientData.DATA_CACHE.platformIdToStation));
	private static final PsdDisplayCache<StopKey, List<Stop>> STOPS =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 128, GuangzhouPsdTopRenderer::buildStops);
	private static final PsdDisplayCache<BranchKey, BranchMatch> BRANCHES =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.ROUTES, 256, GuangzhouPsdTopRenderer::branchFor);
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
		final boolean emergency = SwingEmergencyDoorBlock.supports(below, top);
		if (emergency) SwingEmergencyRenderer.GUANGZHOU.draw(entity, below, level, tickDelta, matrices, buffers, overlay);
		final var part = emergency ? below.getValue(SwingEmergencyDoorBlock.PART) : null;
		final boolean glass = block instanceof GuangzhouPsdGlassBlock || emergency && part.width > 1;
		final boolean end = block instanceof GuangzhouPsdGlassEndBlock || emergency && part.width == 1;
		final boolean colorStripOnly = block instanceof GuangzhouPsdGlassColorStripBlock;
		if (!door && !glass && !end && !colorStripOnly) return;
		if (door && below.getValue(BlockPSDAPGDoorBase.SIDE) != IBlock.EnumSide.LEFT) return;
		final Direction facing = top.getValue(BlockPSDTop.FACING);
		if (!door && !emergency) GroundGuideRenderer.fromCover(level, pos, facing, matrices, buffers, overlay);
		final boolean cover = PsdRenderBatch.visible(buffers, PsdRenderBounds.cover(pos, facing, door));
		final boolean waist = !emergency && !door && PsdRenderBatch.visible(buffers, PsdRenderBounds.waist(pos));
		if (!cover && !waist) return;
		// Only ordinary glass needs the row for the route map. A visible waist needs no route.
		final PsdGlassRows.Panel run = !emergency && (waist || glass)
				? GuangzhouGlassWaistRenderer.render(level, pos, facing, below, matrices, buffers, overlay, waist) : null;
		if (!cover) return;
		final long platformId = entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
		if (platformId == 0 && !door) return;
		// Strip-only covers still use the complete glass waist below them.
		final int glassLeft = emergency ? part.column : glass && run != null ? run.index() : 0;
		final int glassPanels = emergency && glass ? part.width : glass && run != null ? run.count() : 0;
		final int segmentStart = glassLeft / 6 * 6;
		final boolean leftward = (top.getValue(BlockPSDTop.ARROW_DIRECTION) & 1) != 0;
		final SignSpec spec = platformId == 0 ? null : SIGNS.get(new Display(platformId, glassPanels, segmentStart, door, leftward));
		if (spec == null && !door) return;
		final BlockPos signFront = pos.relative(facing.getOpposite());
		final int signLight = LightTexture.pack(level.getBrightness(LightLayer.BLOCK, signFront),
				level.getBrightness(LightLayer.SKY, signFront));
		if (door) {
			boolean lit = spec != null && level.getBlockEntity(pos.below()) instanceof GuangzhouPsdDoorBlockEntity leaf
					&& PsdLampRenderer.lit(leaf.getDoorOpenValue());
			PsdLampRenderer.GUANGZHOU.render(facing, lit, matrices, buffers, signLight, overlay);
		}
		if (spec == null) return;
		final String doorNumber = door && level instanceof ClientLevel clientLevel
				? DoorNumbering.guangzhouDisplayNumber(DoorNumberClient.numberAt(clientLevel, pos.below(2))) : "";
		final int panelIndex = glass ? glassLeft - segmentStart : 0;
		final int band = (int) (Math.sqrt(pos.distToCenterSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())) / 4);
		final var texture = GuangzhouPsdTextureCache.get(spec, panelIndex, band);

		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		UtilitiesClient.rotateYDegrees(matrices, -facing.toYRot());
		UtilitiesClient.rotateZDegrees(matrices, 180);
		matrices.translate(-0.5, 0, 0);
		if (texture != null) {
			IDrawing.drawTexture(matrices, PsdRenderBatch.buffer(buffers, RenderType.entityCutout(texture.id())),
					0, texture.top(), SIGN_Z, 1, 1, SIGN_Z, 0, texture.v(), 1, 1,
					Direction.NORTH, 0xFFFFFFFF, signLight);
		}
		if (door) {
			final var rightTexture = GuangzhouPsdTextureCache.get(spec, 1, band);
			if (rightTexture != null) {
				IDrawing.drawTexture(matrices, PsdRenderBatch.buffer(buffers, RenderType.entityCutout(rightTexture.id())),
						1, rightTexture.top(), SIGN_Z, 2, 1, SIGN_Z, 0, rightTexture.v(), 1, 1,
						Direction.NORTH, 0xFFFFFFFF, signLight);
			}
		}
		if (door && !doorNumber.isBlank()) {
			final ResourceLocation numberTexture = GuangzhouPsdTextureCache.getDoorNumber(doorNumber, spec.lineColor());
			final float stickerZ = SIGN_Z - IGui.SMALL_OFFSET;
			if (numberTexture != PsdRenderBatch.TRANSPARENT) {
				IDrawing.drawTexture(matrices, PsdRenderBatch.buffer(buffers, RenderType.entityCutout(numberTexture)),
						722F / 640, 544F / 640, stickerZ, 778F / 640, 600F / 640, stickerZ,
						0, 0, 1, 1, Direction.NORTH, 0xFFFFFFFF, signLight);
			}
		}
		if (texture != null && end && top.getValue(BlockPSDTop.AIR_LEFT) != top.getValue(BlockPSDTop.AIR_RIGHT)) {
			final boolean exposedLeft = top.getValue(BlockPSDTop.AIR_LEFT);
			final var vertices = PsdRenderBatch.buffer(buffers, RenderType.entityCutout(texture.id()));
			final float outerZ = -0.5F - FACE_OFFSET;
			final float sideX = (exposedLeft ? 6F : 10F) / 16 + (exposedLeft ? FACE_OFFSET : -FACE_OFFSET);
			IDrawing.drawTexture(matrices, vertices,
					exposedLeft ? 0 : sideX, texture.top(), outerZ,
					exposedLeft ? sideX : 1, 1, outerZ,
					0, texture.v(), 1, 1, Direction.NORTH, 0xFFFFFFFF, signLight);
			IDrawing.drawTexture(matrices, vertices,
					sideX, texture.top(), exposedLeft ? outerZ : SIGN_Z,
					sideX, 1, exposedLeft ? SIGN_Z : outerZ,
					0, texture.v(), 1, 1,
						exposedLeft ? Direction.EAST : Direction.WEST, 0xFFFFFFFF, signLight);
		}
		matrices.popPose();
	}

	private static SignSpec sign(Display display) {
		final long platformId = display.platformId();
		final PsdRouteIndex.GuangzhouCall selected = ROUTES.get(platformId);
		if (selected == null) return null;
		final Route route = selected.call().route();
		final int routeIndex = selected.call().index();
		final int panels = display.door() ? 2 : Math.max(1, Math.min(6, display.glassPanels() - display.segmentStart()));
		final int color = 0xFF000000 | route.color;
		final Platform platform = ClientData.DATA_CACHE.platformIdMap.get(platformId);
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platformId);
		if (station == null) return null;
		if (!display.door() && display.glassPanels() <= 1) return SignSpec.blank(color);
		final String code = PsdDisplayCache.stationNumber(station.id, route.color);
		final String stationCode = stationSuffix(code);
		final String lineCode = lineCode(route);
		final boolean leftward = display.leftward();
		final Kind kind = display.door() ? Kind.DOOR
				: route.circularState == Route.CircularState.NONE && selected.next() == null
				? Kind.TERMINAL : Kind.ROUTE;
		final BranchMatch branchMatch = kind == Kind.DOOR || kind == Kind.ROUTE
				? BRANCHES.get(new BranchKey(route, leftward)) : null;
		final BranchSpec branch = kind == Kind.ROUTE && branchMatch != null
				? branchSpec(branchMatch, station.id, leftward) : null;
		final List<Stop> mapStops = kind == Kind.ROUTE
				? branch == null ? stops(route, routeIndex)
				: branchMainStops(branchMatch, station.id, leftward) : List.of();
		final List<BranchNext> branchNext = display.door() ? branchNext(branchMatch, station.id, leftward) : List.of();
		final SignSpec spec = new SignSpec(kind, panels, display.glassPanels(),
				display.segmentStart(), color, lineCode, stationCode,
				platform == null ? "" : platform.name.split("\\|", 2)[0],
				splitName(route.name.split("\\|\\|", 2)[0]),
				splitName(ClientData.DATA_CACHE.getFormattedRouteDestination(route, routeIndex, "")),
				splitName(station.name), selected.next() == null ? TextPair.EMPTY : splitName(selected.next().name),
				mapStops, leftward, branch, branchNext);
		if (kind == Kind.ROUTE && spec.stops().isEmpty()) return null;
		return spec;
	}

	private static BranchMatch branchFor(BranchKey key) {
		final Route route = key.route();
		final boolean leftward = key.leftward();
		if (route.circularState != Route.CircularState.NONE) return null;
		final List<Long> routeStations = stationIds(route, leftward);
		BranchMatch best = null;
		for (final Route candidate : PsdRouteVisibility.index().ofColor(route.color)) {
			if (candidate == route || candidate.circularState != Route.CircularState.NONE) continue;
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
					(main == route ? routeStations : candidateStations).size() - shared,
					(branch == route ? routeStations : candidateStations).size() - shared, shared, leftSide);
			if (best == null || leftSide && !best.leftSide()
					|| leftSide == best.leftSide() && (shared > best.shared()
					|| shared == best.shared() && candidate.id < (best.main() == route ? best.branch().id : best.main().id))) {
				best = match;
			}
		}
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
		return PsdDisplayCache.lineCode(route.color);
	}

	private static String stationSuffix(String code) {
		return code.contains("-") ? code.substring(code.lastIndexOf('-') + 1) : code;
	}

	private static TextPair nextStation(Route route, int index) {
		Station next = new PsdRouteIndex.Call(route, index).nextStation(ClientData.DATA_CACHE.platformIdToStation);
		return next == null ? TextPair.EMPTY : splitName(next.name);
	}

	private static List<Stop> stops(Route route, int currentIndex) {
		return STOPS.get(new StopKey(route, currentIndex));
	}

	private static List<Stop> buildStops(StopKey key) {
		final Route route = key.route();
		final int currentIndex = key.currentIndex();
		final List<Stop> stations = new ArrayList<>();
		long previousStationId = -1;
		int currentStop = -1;
		for (int i = 0; i < route.platformIds.size(); i++) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(i).platformId);
			if (station == null) continue;
			if (station.id != previousStationId) {
				stations.add(new Stop(splitName(station.name),
						stationSuffix(PsdDisplayCache.stationNumber(station.id, route.color)),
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
		return List.copyOf(stations);
	}

	private static List<GuangzhouPsdTextureCache.Transfer> transfersAt(long stationId, Route current) {
		final Map<Integer, GuangzhouPsdTextureCache.Transfer> byColor = new LinkedHashMap<>();
		for (Route candidate : PsdRouteVisibility.index().atStation(stationId)) {
			if (candidate.color == current.color || byColor.containsKey(candidate.color)) continue;
			byColor.put(candidate.color, new GuangzhouPsdTextureCache.Transfer(PsdDisplayCache.lineCode(candidate.color),
					splitName(candidate.name.split("\\|\\|", 2)[0]), 0xFF000000 | candidate.color));
		}
		return List.copyOf(byColor.values());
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
