package dev.hibari.client.render;

import dev.hibari.door.HoshinoApgTracks;
import dev.hibari.door.HoshinoCabinet;
import dev.hibari.door.HoshinoGate;
import dev.hibari.door.HibariRailworksFacilities.DoorEntity;
import dev.hibari.door.PlatformDesign;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.IBlock;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

public final class TransitDoorRenderer implements BlockEntityRenderer<DoorEntity> {
	private static final ResourceLocation PLUG_LEFT = model("hoshino", "hoshino_apg_plug_left");
	private static final ResourceLocation PLUG_RIGHT = model("hoshino", "hoshino_apg_plug_right");
	private static final ResourceLocation LIT_LEFT = model("hoshino", "hoshino_apg_lamp_lit_left");
	private static final ResourceLocation LIT_RIGHT = model("hoshino", "hoshino_apg_lamp_lit_right");
	private final PlatformDesign design;
	private final BlockEntityRenderer<DoorEntity> nativeDoor;
	private final ResourceLocation[] leaves;
	private final Map<ResourceLocation, DoorLeafMesh> meshes = new HashMap<>();

	public TransitDoorRenderer(PlatformDesign design, BlockEntityRenderer<DoorEntity> nativeDoor) {
		this.design = design;
		this.nativeDoor = nativeDoor;
		leaves = nativeDoor == null ? leaves(design) : null;
	}

	private static ResourceLocation model(String folder, String name) {
		return new ResourceLocation("hibarirail", "block/railway/" + folder + "-railway-platform-door/" + name);
	}

	private static ResourceLocation[] leaves(PlatformDesign design) {
		if (design == PlatformDesign.LANZHOU) return new ResourceLocation[] {
				model("lanzhou", "lanzhou_door_left_lower"), model("lanzhou", "lanzhou_door_right_lower"),
				model("lanzhou", "lanzhou_door_left_upper"), model("lanzhou", "lanzhou_door_right_upper") };
		String folder = switch (design) {
			case HOSHINO, HOSHINO_APG -> "hoshino";
			case TOKYU -> "tokyu";
			case GUANGZHOU -> "guangzhou";
			default -> throw new IllegalArgumentException(design.name());
		};
		String prefix = folder + (design == PlatformDesign.HOSHINO_APG ? "_apg_" : "_psd_") + "door_leaf_";
		return new ResourceLocation[] {model(folder, prefix + "left_full"), model(folder, prefix + "right_full")};
	}

	public static void registerModels(Consumer<ResourceLocation> register) {
		for (PlatformDesign design : PlatformDesign.values()) {
			if (design == PlatformDesign.DEFAULT || design == PlatformDesign.DEFAULT_APG) continue;
			for (ResourceLocation model : leaves(design)) register.accept(model);
		}
		register.accept(PLUG_LEFT);
		register.accept(PLUG_RIGHT);
		register.accept(LIT_LEFT);
		register.accept(LIT_RIGHT);
		PsdLampRenderer.registerModels(register);
		SwingEmergencyRenderer.registerModels(register);
	}

	@Override public void render(DoorEntity entity, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
		var level = entity.getLevel();
		if (level == null) return;
		if (nativeDoor != null) {
			nativeDoor.render(entity, partialTick, poses, buffers, light, overlay);
			OutsideDoorNumberRenderer.render(entity, poses, buffers, light, (float) entity.getDoorValue(), 0);
			return;
		}
		var state = entity.getBlockState();
		boolean upper = state.getValue(IBlock.HALF.data) == IBlock.DoubleBlockHalf.UPPER;
		boolean split = design == PlatformDesign.LANZHOU;
		if (upper && !split) return;
		if (!upper) entity.tick(partialTick);
		boolean left = state.getValue(IBlock.SIDE.data) == IBlock.EnumSide.LEFT;
		Direction facing = state.getValue(BlockPSDAPGBase.FACING.data);
		float open = (float) Math.min(1, Math.max(0, entity.getDoorValue()));
		boolean gate = design == PlatformDesign.HOSHINO_APG;
		double track = gate ? HoshinoApgTracks.offset(state.getValue(HoshinoGate.REAR_TRACK.data)) / 16 : 0;
		float slide = gate ? HoshinoApgTracks.slide(left, open) : (left ? open : -open);
		ResourceLocation id = leaves[(upper ? 2 : 0) + (left ? 0 : 1)];
		var model = Minecraft.getInstance().getModelManager().getModel(id);
		DoorLeafMesh mesh = meshes.get(id);
		if (mesh == null || mesh.source() != model) {
			mesh = new DoorLeafMesh(model, split, upper);
			meshes.put(id, mesh);
		}
		TransitGroundGuide.render(entity, level, state, design, poses, buffers, light, overlay);
		poses.pushPose();
		poses.translate(0.5, 0, 0.5);
		poses.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		poses.translate(-0.5, 0, -0.5);
		if (gate) cabinet(entity, facing, left, track, poses, buffers, light, overlay);
		poses.translate(slide, 0, track);
		mesh.render(entity, level, poses, buffers, light, overlay, design == PlatformDesign.GUANGZHOU, facing);
		poses.popPose();
		OutsideDoorNumberRenderer.render(entity, poses, buffers, light, slide, track);
	}

	private static void cabinet(DoorEntity entity, Direction facing, boolean left, double track, PoseStack poses,
			MultiBufferSource buffers, int light, int overlay) {
		var level = entity.getLevel();
		var pos = entity.getBlockPos().relative(left ? facing.getCounterClockWise() : facing.getClockWise());
		if (level == null || !level.hasChunkAt(pos)) return;
		var state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof HoshinoCabinet) || state.getValue(BlockPSDAPGBase.FACING.data) != facing
				|| state.getValue(IBlock.HALF.data) != IBlock.DoubleBlockHalf.LOWER) return;
		var connection = state.getValue(IBlock.SIDE_EXTENDED.data);
		if (connection != IBlock.EnumSide.MIDDLE && connection != entity.getBlockState().getValue(IBlock.SIDE.data)) return;
		Minecraft client = Minecraft.getInstance();
		float shade = level.getShade(facing.getClockWise(), true);
		poses.pushPose();
		poses.translate(left ? 1 : -1, 0, 0);
		var renderer = client.getBlockRenderer().getModelRenderer();
		var buffer = buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
		var anchor = HoshinoApgTracks.leftLeaf(entity.getBlockPos(), facing, left);
		if (TransitDoorWarnings.lit(level, anchor)) {
			renderer.renderModel(poses.last(), buffer, null, client.getModelManager().getModel(left ? LIT_LEFT : LIT_RIGHT),
					1, 1, 1, LightTexture.FULL_BRIGHT, overlay);
		}
		poses.translate(0, 0, -track);
		renderer.renderModel(poses.last(), buffer, null, client.getModelManager().getModel(left ? PLUG_LEFT : PLUG_RIGHT),
				shade, shade, shade, light, overlay);
		poses.popPose();
	}

	@Override public boolean shouldRenderOffScreen(DoorEntity entity) { return true; }
}
