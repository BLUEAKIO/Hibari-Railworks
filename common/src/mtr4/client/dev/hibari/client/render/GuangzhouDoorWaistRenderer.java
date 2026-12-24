package dev.hibari.client.render;

import dev.hibari.door.EmergencyDoorPart;
import dev.hibari.door.HibariRailworksFacilities.DoorEntity;
import dev.hibari.client.render.PsdGlassRows.Column;
import dev.hibari.door.waist.DoorWaistGeometry;
import dev.hibari.door.waist.GlassEndWaistShape;
import dev.hibari.door.waist.GlassWaistLayout;
import dev.hibari.door.waist.GuangzhouDoorWaist;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.BlockPSDAPGGlassEndBase;
import org.mtr.mod.block.BlockPSDAPGGlassEndBase.EnumPSDAPGGlassEndSide;
import org.mtr.mod.block.IBlock;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

final class GuangzhouDoorWaistRenderer {
	private record Panel(int count, int index) { }
	private record Artwork(DoorWaistGeometry geometry, Map<String, ResourceLocation> textures) { }
	private static final ResourceLocation GAP = new ResourceLocation("hibarirail", GuangzhouDoorWaist.Artwork.GAP.texturePath());
	private static final Map<GuangzhouDoorWaist.Artwork, ResourceLocation> WAIST =
			new java.util.EnumMap<>(GuangzhouDoorWaist.Artwork.class);
	private static final Map<String, Artwork> MODELS = new HashMap<>();
	private static final Map<Block, PsdGlassRows> ROWS = new IdentityHashMap<>();
	private static final Map<Panel, DoorWaistGeometry> PANELS = new HashMap<>();
	private static final Map<EmergencyDoorPart, DoorWaistGeometry> LEAVES = new java.util.EnumMap<>(EmergencyDoorPart.class);
	private static WeakReference<Level> world = new WeakReference<>(null);
	private static GlassWaistLayout layout;
	private static ResourceLocation glassTexture;
	private static boolean loaded;

	static {
		for (var artwork : GuangzhouDoorWaist.Artwork.values()) {
			WAIST.put(artwork, new ResourceLocation("hibarirail", artwork.texturePath()));
		}
	}

	private GuangzhouDoorWaistRenderer() { }

	static void clear() {
		ROWS.clear();
		MODELS.clear();
		PANELS.clear();
		LEAVES.clear();
		world.clear();
		layout = null;
		glassTexture = null;
		loaded = false;
		TransitWaistSupply.clear();
	}

	private static Artwork model(String path, boolean plainBand) {
		return MODELS.computeIfAbsent(path, key -> {
			var resource = new ResourceLocation("hibarirail", key);
			try (var reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(resource).openAsReader()) {
				var geometry = DoorWaistGeometry.parse(reader);
				Map<String, ResourceLocation> textures = new HashMap<>();
				geometry.textures().forEach((name, texture) -> textures.put(name, new ResourceLocation(texture)));
				if (plainBand) geometry = layout.plainBand(geometry);
				return new Artwork(geometry, textures);
			} catch (IOException | RuntimeException failure) {
				LoggerFactory.getLogger(GuangzhouDoorWaistRenderer.class).error("Invalid waist geometry {}", resource, failure);
				return new Artwork(DoorWaistGeometry.EMPTY, Map.of());
			}
		});
	}

	static void render(BlockEntity entity, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
		final var state = entity.getBlockState();
		if (!state.hasProperty(IBlock.SIDE.data) || !state.hasProperty(BlockPSDAPGBase.FACING.data)) return;
		final boolean right = state.getValue(IBlock.SIDE.data) == IBlock.EnumSide.RIGHT;
		final Direction facing = state.getValue(BlockPSDAPGBase.FACING.data);
		final BlockPos lower = state.hasProperty(IBlock.HALF.data) && state.getValue(IBlock.HALF.data) == IBlock.DoubleBlockHalf.UPPER
				? entity.getBlockPos().below() : entity.getBlockPos();
		final BlockPos anchor = GuangzhouDoorWaist.groupAnchor(lower, facing, right);
		final GuangzhouDoorWaist.Selection selection = entity instanceof DoorEntity door && door.waistSelection().platformId() != 0
				? door.waistSelection() : TransitWaistSupply.selection(entity.getLevel(), anchor, facing);
		final ResourceLocation waist = WAIST.get(selection.style().artwork());
		Artwork artwork = model(GuangzhouDoorWaist.geometryPath(right), false);
		for (var quad : artwork.geometry().quads()) {
			ResourceLocation material = "waist".equals(quad.material()) ? waist : artwork.textures().get(quad.material());
			draw(quad, material, poses, buffers, light, overlay);
		}
	}

	private static Column column(Level level, BlockPos pos, Block block, Block cover, Direction facing) {
		if (!level.hasChunkAt(pos)) return Column.UNLOADED;
		var top = level.getBlockState(pos);
		var upper = level.getBlockState(pos.below());
		var lower = level.getBlockState(pos.below(2));
		if (!top.is(cover) || !upper.is(block) || !lower.is(block)
				|| top.getValue(BlockPSDAPGBase.FACING.data) != facing || upper.getValue(BlockPSDAPGBase.FACING.data) != facing
				|| lower.getValue(BlockPSDAPGBase.FACING.data) != facing || upper.getValue(IBlock.HALF.data) != IBlock.DoubleBlockHalf.UPPER
				|| lower.getValue(IBlock.HALF.data) != IBlock.DoubleBlockHalf.LOWER) return Column.GAP;
		return Column.glass(lower.getValue(IBlock.SIDE_EXTENDED.data));
	}

	private static void loadLayout() {
		if (!loaded) {
			loaded = true;
			var resource = new ResourceLocation("hibarirail", GlassWaistLayout.RESOURCE);
			try (var reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(resource).openAsReader()) {
				layout = GlassWaistLayout.parse(reader);
				glassTexture = new ResourceLocation(layout.texture());
			} catch (IOException | RuntimeException failure) {
				layout = null;
				LoggerFactory.getLogger(GuangzhouDoorWaistRenderer.class).error("Invalid glass waist {}", resource, failure);
			}
		}
	}

	static void emergency(EmergencyDoorPart part, BlockPos lower, Direction facing, Level level, PoseStack poses,
			MultiBufferSource buffers, int overlay) {
		loadLayout();
		if (layout == null) return;
		var geometry = LEAVES.computeIfAbsent(part, key -> layout.emergencyLeaf(key.width, key.right()));
		poses.pushPose();
		poses.translate(0, 0, 0.5F / 16);
		drawGlass(geometry, lower, facing, level, poses, buffers, overlay, false);
		poses.popPose();
	}

	static PsdGlassRows.Panel glass(Level level, BlockPos pos, Direction facing, Block block, PoseStack poses,
			MultiBufferSource buffers, int overlay) {
		if (world.get() != level) {
			ROWS.clear();
			world = new WeakReference<>(level);
		}
		loadLayout();
		if (layout == null) return null;
		Block cover = level.getBlockState(pos).getBlock();
		Column current = column(level, pos, block, cover, facing);
		if (!current.glass()) return null;
		BlockPos lower = pos.below(2);
		DoorWaistGeometry geometry;
		boolean end = block instanceof BlockPSDAPGGlassEndBase;
		if (end) {
			var state = level.getBlockState(lower);
			var shape = GlassEndWaistShape.select(state.getValue(BlockPSDAPGGlassEndBase.TOUCHING_LEFT.data) == EnumPSDAPGGlassEndSide.AIR,
					state.getValue(BlockPSDAPGGlassEndBase.TOUCHING_RIGHT.data) == EnumPSDAPGGlassEndSide.AIR);
			geometry = model(shape.resource(), true).geometry();
		} else {
			var run = ROWS.computeIfAbsent(block, ignored -> new PsdGlassRows()).get(pos, facing, level.getGameTime(), current,
					cursor -> column(level, cursor, block, cover, facing));
			if (run == null) return null;
			if (run.waistCount() > 0) {
				if (PANELS.size() >= 4096) PANELS.clear();
				geometry = PANELS.computeIfAbsent(new Panel(run.waistCount(), run.waistIndex()),
						key -> layout.panel(key.count(), key.index()));
			} else {
				geometry = null;
			}
			if (geometry != null) {
				poses.pushPose();
				poses.translate(0.5, -2, 0.5);
				poses.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
				poses.translate(-0.5, 0, -0.5);
				drawGlass(geometry, lower, facing, level, poses, buffers, overlay, false);
				poses.popPose();
			}
			return run;
		}
		poses.pushPose();
		poses.translate(0.5, -2, 0.5);
		poses.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		poses.translate(-0.5, 0, -0.5);
		drawGlass(geometry, lower, facing, level, poses, buffers, overlay, end);
		poses.popPose();
		return null;
	}

	private static void drawGlass(DoorWaistGeometry geometry, BlockPos lower, Direction facing, Level level,
			PoseStack poses, MultiBufferSource buffers, int overlay, boolean end) {
		int front = LevelRenderer.getLightColor(level, lower.relative(facing));
		int back = LevelRenderer.getLightColor(level, lower.relative(facing.getOpposite()));
		int east = end ? LevelRenderer.getLightColor(level, lower.relative(facing.getCounterClockWise())) : front;
		int west = end ? LevelRenderer.getLightColor(level, lower.relative(facing.getClockWise())) : back;
		for (var quad : geometry.quads()) {
			int light = switch (Direction.getNearest(quad.normalX(), quad.normalY(), quad.normalZ())) {
				case SOUTH -> front;
				case NORTH -> back;
				case EAST -> east;
				case WEST -> west;
				case UP -> LevelRenderer.getLightColor(level, lower.above());
				case DOWN -> LevelRenderer.getLightColor(level, lower.below());
			};
			draw(quad, glassTexture, poses, buffers, light, overlay);
		}
	}

	private static void draw(DoorWaistGeometry.Quad quad, ResourceLocation texture, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
		var pose = poses.last();
		var vertices = buffers.getBuffer(RenderType.entityCutout(texture));
		for (var vertex : quad.vertices()) {
			vertices.vertex(pose.pose(), vertex.x(), vertex.y(), vertex.z()).color(255, 255, 255, 255)
					.uv(vertex.u(), vertex.v()).overlayCoords(overlay).uv2(light)
					.normal(pose.normal(), quad.normalX(), quad.normalY(), quad.normalZ()).endVertex();
		}
	}
}
