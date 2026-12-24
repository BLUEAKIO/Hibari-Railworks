package dev.hibari.client.render;

import dev.hibari.client.render.HoshinoPsdSignTextureCache.SignSpec;
import dev.hibari.client.render.HoshinoPsdSignTextureCache.TextPair;
import dev.hibari.client.screen.TransitStationData;
import dev.hibari.door.PlatformDesign.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Route;
import org.mtr.core.data.Station;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.BlockPSDTop;
import org.mtr.mod.block.IBlock;
import org.mtr.mod.client.MinecraftClientData;

import java.util.List;
import java.util.Map;

/** Hoshino two-panel door signs and strip-only glass covers. */
final class TransitHoshinoSigns {
	private record Display(long platformId, boolean door, boolean leftward) { }
	private static final PsdDisplayCache<Display, SignSpec> SIGNS =
			new PsdDisplayCache<>(512, TransitHoshinoSigns::sign);
	private static final float FACE_OFFSET = 0.01F;
	private static final float SIGN_FACE_Z = 2F / 16 - FACE_OFFSET;
	private static final float END_RETURN_LEFT_X = 6F / 16;
	private static final float END_RETURN_RIGHT_X = 10F / 16;
	private static final float STRIP_TOP = 15F / 16;

	private TransitHoshinoSigns() { }

	static void render(Level level, BlockPos pos, BlockState topState, BlockState belowState, Part part,
			PoseStack matrices, MultiBufferSource buffers, int light, int overlay) {
		if (part == null) return;
		final boolean door = part == Part.DOOR;
		final boolean end = part == Part.GLASS_END;
		if (!door && part != Part.GLASS && !end) return;
		if (door && belowState.getValue(IBlock.SIDE.data) != IBlock.EnumSide.LEFT) return;
		final Direction facing = topState.getValue(BlockPSDAPGBase.FACING.data);
		final long platformId = TransitPlatformLookup.platformId(level, pos.below(3));
		final boolean leftward = door && (topState.getValue(BlockPSDTop.ARROW_DIRECTION.data) & 1) != 0;
		final SignSpec spec = SIGNS.get(new Display(platformId, door, leftward));
		if (spec == null) return;
		final int signLight = LevelRenderer.getLightColor(level, pos.relative(facing.getOpposite()));
		final ResourceLocation texture = HoshinoPsdSignTextureCache.get(spec);
		if (texture == null) return;

		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		matrices.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		matrices.mulPose(Axis.ZP.rotationDegrees(180));
		matrices.translate(-0.5, 0, 0);
		final var pose = matrices.last();
		TransitPsdDraw.texture(pose, buffers.getBuffer(RenderType.entityCutout(texture)),
				0, 0, SIGN_FACE_Z, door ? 2 : 1, 1, SIGN_FACE_Z, 0, 0, 1, 1,
				Direction.NORTH, 0xFFFFFFFF, signLight);
		if (end && topState.getValue(BlockPSDTop.AIR_LEFT.data) != topState.getValue(BlockPSDTop.AIR_RIGHT.data)) {
			final boolean exposedLeft = topState.getValue(BlockPSDTop.AIR_LEFT.data);
			final var vertices = buffers.getBuffer(RenderType.entityCutout(texture));
			TransitPsdDraw.texture(pose, vertices,
					exposedLeft ? 0 : 0.625F, 0, -0.5F - FACE_OFFSET,
					exposedLeft ? 0.375F : 1, 1, -0.5F - FACE_OFFSET,
					0, 0, 1, 1, Direction.NORTH, 0xFFFFFFFF, signLight);
			final float sideX = (exposedLeft ? END_RETURN_LEFT_X : END_RETURN_RIGHT_X)
					+ (exposedLeft ? FACE_OFFSET : -FACE_OFFSET);
			TransitPsdDraw.texture(pose, vertices,
					sideX, STRIP_TOP, exposedLeft ? -0.5F : SIGN_FACE_Z,
					sideX, 1, exposedLeft ? SIGN_FACE_Z : -0.5F,
					0, STRIP_TOP, 1, 1,
					exposedLeft ? Direction.EAST : Direction.WEST, 0xFFFFFFFF, signLight);
		}
		matrices.popPose();
	}

	private static SignSpec sign(Display display) {
		final long platformId = display.platformId();
		final List<PsdRouteIndex.Call> routes = PsdRouteVisibility.routes(platformId);
		if (routes.isEmpty()) return null;
		final Route route = routes.get(0).route();
		final int lineColor = 0xFF000000 | route.getColor();
		if (!display.door()) {
			return new SignSpec(false, lineColor, "", false, false,
					TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY,
					TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY);
		}
		final Platform platform = MinecraftClientData.getInstance().platformIdMap.get(platformId);
		final String platformCode = platform == null || platform.getName() == null ? "" : platform.getName();
		final int stationIndex = routes.get(0).index();
		final Map<Long, Station> stations = TransitStationData.platformStations();
		final TextPair routeDestination = destinationAt(route, stationIndex);
		final int platformCount = route.getRoutePlatforms().size();
		final boolean hasNext = stationIndex + 1 < platformCount;
		final TextPair previous = stationIndex == 0
				? new TextPair("起点站", "Starting Station") : stationAt(route, stationIndex - 1, stations);
		final TextPair current = stationAt(route, stationIndex, stations);
		final TextPair next = stationIndex == platformCount - 1
				? new TextPair("终点站", "Terminal Station") : stationAt(route, stationIndex + 1, stations);
		TextPair secondaryPrevious = TextPair.EMPTY;
		TextPair secondaryNext = TextPair.EMPTY;
		TextPair secondaryNextDestination = TextPair.EMPTY;
		TextPair secondaryDestination = TextPair.EMPTY;
		final long previousId = stationIdAt(route, stationIndex - 1, stations);
		final long nextId = stationIdAt(route, stationIndex + 1, stations);
		for (int i = 1; i < routes.size(); i++) {
			final Route branch = routes.get(i).route();
			if (branch.getColor() != route.getColor()) continue;
			final int branchIndex = routes.get(i).index();
			final long branchPreviousId = stationIdAt(branch, branchIndex - 1, stations);
			final long branchNextId = stationIdAt(branch, branchIndex + 1, stations);
			if (!(previousId != -1 && previousId == branchPreviousId
					|| nextId != -1 && nextId == branchNextId)) continue;
			if (secondaryDestination.equals(TextPair.EMPTY) && branchNextId != -1) {
				final TextPair branchDestination = destinationAt(branch, branchIndex);
				if (!branchDestination.equals(routeDestination)) secondaryDestination = branchDestination;
			}
			if (secondaryPrevious.equals(TextPair.EMPTY) && branchPreviousId != -1 && branchPreviousId != previousId) {
				secondaryPrevious = stationAt(branch, branchIndex - 1, stations);
			}
			if (secondaryNext.equals(TextPair.EMPTY) && branchNextId != -1 && branchNextId != nextId) {
				secondaryNext = stationAt(branch, branchIndex + 1, stations);
				secondaryNextDestination = destinationAt(branch, branchIndex);
			}
		}
		final TextPair destination = joinDestinations(routeDestination,
				secondaryNextDestination.equals(TextPair.EMPTY) ? secondaryDestination : secondaryNextDestination);
		return new SignSpec(true, lineColor, platformCode, display.leftward(), hasNext,
				destination, previous, current, next, secondaryPrevious, secondaryNext,
				routeDestination, secondaryNextDestination);
	}

	private static long stationIdAt(Route route, int index, Map<Long, Station> stations) {
		if (route == null) return -1;
		final var platforms = route.getRoutePlatforms();
		if (index < 0 || index >= platforms.size()) return -1;
		final Station station = TransitStationData.stationAt(platforms.get(index), stations);
		return station == null ? -1 : station.getId();
	}

	private static TextPair destinationAt(Route route, int index) {
		if (route == null) return TextPair.EMPTY;
		final int count = route.getRoutePlatforms().size();
		return splitName(route.getDestination(Math.max(0, Math.min(count - 1, index))));
	}

	private static TextPair joinDestinations(TextPair first, TextPair second) {
		if (second.equals(TextPair.EMPTY) || first.equals(second)) return first;
		return new TextPair(joinNames(withoutToPrefix(first.cjk()), withoutToPrefix(second.cjk()), "/"),
				joinNames(first.latin(), second.latin(), ", "));
	}

	private static String withoutToPrefix(String name) {
		return name.startsWith("往") ? name.substring(1) : name;
	}

	private static String joinNames(String first, String second, String separator) {
		if (first.isBlank()) return second;
		if (second.isBlank() || first.equals(second)) return first;
		return first + separator + second;
	}

	private static TextPair stationAt(Route route, int index, Map<Long, Station> stations) {
		if (route == null) return TextPair.EMPTY;
		final var platforms = route.getRoutePlatforms();
		if (index < 0 || index >= platforms.size()) return TextPair.EMPTY;
		final Station station = TransitStationData.stationAt(platforms.get(index), stations);
		return station == null ? TextPair.EMPTY : splitName(station.getName());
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
