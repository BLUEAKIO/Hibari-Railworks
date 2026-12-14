package dev.hibari.client.render;

import dev.hibari.HibariRailworksMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Animates a two-block-high Hoshino leaf for Hoshino and Guangzhou doors. */
public final class HoshinoPsdDoorRenderer<T extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase>
		implements BlockEntityRenderer<T> {
	public static final ResourceLocation LEFT_MODEL = model("hoshino_psd_door_leaf_left_full");
	public static final ResourceLocation RIGHT_MODEL = model("hoshino_psd_door_leaf_right_full");
	public static final ResourceLocation GUANGZHOU_LEFT_MODEL = new ResourceLocation(HibariRailworksMod.MOD_ID,
			"block/railway/guangzhou-railway-platform-door/guangzhou_psd_door_leaf_left_full");
	public static final ResourceLocation GUANGZHOU_RIGHT_MODEL = new ResourceLocation(HibariRailworksMod.MOD_ID,
			"block/railway/guangzhou-railway-platform-door/guangzhou_psd_door_leaf_right_full");
	private final boolean guangzhou;
	private final ResourceLocation leftModel;
	private final ResourceLocation rightModel;
	private BakedModel cachedModel;
	private BakedModel frameModel;
	private BakedModel paneModel;
	private final RandomSource modelRandom = RandomSource.create();

	public HoshinoPsdDoorRenderer() {
		this(false);
	}

	public HoshinoPsdDoorRenderer(boolean guangzhou) {
		this.guangzhou = guangzhou;
		leftModel = guangzhou ? GUANGZHOU_LEFT_MODEL : LEFT_MODEL;
		rightModel = guangzhou ? GUANGZHOU_RIGHT_MODEL : RIGHT_MODEL;
	}

	private static ResourceLocation model(String name) {
		return new ResourceLocation(HibariRailworksMod.MOD_ID,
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

		final EnumSide side = state.getValue(BlockPSDAPGDoorBase.SIDE);
		final Minecraft minecraft = Minecraft.getInstance();
		final BakedModel model = minecraft.getModelManager()
				.getModel(side == EnumSide.LEFT ? leftModel : rightModel);
		if (model == null) {
			return;
		}
		if (model != cachedModel) {
			cachedModel = model;
			frameModel = HoshinoPsdLayeredModel.leafPart(model, false);
			paneModel = HoshinoPsdLayeredModel.leafPart(model, true);
		}
		final float open = Math.min(entity.getOpen(MTRClient.getLastFrameDuration()), 1);
		final BlockPos pos = entity.getBlockPos();
		final float yaw = -state.getValue(BlockPSDAPGDoorBase.FACING).toYRot();
		final float slide = open * (side == EnumSide.RIGHT ? -1 : 1);

		poseStack.pushPose();
		poseStack.translate(0.5, 0, 0.5);
		// JSON blockstate Y rotations use the opposite sign of PoseStack rotations.
		poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
		poseStack.translate(-0.5, 0, -0.5);
		poseStack.translate(slide, 0, 0);

		// Render both parts with the block entity's camera-relative pose. Queuing
		// the frame in RenderTrains can lose the leaf's transform entirely.
		final VertexConsumer frames = buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
		minecraft.getBlockRenderer().getModelRenderer().tesselateBlock(level, frameModel, state,
				pos, poseStack, frames, false, modelRandom, 42L, overlay);
		if (guangzhou) GuangzhouDoorWaistRenderer.render(entity, poseStack, buffers, light, overlay);
		// Use the fixed block-atlas translucent buffer. Vanilla flushes it after all
		// block entities, so a front pane cannot depth-occlude a later block entity.
		final VertexConsumer panes = buffers.getBuffer(Sheets.translucentCullBlockSheet());
		minecraft.getBlockRenderer().getModelRenderer().tesselateBlock(level, paneModel, state,
				pos, poseStack, panes, false, modelRandom, 42L, overlay);
		poseStack.popPose();
		GroundGuideRenderer.render(entity, poseStack, buffers, light, overlay);
	}

	@Override
	public boolean shouldRenderOffScreen(T entity) {
		return true;
	}
}
