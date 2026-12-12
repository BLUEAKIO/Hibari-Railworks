package dev.hibari.client.render;

import dev.hibari.door.LanzhouPsdDoorBlock;
import dev.hibari.door.PsdDoorBlock;
import dev.hibari.door.PsdDoorBlockEntity;

import dev.hibari.HibariRailworksMod;
import dev.hibari.door.LanzhouPsdDoorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mtr.MTRClient;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.IBlock.EnumSide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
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
	private final Map<ResourceLocation, Parts> partsById = new HashMap<>();
	private final RandomSource modelRandom = RandomSource.create();

	private static ResourceLocation model(String name) {
		return new ResourceLocation(HibariRailworksMod.MOD_ID,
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
		final EnumSide side = state.getValue(BlockPSDAPGDoorBase.SIDE);
		final ResourceLocation id = side == EnumSide.LEFT ? upper ? LEFT_UPPER : LEFT_LOWER
				: upper ? RIGHT_UPPER : RIGHT_LOWER;
		final Minecraft minecraft = Minecraft.getInstance();
		final BakedModel model = minecraft.getModelManager().getModel(id);
		if (model == null) {
			return;
		}
		Parts parts = partsById.get(id);
		if (parts == null || parts.source() != model) {
			parts = new Parts(model, LanzhouPsdLayeredModel.leafPart(model, upper, false),
					LanzhouPsdLayeredModel.leafPart(model, upper, true));
			partsById.put(id, parts);
		}

		final float open = Math.min(entity.getOpen(MTRClient.getLastFrameDuration()), 1);
		final float slide = open * (side == EnumSide.RIGHT ? -1 : 1);
		poseStack.pushPose();
		poseStack.translate(0.5, 0, 0.5);
		poseStack.mulPose(Axis.YP.rotationDegrees(-state.getValue(BlockPSDAPGDoorBase.FACING).toYRot()));
		poseStack.translate(-0.5, 0, -0.5);
		poseStack.translate(slide, 0, 0);

		minecraft.getBlockRenderer().getModelRenderer().tesselateBlock(level, parts.frame(), state,
				entity.getBlockPos(), poseStack, buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS)),
				false, modelRandom, 42L, overlay);
		minecraft.getBlockRenderer().getModelRenderer().tesselateBlock(level, parts.pane(), state,
				entity.getBlockPos(), poseStack, buffers.getBuffer(Sheets.translucentCullBlockSheet()),
				false, modelRandom, 42L, overlay);
		poseStack.popPose();
		GroundGuideRenderer.render(entity, poseStack, buffers, light, overlay);
	}

	@Override
	public boolean shouldRenderOffScreen(LanzhouPsdDoorBlockEntity entity) {
		return true;
	}

	private record Parts(BakedModel source, BakedModel frame, BakedModel pane) {
	}
}
