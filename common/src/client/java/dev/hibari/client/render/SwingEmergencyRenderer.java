package dev.hibari.client.render;

import dev.hibari.door.EmergencyDoorPart;
import dev.hibari.door.EmergencyDoorShapes;
import dev.hibari.door.SwingEmergencyDoorBlock;
import dev.hibari.door.EmergencyDoorTopBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
//? if <1.19 {
/*
import com.mojang.math.Vector3f;
*/
//? } else {
import com.mojang.math.Axis;
//? }
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Consumer;

/** Stationary cover supplies the renderer; a wide middle panel never renders a third leaf. */
enum SwingEmergencyRenderer {
	HOSHINO("hoshino"), TOKYU("tokyu"), LANZHOU("lanzhou"), GUANGZHOU("guangzhou"),
	MTR_PSD("mtr"), MTR_APG("mtr", "apg_emergency");

	private final ResourceLocation[] models = new ResourceLocation[4];
	private final DoorLeafMesh[] meshes = new DoorLeafMesh[models.length];

	SwingEmergencyRenderer(String style) {
		this(style, "emergency");
	}

	SwingEmergencyRenderer(String style, String directory) {
		String root = "block/railway/" + style + "-railway-platform-door/" + directory + "/";
		String[] names = { "left", "right", "wide_left", "wide_right" };
		for (int i = 0; i < names.length; i++) models[i] = new ResourceLocation("hibarirail", root + names[i]);
	}

	static void registerModels(Consumer<ResourceLocation> register) {
		for (var style : values()) for (var model : style.models) register.accept(model);
	}

	void draw(EmergencyDoorTopBlockEntity top, BlockState state, Level level, float partial,
			PoseStack poses, MultiBufferSource buffers, int overlay) {
		EmergencyDoorPart part = state.getValue(SwingEmergencyDoorBlock.PART);
		//? if mtr4 {
		/*
		if (part == EmergencyDoorPart.MIDDLE) return;
		*/
		//? } else {
		if (part == EmergencyDoorPart.MIDDLE || !PsdRenderBatch.visible(buffers, top.getRenderBoundingBox())) return;
		//? }
		int rows = this == MTR_APG ? 1 : 2;
		BlockPos lower = top.getBlockPos().below(rows);
		Direction facing = state.getValue(SwingEmergencyDoorBlock.FACING);
		boolean right = part.right();
		int index = (part.width == 3 ? 2 : 0) + (right ? 1 : 0);
		//? if <1.19 {
		/*
		var model = ((dev.hibari.client.mixin.DoorModelAccessor) Minecraft.getInstance().getModelManager()).hibarirail$models().getOrDefault(models[index], Minecraft.getInstance().getModelManager().getMissingModel());
		*/
		//? } else {
		var model = Minecraft.getInstance().getModelManager().getModel(models[index]);
		//? }
		DoorLeafMesh mesh = meshes[index];
		if (mesh == null || mesh.source() != model) meshes[index] = mesh = new DoorLeafMesh(model, false, false);
		float progress = top.emergencyStep(state.getValue(SwingEmergencyDoorBlock.STEP), level.getGameTime(), partial)
				/ EmergencyDoorShapes.STEPS;
		float pivot = EmergencyDoorShapes.PIVOT / 16F;
		float x = right ? pivot : 1 - pivot, z = 1 - ((SwingEmergencyDoorBlock) state.getBlock()).inset() / 16F;
		poses.pushPose();
		poses.translate(0.5, -rows, 0.5);
		//? if <1.19 {
		/*
		poses.mulPose(Vector3f.YP.rotationDegrees(-facing.toYRot()));
		*/
		//? } else {
		poses.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		//? }
		poses.translate(x - 0.5, 0, z - 0.5);
		//? if <1.19 {
		/*
		poses.mulPose(Vector3f.YP.rotationDegrees((right ? 90 : -90) * progress));
		*/
		//? } else {
		poses.mulPose(Axis.YP.rotationDegrees((right ? 90 : -90) * progress));
		//? }
		poses.translate(-x, 0, -z);
		Direction normal = progress < 0.5F ? facing : right ? facing.getCounterClockWise() : facing.getClockWise();
		mesh.render(lower, level.getBlockState(lower), level, poses, buffers,
				LevelRenderer.getLightColor(level, lower), overlay, null, normal);
		//? if mtr4 {
		/*
		if (this == GUANGZHOU) GuangzhouDoorWaistRenderer.emergency(part, lower, normal, level, poses, buffers, overlay);
		*/
		//? } else {
		if (this == GUANGZHOU) GuangzhouGlassWaistRenderer.emergency(part, lower, normal, level, poses, buffers, overlay);
		//? }
		poses.popPose();
	}
}
