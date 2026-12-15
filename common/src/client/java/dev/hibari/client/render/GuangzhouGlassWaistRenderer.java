package dev.hibari.client.render;

import dev.hibari.door.GuangzhouPsdGlassBlock;
import dev.hibari.door.GuangzhouPsdGlassColorStripBlock;
import dev.hibari.door.GuangzhouPsdGlassEndBlock;
import dev.hibari.door.GuangzhouPsdTopBlock;
import dev.hibari.door.GuangzhouPsdTopBlockEntity;
import dev.hibari.door.waist.DoorWaistGeometry;
import dev.hibari.door.waist.GlassEndWaistShape;
import dev.hibari.door.waist.GlassWaistLayout;
import dev.hibari.door.waist.GlassWaistRun;
import com.mojang.blaze3d.vertex.PoseStack;
import mtr.block.BlockPSDAPGBase;
import mtr.block.BlockPSDAPGGlassEndBase;
import mtr.block.BlockPSDAPGGlassEndBase.EnumPSDAPGGlassEndSide;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.mappings.UtilitiesClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Independent fixed-glass decal, clipped to this panel; it never depends on route display data. */
public final class GuangzhouGlassWaistRenderer {
	private static final Logger LOGGER = LoggerFactory.getLogger(GuangzhouGlassWaistRenderer.class);
	private static final Map<BlockPos, Cached> RUNS = new HashMap<>();
	private static final Map<PanelKey, DoorWaistGeometry> PANELS = new HashMap<>();
	private static final Map<GlassEndWaistShape, DoorWaistGeometry> ENDS = new EnumMap<>(GlassEndWaistShape.class);
	private static WeakReference<Level> cachedWorld = new WeakReference<>(null);
	private static GlassWaistLayout layout;
	private static ResourceLocation texture;
	private static boolean loaded;
	private record Cached(BlockState state, long checkedAt, int index, int panels) { }
	private record PanelKey(int panels, int index) { }

	private GuangzhouGlassWaistRenderer() { }

	public static void invalidate() {
		RUNS.clear(); PANELS.clear(); ENDS.clear(); cachedWorld.clear();
		layout = null; texture = null; loaded = false;
	}

	static void collectTextures(Set<ResourceLocation> textures) {
		GlassWaistLayout current = layout();
		if (current == null) return;
		textures.add(texture);
		for (GlassEndWaistShape shape : GlassEndWaistShape.values()) endGeometry(shape, current);
		// Warm the common straight runs (including plain bands); uncommon lengths stay lazy.
		for (int length = 1; length <= 6; length++) {
			for (int i = 0; i < length; i++) panelGeometry(length, i, current);
		}
	}

	private static GlassWaistLayout layout() {
		if (!loaded) {
			loaded = true;
			ResourceLocation resource = new ResourceLocation("hibarirail", GlassWaistLayout.RESOURCE);
			try (var reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(resource).openAsReader()) {
				layout = GlassWaistLayout.parse(reader);
				texture = new ResourceLocation(layout.texture());
			} catch (IOException | RuntimeException failure) {
				layout = null;
				LOGGER.error("Could not load glass waist layout {}; hiding this waist until resource reload", resource, failure);
			}
		}
		return layout;
	}

	private static BlockState panel(Level level, BlockPos lower, Direction facing, Block block) {
		if (!level.hasChunkAt(lower)) return null;
		BlockState state = level.getBlockState(lower), upper = level.getBlockState(lower.above());
		BlockState top = level.getBlockState(lower.above(2));
		return state.is(block) && upper.is(block)
				&& state.getValue(BlockPSDAPGBase.HALF) == DoubleBlockHalf.LOWER
				&& upper.getValue(BlockPSDAPGBase.HALF) == DoubleBlockHalf.UPPER
				&& state.getValue(BlockPSDAPGBase.FACING) == facing && upper.getValue(BlockPSDAPGBase.FACING) == facing
				&& top.getBlock() instanceof GuangzhouPsdTopBlock && top.getValue(BlockPSDTop.FACING) == facing ? state : null;
	}

	private static Cached run(Level level, BlockPos lower, Direction facing, BlockState state) {
		if (cachedWorld.get() != level) { RUNS.clear(); cachedWorld = new WeakReference<>(level); }
		long now = level.getGameTime();
		Cached cached = RUNS.get(lower);
		if (cached != null && cached.state() == state && now >= cached.checkedAt() && now - cached.checkedAt() < 10) return cached;
		Direction positive = facing.getCounterClockWise();
		Block block = state.getBlock();
		GlassWaistRun run = GlassWaistRun.scan(offset -> {
			BlockState candidate = panel(level, lower.relative(positive, offset), facing, block);
			return candidate == null ? null : candidate.getValue(IBlock.SIDE_EXTENDED);
		});
		if (RUNS.size() + run.panels() >= 4096) RUNS.clear();
		if (run.complete()) {
			for (int offset = -run.negative(); offset <= run.positive(); offset++) {
				BlockPos pos = lower.relative(positive, offset).immutable();
				RUNS.put(pos, new Cached(level.getBlockState(pos), now, run.index() + offset, run.panels()));
			}
		} else {
			// Do not briefly recenter the warning on only the loaded half of a long glass run.
			for (int offset = -run.negative(); offset <= run.positive(); offset++) {
				BlockPos pos = lower.relative(positive, offset).immutable();
				RUNS.put(pos, new Cached(level.getBlockState(pos), now, 0, 0));
			}
		}
		return RUNS.get(lower);
	}

	private static DoorWaistGeometry geometry(Level level, BlockPos lower, Direction facing, BlockState state) {
		if (state.getBlock() instanceof GuangzhouPsdGlassEndBlock) {
			if (panel(level, lower, facing, state.getBlock()) == null) return DoorWaistGeometry.EMPTY;
			GlassWaistLayout layout = layout();
			if (layout == null) return DoorWaistGeometry.EMPTY;
			GlassEndWaistShape shape = GlassEndWaistShape.select(
					state.getValue(BlockPSDAPGGlassEndBase.TOUCHING_LEFT) == EnumPSDAPGGlassEndSide.AIR,
					state.getValue(BlockPSDAPGGlassEndBase.TOUCHING_RIGHT) == EnumPSDAPGGlassEndSide.AIR);
			return endGeometry(shape, layout);
		}
		// "Colour strip only" describes the cover, not the waist on the glass below it.
		if (!(state.getBlock() instanceof GuangzhouPsdGlassBlock)
				&& !(state.getBlock() instanceof GuangzhouPsdGlassColorStripBlock)) return DoorWaistGeometry.EMPTY;
		Cached run = run(level, lower, facing, state);
		if (run.panels() < 1) return DoorWaistGeometry.EMPTY;
		GlassWaistLayout layout = layout();
		if (layout == null) return DoorWaistGeometry.EMPTY;
		return panelGeometry(run.panels(), run.index(), layout);
	}

	private static DoorWaistGeometry endGeometry(GlassEndWaistShape shape, GlassWaistLayout layout) {
		return ENDS.computeIfAbsent(shape, key -> {
			ResourceLocation resource = new ResourceLocation("hibarirail", key.resource());
			try (var reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(resource).openAsReader()) {
				return layout.plainBand(DoorWaistGeometry.parse(reader));
			} catch (IOException | RuntimeException failure) {
				LOGGER.error("Could not load end glass waist {}; hiding this shape until resource reload", resource, failure);
				return DoorWaistGeometry.EMPTY;
			}
		});
	}

	private static DoorWaistGeometry panelGeometry(int length, int index, GlassWaistLayout layout) {
		if (PANELS.size() >= 4096) PANELS.clear();
		return PANELS.computeIfAbsent(new PanelKey(length, index),
				key -> layout.panel(key.panels(), key.index()));
	}

	public static void render(GuangzhouPsdTopBlockEntity entity, PoseStack poses, MultiBufferSource buffers, int overlay) {
		Level level = entity.getLevel();
		if (level == null) return;
		BlockPos lower = entity.getBlockPos().below(2);
		BlockState state = level.getBlockState(lower);
		Direction facing = entity.getBlockState().getValue(BlockPSDTop.FACING);
		DoorWaistGeometry geometry = geometry(level, lower, facing, state);
		if (geometry.quads().isEmpty()) return;
		int northLight = LevelRenderer.getLightColor(level, lower.relative(facing.getOpposite()));
		int southLight = LevelRenderer.getLightColor(level, lower.relative(facing));
		boolean end = state.getBlock() instanceof GuangzhouPsdGlassEndBlock;
		int eastLight = end ? LevelRenderer.getLightColor(level, lower.relative(facing.getCounterClockWise())) : southLight;
		int westLight = end ? LevelRenderer.getLightColor(level, lower.relative(facing.getClockWise())) : northLight;
		poses.pushPose();
		poses.translate(0.5, -2, 0.5);
		UtilitiesClient.rotateYDegrees(poses, -facing.toYRot());
		poses.translate(-0.5, 0, -0.5);
		var pose = poses.last();
		var vertices = buffers.getBuffer(RenderType.entityCutout(texture));
		for (var quad : geometry.quads()) {
			int light = switch (Direction.getNearest(quad.normalX(), quad.normalY(), quad.normalZ())) {
				case NORTH -> northLight;
				case SOUTH -> southLight;
				case EAST -> eastLight;
				case WEST -> westLight;
				case UP -> LevelRenderer.getLightColor(level, lower.above());
				case DOWN -> LevelRenderer.getLightColor(level, lower.below());
			};
			for (var vertex : quad.vertices()) {
				vertices.vertex(pose.pose(), vertex.x(), vertex.y(), vertex.z()).color(255, 255, 255, 255)
						.uv(vertex.u(), vertex.v()).overlayCoords(overlay).uv2(light)
						.normal(pose.normal(), quad.normalX(), quad.normalY(), quad.normalZ()).endVertex();
			}
		}
		poses.popPose();
	}
}
