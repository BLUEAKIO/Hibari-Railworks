package dev.hibari.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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

/** Animates a two-block-high Hoshino leaf for Hoshino and Guangzhou doors. */
public final class HoshinoPsdDoorRenderer<T extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase>
		implements BlockEntityRenderer<T> {
	public static final ResourceLocation LEFT_MODEL = model("hoshino_psd_door_leaf_left_full");
	public static final ResourceLocation RIGHT_MODEL = model("hoshino_psd_door_leaf_right_full");
	public static final ResourceLocation GUANGZHOU_LEFT_MODEL = new ResourceLocation("hibarirail",
			"block/railway/guangzhou-railway-platform-door/guangzhou_psd_door_leaf_left_full");
	public static final ResourceLocation GUANGZHOU_RIGHT_MODEL = new ResourceLocation("hibarirail",
			"block/railway/guangzhou-railway-platform-door/guangzhou_psd_door_leaf_right_full");
	private final boolean guangzhou;
	private final ResourceLocation leftModel;
	private final ResourceLocation rightModel;
	private DoorLeafMesh leftParts;
	private DoorLeafMesh rightParts;

	public HoshinoPsdDoorRenderer() {
		this(false);
	}

	public HoshinoPsdDoorRenderer(boolean guangzhou) {
		this.guangzhou = guangzhou;
		leftModel = guangzhou ? GUANGZHOU_LEFT_MODEL : LEFT_MODEL;
		rightModel = guangzhou ? GUANGZHOU_RIGHT_MODEL : RIGHT_MODEL;
	}

	private static ResourceLocation model(String name) {
		return new ResourceLocation("hibarirail",
				"block/railway/hoshino-railway-platform-door/" + name);
	}

	@Override
	public void render(T entity, float partialTick, PoseStack poseStack,
			MultiBufferSource buffers, int light, int overlay) {
		final Level level = entity.getLevel();
		if (level == null) {
			return;
		}
		final BlockState state = entity.getBlockState();
		if (state.getValue(BlockPSDAPGDoorBase.HALF) != DoubleBlockHalf.LOWER) {
			return;
		}

		final Direction facing = state.getValue(BlockPSDAPGDoorBase.FACING);
		final EnumSide side = state.getValue(BlockPSDAPGDoorBase.SIDE);
		final Minecraft minecraft = Minecraft.getInstance();
		final BakedModel model = minecraft.getModelManager()
				.getModel(side == EnumSide.LEFT ? leftModel : rightModel);
		if (model == null) {
			return;
		}
		DoorLeafMesh parts = side == EnumSide.LEFT ? leftParts : rightParts;
		if (parts == null || parts.source() != model) {
			parts = new DoorLeafMesh(model, false, false);
			if (side == EnumSide.LEFT) leftParts = parts;
			else rightParts = parts;
		}
		final float open = Math.min(entity.getOpen(MTRClient.getLastFrameDuration()), 1);
		final float yaw = -facing.toYRot();
		final float slide = open * (side == EnumSide.RIGHT ? -1 : 1);

		poseStack.pushPose();
		poseStack.translate(0.5, 0, 0.5);
		// JSON blockstate Y rotations use the opposite sign of PoseStack rotations.
		poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
		poseStack.translate(-0.5, 0, -0.5);
		poseStack.translate(slide, 0, 0);

		parts.render(entity, level, poseStack, buffers, light, overlay, guangzhou, facing);
		poseStack.popPose();
		OutsideDoorNumberRenderer.render(entity, poseStack, buffers, light);
		GroundGuideRenderer.render(entity, poseStack, buffers, light, overlay);
	}

	@Override
	public boolean shouldRenderOffScreen(T entity) {
		return true;
	}
}
