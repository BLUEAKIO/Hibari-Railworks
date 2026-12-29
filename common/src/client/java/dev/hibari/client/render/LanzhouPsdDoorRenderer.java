package dev.hibari.client.render;

import dev.hibari.door.LanzhouPsdDoorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
//? if <1.19 {
/*
import com.mojang.math.Vector3f;
*/
//? } else {
import com.mojang.math.Axis;
//? }
import mtr.MTRClient;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.IBlock.EnumSide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.HashMap;
import java.util.Map;

/** Slides each Lanzhou leaf using YMTR's opening value and its exported half-model. */
public final class LanzhouPsdDoorRenderer implements BlockEntityRenderer<LanzhouPsdDoorBlockEntity> {
	public static final ResourceLocation LEFT_LOWER = model("lanzhou_door_left_lower");
	public static final ResourceLocation LEFT_UPPER = model("lanzhou_door_left_upper");
	public static final ResourceLocation RIGHT_LOWER = model("lanzhou_door_right_lower");
	public static final ResourceLocation RIGHT_UPPER = model("lanzhou_door_right_upper");
	private final Map<ResourceLocation, DoorLeafMesh> partsById = new HashMap<>();

	private static ResourceLocation model(String name) {
		return new ResourceLocation("hibarirail",
				"block/railway/lanzhou-railway-platform-door/" + name);
	}

	@Override
	public void render(LanzhouPsdDoorBlockEntity entity, float partialTick, PoseStack poseStack,
			MultiBufferSource buffers, int light, int overlay) {
		final Level level = entity.getLevel();
		if (level == null) {
			return;
		}
		final BlockState state = entity.getBlockState();
		final boolean upper = state.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.UPPER;
		final Direction facing = state.getValue(BlockPSDAPGDoorBase.FACING);
		final EnumSide side = state.getValue(BlockPSDAPGDoorBase.SIDE);
		final float open = Math.min(entity.getOpen(MTRClient.getLastFrameDuration()), 1);
		if (!PsdRenderBatch.visible(buffers, PsdRenderBounds.leaf(entity.getBlockPos(), facing, side == EnumSide.LEFT, 1))) {
			GroundGuideRenderer.render(entity, poseStack, buffers, light, overlay);
			return;
		}

		final ResourceLocation id = side == EnumSide.LEFT ? upper ? LEFT_UPPER : LEFT_LOWER
				: upper ? RIGHT_UPPER : RIGHT_LOWER;
		final Minecraft minecraft = Minecraft.getInstance();
		//? if <1.19 {
		/*
		final BakedModel model = ((dev.hibari.client.mixin.DoorModelAccessor) minecraft.getModelManager()).hibarirail$models().getOrDefault(id, minecraft.getModelManager().getMissingModel());
		*/
		//? } else {
		final BakedModel model = minecraft.getModelManager().getModel(id);
		//? }
		if (model == null) {
			return;
		}
		DoorLeafMesh parts = partsById.get(id);
		if (parts == null || parts.source() != model) {
			parts = new DoorLeafMesh(model, true, upper);
			partsById.put(id, parts);
		}

		final float slide = open * (side == EnumSide.RIGHT ? -1 : 1);
		poseStack.pushPose();
		poseStack.translate(0.5, 0, 0.5);
		//? if <1.19 {
		/*
		poseStack.mulPose(Vector3f.YP.rotationDegrees(-facing.toYRot()));
		*/
		//? } else {
		poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		//? }
		poseStack.translate(-0.5, 0, -0.5);
		poseStack.translate(slide, 0, 0);

		parts.render(entity, level, poseStack, buffers, light, overlay, false, facing);
		poseStack.popPose();
		GroundGuideRenderer.render(entity, poseStack, buffers, light, overlay);
	}

	@Override
	public boolean shouldRenderOffScreen(LanzhouPsdDoorBlockEntity entity) {
		return true;
	}
}
