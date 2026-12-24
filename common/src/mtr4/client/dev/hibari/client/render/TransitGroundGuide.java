package dev.hibari.client.render;

import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.HibariRailworksFacilities.DoorEntity;
import dev.hibari.door.PlatformDesign;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.BlockPSDAPGDoorBase;
import org.mtr.mod.block.IBlock;

import java.util.IdentityHashMap;
import java.util.function.Function;
import java.util.List;
import java.util.Map;

/** Door-cell platform arrows for the Hibari designs that replace MTR's own door models. */
final class TransitGroundGuide {
	private static final float SURFACE_OFFSET = 0.0125F;
	private static final int MAX_SURFACE_SHAPES = 128;
	private static final Map<VoxelShape, Float> SURFACE_HEIGHTS = new IdentityHashMap<>();
	private static final GroundGuideRows RUNS = new GroundGuideRows();
	private static final ResourceLocation GZ_END_LEFT = gz("end_left");
	private static final ResourceLocation GZ_END_LEFT_ARROW = gz("end_left_arrow");
	private static final ResourceLocation GZ_GLASS_LEFT = gz("glass_left");
	private static final ResourceLocation GZ_GLASS_RIGHT = gz("glass_right");
	private static final ResourceLocation GZ_END_RIGHT = gz("end_right");
	private static final ResourceLocation GZ_END_RIGHT_ARROW = gz("end_right_arrow");
	private static final ResourceLocation GZ_MIDDLE = gz("middle");
	private static final ResourceLocation HOSHINO = texture("mtr-railway-platform-door", "mtr_hoshino_platform_arrow");
	private static final ResourceLocation LANZHOU = texture("mtr-railway-platform-door", "mtr_lanzhou_platform_arrow");
	private static final ResourceLocation TOKYU = texture("tokyu-railway-platform-door", "tokyu_platform_arrow");
	private static final String GZ = "textures/psd/guangzhou_2017/ground/guangzhou_platform_arrow_";

	private TransitGroundGuide() { }

	private static ResourceLocation texture(String folder, String name) {
		return new ResourceLocation("hibarirail", "textures/block/railway/" + folder + "/" + name + ".png");
	}

	private static ResourceLocation gz(String name) {
		return new ResourceLocation("hibarirail", GZ + name + ".png");
	}

	static void clear() {
		RUNS.clear();
		SURFACE_HEIGHTS.clear();
	}

	static void render(DoorEntity entity, Level level, BlockState state, PlatformDesign design, PoseStack poses,
			MultiBufferSource buffers, int light, int overlay) {
		// Native Hibari doors keep MTR's own platform block arrows, so only our own models need the decal.
		if (design == PlatformDesign.DEFAULT || design == PlatformDesign.DEFAULT_APG) return;
		if (!state.hasProperty(IBlock.HALF.data) || state.getValue(IBlock.HALF.data) != IBlock.DoubleBlockHalf.LOWER) return;
		if (!state.hasProperty(IBlock.SIDE.data)) return;
		var side = state.getValue(IBlock.SIDE.data);
		if (side != IBlock.EnumSide.LEFT && side != IBlock.EnumSide.RIGHT) return;
		BlockPos pos = entity.getBlockPos();
		Direction facing = state.getValue(BlockPSDAPGBase.FACING.data);
		boolean left = side == IBlock.EnumSide.LEFT;
		if (design == PlatformDesign.GUANGZHOU) {
			VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(gz(left ? "door_left" : "door_right")));
			draw(pos, pos, floorHeight(level, pos), GroundGuideQuad.DOOR.facing(facing), poses.last(), vertices, light, overlay);
			return;
		}
		VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture(design)));
		Direction outward = left ? facing.getCounterClockWise() : facing.getClockWise();
		BlockPos outer = pos.relative(outward);
		if (level.hasChunkAt(outer) && ownsEdge(state, level.getBlockState(outer), left)) {
			GroundGuideQuad edge = left ? GroundGuideQuad.LEFT_OUTER : GroundGuideQuad.RIGHT_OUTER;
			draw(pos, outer, floorHeight(level, outer), edge.facing(facing), poses.last(), vertices, light, overlay);
		}
		GroundGuideQuad center = left ? GroundGuideQuad.LEFT_INNER : GroundGuideQuad.RIGHT_INNER;
		draw(pos, pos, floorHeight(level, pos), center.facing(facing), poses.last(), vertices, light, overlay);
	}

	static void fromCover(Level level, BlockPos top, Direction facing, boolean emergency, PoseStack poses,
			MultiBufferSource buffers, int overlay) {
		// The caller passes the cover position; guide cells sit below the door/glass row.
		final BlockPos floorAnchor = top.below(2);
		if (emergency) {
			final ResourceLocation texture = emergencyMaterial(floorAnchor, facing, pos -> probe(level, pos, facing));
			draw(top, floorAnchor, floorHeight(level, floorAnchor), GroundGuideQuad.CELL.facing(facing), poses.last(),
					buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), LevelRenderer.getLightColor(level, floorAnchor), overlay);
			return;
		}
		drawGlass(level, top, floorAnchor, facing, poses, buffers, overlay);
	}

	private static ResourceLocation emergencyMaterial(BlockPos lower, Direction facing, Function<BlockPos, GroundGuideRows.Cell> probe) {
		final boolean doorOnLeft = probe.apply(lower.relative(facing.getCounterClockWise())) == GroundGuideRows.Cell.RIGHT_DOOR;
		final boolean doorOnRight = probe.apply(lower.relative(facing.getClockWise())) == GroundGuideRows.Cell.LEFT_DOOR;
		if (doorOnLeft == doorOnRight) return GZ_MIDDLE;
		return doorOnLeft ? GZ_GLASS_RIGHT : GZ_GLASS_LEFT;
	}

	private static void drawGlass(Level level, BlockPos origin, BlockPos glass, Direction facing,
			PoseStack poses, MultiBufferSource buffers, int overlay) {
		final var row = RUNS.get(glass, facing, level.getGameTime(), pos -> probe(level, pos, facing));
		if (row == null || row.glass.length == 0 || !glass.equals(row.glass[0])) return;
		final GroundGuideQuad.Quad quad = GroundGuideQuad.CELL.facing(facing);
		final var pose = poses.last();
		ResourceLocation last = null;
		VertexConsumer vertices = null;
		for (final var segment : row.segments) {
			for (int i = segment.from(); i < segment.to(); i++) {
				final BlockPos target = row.glass[i];
				if (!level.hasChunkAt(target)) continue;
				final float height = floorHeight(level, target);
				if (Float.isNaN(height)) continue;
				final ResourceLocation texture = row.owner == null || i > 0 && i < row.glass.length - 1 ? GZ_MIDDLE
						: glassMaterial(row.materialIndex(i), row.materialLength(), row.betweenDoors, row.left);
				if (last != texture) {
					last = texture;
					vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
				}
				draw(origin, target, height, quad, pose, vertices, LevelRenderer.getLightColor(level, target), overlay);
			}
		}
	}

	private static GroundGuideRows.Cell probe(Level level, BlockPos pos, Direction facing) {
		if (!level.hasChunkAt(pos)) return GroundGuideRows.Cell.UNLOADED;
		final BlockState state = level.getBlockState(pos);
		if (HibariRailworksFacilities.emergencyDesign(state.getBlock()) == PlatformDesign.GUANGZHOU
				&& state.hasProperty(BlockPSDAPGBase.FACING.data)
				&& state.hasProperty(IBlock.HALF.data)
				&& state.getValue(BlockPSDAPGBase.FACING.data) == facing
				&& state.getValue(IBlock.HALF.data) == IBlock.DoubleBlockHalf.LOWER) {
			return GroundGuideRows.Cell.EMERGENCY;
		}
		final PlatformDesign design = HibariRailworksFacilities.design(state.getBlock());
		if (design == PlatformDesign.GUANGZHOU && HibariRailworksFacilities.part(state.getBlock()) != PlatformDesign.Part.DOOR
				&& state.hasProperty(BlockPSDAPGBase.FACING.data) && state.hasProperty(IBlock.HALF.data)) {
			return state.getValue(BlockPSDAPGBase.FACING.data) == facing
					&& state.getValue(IBlock.HALF.data) == IBlock.DoubleBlockHalf.LOWER
					? GroundGuideRows.Cell.GLASS : GroundGuideRows.Cell.GAP;
		}
		if (!(state.getBlock() instanceof BlockPSDAPGDoorBase)) return GroundGuideRows.Cell.GAP;
		if (design != PlatformDesign.GUANGZHOU
				|| state.getValue(BlockPSDAPGBase.FACING.data) != facing
				|| state.getValue(IBlock.HALF.data) != IBlock.DoubleBlockHalf.LOWER) {
			return GroundGuideRows.Cell.OTHER_DOOR;
		}
		return state.getValue(IBlock.SIDE.data) == IBlock.EnumSide.LEFT
				? GroundGuideRows.Cell.LEFT_DOOR : GroundGuideRows.Cell.RIGHT_DOOR;
	}

	private static ResourceLocation glassMaterial(int index, int count, boolean betweenDoors, boolean left) {
		if (count == 1) {
			if (betweenDoors) return GZ_MIDDLE;
			return left ? GZ_END_LEFT_ARROW : GZ_END_RIGHT_ARROW;
		}
		if (index == 0) return left ? GZ_GLASS_LEFT : GZ_GLASS_RIGHT;
		if (index < count - 1) return GZ_MIDDLE;
		if (betweenDoors) return left ? GZ_GLASS_RIGHT : GZ_GLASS_LEFT;
		return left ? GZ_END_LEFT : GZ_END_RIGHT;
	}

	private static ResourceLocation texture(PlatformDesign design) {
		return switch (design) {
			case LANZHOU -> LANZHOU;
			case TOKYU -> TOKYU;
			default -> HOSHINO;
		};
	}

	private static boolean ownsEdge(BlockState door, BlockState next, boolean left) {
		// The neighbouring door paints the shared cell; a shared cabinet has one cell painted by the right leaf.
		if (next.getBlock() instanceof BlockPSDAPGDoorBase) return false;
		return !left || HibariRailworksFacilities.design(door.getBlock()) != PlatformDesign.HOSHINO_APG
				|| HibariRailworksFacilities.design(next.getBlock()) != PlatformDesign.HOSHINO_APG
				|| !next.hasProperty(IBlock.SIDE_EXTENDED.data)
				|| next.getValue(IBlock.SIDE_EXTENDED.data) != IBlock.EnumSide.MIDDLE;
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
		return surfaceHeight(level.getBlockState(pos).getCollisionShape(level, pos));
	}

	private static float surfaceHeight(VoxelShape shape) {
		if (shape == Shapes.block()) return 1;
		if (shape.isEmpty()) return Float.NaN;
		Float cached = SURFACE_HEIGHTS.get(shape);
		if (cached != null) return cached;
		List<AABB> boxes = shape.toAabbs();
		float result = Float.NaN;
		double highest = 0;
		for (AABB box : boxes) highest = Math.max(highest, box.maxY);
		if (highest > 0 && coversWholeCell(boxes, highest)) result = (float) highest;
		if (SURFACE_HEIGHTS.size() >= MAX_SURFACE_SHAPES) SURFACE_HEIGHTS.clear();
		SURFACE_HEIGHTS.put(shape, result);
		return result;
	}

	private static boolean coversWholeCell(List<AABB> boxes, double highest) {
		// A recessed platform splits its flat top into several boxes; sample the whole cell at 1/16 blocks.
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				double sampleX = (x + 0.5) / 16, sampleZ = (z + 0.5) / 16;
				boolean covered = false;
				for (AABB box : boxes) {
					if (Math.abs(box.maxY - highest) < 1e-6 && sampleX >= box.minX && sampleX <= box.maxX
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
