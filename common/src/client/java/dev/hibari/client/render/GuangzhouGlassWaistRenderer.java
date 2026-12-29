package dev.hibari.client.render;

import dev.hibari.door.EmergencyDoorPart;
import dev.hibari.door.GuangzhouPsdGlassBlock;
import dev.hibari.door.GuangzhouPsdGlassColorStripBlock;
import dev.hibari.door.GuangzhouPsdGlassEndBlock;
import dev.hibari.door.GuangzhouPsdTopBlock;
import dev.hibari.door.waist.DoorWaistGeometry;
import dev.hibari.door.waist.GlassEndWaistShape;
import dev.hibari.door.waist.GlassWaistLayout;
import dev.hibari.client.render.PsdGlassRows.Column;
import dev.hibari.client.render.PsdGlassRows.Panel;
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
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** Independent fixed-glass decal, clipped to this panel; it never depends on route display data. */
public final class GuangzhouGlassWaistRenderer {
	private static final Logger LOGGER = LoggerFactory.getLogger(GuangzhouGlassWaistRenderer.class);
	private static final Map<Block, PsdGlassRows> RUNS = new IdentityHashMap<>();
	private static final Map<PanelKey, DoorWaistGeometry> PANELS = new HashMap<>();
	private static final Map<GlassEndWaistShape, DoorWaistGeometry> ENDS = new EnumMap<>(GlassEndWaistShape.class);
	private static final Map<EmergencyDoorPart, DoorWaistGeometry> LEAVES = new EnumMap<>(EmergencyDoorPart.class);
	private static GlassWaistLayout layout;
	private static ResourceLocation texture;
	private static boolean loaded;
	private record PanelKey(int panels, int index) { }

	private GuangzhouGlassWaistRenderer() { }

	static void clearRuns() { RUNS.clear(); }

	public static void invalidate() {
		PANELS.clear(); ENDS.clear(); LEAVES.clear();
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
			//? if <1.19 {
			/*
			try (var reader = new java.io.InputStreamReader(Minecraft.getInstance().getResourceManager().getResource(resource).getInputStream(), java.nio.charset.StandardCharsets.UTF_8)) {
			*/
			//? } else {
			try (var reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(resource).openAsReader()) {
			//? }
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

	private static Column column(BlockState upper, BlockState lower, Direction facing) {
		if (!lower.is(upper.getBlock()) || upper.getValue(BlockPSDAPGBase.HALF) != DoubleBlockHalf.UPPER
				|| lower.getValue(BlockPSDAPGBase.HALF) != DoubleBlockHalf.LOWER
				|| lower.getValue(BlockPSDAPGBase.FACING) != facing) return Column.GLASS;
		return Column.glass(lower.getValue(IBlock.SIDE_EXTENDED));
	}

	private static Column neighbor(Level level, BlockPos top, Direction facing, Block block) {
		if (!level.hasChunkAt(top)) return Column.UNLOADED;
		BlockState cover = level.getBlockState(top);
		if (!(cover.getBlock() instanceof GuangzhouPsdTopBlock) || cover.getValue(BlockPSDTop.FACING) != facing) return Column.GAP;
		BlockState upper = level.getBlockState(top.below());
		if (!upper.is(block) || upper.getValue(BlockPSDAPGBase.FACING) != facing) return Column.GAP;
		return column(upper, level.getBlockState(top.below(2)), facing);
	}

	private static Panel run(Level level, BlockPos top, Direction facing, BlockState upper, BlockState lower) {
		Block block = upper.getBlock();
		if (!(block instanceof GuangzhouPsdGlassBlock) && !(block instanceof GuangzhouPsdGlassColorStripBlock)
				|| upper.getValue(BlockPSDAPGBase.FACING) != facing) return null;
		// Public and legacy IDs, and ordinary and strip-only panels, each have their own connections.
		return RUNS.computeIfAbsent(block, ignored -> new PsdGlassRows()).get(top, facing, level.getGameTime(),
				column(upper, lower, facing), cursor -> neighbor(level, cursor, facing, block));
	}

	// The in-world checks query the same geometry without submitting vertices.
	private static DoorWaistGeometry geometry(Level level, BlockPos lower, Direction facing, BlockState state) {
		return geometry(level, lower, facing, state, run(level, lower.above(2), facing, level.getBlockState(lower.above()), state));
	}

	private static DoorWaistGeometry geometry(Level level, BlockPos lower, Direction facing, BlockState state, Panel run) {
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
		if (run == null || run.waistCount() == 0) return DoorWaistGeometry.EMPTY;
		GlassWaistLayout layout = layout();
		if (layout == null) return DoorWaistGeometry.EMPTY;
		return panelGeometry(run.waistCount(), run.waistIndex(), layout);
	}

	private static DoorWaistGeometry endGeometry(GlassEndWaistShape shape, GlassWaistLayout layout) {
		return ENDS.computeIfAbsent(shape, key -> {
			ResourceLocation resource = new ResourceLocation("hibarirail", key.resource());
			//? if <1.19 {
			/*
			try (var reader = new java.io.InputStreamReader(Minecraft.getInstance().getResourceManager().getResource(resource).getInputStream(), java.nio.charset.StandardCharsets.UTF_8)) {
			*/
			//? } else {
			try (var reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(resource).openAsReader()) {
			//? }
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

	static Panel render(Level level, BlockPos top, Direction facing, BlockState upper, PoseStack poses,
			MultiBufferSource buffers, int overlay, boolean drawWaist) {
		BlockPos lower = top.below(2);
		BlockState state = level.getBlockState(lower);
		Panel run = run(level, top, facing, upper, state);
		if (!drawWaist) return run;
		DoorWaistGeometry geometry = geometry(level, lower, facing, state, run);
		if (geometry.quads().isEmpty()) return run;
		poses.pushPose();
		poses.translate(0.5, -2, 0.5);
		UtilitiesClient.rotateYDegrees(poses, -facing.toYRot());
		poses.translate(-0.5, 0, -0.5);
		draw(geometry, lower, facing, level, poses, buffers, overlay, state.getBlock() instanceof GuangzhouPsdGlassEndBlock);
		poses.popPose();
		return run;
	}

	/** Uses the already rotated leaf pose. The wide middle column owns neither half. */
	static void emergency(EmergencyDoorPart part, BlockPos lower, Direction facing, Level level, PoseStack poses,
			MultiBufferSource buffers, int overlay) {
		GlassWaistLayout current = layout();
		if (current == null) return;
		var geometry = LEAVES.computeIfAbsent(part, key -> current.emergencyLeaf(key.width, key.right()));
		// The moving pane starts at Z=11.5, half a unit behind the fixed glass.
		// Keep the authored clearance so the stiles occlude the band at oblique angles.
		poses.pushPose();
		poses.translate(0, 0, 0.5F / 16);
		draw(geometry, lower, facing, level, poses, buffers, overlay, false);
		poses.popPose();
	}

	private static void draw(DoorWaistGeometry geometry, BlockPos lower, Direction facing, Level level, PoseStack poses,
			MultiBufferSource buffers, int overlay, boolean end) {
		int northLight = LevelRenderer.getLightColor(level, lower.relative(facing.getOpposite()));
		int southLight = LevelRenderer.getLightColor(level, lower.relative(facing));
		int eastLight = end ? LevelRenderer.getLightColor(level, lower.relative(facing.getCounterClockWise())) : southLight;
		int westLight = end ? LevelRenderer.getLightColor(level, lower.relative(facing.getClockWise())) : northLight;
		var pose = poses.last();
		var vertices = PsdRenderBatch.buffer(buffers, RenderType.entityCutout(texture));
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
	}
}
