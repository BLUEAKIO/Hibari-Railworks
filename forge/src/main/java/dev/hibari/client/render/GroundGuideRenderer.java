package dev.hibari.client.render;


import dev.hibari.door.HibariRailworksFacilities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.IBlock.EnumSide;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Draws the platform guide from the lower KR door entities. */
final class GroundGuideRenderer {
	private static final ResourceLocation MAIN_PSD_TEXTURE = new ResourceLocation("hibarirail",
			"textures/block/railway/platform-door/kr_main_platform_arrow.png");
	private static final ResourceLocation MAIN_APG_TEXTURE = new ResourceLocation("hibarirail",
			"textures/block/railway/platform-door/kr_main_apg_platform_arrow.png");
	private static final ResourceLocation LANZHOU_TEXTURE = new ResourceLocation("hibarirail",
			"textures/block/railway/platform-door/kr_lanzhou_platform_arrow.png");
	private static final ResourceLocation TOKYU_TEXTURE = new ResourceLocation("hibarirail",
			"textures/block/railway/tokyu-railway-platform-door/tokyu_platform_arrow.png");
	private static final String GZ_PATH = "textures/block/railway/guangzhou-railway-platform-door/guangzhou_platform_arrow_";
	private static final ResourceLocation GZ_END_LEFT_TEXTURE = gz("end_left");
	private static final ResourceLocation GZ_END_LEFT_ARROW_TEXTURE = gz("end_left_arrow");
	private static final ResourceLocation GZ_GLASS_LEFT_TEXTURE = gz("glass_left");
	private static final ResourceLocation GZ_DOOR_LEFT_TEXTURE = gz("door_left");
	private static final ResourceLocation GZ_DOOR_RIGHT_TEXTURE = gz("door_right");
	private static final ResourceLocation GZ_GLASS_RIGHT_TEXTURE = gz("glass_right");
	private static final ResourceLocation GZ_END_RIGHT_TEXTURE = gz("end_right");
	private static final ResourceLocation GZ_END_RIGHT_ARROW_TEXTURE = gz("end_right_arrow");
	private static final ResourceLocation GZ_MIDDLE_TEXTURE = gz("middle");
	private static final float GZ_DOOR_EXTRA_DEPTH = 30F / 128F;
	private static final int GZ_MAX_RUN = 256;
	// Keep the guide just above the floor; the YMTR arrow model is hidden for KR doors.
	private static final float SURFACE_OFFSET = 0.0125F;
	private static final Map<VoxelShape, Float> SURFACE_HEIGHTS = new IdentityHashMap<>();
	private static final int MAX_SURFACE_SHAPES = 128;

	private GroundGuideRenderer() {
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

		final ResourceLocation texture = textureFor(state);
		final VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
		if (side == EnumSide.LEFT) {
			final BlockPos outer = doorPos.relative(facing.getCounterClockWise());
			if (!(level.getBlockState(outer).getBlock() instanceof BlockPSDAPGDoorBase)) {
				draw(level, doorPos, outer, facing, 0, 0.5F, -0.5F, 0.5F,
						poseStack, vertices, light, overlay);
			}
			draw(level, doorPos, doorPos, facing, 0.5F, 1, -0.5F, 0.5F,
					poseStack, vertices, light, overlay);
		} else {
			draw(level, doorPos, doorPos, facing, 1, 0.5F, -0.5F, 0.5F,
					poseStack, vertices, light, overlay);
			final BlockPos outer = doorPos.relative(facing.getClockWise());
			if (!(level.getBlockState(outer).getBlock() instanceof BlockPSDAPGDoorBase)) {
				draw(level, doorPos, outer, facing, 0.5F, 0, -0.5F, 0.5F,
						poseStack, vertices, light, overlay);
			}
		}
	}

	private static void renderGuangzhou(Level level, BlockPos doorPos, Direction facing, EnumSide side,
			PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
		final boolean leftLeaf = side == EnumSide.LEFT;
		final Direction outward = leftLeaf
				? facing.getClockWise().getOpposite()
				: facing.getClockWise();
		// The door itself always uses a down-arrow cell.
		drawDoorCell(level, doorPos, doorPos, facing,
				leftLeaf ? GZ_DOOR_LEFT_TEXTURE : GZ_DOOR_RIGHT_TEXTURE,
				poseStack, buffers, light, overlay);
		drawGuangzhouGlassRun(level, doorPos, facing, outward, leftLeaf,
				poseStack, buffers, light, overlay);
	}

	/*
	 * Guangzhou cell rules:
	 * - door leaf: down-arrow cell
	 * - glass touching a door: arrow plus divider on the door side
	 * - glass middle: bar only
	 * - outer end away from a door: end cell (bar only placeholder)
	 * - one glass cell between two doors: middle cell
	 * A glass run is drawn once from the door with the lower row coordinate.
	 */
	private static void drawGuangzhouGlassRun(Level level, BlockPos doorPos, Direction facing,
			Direction outward, boolean leftLeaf, PoseStack poseStack, MultiBufferSource buffers,
			int light, int overlay) {
		final List<BlockPos> glasses = new ArrayList<>();
		BlockPos cursor = doorPos.relative(outward);
		BlockPos farDoor = null;
		while (glasses.size() < GZ_MAX_RUN) {
			final BlockState state = level.getBlockState(cursor);
			if (isGuangzhouGlass(state)) {
				glasses.add(cursor);
				cursor = cursor.relative(outward);
				continue;
			}
			if (state.getBlock() instanceof BlockPSDAPGDoorBase) farDoor = cursor;
			break;
		}
		if (glasses.isEmpty()) return;
		// Draw once, from the door with the lower row coordinate. The other
		// door sees the same run and skips it.
		if (farDoor != null && isAfter(doorPos, farDoor)) return;

		final boolean singleMiddle = farDoor != null && glasses.size() == 1;
		for (int i = 0; i < glasses.size(); i++) {
			final BlockPos target = glasses.get(i);
			final ResourceLocation texture;
			if (singleMiddle) {
				texture = GZ_MIDDLE_TEXTURE;
			} else if (i == 0) {
				if (glasses.size() == 1) {
					// A single glass cell at the end next to a door uses the
					// end-with-arrow cell, not the longer-run near-door cell.
					texture = leftLeaf ? GZ_END_LEFT_ARROW_TEXTURE : GZ_END_RIGHT_ARROW_TEXTURE;
				} else {
					// The door is opposite the outward direction; the arrow
					// points back toward that door.
					texture = leftLeaf ? GZ_GLASS_LEFT_TEXTURE : GZ_GLASS_RIGHT_TEXTURE;
				}
			} else if (farDoor != null && i == glasses.size() - 1) {
				// The far door is on the outward side; use the opposite glass
				// cell so its arrow points toward that door.
				texture = leftLeaf ? GZ_GLASS_RIGHT_TEXTURE : GZ_GLASS_LEFT_TEXTURE;
			} else if (farDoor == null && i == glasses.size() - 1) {
				// The outer end of the run has no door; use the matching end
				// cell. Left/right ends are separate files for later artwork.
				texture = leftLeaf ? GZ_END_LEFT_TEXTURE : GZ_END_RIGHT_TEXTURE;
			} else {
				texture = GZ_MIDDLE_TEXTURE;
			}
			drawCell(level, doorPos, target, facing, texture,
					poseStack, buffers, light, overlay);
		}
	}

	private static boolean isGuangzhouGlass(BlockState state) {
		return HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_BLOCK)
				|| HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_END_BLOCK)
				|| HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.GUANGZHOU_PSD_GLASS_COLOR_STRIP_BLOCK);
	}

	private static boolean isAfter(BlockPos a, BlockPos b) {
		if (a.getX() != b.getX()) return a.getX() > b.getX();
		return a.getZ() > b.getZ();
	}

	private static void drawCell(Level level, BlockPos origin, BlockPos target, Direction facing,
			ResourceLocation texture, PoseStack poseStack, MultiBufferSource buffers,
			int light, int overlay) {
		final VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
		draw(level, origin, target, facing, 0, 1, -0.5F, 0.5F,
				poseStack, vertices, light, overlay);
	}

	private static void drawDoorCell(Level level, BlockPos origin, BlockPos target, Direction facing,
			ResourceLocation texture, PoseStack poseStack, MultiBufferSource buffers,
			int light, int overlay) {
		// Door textures are 128 x 158. Keep the 128 px body on the cell and
		// let the extra 30 px divider tail extend toward the platform instead
		// of squeezing all 158 px into one block.
		final VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
		draw(level, origin, target, facing, 0, 1, -0.5F, 0.5F + GZ_DOOR_EXTRA_DEPTH,
				poseStack, vertices, light, overlay);
	}

	private static ResourceLocation textureFor(BlockState state) {
		if (HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.APG_DOOR_BLOCK)) return MAIN_APG_TEXTURE;
		if (HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.LANZHOU_PSD_DOOR_BLOCK)) return LANZHOU_TEXTURE;
		if (HibariRailworksFacilities.matches(state.getBlock(), HibariRailworksFacilities.TOKYU_PSD_DOOR_BLOCK)) return TOKYU_TEXTURE;
		return MAIN_PSD_TEXTURE;
	}

	private static void draw(Level level, BlockPos origin, BlockPos target, Direction facing,
			float u0, float u1, float depthMin, float depthMax, PoseStack poseStack,
			VertexConsumer vertices, int light, int overlay) {
		final BlockPos floorPos = target.below();
		final VoxelShape shape = level.getBlockState(floorPos).getCollisionShape(level, floorPos, CollisionContext.empty());
		final float height = surfaceHeight(shape);
		if (Float.isNaN(height)) return;
		final float y = target.getY() - 1 + height - origin.getY() + SURFACE_OFFSET;
		final float x = target.getX() - origin.getX() + 0.5F;
		final float z = target.getZ() - origin.getZ() + 0.5F;
		final Direction across = facing.getClockWise();
		final Direction depth = facing.getOpposite();
		final float ax = across.getStepX() * 0.5F;
		final float az = across.getStepZ() * 0.5F;
		final float dx = depth.getStepX();
		final float dz = depth.getStepZ();
		final PoseStack.Pose pose = poseStack.last();
		vertex(vertices, pose, x - ax + dx * depthMin, y, z - az + dz * depthMin, u0, 0, light, overlay);
		vertex(vertices, pose, x - ax + dx * depthMax, y, z - az + dz * depthMax, u0, 1, light, overlay);
		vertex(vertices, pose, x + ax + dx * depthMax, y, z + az + dz * depthMax, u1, 1, light, overlay);
		vertex(vertices, pose, x + ax + dx * depthMin, y, z + az + dz * depthMin, u1, 0, light, overlay);
	}

	private static float surfaceHeight(VoxelShape shape) {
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

	private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float z,
			float u, float v, int light, int overlay) {
		vertices.vertex(pose.pose(), x, y, z).color(255, 255, 255, 255).uv(u, v)
				.overlayCoords(overlay).uv2(light).normal(pose.normal(), 0, 1, 0).endVertex();
	}
}
