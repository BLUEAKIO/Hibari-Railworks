package dev.hibari.client.render;

import dev.hibari.client.render.GroundGuideRows.Cell;
import dev.hibari.door.HoshinoApgGlassBlock;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.SwingEmergencyDoorBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.IBlock.EnumSide;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Draws the platform guide from the lower Hibari door entities. */
final class GroundGuideRenderer {
	private static final ResourceLocation MAIN_PSD_TEXTURE = new ResourceLocation("hibarirail",
			"textures/block/railway/mtr-railway-platform-door/mtr_platform_arrow.png");
	private static final ResourceLocation MAIN_APG_TEXTURE = new ResourceLocation("hibarirail",
			"textures/block/railway/mtr-railway-platform-door/mtr_apg_platform_arrow.png");
	private static final ResourceLocation HOSHINO_TEXTURE = new ResourceLocation("hibarirail",
			"textures/block/railway/mtr-railway-platform-door/mtr_hoshino_platform_arrow.png");
	private static final ResourceLocation LANZHOU_TEXTURE = new ResourceLocation("hibarirail",
			"textures/block/railway/mtr-railway-platform-door/mtr_lanzhou_platform_arrow.png");
	private static final ResourceLocation TOKYU_TEXTURE = new ResourceLocation("hibarirail",
			"textures/block/railway/tokyu-railway-platform-door/tokyu_platform_arrow.png");
	private static final String GZ_PATH = "textures/psd/guangzhou_2017/ground/guangzhou_platform_arrow_";
	private static final ResourceLocation GZ_END_LEFT_TEXTURE = gz("end_left");
	private static final ResourceLocation GZ_END_LEFT_ARROW_TEXTURE = gz("end_left_arrow");
	private static final ResourceLocation GZ_GLASS_LEFT_TEXTURE = gz("glass_left");
	private static final ResourceLocation GZ_DOOR_LEFT_TEXTURE = gz("door_left");
	private static final ResourceLocation GZ_DOOR_RIGHT_TEXTURE = gz("door_right");
	private static final ResourceLocation GZ_GLASS_RIGHT_TEXTURE = gz("glass_right");
	private static final ResourceLocation GZ_END_RIGHT_TEXTURE = gz("end_right");
	private static final ResourceLocation GZ_END_RIGHT_ARROW_TEXTURE = gz("end_right_arrow");
	private static final ResourceLocation GZ_MIDDLE_TEXTURE = gz("middle");
	private static final Map<ResourceLocation, RenderType> LAYERS = new IdentityHashMap<>();
	private static final GroundGuideRows RUNS = new GroundGuideRows();
	// Keep the guide just above the floor; the YMTR arrow model is hidden for Hibari doors.
	private static final float SURFACE_OFFSET = 0.0125F;
	private static final Map<VoxelShape, Float> SURFACE_HEIGHTS = new IdentityHashMap<>();
	private static final int MAX_SURFACE_SHAPES = 128;

	private GroundGuideRenderer() {
	}

	static void beginFrame() { RUNS.beginFrame(); }

	static void clearRuns() {
		RUNS.clear();
		SURFACE_HEIGHTS.clear();
	}

	static void reload(Set<ResourceLocation> textures) {
		LAYERS.clear();
		textures.addAll(List.of(MAIN_PSD_TEXTURE, MAIN_APG_TEXTURE, HOSHINO_TEXTURE, LANZHOU_TEXTURE,
				TOKYU_TEXTURE, GZ_END_LEFT_TEXTURE, GZ_END_LEFT_ARROW_TEXTURE, GZ_GLASS_LEFT_TEXTURE,
				GZ_DOOR_LEFT_TEXTURE, GZ_DOOR_RIGHT_TEXTURE, GZ_GLASS_RIGHT_TEXTURE, GZ_END_RIGHT_TEXTURE,
				GZ_END_RIGHT_ARROW_TEXTURE, GZ_MIDDLE_TEXTURE));
	}

	private static ResourceLocation gz(String name) {
		return new ResourceLocation("hibarirail", GZ_PATH + name + ".png");
	}

	static void render(BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase entity, PoseStack poseStack,
			MultiBufferSource buffers, int light, int overlay) {
		final Level level = entity.getLevel();
		if (level == null) return;
		final BlockState state = entity.getBlockState();
		if (state.getValue(BlockPSDAPGDoorBase.HALF) != DoubleBlockHalf.LOWER) return;
		final EnumSide side = state.getValue(BlockPSDAPGDoorBase.SIDE);
		if (side != EnumSide.LEFT && side != EnumSide.RIGHT) return;

		final BlockPos doorPos = entity.getBlockPos();
		final Direction facing = state.getValue(BlockPSDAPGDoorBase.FACING);
		if (HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK)) {
			renderGuangzhou(level, doorPos, facing, side, poseStack, buffers, light, overlay);
			return;
		}

		Direction outward = side == EnumSide.LEFT ? facing.getCounterClockWise() : facing.getClockWise();
		if (!PsdRenderBatch.visible(buffers, PsdRenderBounds.guide(doorPos, outward, 1))) return;
		boolean left = side == EnumSide.LEFT;
		VertexConsumer vertices = buffer(buffers, textureFor(state));
		BlockPos outer = doorPos.relative(outward);
		if (level.hasChunkAt(outer) && ownsEdge(state, level.getBlockState(outer), left)) {
			GroundGuideQuad edge = left ? GroundGuideQuad.LEFT_OUTER : GroundGuideQuad.RIGHT_OUTER;
			draw(doorPos, outer, floorHeight(level, outer), edge.facing(facing), poseStack.last(), vertices, light, overlay);
		}
		GroundGuideQuad center = left ? GroundGuideQuad.LEFT_INNER : GroundGuideQuad.RIGHT_INNER;
		draw(doorPos, doorPos, floorHeight(level, doorPos), center.facing(facing), poseStack.last(), vertices, light, overlay);
	}

	private static boolean ownsEdge(BlockState door, BlockState next, boolean left) {
		if (next.getBlock() instanceof BlockPSDAPGDoorBase) return false;
		// A shared cabinet has one floor cell. Only the right leaf paints it.
		return !left || !HibariRailworksFacilities.matches(door.getBlock(), HibariRailworksFacilities.HOSHINO_APG_DOOR_BLOCK)
				|| !(next.getBlock() instanceof HoshinoApgGlassBlock)
				|| next.getValue(BlockPSDAPGDoorBase.SIDE_EXTENDED) != EnumSide.MIDDLE;
	}

	private static VertexConsumer buffer(MultiBufferSource buffers, ResourceLocation texture) {
		return PsdRenderBatch.buffer(buffers, LAYERS.computeIfAbsent(texture, RenderType::entityCutoutNoCull));
	}

	private static void renderGuangzhou(Level level, BlockPos doorPos, Direction facing, EnumSide side,
			PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
		boolean left = side == EnumSide.LEFT;
		if (PsdRenderBatch.visible(buffers, PsdRenderBounds.guide(doorPos, facing.getOpposite(), GroundGuideQuad.DOOR.extraDepth))) {
			ResourceLocation texture = left ? GZ_DOOR_LEFT_TEXTURE : GZ_DOOR_RIGHT_TEXTURE;
			draw(doorPos, doorPos, floorHeight(level, doorPos), GroundGuideQuad.DOOR.facing(facing),
					poseStack.last(), buffer(buffers, texture), light, overlay);
		}
		Direction outward = left ? facing.getCounterClockWise() : facing.getClockWise();
		drawGlass(level, doorPos, doorPos.relative(outward), facing, poseStack, buffers, overlay);
	}

	// A long row can outlive both doors' render distance. Let an in-range glass cover
	// submit the row in the world pass only; its pose is two blocks above the guide.
	static void fromCover(Level level, BlockPos top, Direction facing, boolean emergency, PoseStack poses,
			MultiBufferSource buffers, int overlay) {
		if (!PsdRenderBatch.worldPass(buffers)) return;
		BlockPos lower = top.below(2);
		if (!PsdRenderBatch.visible(buffers, PsdRenderBounds.guide(lower, facing, 0))) return;
		if (emergency) {
			ResourceLocation texture = emergencyMaterial(lower, facing, pos -> probe(level, pos, facing));
			draw(top, lower, floorHeight(level, lower), GroundGuideQuad.CELL.facing(facing), poses.last(),
					buffer(buffers, texture), LevelRenderer.getLightColor(level, lower), overlay);
			return;
		}
		drawGlass(level, top, lower, facing, poses, buffers, overlay);
	}

	static ResourceLocation emergencyMaterial(BlockPos lower, Direction facing, Function<BlockPos, Cell> probe) {
		boolean doorOnLeft = probe.apply(lower.relative(facing.getCounterClockWise())) == Cell.RIGHT_DOOR;
		boolean doorOnRight = probe.apply(lower.relative(facing.getClockWise())) == Cell.LEFT_DOOR;
		// As on fixed glass, a single cell shared by two entrances has no room for both arrows.
		if (doorOnLeft == doorOnRight) return GZ_MIDDLE_TEXTURE;
		return doorOnLeft ? GZ_GLASS_RIGHT_TEXTURE : GZ_GLASS_LEFT_TEXTURE;
	}

	private static void drawGlass(Level level, BlockPos origin, BlockPos glass, Direction facing,
			PoseStack poses, MultiBufferSource buffers, int overlay) {
		var row = RUNS.get(glass, facing, level.getGameTime(), pos -> probe(level, pos, facing));
		if (row == null) return;
		if (PsdRenderBatch.worldPass(buffers)) {
			if (!row.claim(PsdClientResources.frame())) return;
		} else if (!origin.equals(row.owner)) return;

		GroundGuideQuad.Quad quad = GroundGuideQuad.CELL.facing(facing);
		var pose = poses.last();
		ResourceLocation last = null;
		VertexConsumer vertices = null;
		for (var segment : row.segments) {
			if (!PsdRenderBatch.visible(buffers, segment.bounds()) || !level.hasChunkAt(row.glass[segment.from()])) continue;
			for (int i = segment.from(); i < segment.to(); i++) {
				BlockPos target = row.glass[i];
				float height = floorHeight(level, target);
				if (Float.isNaN(height)) continue;
				ResourceLocation texture = row.owner == null || i > 0 && i < row.glass.length - 1 ? GZ_MIDDLE_TEXTURE
						: glassMaterial(row.materialIndex(i), row.materialLength(), row.betweenDoors, row.left);
				if (last != texture) {
					last = texture;
					vertices = buffer(buffers, texture);
				}
				draw(origin, target, height, quad, pose, vertices, LevelRenderer.getLightColor(level, target), overlay);
			}
		}
	}

	private static Cell probe(Level level, BlockPos pos, Direction facing) {
		if (!level.hasChunkAt(pos)) return Cell.UNLOADED;
		BlockState state = level.getBlockState(pos);
		if (HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.GUANGZHOU_EMERGENCY_BLOCK)) {
			return state.getValue(SwingEmergencyDoorBlock.FACING) == facing
					&& state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? Cell.EMERGENCY : Cell.GAP;
		}
		if (isGuangzhouGlass(state)) {
			return state.getValue(BlockPSDAPGDoorBase.FACING) == facing && state.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.LOWER
					? Cell.GLASS : Cell.GAP;
		}
		if (!(state.getBlock() instanceof BlockPSDAPGDoorBase)) return Cell.GAP;
		if (!HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.GUANGZHOU_PSD_DOOR_BLOCK)
				|| state.getValue(BlockPSDAPGDoorBase.FACING) != facing || state.getValue(BlockPSDAPGDoorBase.HALF) != DoubleBlockHalf.LOWER) {
			return Cell.OTHER_DOOR;
		}
		return state.getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.LEFT ? Cell.LEFT_DOOR : Cell.RIGHT_DOOR;
	}

	static ResourceLocation glassMaterial(int index, int count, boolean betweenDoors, boolean left) {
		if (count == 1) {
			if (betweenDoors) return GZ_MIDDLE_TEXTURE;
			return left ? GZ_END_LEFT_ARROW_TEXTURE : GZ_END_RIGHT_ARROW_TEXTURE;
		}
		if (index == 0) return left ? GZ_GLASS_LEFT_TEXTURE : GZ_GLASS_RIGHT_TEXTURE;
		if (index < count - 1) return GZ_MIDDLE_TEXTURE;
		if (betweenDoors) return left ? GZ_GLASS_RIGHT_TEXTURE : GZ_GLASS_LEFT_TEXTURE;
		return left ? GZ_END_LEFT_TEXTURE : GZ_END_RIGHT_TEXTURE;
	}

	private static boolean isGuangzhouGlass(BlockState state) {
		return HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_END_BLOCK)
				|| HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK);
	}

	private static ResourceLocation textureFor(BlockState state) {
		if (HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.APG_DOOR_BLOCK)) return MAIN_APG_TEXTURE;
		if (HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.HOSHINO_APG_DOOR_BLOCK)
				|| HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.HOSHINO_PSD_DOOR_BLOCK)) return HOSHINO_TEXTURE;
		if (HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK)) return LANZHOU_TEXTURE;
		if (HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK)) return TOKYU_TEXTURE;
		return MAIN_PSD_TEXTURE;
	}

	private static void draw(BlockPos origin, BlockPos target, float height, GroundGuideQuad.Quad quad,
			PoseStack.Pose pose, VertexConsumer vertices, int light, int overlay) {
		if (Float.isNaN(height)) return;
		float y = target.getY() - origin.getY() - 1 + height + SURFACE_OFFSET;
		int x = target.getX() - origin.getX(), z = target.getZ() - origin.getZ();
		vertex(vertices, pose, x, y, z, quad.a(), light, overlay);
		vertex(vertices, pose, x, y, z, quad.b(), light, overlay);
		vertex(vertices, pose, x, y, z, quad.c(), light, overlay);
		vertex(vertices, pose, x, y, z, quad.d(), light, overlay);
	}

	private static float floorHeight(Level level, BlockPos target) {
		BlockPos pos = target.below();
		BlockState state = level.getBlockState(pos);
		// The two-argument overload uses Minecraft's state cache when available and
		// asks dynamic blocks for their current collision shape at this position otherwise.
		return surfaceHeight(state.getCollisionShape(level, pos));
	}

	static float surfaceHeight(VoxelShape shape) {
		if (shape == Shapes.block()) return 1;
		if (shape.isEmpty()) return Float.NaN;
		final Float cached = SURFACE_HEIGHTS.get(shape);
		if (cached != null) return cached;
		// Shape objects are immutable. Cache their geometry, not a floor position,
		// so a changed floor is reflected on the very next render.
		final List<AABB> boxes = shape.toAabbs();
		float result = Float.NaN;
		// An indented YMTR platform splits its flat top into a full-depth front
		// box and a thin rear lip. Both share the same highest Y, so the top is
		// continuous even though no single box covers the whole cell.
		double highest = 0;
		for (AABB box : boxes) highest = Math.max(highest, box.maxY);
		if (highest > 0 && coversWholeCell(boxes, highest)) result = (float) highest;
		if (SURFACE_HEIGHTS.size() >= MAX_SURFACE_SHAPES) SURFACE_HEIGHTS.clear();
		SURFACE_HEIGHTS.put(shape, result);
		return result;
	}

	private static boolean coversWholeCell(List<AABB> boxes, double highest) {
		// Sample the cell at 1/16 blocks. Collision boxes are grid-aligned for
		// the platform shapes, so each sample lies clearly inside one top box.
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				final double sampleX = (x + 0.5) / 16;
				final double sampleZ = (z + 0.5) / 16;
				boolean covered = false;
				for (AABB box : boxes) {
					if (Math.abs(box.maxY - highest) < 1e-6
							&& sampleX >= box.minX && sampleX <= box.maxX
							&& sampleZ >= box.minZ && sampleZ <= box.maxZ) {
						covered = true;
						break;
					}
				}
				if (!covered) return false;
			}
		}
		return true;
	}

	private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, int x, float y, int z,
			GroundGuideQuad.Corner corner, int light, int overlay) {
		vertices.vertex(pose.pose(), x + corner.x(), y, z + corner.z()).color(255, 255, 255, 255).uv(corner.u(), corner.v())
				.overlayCoords(overlay).uv2(light).normal(pose.normal(), 0, 1, 0).endVertex();
	}
}
