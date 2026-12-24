package dev.hibari.client.render;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.client.screen.TransitStationData;
import dev.hibari.client.render.GuangzhouPsdTextureCache.BranchNext;
import dev.hibari.client.render.GuangzhouPsdTextureCache.BranchSpec;
import dev.hibari.client.render.GuangzhouPsdTextureCache.Kind;
import dev.hibari.client.render.GuangzhouPsdTextureCache.SignSpec;
import dev.hibari.client.render.GuangzhouPsdTextureCache.Stop;
import dev.hibari.client.render.GuangzhouPsdTextureCache.TextPair;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.PlatformDesign;
import dev.hibari.door.PlatformDesign.Part;
import dev.hibari.station.BranchTopology;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Route;
import org.mtr.core.data.RoutePlatformData;
import org.mtr.core.data.Station;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.BlockPSDTop;
import org.mtr.mod.block.IBlock;
import org.mtr.mod.client.MinecraftClientData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Guangzhou 2017 door signs and route maps, including fork and express rendering. */
final class TransitGuangzhouSigns {
	private static final float FACE_OFFSET = 0.01F;
	private static final float SIGN_Z = 2F / 16 - FACE_OFFSET;
	private record Display(long platformId, int glassPanels, int segmentStart, boolean door, boolean leftward) { }
	private record StopKey(Route route, int currentIndex) { }
	private record BranchKey(Route route, boolean leftward) { }
	private record BranchMatch(Route main, Route branch, int mainUnique, int branchUnique,
			int shared, boolean leftSide) { }
	private static final PsdDisplayCache<Display, SignSpec> SIGNS =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 512, TransitGuangzhouSigns::sign);
	private static final PsdDisplayCache<Long, PsdRouteIndex.GuangzhouCall> ROUTES =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 1024, id -> PsdRouteIndex.forGuangzhou(
					PsdRouteVisibility.routes(id), TransitStationData.platformStations(), PsdDisplayCache::isExpress));
	private static final PsdDisplayCache<StopKey, List<Stop>> STOPS =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 128, TransitGuangzhouSigns::buildStops);
	private static final PsdDisplayCache<BranchKey, BranchMatch> BRANCHES =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 256, TransitGuangzhouSigns::branchFor);

	private TransitGuangzhouSigns() { }

	static void render(Level level, BlockPos pos, BlockState top, BlockState below, Part part,
			PsdGlassRows.Panel run, PoseStack matrices, MultiBufferSource buffers, int light, int overlay) {
		if (part == null) return;
		final boolean door = part == Part.DOOR;
		final boolean glass = part == Part.GLASS;
		final boolean end = part == Part.GLASS_END;
		final boolean colorStrip = part == Part.GLASS_COLOR_STRIP;
		if (!door && !glass && !end && !colorStrip) return;
		if (door && below.getValue(IBlock.SIDE.data) != IBlock.EnumSide.LEFT) return;
		final Direction facing = top.getValue(BlockPSDAPGBase.FACING.data);
		if (!door) TransitGroundGuide.fromCover(level, pos, facing, false, matrices, buffers, overlay);
		final long platformId = TransitPlatformLookup.platformId(level, pos.below(3));
		if (platformId == 0 && !door) return;
		final int glassLeft = glass && run != null ? run.index() : 0;
		final int glassPanels = glass && run != null ? run.count() : 0;
		final int segmentStart = glassLeft / 6 * 6;
		final boolean leftward = (top.getValue(BlockPSDTop.ARROW_DIRECTION.data) & 1) != 0;
		final SignSpec spec = platformId == 0 ? null : SIGNS.get(new Display(platformId, glassPanels, segmentStart, door, leftward));
		if (spec == null) return;
		final int signLight = LevelRenderer.getLightColor(level, pos.relative(facing.getOpposite()));
		final int panelIndex = glass ? glassLeft - segmentStart : 0;
		final int band = (int) (Math.sqrt(pos.distToCenterSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())) / 4);
		final var texture = GuangzhouPsdTextureCache.get(spec, panelIndex, band);

		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		matrices.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		matrices.mulPose(Axis.ZP.rotationDegrees(180));
		matrices.translate(-0.5, 0, 0);
		final var pose = matrices.last();
		if (texture != null) {
			drawTexture(pose, buffers.getBuffer(RenderType.entityCutout(texture.id())),
					0, texture.top(), SIGN_Z, 1, 1, SIGN_Z, 0, texture.v(), 1, 1,
					Direction.NORTH, 0xFFFFFFFF, signLight);
		}
		if (door) {
			final var rightTexture = GuangzhouPsdTextureCache.get(spec, 1, band);
			if (rightTexture != null) {
				drawTexture(pose, buffers.getBuffer(RenderType.entityCutout(rightTexture.id())),
						1, rightTexture.top(), SIGN_Z, 2, 1, SIGN_Z, 0, rightTexture.v(), 1, 1,
						Direction.NORTH, 0xFFFFFFFF, signLight);
			}
		}
		if (texture != null && end && top.getValue(BlockPSDTop.AIR_LEFT.data) != top.getValue(BlockPSDTop.AIR_RIGHT.data)) {
			final boolean exposedLeft = top.getValue(BlockPSDTop.AIR_LEFT.data);
			final var vertices = buffers.getBuffer(RenderType.entityCutout(texture.id()));
			final float outerZ = -0.5F - FACE_OFFSET;
			final float sideX = (exposedLeft ? 6F : 10F) / 16 + (exposedLeft ? FACE_OFFSET : -FACE_OFFSET);
			drawTexture(pose, vertices,
					exposedLeft ? 0 : sideX, texture.top(), outerZ,
					exposedLeft ? sideX : 1, 1, outerZ,
					0, texture.v(), 1, 1, Direction.NORTH, 0xFFFFFFFF, signLight);
			drawTexture(pose, vertices,
					sideX, texture.top(), exposedLeft ? outerZ : SIGN_Z,
					sideX, 1, exposedLeft ? SIGN_Z : outerZ,
					0, texture.v(), 1, 1,
					exposedLeft ? Direction.EAST : Direction.WEST, 0xFFFFFFFF, signLight);
		}
		matrices.popPose();
	}

	private static void drawTexture(PoseStack.Pose pose, VertexConsumer vertices,
			float x1, float y1, float z1, float x2, float y2, float z2,
			float u1, float v1, float u2, float v2, Direction facing, int color, int light) {
		drawVertex(vertices, pose, x1, y2, z1, u1, v2, facing, color, light);
		drawVertex(vertices, pose, x2, y2, z2, u2, v2, facing, color, light);
		drawVertex(vertices, pose, x2, y1, z2, u2, v1, facing, color, light);
		drawVertex(vertices, pose, x1, y1, z1, u1, v1, facing, color, light);
	}

	private static void drawVertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float z,
			float u, float v, Direction facing, int color, int light) {
		vertices.vertex(pose.pose(), x, y, z).color((color >> 16) & 255, (color >> 8) & 255, color & 255, (color >>> 24) & 255)
				.uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
				.normal(pose.normal(), facing.getStepX(), facing.getStepY(), facing.getStepZ()).endVertex();
	}

	private static SignSpec sign(Display display) {
		final long platformId = display.platformId();
		final PsdRouteIndex.GuangzhouCall selected = ROUTES.get(platformId);
		if (selected == null) return null;
		final Route route = selected.call().route();
		final int routeIndex = selected.call().index();
		final int panels = display.door() ? 2 : Math.max(1, Math.min(6, display.glassPanels() - display.segmentStart()));
		final int color = 0xFF000000 | route.getColor();
		final Platform platform = MinecraftClientData.getInstance().platformIdMap.get(platformId);
		final Station station = TransitStationData.stationForPlatform(platformId);
		if (station == null) return null;
		if (!display.door() && display.glassPanels() <= 1) return SignSpec.blank(color);
		final String stationCode = PsdDisplayCache.stationNumber(station.getId(), route.getColor());
		final String lineCode = PsdDisplayCache.lineCode(route.getColor());
		final boolean leftward = display.leftward();
		final Kind kind = display.door() ? Kind.DOOR
				: route.getCircularState() == Route.CircularState.NONE && selected.next() == null
				? Kind.TERMINAL : Kind.ROUTE;
		final BranchMatch branchMatch = kind == Kind.DOOR || kind == Kind.ROUTE
				? BRANCHES.get(new BranchKey(route, leftward)) : null;
		final BranchSpec branch = kind == Kind.ROUTE && branchMatch != null
				? branchSpec(branchMatch, station.getId(), leftward) : null;
		final List<Stop> mapStops = kind == Kind.ROUTE
				? branch == null ? stops(route, routeIndex)
				: branchMainStops(branchMatch, station.getId(), leftward) : List.of();
		final List<BranchNext> branchNext = display.door() ? branchNext(branchMatch, station.getId(), leftward) : List.of();
		final String platformName = platform == null ? "" : platform.getName() == null || platform.getName().isBlank()
				? platform.getStationName() : platform.getName();
		final SignSpec spec = new SignSpec(kind, panels, display.glassPanels(),
				display.segmentStart(), color, lineCode, stationCode,
				platformName.split("\\|", 2)[0],
				splitName(route.getName().split("\\|\\|", 2)[0]),
				splitName(route.getDestination(routeIndex)),
				splitName(station.getName()), selected.next() == null ? TextPair.EMPTY : splitName(selected.next().getName()),
				mapStops, leftward, branch, branchNext);
		if (kind == Kind.ROUTE && spec.stops().isEmpty()) return null;
		return spec;
	}

	private static BranchMatch branchFor(BranchKey key) {
		final var fork = BranchTopology.find(key.route(), PsdRouteVisibility.index().ofColor(key.route().getColor()),
				TransitStationData.platformStations(), key.leftward(), PsdDisplayCache::isExpress);
		if (fork == null) return null;
		final var main = fork.main(fork.editable() ? PsdDisplayCache.mainArm(fork.key()) : null);
		final var branch = main == fork.current() ? fork.other() : fork.current();
		return new BranchMatch(main.route(), branch.route(), main.length(), branch.length(), fork.shared(),
				fork.commonAtEnd() != key.leftward());
	}

	private static int indexAtStation(Route route, long stationId) {
		final Map<Long, Station> stations = TransitStationData.platformStations();
		final var platforms = route.getRoutePlatforms();
		for (int i = 0; i < platforms.size(); i++) {
			final Station station = stationAt(platforms.get(i), stations);
			if (station != null && station.getId() == stationId) return i;
		}
		return -1;
	}

	private static Station stationAt(RoutePlatformData entry, Map<Long, Station> stations) {
		final Platform platform = entry.getPlatform();
		if (platform == null) return null;
		final Station station = stations.get(platform.getId());
		return station != null ? station : platform.area;
	}

	private static TextPair destinationAt(Route route, long currentStationId, long junctionStationId) {
		final int current = indexAtStation(route, currentStationId);
		final int junction = indexAtStation(route, junctionStationId);
		final int index = current >= 0 ? current : Math.max(0, junction);
		final int size = route.getRoutePlatforms().size();
		return splitName(route.getDestination(Math.max(0, Math.min(size - 1, index))));
	}

	private static BranchSpec branchSpec(BranchMatch match, long currentStationId, boolean leftward) {
		final Map<Long, Station> stations = TransitStationData.platformStations();
		final List<Long> mainIds = BranchTopology.stationIds(match.main(), stations);
		if (leftward) Collections.reverse(mainIds);
		final int branchIndex = indexAtStation(match.branch(), currentStationId);
		final List<Stop> displayedBranch = new ArrayList<>(stops(match.branch(), branchIndex));
		if (leftward) Collections.reverse(displayedBranch);
		final int junctionIndex = match.leftSide() ? match.mainUnique() : match.shared() - 1;
		final int safeJunction = Math.max(0, Math.min(mainIds.size() - 1, junctionIndex));
		final long junctionId = mainIds.isEmpty() ? 0 : mainIds.get(safeJunction);
		final int from = match.leftSide() ? 0 : Math.min(match.shared(), displayedBranch.size());
		final int to = match.leftSide() ? Math.min(match.branchUnique(), displayedBranch.size()) : displayedBranch.size();
		final List<Stop> uniqueArm = displayedBranch.subList(from, to);
		final List<Stop> naturalArm = new ArrayList<>(uniqueArm);
		if (leftward) Collections.reverse(naturalArm);
		final List<Stop> displayedArm = branchIndex < 0
				? naturalArm.stream().map(TransitGuangzhouSigns::muted).toList() : naturalArm;
		final boolean sharedCurrent = indexAtStation(match.main(), currentStationId) >= 0
				&& indexAtStation(match.branch(), currentStationId) >= 0;
		return new BranchSpec(displayedArm, junctionIndex, !match.leftSide(), sharedCurrent,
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
				final int sharedIndex = match.leftSide()
						? match.branchUnique() + i - match.mainUnique() : i;
				if (sharedIndex < 0 || sharedIndex >= active.size()) {
					main.set(i, muted(stop));
					continue;
				}
				final Stop progress = active.get(sharedIndex);
				final boolean express = progress.express() || mainIndex >= 0 && stop.express();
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
		final BranchNext main = new BranchNext(mainNext, destinationAt(match.main(), stationId, stationId));
		final BranchNext branch = new BranchNext(branchNext, destinationAt(match.branch(), stationId, stationId));
		return leftward ? List.of(branch, main) : List.of(main, branch);
	}

	private static TextPair nextStation(Route route, int index) {
		final Station next = new PsdRouteIndex.Call(route, index).nextStation(TransitStationData.platformStations());
		return next == null ? TextPair.EMPTY : splitName(next.getName());
	}

	private static List<Stop> stops(Route route, int currentIndex) {
		return STOPS.get(new StopKey(route, currentIndex));
	}

	private static List<Stop> buildStops(StopKey key) {
		final Route route = key.route();
		final int currentIndex = key.currentIndex();
		final List<Stop> stations = new ArrayList<>();
		final Map<Long, Station> byPlatform = TransitStationData.platformStations();
		final var expressStops = PsdRouteVisibility.index().expressStops(route, byPlatform, PsdDisplayCache::isExpress);
		long previousStationId = -1;
		int currentStop = -1;
		final var platforms = route.getRoutePlatforms();
		for (int i = 0; i < platforms.size(); i++) {
			final Station station = stationAt(platforms.get(i), byPlatform);
			if (station == null) continue;
			if (station.getId() != previousStationId) {
				stations.add(new Stop(splitName(station.getName()),
						PsdDisplayCache.stationNumber(station.getId(), route.getColor()),
						false, false, expressStops.contains(station.getId()), transfersAt(station.getId(), route)));
				previousStationId = station.getId();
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
		for (final Route candidate : PsdRouteVisibility.index().atStation(stationId)) {
			if (candidate.getColor() == current.getColor() || byColor.containsKey(candidate.getColor())) continue;
			byColor.put(candidate.getColor(), new GuangzhouPsdTextureCache.Transfer(
					PsdDisplayCache.lineCode(candidate.getColor()),
					splitName(candidate.getName().split("\\|\\|", 2)[0]), 0xFF000000 | candidate.getColor()));
		}
		return List.copyOf(byColor.values());
	}

	static TextPair splitName(String name) {
		if (name == null || name.isBlank()) return TextPair.EMPTY;
		String cjk = "";
		String latin = "";
		for (final String part : name.split("\\|")) {
			if (isCjk(part)) {
				if (cjk.isBlank()) cjk = part.trim();
			} else if (latin.isBlank()) latin = part.trim();
		}
		return new TextPair(cjk, latin);
	}

	private static boolean isCjk(String text) {
		return text.codePoints().anyMatch(code -> Character.isIdeographic(code)
				|| Character.UnicodeBlock.of(code) == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
				|| Character.UnicodeBlock.of(code) == Character.UnicodeBlock.CJK_COMPATIBILITY);
	}
}
