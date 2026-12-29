package dev.hibari.client.render;

import dev.hibari.client.network.DoorLampClient;

import dev.hibari.client.network.DoorNumberClient;
import dev.hibari.station.BranchTopology;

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
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 1024, id -> PsdRouteIndex.forGuangzhou(
					PsdRouteVisibility.routes(id), ClientData.DATA_CACHE.platformIdToStation, PsdDisplayCache::isExpress));
	private static final PsdDisplayCache<StopKey, List<Stop>> STOPS =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 128, GuangzhouPsdTopRenderer::buildStops);
	private static final PsdDisplayCache<BranchKey, BranchMatch> BRANCHES =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 256, GuangzhouPsdTopRenderer::branchFor);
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
		if (!door) GroundGuideRenderer.fromCover(level, pos, facing, emergency, matrices, buffers, overlay);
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
					&& DoorLampClient.lit(level, pos.below(2), PsdLampRenderer.lit(leaf.getDoorOpenValue()));
			PsdLampRenderer.GUANGZHOU.render(facing, lit, matrices, buffers, signLight, overlay);
		}
		if (spec == null) return;
		final String doorNumber = door && level instanceof ClientLevel clientLevel
				? DoorNumbering.guangzhouDisplayNumber(DoorNumberClient.numberAt(clientLevel, pos.below(2))) : "";
		final int panelIndex = glass ? glassLeft - segmentStart : 0;
		//? if <1.18 {
		/*
		final int band = (int) (Math.sqrt(net.minecraft.world.phys.Vec3.atCenterOf(pos).distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())) / 4);
		*/
		//? } else {
		final int band = (int) (Math.sqrt(pos.distToCenterSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())) / 4);
		//? }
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
		final String stationCode = PsdDisplayCache.stationNumber(station.id, route.color);
		final String lineCode = PsdDisplayCache.lineCode(route.color);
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
		var fork = BranchTopology.find(key.route(), PsdRouteVisibility.index().ofColor(key.route().color),
				ClientData.DATA_CACHE.platformIdToStation, key.leftward(), PsdDisplayCache::isExpress);
		if (fork == null) return null;
		var main = fork.main(fork.editable() ? PsdDisplayCache.mainArm(fork.key()) : null);
		var branch = main == fork.current() ? fork.other() : fork.current();
		return new BranchMatch(main.route(), branch.route(), main.length(), branch.length(), fork.shared(),
				fork.commonAtEnd() != key.leftward());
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
		final List<Long> mainIds = BranchTopology.stationIds(match.main(), ClientData.DATA_CACHE.platformIdToStation);
		if (leftward) Collections.reverse(mainIds);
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
		final int branchIndex = indexAtStation(match.branch(), currentStationId);
		if (branchIndex < 0) return stops(match.main(), mainIndex);
		final List<Stop> main = new ArrayList<>(stops(match.main(), mainIndex));
		final List<Stop> active = new ArrayList<>(stops(match.branch(), branchIndex));
		if (leftward) {
			Collections.reverse(main);
			Collections.reverse(active);
		}
		for (int i = 0; i < main.size(); i++) {
			final Stop stop = main.get(i);
			final boolean unique = match.leftSide() ? i < match.mainUnique() : i >= match.shared();
			if (unique) {
				if (mainIndex < 0) main.set(i, muted(stop));
			} else {
				// Shared stations retain the progress of the route actually being used.
				final int sharedIndex = match.leftSide()
						? match.branchUnique() + i - match.mainUnique() : i;
				if (sharedIndex >= active.size()) {
					main.set(i, muted(stop));
					continue;
				}
				final Stop progress = active.get(sharedIndex);
				// On the trunk both services can be boarded; past the fork only the active arm can.
				boolean express = progress.express() || mainIndex >= 0 && stop.express();
				main.set(i, new Stop(stop.name(), stop.code(), progress.current(),
						progress.passed(), express, stop.transfers()));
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
		final var expressStops = PsdRouteVisibility.index().expressStops(route,
				ClientData.DATA_CACHE.platformIdToStation, PsdDisplayCache::isExpress);
		long previousStationId = -1;
		int currentStop = -1;
		for (int i = 0; i < route.platformIds.size(); i++) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(i).platformId);
			if (station == null) continue;
			if (station.id != previousStationId) {
				stations.add(new Stop(splitName(station.name),
						PsdDisplayCache.stationNumber(station.id, route.color),
						false, false, expressStops.contains(station.id), transfersAt(station.id, route)));
				previousStationId = station.id;
			}
			if (i == currentIndex) currentStop = stations.size() - 1;
		}
		if (currentStop >= 0) {
			for (int i = 0; i < stations.size(); i++) {
				final Stop stop = stations.get(i);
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
