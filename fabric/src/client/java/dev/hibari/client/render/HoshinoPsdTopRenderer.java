package dev.hibari.client.render;

import mtr.MTRClient;
import dev.hibari.door.HoshinoPsdDoorBlockEntity;
import net.minecraft.world.level.Level;
import dev.hibari.door.HoshinoPsdDoorBlock;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.HoshinoPsdGlassBlock;
import dev.hibari.door.HoshinoPsdGlassEndBlock;
import dev.hibari.door.HoshinoPsdTopBlockEntity;
import dev.hibari.door.HoshinoPsdTopBlock;
import dev.hibari.client.render.HoshinoPsdSignTextureCache.SignSpec;
import dev.hibari.client.render.HoshinoPsdSignTextureCache.TextPair;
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
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** The two-panel Hoshino door sign and the strip-only glass cover. */
public final class HoshinoPsdTopRenderer extends BlockEntityRendererMapper<HoshinoPsdTopBlockEntity> {

	private record Display(long platformId, boolean door, boolean leftward) { }
	private static final PsdDisplayCache<Display, SignSpec> SIGNS =
			new PsdDisplayCache<>(512, HoshinoPsdTopRenderer::sign);
	private static final float FACE_OFFSET = 0.01F;
	private static final float SIGN_FACE_Z = 2F / 16 - FACE_OFFSET;
	private static final float END_RETURN_LEFT_X = 6F / 16;
	private static final float END_RETURN_RIGHT_X = 10F / 16;
	private static final float STRIP_TOP = 15F / 16;

	public HoshinoPsdTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		super(dispatcher);
	}

	@Override
	public void render(HoshinoPsdTopBlockEntity entity, float tickDelta, PoseStack matrices, MultiBufferSource buffers, int light, int overlay) {
		final Level level = entity.getLevel();
		if (level == null) {
			return;
		}

		final BlockPos pos = entity.getBlockPos();
		final BlockState topState = level.getBlockState(pos);
		// A queued renderer can outlive the cap's block update for one frame.
		if (!(topState.getBlock() instanceof HoshinoPsdTopBlock)) return;
		final BlockState belowState = level.getBlockState(pos.below());
		final Block below = belowState.getBlock();
		final boolean door = below instanceof HoshinoPsdDoorBlock;
		if (HibariRailworksFacilities.matches(below, HibariRailworksFacilities.HOSHINO_EMERGENCY_BLOCK)) {
			SwingEmergencyRenderer.HOSHINO.draw(entity, belowState, level, tickDelta, matrices, buffers, overlay);
		} else if (!door && !(below instanceof HoshinoPsdGlassBlock) && !(below instanceof HoshinoPsdGlassEndBlock)) {
			return;
		}

		if (door && belowState.getValue(BlockPSDAPGDoorBase.SIDE) != IBlock.EnumSide.LEFT) return;
		final Direction facing = topState.getValue(BlockPSDTop.FACING);
		if (!PsdRenderBatch.visible(buffers, PsdRenderBounds.cover(pos, facing, door))) return;
		final long platformId = entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
		final boolean leftward = door && (topState.getValue(BlockPSDTop.ARROW_DIRECTION) & 1) != 0;
		final SignSpec spec = SIGNS.get(new Display(platformId, door, leftward));
		if (spec == null && !door) return;
		// Sample the platform side; the cover or ceiling can shade the entity itself.
		final BlockPos signFront = pos.relative(facing.getOpposite());
		final int signLight = LightTexture.pack(level.getBrightness(LightLayer.BLOCK, signFront),
				level.getBrightness(LightLayer.SKY, signFront));
		if (door) {
			boolean lit = spec != null && lampLit(level, pos.below(2), facing);
			PsdLampRenderer.HOSHINO.render(facing, lit, matrices, buffers, signLight, overlay);
		}
		if (spec == null) return;
		final ResourceLocation texture = HoshinoPsdSignTextureCache.get(spec);
		if (texture == PsdRenderBatch.TRANSPARENT) return;

		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		UtilitiesClient.rotateYDegrees(matrices, -facing.toYRot());
		UtilitiesClient.rotateZDegrees(matrices, 180);
		matrices.translate(-0.5, 0, 0);
		IDrawing.drawTexture(matrices, PsdRenderBatch.buffer(buffers, RenderType.entityCutout(texture)),
				0, 0, SIGN_FACE_Z, door ? 2 : 1, 1, SIGN_FACE_Z, 0, 0, 1, 1, Direction.NORTH, 0xFFFFFFFF, signLight);
		if (below instanceof HoshinoPsdGlassEndBlock && topState.getValue(BlockPSDTop.AIR_LEFT) != topState.getValue(BlockPSDTop.AIR_RIGHT)) {
			final boolean exposedLeft = topState.getValue(BlockPSDTop.AIR_LEFT);
			renderEndReturn(matrices, buffers, exposedLeft, texture, signLight);
		}
		matrices.popPose();
	}

	private static SignSpec sign(Display display) {
		final long platformId = display.platformId();
		final List<PsdRouteIndex.Call> routes = PsdRouteVisibility.routes(platformId);
		if (routes.isEmpty()) return null;
		final Route route = routes.get(0).route();
		final int lineColor = 0xFF000000 | route.color;
		if (!display.door()) {
			return new SignSpec(false, lineColor, "", false, false,
					TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY,
					TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY);
		}
		final Platform platform = ClientData.DATA_CACHE.platformIdMap.get(platformId);
		final String platformCode = platform == null ? "" : platform.name;
		final int stationIndex = routes.get(0).index();
		final TextPair routeDestination = destinationAt(route, stationIndex);
		final boolean hasNext = stationIndex + 1 < route.platformIds.size();
		final TextPair previous = stationIndex == 0 ?
				new TextPair("起点站", "Starting Station") : stationAt(route, stationIndex - 1);
		final TextPair current = stationAt(route, stationIndex);
		final TextPair next = stationIndex == route.platformIds.size() - 1 ?
				new TextPair("终点站", "Terminal Station") : stationAt(route, stationIndex + 1);
		TextPair secondaryPrevious = TextPair.EMPTY;
		TextPair secondaryNext = TextPair.EMPTY;
		TextPair secondaryNextDestination = TextPair.EMPTY;
		TextPair secondaryDestination = TextPair.EMPTY;
		final long previousId = stationIdAt(route, stationIndex - 1);
		final long nextId = stationIdAt(route, stationIndex + 1);
		for (int i = 1; i < routes.size(); i++) {
			final Route branch = routes.get(i).route();
			if (branch.color != route.color) continue;
			final int branchIndex = routes.get(i).index();
			final long branchPreviousId = stationIdAt(branch, branchIndex - 1);
			final long branchNextId = stationIdAt(branch, branchIndex + 1);
			// Shared platform and color alone can also describe opposite directions.
			// At least one adjacent station must match the primary route.
			if (!(previousId != -1 && previousId == branchPreviousId ||
					nextId != -1 && nextId == branchNextId)) continue;
			// Routes can share the next station and diverge later. Their distinct
			// destinations still belong on the upper panel at this station.
			if (secondaryDestination.equals(TextPair.EMPTY) && branchNextId != -1) {
				final TextPair branchDestination = destinationAt(branch, branchIndex);
				if (!branchDestination.equals(routeDestination)) {
					secondaryDestination = branchDestination;
				}
			}
			if (secondaryPrevious.equals(TextPair.EMPTY) && branchPreviousId != -1 && branchPreviousId != previousId) {
				secondaryPrevious = stationAt(branch, branchIndex - 1);
			}
			if (secondaryNext.equals(TextPair.EMPTY) && branchNextId != -1 && branchNextId != nextId) {
				secondaryNext = stationAt(branch, branchIndex + 1);
				secondaryNextDestination = destinationAt(branch, branchIndex);
			}
		}
		final TextPair destination = joinDestinations(routeDestination,
				secondaryNextDestination.equals(TextPair.EMPTY) ? secondaryDestination : secondaryNextDestination);
		return new SignSpec(true, lineColor, platformCode, display.leftward(), hasNext,
				destination, previous, current, next, secondaryPrevious, secondaryNext,
				routeDestination, secondaryNextDestination);
	}

	private static long stationIdAt(Route route, int index) {
		if (index < 0 || index >= route.platformIds.size()) return -1;
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(index).platformId);
		return station == null ? -1 : station.id;
	}

	private static TextPair destinationAt(Route route, int index) {
		return route == null ? TextPair.EMPTY :
				splitName(ClientData.DATA_CACHE.getFormattedRouteDestination(route, index, ""));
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

	private static TextPair stationAt(Route route, int index) {
		if (route == null || index < 0 || index >= route.platformIds.size()) {
			return TextPair.EMPTY;
		}
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(route.platformIds.get(index).platformId);
		return station == null ? TextPair.EMPTY : splitName(station.name);
	}

	private static TextPair splitName(String name) {
		if (name == null || name.isBlank()) {
			return TextPair.EMPTY;
		}
		String cjk = "";
		String latin = "";
		for (final String part : name.split("\\|")) {
			if (IGui.isCjk(part)) {
				if (cjk.isEmpty()) cjk = part.trim();
			} else if (latin.isEmpty()) {
				latin = part.trim();
			}
		}
		return new TextPair(cjk, latin);
	}

	private static void renderEndReturn(PoseStack matrices, MultiBufferSource buffers,
			boolean exposedLeft, ResourceLocation texture, int light) {
		final var vertices = PsdRenderBatch.buffer(buffers, RenderType.entityCutout(texture));
		// Continue the strip across the exposed tip and the inside of the square return.
		// The outside and track-facing surfaces retain the unmarked cover texture.
		IDrawing.drawTexture(matrices, vertices,
				exposedLeft ? 0 : 0.625F, 0, -0.5F - FACE_OFFSET,
				exposedLeft ? 0.375F : 1, 1, -0.5F - FACE_OFFSET,
				0, 0, 1, 1, Direction.NORTH, 0xFFFFFFFF, light);
		final float sideX = (exposedLeft ? END_RETURN_LEFT_X : END_RETURN_RIGHT_X) +
				(exposedLeft ? FACE_OFFSET : -FACE_OFFSET);
		IDrawing.drawTexture(matrices, vertices,
				sideX, STRIP_TOP, exposedLeft ? -0.5F : SIGN_FACE_Z,
				sideX, 1, exposedLeft ? SIGN_FACE_Z : -0.5F,
				0, STRIP_TOP, 1, 1, exposedLeft ? Direction.EAST : Direction.WEST,
				0xFFFFFFFF, light);
	}

	@Override
	public boolean shouldRenderOffScreen(HoshinoPsdTopBlockEntity entity) {
		return true;
	}

	private static boolean lampLit(Level level, BlockPos anchor, Direction facing) {
		if (!(level.getBlockEntity(anchor) instanceof HoshinoPsdDoorBlockEntity left)) return false;
		long frame = PsdClientResources.frame();
		float elapsed = MTRClient.getLastFrameDuration();
		float first = left.getOpenForRender(frame, elapsed);
		BlockPos other = anchor.relative(facing.getClockWise());
		float second = level.hasChunkAt(other) && level.getBlockEntity(other) instanceof HoshinoPsdDoorBlockEntity right
				? right.getOpenForRender(frame, elapsed) : first;
		return PsdLampRenderer.hoshinoLit(first, second, level.getGameTime());
	}
}
