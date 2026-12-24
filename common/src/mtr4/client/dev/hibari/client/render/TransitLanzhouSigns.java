package dev.hibari.client.render;

import dev.hibari.door.PlatformDesign.Part;
import dev.hibari.client.screen.TransitStationData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.core.data.Route;
import org.mtr.core.data.Station;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.BlockPSDTop;
import org.mtr.mod.block.IBlock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lanzhou door signs and live glass route diagrams. */
final class TransitLanzhouSigns {
	private static final Pattern LINE_NUMBER = Pattern.compile("(?<!\\d)(\\d{1,3})号线|(?:^|\\|)\\s*(\\d{1,3})\\b");
	private static final LanzhouGlassRuns GLASS = new LanzhouGlassRuns();
	private record DoorKey(long platformId, boolean nextMode) { }
	private record DiagramKey(long platformId, boolean flip, int blocks) { }
	private static final PsdDisplayCache<DoorKey, LanzhouPsdSignTextureCache.SignSpec> SIGNS =
			new PsdDisplayCache<>(256, key -> signForPlatform(key.platformId(), key.nextMode()));
	private static final PsdDisplayCache<Long, List<LanzhouPsdRouteTextureCache.Stop>> ROUTE_STOPS =
			new PsdDisplayCache<>(128, TransitLanzhouSigns::buildStopsForPlatform);
	private static final PsdDisplayCache<DiagramKey, LanzhouPsdRouteTextureCache.RouteSpec> DIAGRAMS =
			new PsdDisplayCache<>(256, key -> new LanzhouPsdRouteTextureCache.RouteSpec(
					key.blocks() == 1 ? List.of() : ROUTE_STOPS.get(key.platformId()), key.flip(), key.blocks()));
	private static final float SMALL_OFFSET_16 = 0.05F;
	private static final double MAX_RENDER_DISTANCE_SQR = 128D * 128D;

	private TransitLanzhouSigns() { }

	static void clearRuns() {
		GLASS.clear();
	}

	static void render(Level level, BlockPos pos, BlockState topState, BlockState belowState, Part part,
			PoseStack matrices, MultiBufferSource buffers, int light, int overlay) {
		if (part != Part.DOOR && part != Part.GLASS) return;
		final boolean door = part == Part.DOOR;
		if (topState.getValue(BlockPSDTop.PERSISTENT.data) != BlockPSDTop.EnumPersistent.NONE) return;
		if (door && topState.getValue(IBlock.SIDE_EXTENDED.data) != IBlock.EnumSide.LEFT) return;
		final var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		if (pos.distToCenterSqr(camera) > MAX_RENDER_DISTANCE_SQR) return;
		final Direction facing = topState.getValue(BlockPSDAPGBase.FACING.data);
		final long platformId = TransitPlatformLookup.platformId(level, pos.below(3));
		if (!PsdRouteVisibility.hasRoute(platformId)) return;
		final int arrow = topState.getValue(BlockPSDTop.ARROW_DIRECTION.data);
		final ResourceLocation texture;
		final float u0, u1;
		if (door) {
			texture = LanzhouPsdSignTextureCache.get(SIGNS.get(new DoorKey(platformId, (arrow & 1) != 0)));
			u0 = 0;
			u1 = 1;
		} else {
			final LanzhouGlassRuns.Run run = GLASS.get(pos, facing, topState.getValue(IBlock.SIDE_EXTENDED.data),
					cursor -> {
						if (!level.hasChunkAt(cursor)) return null;
						final BlockState neighbor = level.getBlockState(cursor);
						return neighbor.getBlock() == topState.getBlock()
								&& neighbor.getValue(BlockPSDAPGBase.FACING.data) == facing
								? neighbor.getValue(IBlock.SIDE_EXTENDED.data) : null;
					});
			final int left = run.index(pos);
			final int count = run.count();
			texture = LanzhouPsdRouteTextureCache.get(DIAGRAMS.get(new DiagramKey(platformId, arrow == 2, count)));
			u0 = (float) left / count;
			u1 = (float) (left + 1) / count;
		}
		if (texture == null) return;

		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		matrices.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		matrices.mulPose(Axis.ZP.rotationDegrees(180));
		matrices.translate(-0.5, 0, (2F - SMALL_OFFSET_16) / 16F);
		TransitPsdDraw.texture(matrices.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(texture)),
				0, 0, 0, door ? 2 : 1, 1, 0, u0, 0, u1, 1,
				Direction.NORTH, 0xFFFFFFFF, light);
		matrices.popPose();
	}

	private static LanzhouPsdSignTextureCache.SignSpec signForPlatform(long platformId, boolean nextMode) {
		final Station currentStation = TransitStationData.stationForPlatform(platformId);
		final PsdRouteIndex.Call call = PsdRouteVisibility.index().forLanzhou(platformId);
		final Route route = call == null ? null : call.route();
		final int index = call == null ? -1 : call.index();
		final LanzhouPsdSignTextureCache.TextPair current = splitName(
				currentStation == null ? "" : currentStation.getName());
		final LanzhouPsdSignTextureCache.TextPair next = route == null
				|| index + 1 >= route.getRoutePlatforms().size()
				? LanzhouPsdSignTextureCache.TextPair.EMPTY
				: splitName(stationName(TransitStationData.platformId(route.getRoutePlatforms().get(index + 1))));
		LanzhouPsdSignTextureCache.TextPair destination = route == null
				? LanzhouPsdSignTextureCache.TextPair.EMPTY
				: splitName(route.getDestination(Math.max(0, index)));
		if (destination.equals(LanzhouPsdSignTextureCache.TextPair.EMPTY) && route != null) {
			final int count = route.getRoutePlatforms().size();
			destination = splitName(stationName(TransitStationData.platformId(route.getRoutePlatforms().get(count - 1))));
		}
		return new LanzhouPsdSignTextureCache.SignSpec(nextMode, current, destination, next,
				route == null ? "" : lineNumber(route));
	}

	private static List<LanzhouPsdRouteTextureCache.Stop> buildStopsForPlatform(long platformId) {
		final PsdRouteIndex routes = PsdRouteVisibility.index();
		final PsdRouteIndex.Call call = routes.forLanzhou(platformId);
		if (call == null) return List.of();
		final Route route = call.route();
		final Map<Long, Station> stationMap = TransitStationData.platformStations();
		final List<Station> stations = new ArrayList<>();
		int currentIndex = -1;
		for (final var routePlatform : route.getRoutePlatforms()) {
			final Station station = TransitStationData.stationAt(routePlatform, stationMap);
			if (station == null) continue;
			if (stations.isEmpty() || stations.get(stations.size() - 1).getId() != station.getId()) {
				stations.add(station);
			}
			if (TransitStationData.platformId(routePlatform) == platformId) currentIndex = stations.size() - 1;
		}
		if (currentIndex < 0) return List.of();
		final List<LanzhouPsdRouteTextureCache.Stop> allStops = new ArrayList<>(stations.size());
		final String primaryLine = routeLineKey(route, lineNumber(route));
		for (int index = 0; index < stations.size(); index++) {
			final Station station = stations.get(index);
			final List<LanzhouPsdRouteTextureCache.Transfer> transfers = new ArrayList<>();
			final Set<String> seenLines = new HashSet<>();
			for (final Route candidate : routes.atStation(station.getId())) {
				if (candidate.getId() == route.getId()) continue;
				final String number = lineNumber(candidate);
				final String lineKey = routeLineKey(candidate, number);
				if (lineKey.equals(primaryLine) || !seenLines.add(lineKey)) continue;
				String label = number;
				if (number.isBlank()) {
					final var name = splitName(candidate.getName().split("\\|\\|", 2)[0]);
					label = name.cjk().isBlank() ? name.latin() : name.cjk();
				}
				transfers.add(new LanzhouPsdRouteTextureCache.Transfer(label, candidate.getColor(), !number.isBlank()));
			}
			allStops.add(new LanzhouPsdRouteTextureCache.Stop(splitName(station.getName()),
					index == currentIndex, List.copyOf(transfers)));
		}
		return List.copyOf(allStops);
	}

	private static String routeLineKey(Route route, String number) {
		return number.isBlank() ? route.getColor() + ":" + route.getName().split("\\|\\|", 2)[0].trim()
				: "number:" + number + ":" + route.getColor();
	}

	private static String stationName(long platformId) {
		final Station station = TransitStationData.stationForPlatform(platformId);
		return station == null ? "" : station.getName();
	}

	private static LanzhouPsdSignTextureCache.TextPair splitName(String name) {
		if (name == null || name.isBlank()) return LanzhouPsdSignTextureCache.TextPair.EMPTY;
		String cjk = "";
		String latin = "";
		for (final String part : name.split("\\|")) {
			if (isCjk(part)) {
				if (cjk.isBlank()) cjk = part.trim();
			} else if (latin.isBlank()) {
				latin = part.trim();
			}
		}
		return new LanzhouPsdSignTextureCache.TextPair(cjk, latin);
	}

	private static boolean isCjk(String text) {
		return text.codePoints().anyMatch(code -> Character.isIdeographic(code)
				|| Character.UnicodeBlock.of(code) == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
				|| Character.UnicodeBlock.of(code) == Character.UnicodeBlock.CJK_COMPATIBILITY);
	}

	private static String lineNumber(Route route) {
		final String number = route.getRouteNumber();
		if (number != null && !number.isBlank()) return number.trim();
		final String name = route.getName();
		if (name == null) return "";
		final Matcher matcher = LINE_NUMBER.matcher(name);
		return matcher.find() ? matcher.group(1) == null ? matcher.group(2) : matcher.group(1) : "";
	}
}
