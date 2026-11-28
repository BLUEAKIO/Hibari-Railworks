package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayMod;
import com.kivotosrailway.KivotosRailwayFacilities;
import com.kivotosrailway.KrGuangzhouPsdTopBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock.EnumSide;
import mtr.client.ClientData;
import mtr.data.Route;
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
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Draws the four-part platform guide from the two lower KR door entities. */
final class KrGroundGuideRenderer {
	private static final ResourceLocation MAIN_PSD_TEXTURE = new ResourceLocation(KivotosRailwayMod.MOD_ID,
			"textures/block/railway/platform-door/kr_main_platform_arrow.png");
	private static final ResourceLocation MAIN_APG_TEXTURE = new ResourceLocation(KivotosRailwayMod.MOD_ID,
			"textures/block/railway/platform-door/kr_main_apg_platform_arrow.png");
	private static final ResourceLocation LANZHOU_TEXTURE = new ResourceLocation(KivotosRailwayMod.MOD_ID,
			"textures/block/railway/platform-door/kr_lanzhou_platform_arrow.png");
	private static final ResourceLocation TOKYU_TEXTURE = new ResourceLocation(KivotosRailwayMod.MOD_ID,
			"textures/block/railway/tokyu-railway-platform-door/tokyu_platform_arrow.png");
	// Keep the guide just above the floor; the YMTR arrow model is hidden for KR doors.
	private static final float SURFACE_OFFSET = 0.0125F;

	private KrGroundGuideRenderer() {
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
		final boolean guangzhou = state.is(KivotosRailwayFacilities.GUANGZHOU_PSD_DOOR_BLOCK);
		final ResourceLocation texture;
		if (guangzhou) {
			if (!(level.getBlockEntity(doorPos.above(2)) instanceof KrGuangzhouPsdTopBlockEntity top)) return;
			final long platformId = top.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
			if (!KrPsdRouteVisibility.hasRoute(platformId)) return;
			final Route route = KrGuangzhouPsdTopRenderer.routeForPlatform(platformId);
			if (route == null) return;
			final int index = route.getPlatformIdIndex(platformId);
			if (index < 0) return;
			final var destination = KrGuangzhouPsdTopRenderer.splitName(
					ClientData.DATA_CACHE.getFormattedRouteDestination(route, index, ""));
			if (destination.cjk().isBlank() && destination.latin().isBlank()) return;
			final boolean leftward = (top.getBlockState().getValue(BlockPSDTop.ARROW_DIRECTION) & 1) != 0;
			texture = KrGuangzhouGroundGuideTextureCache.get(destination, leftward);
		} else {
			texture = textureFor(state);
		}
		final VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
		if (side == EnumSide.LEFT) {
			final BlockPos outer = doorPos.relative(facing.getCounterClockWise());
			if (!(level.getBlockState(outer).getBlock() instanceof BlockPSDAPGDoorBase)) {
				draw(level, doorPos, outer, facing, 0, guangzhou ? 0.25F : 0.5F,
						poseStack, vertices, light, overlay);
			}
			draw(level, doorPos, doorPos, facing, guangzhou ? 0.25F : 0.5F, guangzhou ? 0.5F : 1,
					poseStack, vertices, light, overlay);
		} else {
			draw(level, doorPos, doorPos, facing, guangzhou ? 0.5F : 1, guangzhou ? 0.75F : 0.5F,
					poseStack, vertices, light, overlay);
			final BlockPos outer = doorPos.relative(facing.getClockWise());
			if (!(level.getBlockState(outer).getBlock() instanceof BlockPSDAPGDoorBase)) {
				draw(level, doorPos, outer, facing, guangzhou ? 0.75F : 0.5F, guangzhou ? 1 : 0,
						poseStack, vertices, light, overlay);
			}
		}
	}

	private static ResourceLocation textureFor(BlockState state) {
		if (state.is(KivotosRailwayFacilities.APG_DOOR_BLOCK)) return MAIN_APG_TEXTURE;
		if (state.is(KivotosRailwayFacilities.LANZHOU_PSD_DOOR_BLOCK)) return LANZHOU_TEXTURE;
		if (state.is(KivotosRailwayFacilities.TOKYU_PSD_DOOR_BLOCK)) return TOKYU_TEXTURE;
		return MAIN_PSD_TEXTURE;
	}

	private static void draw(Level level, BlockPos origin, BlockPos target, Direction facing,
			float u0, float u1, PoseStack poseStack, VertexConsumer vertices, int light, int overlay) {
		final BlockPos floorPos = target.below();
		final VoxelShape shape = level.getBlockState(floorPos).getCollisionShape(level, floorPos, CollisionContext.empty());
		final List<AABB> boxes = shape.toAabbs();
		// A single full-width, flat surface also covers slabs and carpets; skip air and uneven floors.
		if (boxes.size() != 1) return;
		final AABB surface = boxes.get(0);
		if (surface.minX > 0 || surface.maxX < 1 || surface.minZ > 0 || surface.maxZ < 1
				|| surface.maxY <= 0) return;
		final float y = (float) (target.getY() - 1 + surface.maxY - origin.getY()) + SURFACE_OFFSET;
		final float x = target.getX() - origin.getX() + 0.5F;
		final float z = target.getZ() - origin.getZ() + 0.5F;
		final Direction across = facing.getClockWise();
		final Direction depth = facing.getOpposite();
		final float ax = across.getStepX() * 0.5F;
		final float az = across.getStepZ() * 0.5F;
		final float dx = depth.getStepX() * 0.5F;
		final float dz = depth.getStepZ() * 0.5F;
		final PoseStack.Pose pose = poseStack.last();
		vertex(vertices, pose, x - ax - dx, y, z - az - dz, u0, 0, light, overlay);
		vertex(vertices, pose, x - ax + dx, y, z - az + dz, u0, 1, light, overlay);
		vertex(vertices, pose, x + ax + dx, y, z + az + dz, u1, 1, light, overlay);
		vertex(vertices, pose, x + ax - dx, y, z + az - dz, u1, 0, light, overlay);
	}

	private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float z,
			float u, float v, int light, int overlay) {
		vertices.vertex(pose.pose(), x, y, z).color(255, 255, 255, 255).uv(u, v)
				.overlayCoords(overlay).uv2(light).normal(pose.normal(), 0, 1, 0).endVertex();
	}
}
