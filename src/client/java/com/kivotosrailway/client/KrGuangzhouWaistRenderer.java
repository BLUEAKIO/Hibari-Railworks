package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayMod;
import com.kivotosrailway.KrGuangzhouPsdDoorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import mtr.MTRClient;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.IBlock.EnumSide;
import mtr.client.IDrawing;
import mtr.mappings.UtilitiesClient;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Independent static waist decals; the door decal moves with its YMTR leaf. */
final class KrGuangzhouWaistRenderer {
	enum Variant { OVERHEAD, THIRD_RAIL_1, THIRD_RAIL_2 }
	private static final Variant DEFAULT_VARIANT = Variant.OVERHEAD;
	private static final float HEIGHT = 129F / 640;
	private static final float FACE_OFFSET = 0.002F;
	// YMTR's lower door cubes occupy z=6..8 and z=4..6 model pixels
	// after its 180-degree X rotation. The platform-facing surfaces are
	// the smaller z values, so place the decals just outside those faces.
	private static final float FRONT_FACE_Z = 0.375F - FACE_OFFSET;
	private static final float END_REAR_FACE_Z = 0.25F - FACE_OFFSET;
	private static final String ROOT = "textures/block/railway/guangzhou-railway-platform-door/guangzhou_waist_";

	private KrGuangzhouWaistRenderer() { }

	static void renderDoor(KrGuangzhouPsdDoorBlockEntity entity, PoseStack matrices,
			MultiBufferSource buffers, int light) {
		if (entity.getBlockState().getValue(BlockPSDAPGDoorBase.HALF) != DoubleBlockHalf.LOWER) return;
		final EnumSide side = entity.getBlockState().getValue(BlockPSDAPGDoorBase.SIDE);
		if (side != EnumSide.LEFT && side != EnumSide.RIGHT) return;
		final Direction facing = entity.getBlockState().getValue(BlockPSDAPGDoorBase.FACING);
		final float open = Math.min(entity.getOpen(MTRClient.getLastFrameDuration()), 1);
		final boolean endModel = entity.getBlockState().getValue(BlockPSDAPGDoorBase.END);
		final ResourceLocation texture = endModel
				? texture("door_plain_" + (side == EnumSide.RIGHT ? "right" : "left"))
				: doorTexture(DEFAULT_VARIANT, side);
		matrices.pushPose();
		matrices.translate(0.5, 0, 0.5);
		UtilitiesClient.rotateYDegrees(matrices, -facing.toYRot());
		if (endModel) {
			// YMTR's special end door has a front half moving at full speed and a
			// recessed half moving at half speed. Keep the two halves of the plain
			// band on those same faces instead of sliding one full-width quad.
			final boolean right = side == EnumSide.RIGHT;
			drawDoorHalf(matrices, buffers, texture, right ? 0 : -0.5F, right ? 0.5F : 0,
					right ? 0.5F : 0, right ? 1 : 0.5F, FRONT_FACE_Z,
					open * (right ? -1 : 1), light);
			drawDoorHalf(matrices, buffers, texture, right ? -0.5F : 0, right ? 0 : 0.5F,
					right ? 0 : 0.5F, right ? 0.5F : 1, END_REAR_FACE_Z,
					open / 2 * (right ? -1 : 1), light);
		} else {
			drawDoorHalf(matrices, buffers, texture, -0.5F, 0.5F, 0, 1,
					FRONT_FACE_Z, open * (side == EnumSide.RIGHT ? -1 : 1), light);
		}
		matrices.popPose();
	}

	private static void drawDoorHalf(PoseStack matrices, MultiBufferSource buffers, ResourceLocation texture,
			float x0, float x1, float u0, float u1, float z, float movement, int light) {
		matrices.pushPose();
		matrices.translate(movement, 0, 0);
		IDrawing.drawTexture(matrices, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)),
				x0, 1 - HEIGHT, z, x1, 1, z,
				1 - u0, 1, 1 - u1, 0, Direction.NORTH, 0xFFFFFFFF, light);
		matrices.popPose();
	}

	static ResourceLocation glassTexture(boolean triple) {
		return texture(triple ? "glass_triple" : "glass_single");
	}

	static ResourceLocation doorTexture(Variant variant, EnumSide side) {
		final String variantName = switch (variant) {
			case OVERHEAD -> "overhead";
			case THIRD_RAIL_1 -> "third_rail_1";
			case THIRD_RAIL_2 -> "third_rail_2";
		};
		return texture("door_" + variantName + "_" + (side == EnumSide.RIGHT ? "right" : "left"));
	}

	private static ResourceLocation texture(String name) {
		return new ResourceLocation(KivotosRailwayMod.MOD_ID, ROOT + name + ".png");
	}
}
