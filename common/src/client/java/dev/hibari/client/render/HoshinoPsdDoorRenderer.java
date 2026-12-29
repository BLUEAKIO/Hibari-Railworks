package dev.hibari.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
//? if <1.19 {
/*
import com.mojang.math.Vector3f;
*/
//? } else {
import com.mojang.math.Axis;
//? }
import mtr.MTRClient;
import dev.hibari.door.HoshinoApgDoorBlock;
import dev.hibari.door.HoshinoApgTracks;
import dev.hibari.door.HoshinoApgGlassBlock;
import dev.hibari.door.lamp.HoshinoLampGroupAdapter;
import mtr.client.ClientData;
import mtr.data.IGui;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.inventory.InventoryMenu;
import java.util.function.Consumer;
import dev.hibari.door.HoshinoPsdDoorBlockEntity;
import dev.hibari.client.network.DoorLampClient;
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

/** Shared sliding animation for independently baked Hoshino, Tokyu and Guangzhou leaves. */
public final class HoshinoPsdDoorRenderer<T extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase>
		implements BlockEntityRenderer<T> {
	private static final ResourceLocation LEFT_MODEL = model("hoshino_psd_door_leaf_left_full");
	private static final ResourceLocation RIGHT_MODEL = model("hoshino_psd_door_leaf_right_full");
	private static final ResourceLocation TOKYU_LEFT_MODEL = new ResourceLocation("hibarirail",
			"block/railway/tokyu-railway-platform-door/tokyu_psd_door_leaf_left_full");
	private static final ResourceLocation TOKYU_RIGHT_MODEL = new ResourceLocation("hibarirail",
			"block/railway/tokyu-railway-platform-door/tokyu_psd_door_leaf_right_full");
	private static final ResourceLocation APG_LEFT_MODEL = model("hoshino_apg_door_leaf_left_full");
	private static final ResourceLocation APG_RIGHT_MODEL = model("hoshino_apg_door_leaf_right_full");
	private static final ResourceLocation GUANGZHOU_LEFT_MODEL = new ResourceLocation("hibarirail",
			"block/railway/guangzhou-railway-platform-door/guangzhou_psd_door_leaf_left_full");
	private static final ResourceLocation GUANGZHOU_RIGHT_MODEL = new ResourceLocation("hibarirail",
			"block/railway/guangzhou-railway-platform-door/guangzhou_psd_door_leaf_right_full");
	private static final ResourceLocation APG_PLUG_LEFT = model("hoshino_apg_plug_left");
	private static final ResourceLocation APG_PLUG_RIGHT = model("hoshino_apg_plug_right");
	private static final ResourceLocation APG_LIT_LEFT = model("hoshino_apg_lamp_lit_left");
	private static final ResourceLocation APG_LIT_RIGHT = model("hoshino_apg_lamp_lit_right");
	private final boolean guangzhou;
	private final ResourceLocation leftModel;
	private final ResourceLocation rightModel;
	private DoorLeafMesh leftParts;
	private DoorLeafMesh rightParts;

	public HoshinoPsdDoorRenderer() {
		this(LEFT_MODEL, RIGHT_MODEL, false);
	}

	private HoshinoPsdDoorRenderer(ResourceLocation left, ResourceLocation right, boolean guangzhou) {
		this.guangzhou = guangzhou;
		leftModel = left;
		rightModel = right;
	}

	public static HoshinoPsdDoorRenderer<HoshinoPsdDoorBlockEntity> halfHeight() {
		return new HoshinoPsdDoorRenderer<>(APG_LEFT_MODEL, APG_RIGHT_MODEL, false);
	}

	public static <E extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase> HoshinoPsdDoorRenderer<E> guangzhou() {
		return new HoshinoPsdDoorRenderer<>(GUANGZHOU_LEFT_MODEL, GUANGZHOU_RIGHT_MODEL, true);
	}

	public static <E extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase> HoshinoPsdDoorRenderer<E> tokyu() {
		return new HoshinoPsdDoorRenderer<>(TOKYU_LEFT_MODEL, TOKYU_RIGHT_MODEL, false);
	}

	public static void registerModels(Consumer<ResourceLocation> register) {
		register.accept(LEFT_MODEL);
		register.accept(RIGHT_MODEL);
		register.accept(TOKYU_LEFT_MODEL);
		register.accept(TOKYU_RIGHT_MODEL);
		register.accept(GUANGZHOU_LEFT_MODEL);
		register.accept(GUANGZHOU_RIGHT_MODEL);
		register.accept(APG_LEFT_MODEL);
		register.accept(APG_RIGHT_MODEL);
		register.accept(APG_PLUG_LEFT);
		register.accept(APG_PLUG_RIGHT);
		register.accept(APG_LIT_LEFT);
		register.accept(APG_LIT_RIGHT);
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
		final float open = entity instanceof HoshinoPsdDoorBlockEntity hoshino
				? DoorLampClient.open(hoshino)
				: Math.min(entity.getOpen(MTRClient.getLastFrameDuration()), 1);
		if (!PsdRenderBatch.visible(buffers, PsdRenderBounds.leaf(entity.getBlockPos(), facing, side == EnumSide.LEFT, 2))) {
			GroundGuideRenderer.render(entity, poseStack, buffers, light, overlay);
			return;
		}

		final Minecraft minecraft = Minecraft.getInstance();
		//? if <1.19 {
		/*
		final BakedModel model = ((dev.hibari.client.mixin.DoorModelAccessor) minecraft.getModelManager()).hibarirail$models().getOrDefault(side == EnumSide.LEFT ? leftModel : rightModel, minecraft.getModelManager().getMissingModel());
		*/
		//? } else {
		final BakedModel model = minecraft.getModelManager()
				.getModel(side == EnumSide.LEFT ? leftModel : rightModel);
		//? }
		if (model == null) {
			return;
		}
		DoorLeafMesh parts = side == EnumSide.LEFT ? leftParts : rightParts;
		if (parts == null || parts.source() != model) {
			parts = new DoorLeafMesh(model, false, false);
			if (side == EnumSide.LEFT) leftParts = parts;
			else rightParts = parts;
		}
		final float yaw = -facing.toYRot();
		final boolean apg = state.getBlock() instanceof HoshinoApgDoorBlock;
		final float slide = apg ? HoshinoApgTracks.slide(side == EnumSide.LEFT, open)
				: open * (side == EnumSide.RIGHT ? -1 : 1);
		final double track = apg ? HoshinoApgTracks.offset(state.getValue(HoshinoApgDoorBlock.REAR_TRACK)) / 16 : 0;

		poseStack.pushPose();
		poseStack.translate(0.5, 0, 0.5);
		// JSON blockstate Y rotations use the opposite sign of PoseStack rotations.
		//? if <1.19 {
		/*
		poseStack.mulPose(Vector3f.YP.rotationDegrees(yaw));
		*/
		//? } else {
		poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
		//? }
		poseStack.translate(-0.5, 0, -0.5);
		if (apg) renderCabinetEnd(entity, facing, side, track, poseStack, buffers, light, overlay);
		poseStack.translate(slide, 0, track);

		parts.render(entity, level, poseStack, buffers, light, overlay, guangzhou, facing);
		poseStack.popPose();
		GroundGuideRenderer.render(entity, poseStack, buffers, light, overlay);
	}

	// Unconnected ends are capped by the cabinet blockstate. On a connected end only
	// the adjacent leaf knows which slot is free, even in worlds saved before this change.
	private static void renderCabinetEnd(BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase entity, Direction facing,
			EnumSide side, double track, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
		Level level = entity.getLevel();
		if (level == null) return;
		boolean left = side == EnumSide.LEFT;
		var pos = entity.getBlockPos().relative(left ? facing.getCounterClockWise() : facing.getClockWise());
		if (!level.hasChunkAt(pos)) return;
		BlockState cabinet = level.getBlockState(pos);
		if (!(cabinet.getBlock() instanceof HoshinoApgGlassBlock) || cabinet.getValue(HoshinoApgGlassBlock.FACING) != facing
				|| cabinet.getValue(HoshinoApgGlassBlock.HALF) != DoubleBlockHalf.LOWER) return;
		EnumSide connection = cabinet.getValue(HoshinoApgGlassBlock.SIDE_EXTENDED);
		if (connection != side && connection != EnumSide.MIDDLE) return;
		Minecraft mc = Minecraft.getInstance();
		var renderer = mc.getBlockRenderer().getModelRenderer();
		var buffer = PsdRenderBatch.buffer(buffers, RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
		poses.pushPose();
		poses.translate(left ? 1 : -1, 0, 0);
		// Even on a shared cabinet, each end follows its own pair's lower left leaf.
		var anchor = HoshinoApgTracks.leftLeaf(entity.getBlockPos(), facing, left);
		if (level.hasChunkAt(anchor) && PsdRouteVisibility.hasRoute(HoshinoLampGroupAdapter.apgPlatformId(
				anchor, ClientData.PLATFORMS, ClientData.DATA_CACHE)) && DoorLampClient.lit(level, anchor)) {
			//? if <1.19 {
			/*
			renderer.renderModel(poses.last(), buffer, null, ((dev.hibari.client.mixin.DoorModelAccessor) mc.getModelManager()).hibarirail$models().getOrDefault(left ? APG_LIT_LEFT : APG_LIT_RIGHT, mc.getModelManager().getMissingModel()),
			*/
			//? } else {
			renderer.renderModel(poses.last(), buffer, null, mc.getModelManager().getModel(left ? APG_LIT_LEFT : APG_LIT_RIGHT),
			//? }
					1, 1, 1, IGui.MAX_LIGHT_GLOWING, overlay);
		}
		// Both plugs are authored in the rear slot. A rear-track leaf needs the front slot covered.
		poses.translate(0, 0, -track);
		float shade = level.getShade(facing.getClockWise(), true);
		//? if <1.19 {
		/*
		renderer.renderModel(poses.last(), buffer, null, ((dev.hibari.client.mixin.DoorModelAccessor) mc.getModelManager()).hibarirail$models().getOrDefault(left ? APG_PLUG_LEFT : APG_PLUG_RIGHT, mc.getModelManager().getMissingModel()),
		*/
		//? } else {
		renderer.renderModel(poses.last(), buffer, null, mc.getModelManager().getModel(left ? APG_PLUG_LEFT : APG_PLUG_RIGHT),
		//? }
				shade, shade, shade, light, overlay);
		poses.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen(T entity) {
		return true;
	}
}
