package dev.hibari.client.render;

import dev.hibari.client.render.PsdGlassRows.Column;
import dev.hibari.client.render.TokyuPsdTextureCache.Kind;
import dev.hibari.client.render.TokyuPsdTextureCache.SignSpec;
import dev.hibari.client.render.TokyuPsdTextureCache.Stop;
import dev.hibari.client.render.TokyuPsdTextureCache.TextPair;
import dev.hibari.client.render.TokyuPsdTextureCache.Transfer;
import dev.hibari.client.screen.TransitStationData;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.PlatformDesign.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Route;
import org.mtr.core.data.Station;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.BlockPSDTop;
import org.mtr.mod.block.IBlock;
import org.mtr.mod.client.MinecraftClientData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tokyu alternating route glass, door sign, direction glass and end covers. */
final class TransitTokyuSigns {
	private record Display(long platformId, Kind kind, int panels, int routePanels, int segmentStart, boolean leftward) { }
	private static final PsdDisplayCache<Display, SignSpec> SIGNS =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 512, TransitTokyuSigns::sign);
	private static final PsdDisplayCache<Long, List<Stop>> STOPS =
			new PsdDisplayCache<>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 128, TransitTokyuSigns::stops);
	private static final Pattern TRANSFER_NUMBER = Pattern.compile(
			"(?i)(?:line\\s*|\\p{IsHan}*(?:地铁|地鐵|轨道交通|軌道交通)\\s*)?([0-9０-９]+)(?:\\s*[号號]?[线線])?");
	private static final float SMALL_OFFSET = 0.003125F;
	private static final float SIGN_Z = 2F / 16 - SMALL_OFFSET;
	private static final PsdGlassRows RUNS = new PsdGlassRows();

	private TransitTokyuSigns() { }

	static void clearRuns() {
		RUNS.clear();
	}

	static void render(Level level, BlockPos pos, BlockState topState, BlockState belowState, Part part,
			PoseStack matrices, MultiBufferSource buffers, int light, int overlay) {
		if (part == null) return;
		final boolean door = part == Part.DOOR;
		final boolean end = part == Part.GLASS_END;
		final boolean glass = part == Part.GLASS;
		final boolean colorStrip = part == Part.GLASS_COLOR_STRIP;
		if (!door && !glass && !end && !colorStrip) return;
		if (door && belowState.getValue(IBlock.SIDE.data) != IBlock.EnumSide.LEFT) return;
		final Direction facing = topState.getValue(BlockPSDAPGBase.FACING.data);
		final long platformId = TransitPlatformLookup.platformId(level, pos.below(3));
		if (platformId == 0 && !door) return;
		final PsdGlassRows.Panel run = glass
				? RUNS.get(pos, facing, level.getGameTime(), Column.GLASS, cursor -> neighbor(level, cursor, facing))
				: null;
		final int glassLeft = run == null ? 0 : run.index();
		final int glassPanels = run == null ? 1 : Math.max(1, run.count());
		final int segmentStart = glassLeft / 8 * 8;
		final int panels = door ? 2 : Math.min(8, glassPanels - segmentStart);
		final Kind kind = door ? Kind.DOOR : glassPanels == 1 ? Kind.END
				: run.doorsToLeft() % 2 == 0 ? Kind.ROUTE : Kind.DIRECTION;
		final boolean leftward = kind != Kind.END && (topState.getValue(BlockPSDTop.ARROW_DIRECTION.data) & 1) != 0;
		final SignSpec spec = platformId == 0 ? null : SIGNS.get(new Display(platformId, kind, panels,
				kind == Kind.ROUTE ? glassPanels : 0, kind == Kind.ROUTE ? segmentStart : 0, leftward));
		if (spec == null) return;
		final ResourceLocation texture = TokyuPsdTextureCache.get(spec);
		if (texture == null) return;

		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		matrices.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		matrices.mulPose(Axis.ZP.rotationDegrees(180));
		matrices.translate(-0.5, 0, 0);
		final var pose = matrices.last();
		final float width = door ? 2 : 1;
		final float u0 = glass ? (float) (glassLeft - segmentStart) / panels : 0;
		final float u1 = glass ? (float) (glassLeft - segmentStart + 1) / panels : 1;
		final var vertices = buffers.getBuffer(RenderType.entityCutout(texture));
		TransitPsdDraw.texture(pose, vertices, 0, 0, SIGN_Z, width, 1, SIGN_Z, u0, 0, u1, 1,
				Direction.NORTH, 0xFFFFFFFF, light);
		if (end && topState.getValue(BlockPSDTop.AIR_LEFT.data) != topState.getValue(BlockPSDTop.AIR_RIGHT.data)) {
			final boolean exposedLeft = topState.getValue(BlockPSDTop.AIR_LEFT.data);
			final float outerZ = -0.5F - SMALL_OFFSET;
			final float sideX = (exposedLeft ? 6F : 10F) / 16 + (exposedLeft ? SMALL_OFFSET : -SMALL_OFFSET);
			TransitPsdDraw.texture(pose, vertices,
					exposedLeft ? 0 : sideX, 0, outerZ,
					exposedLeft ? sideX : 1, 1, outerZ,
					0, 0, 1, 1, Direction.NORTH, 0xFFFFFFFF, light);
			TransitPsdDraw.texture(pose, vertices,
					sideX, 0, exposedLeft ? outerZ : SIGN_Z,
					sideX, 1, exposedLeft ? SIGN_Z : outerZ,
					0, 0, 1, 1,
					exposedLeft ? Direction.EAST : Direction.WEST, 0xFFFFFFFF, light);
		}
		matrices.popPose();
	}

	private static Column neighbor(Level level, BlockPos pos, Direction facing) {
		if (!level.hasChunkAt(pos)) return Column.UNLOADED;
		final BlockState top = level.getBlockState(pos);
		final BlockState support = level.getBlockState(pos.below());
		if (!HibariRailworksFacilities.isCover(support.getBlock(), top.getBlock())
				|| top.getValue(BlockPSDAPGBase.FACING.data) != facing) return Column.GAP;
		final Part part = HibariRailworksFacilities.part(support.getBlock());
		if (part == Part.GLASS) return Column.GLASS;
		if (part == Part.DOOR) return Column.DOOR;
		if (part == Part.GLASS_COLOR_STRIP || part == Part.GLASS_END) return Column.SPACER;
		return Column.GAP;
	}

	private static SignSpec sign(Display display) {
		final long platformId = display.platformId();
		final List<PsdRouteIndex.Call> routes = PsdRouteVisibility.routes(platformId);
		if (routes.isEmpty()) return null;
		final Route route = routes.get(0).route();
		final int color = 0xFF000000 | route.getColor();
		if (display.kind() == Kind.END) {
			return new SignSpec(Kind.END, 1, 0, 0, color, "", "", "", "", "",
					TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY,
					List.of(), false);
		}
		final int routeIndex = routes.get(0).index();
		final Platform platform = MinecraftClientData.getInstance().platformIdMap.get(platformId);
		final Station station = TransitStationData.stationForPlatform(platformId);
		final Map<Long, Station> stations = TransitStationData.platformStations();
		final String stationCode = station == null ? ""
				: PsdDisplayCache.stationNumber(station.getId(), route.getColor());
		final String lineCode = PsdDisplayCache.lineCode(route.getColor());
		final String previousCode = numberAt(route, routeIndex - 1, stations);
		final String nextCode = numberAt(route, routeIndex + 1, stations);
		return new SignSpec(display.kind(), display.panels(), display.routePanels(), display.segmentStart(),
				color, lineCode, stationCode, previousCode, nextCode,
				platform == null || platform.getName() == null ? "" : platform.getName(),
				splitName(route.getName().split("\\|\\|", 2)[0]),
				destinationAt(route, routeIndex),
				stationAt(route, routeIndex - 1, stations), stationAt(route, routeIndex, stations),
				stationAt(route, routeIndex + 1, stations),
				display.kind() == Kind.ROUTE ? STOPS.get(platformId) : List.of(), display.leftward());
	}

	private static TextPair stationAt(Route route, int index, Map<Long, Station> stations) {
		if (route == null) return TextPair.EMPTY;
		final var platforms = route.getRoutePlatforms();
		if (index < 0 || index >= platforms.size()) return TextPair.EMPTY;
		final Station station = TransitStationData.stationAt(platforms.get(index), stations);
		return station == null ? TextPair.EMPTY : splitName(station.getName());
	}

	private static TextPair destinationAt(Route route, int index) {
		if (route == null) return TextPair.EMPTY;
		final int count = route.getRoutePlatforms().size();
		return splitName(route.getDestination(Math.max(0, Math.min(count - 1, index))));
	}

	private static String numberAt(Route route, int index, Map<Long, Station> stations) {
		if (route == null) return "";
		final var platforms = route.getRoutePlatforms();
		if (index < 0 || index >= platforms.size()) return "";
		final Station station = TransitStationData.stationAt(platforms.get(index), stations);
		return station == null ? "" : PsdDisplayCache.stationNumber(station.getId(), route.getColor());
	}

	private static List<Stop> stops(long platformId) {
		final List<PsdRouteIndex.Call> routes = PsdRouteVisibility.routes(platformId);
		if (routes.isEmpty()) return List.of();
		final Route route = routes.get(0).route();
		final int currentIndex = routes.get(0).index();
		final PsdRouteIndex index = PsdRouteVisibility.index();
		final Map<Long, Station> stationMap = TransitStationData.platformStations();
		final List<Stop> stations = new ArrayList<>();
		long previousStationId = -1;
		int currentStationIndex = -1;
		final var platforms = route.getRoutePlatforms();
		for (int i = 0; i < platforms.size(); i++) {
			final Station station = TransitStationData.stationAt(platforms.get(i), stationMap);
			if (station == null) continue;
			if (station.getId() != previousStationId) {
				stations.add(new Stop(splitName(station.getName()),
						PsdDisplayCache.stationNumber(station.getId(), route.getColor()), false,
						transfersAt(index, connectedStations(station), route.getColor())));
				previousStationId = station.getId();
			}
			if (i == currentIndex) currentStationIndex = stations.size() - 1;
		}
		if (currentStationIndex < 0) return List.of();
		final Stop current = stations.get(currentStationIndex);
		stations.set(currentStationIndex, new Stop(current.name(), current.code(), true, current.transfers()));
		return List.copyOf(stations);
	}

	private static Set<Station> connectedStations(Station station) {
		final Set<Station> result = new HashSet<>();
		result.add(station);
		result.addAll(station.connectedStations);
		return result;
	}

	private static List<Transfer> transfersAt(PsdRouteIndex index, Set<Station> stations, int currentColor) {
		final List<Route> candidates = new ArrayList<>();
		for (final Station station : stations) {
			for (final Route route : index.atStation(station.getId())) {
				if (route.getColor() != currentColor) candidates.add(route);
			}
		}
		candidates.sort(Comparator.comparingLong(Route::getId));
		if (candidates.isEmpty()) return List.of();
		final Map<Integer, Transfer> byColor = new LinkedHashMap<>();
		for (final Route route : candidates) {
			final Transfer previous = byColor.get(route.getColor());
			if (previous != null && !previous.code().isBlank()) continue;
			final String code = previous == null ? PsdDisplayCache.lineCode(route.getColor()) : previous.code();
			byColor.put(route.getColor(), new Transfer(route.getColor(),
					code.isBlank() ? transferNumber(route.getName()) : code));
		}
		return List.copyOf(byColor.values());
	}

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
			if (isCjk(part)) {
				if (cjk.isBlank()) cjk = part.trim();
			} else if (latin.isBlank()) {
				latin = part.trim();
			}
		}
		return new TextPair(cjk, latin);
	}

	private static boolean isCjk(String text) {
		return text.codePoints().anyMatch(code -> Character.isIdeographic(code)
				|| Character.UnicodeBlock.of(code) == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
				|| Character.UnicodeBlock.of(code) == Character.UnicodeBlock.CJK_COMPATIBILITY);
	}
}
