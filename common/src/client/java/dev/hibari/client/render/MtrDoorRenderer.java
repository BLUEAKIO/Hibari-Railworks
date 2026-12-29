package dev.hibari.client.render;

import dev.hibari.client.network.DoorLampClient;

import dev.hibari.door.MainApgDoorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
//? if <1.19 {
/*
import com.mojang.math.Vector3f;
*/
//? } else {
import com.mojang.math.Axis;
//? }
import mtr.MTRClient;
import mtr.block.BlockAPGGlass;
import mtr.block.BlockAPGGlassEnd;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.IBlock.EnumSide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.Locale;
import java.util.function.Consumer;

/** Default PSD/APG: YMTR drives the opening, Hibari owns the baked models and their transforms. */
final class MtrDoorRenderer<T extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase>
		implements BlockEntityRenderer<T> {
	private enum Leaf {
		PSD_DOOR, PSD_DOOR_END, PSD_DOOR_END_SECONDARY, APG_DOOR;

		private final ResourceLocation leftLower = model(name().toLowerCase(Locale.ROOT) + "_left_lower");
		private final ResourceLocation leftUpper = model(name().toLowerCase(Locale.ROOT) + "_left_upper");
		private final ResourceLocation rightLower = model(name().toLowerCase(Locale.ROOT) + "_right_lower");
		private final ResourceLocation rightUpper = model(name().toLowerCase(Locale.ROOT) + "_right_upper");

		ResourceLocation select(boolean right, boolean upper) {
			return right ? (upper ? rightUpper : rightLower) : (upper ? leftUpper : leftLower);
		}
	}

	private static final ResourceLocation PSD_ON = model("psd_door_light_on");
	private static final ResourceLocation PSD_OFF = model("psd_door_light_off");
	private static final ResourceLocation APG_ON = model("apg_door_light_on");
	private static final ResourceLocation APG_OFF = model("apg_door_light_off");
	private static final ResourceLocation LOCKED = model("door_not_in_use");

	private static ResourceLocation model(String name) {
		return new ResourceLocation("hibarirail", "block/railway/mtr-railway-platform-door/mtr_" + name);
	}

	static void registerModels(Consumer<ResourceLocation> register) {
		for (Leaf leaf : Leaf.values()) {
			register.accept(leaf.leftLower);
			register.accept(leaf.leftUpper);
			register.accept(leaf.rightLower);
			register.accept(leaf.rightUpper);
		}
		register.accept(PSD_ON);
		register.accept(PSD_OFF);
		register.accept(APG_ON);
		register.accept(APG_OFF);
		register.accept(LOCKED);
	}

	@Override
	public void render(T entity, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
		Level level = entity.getLevel();
		if (level == null) return;
		BlockState state = entity.getBlockState();
		Direction facing = state.getValue(BlockPSDAPGDoorBase.FACING);
		boolean right = state.getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.RIGHT;
		// getOpen advances this half's client animation, including when culled.
		float open = Math.min(1, entity.getOpen(MTRClient.getLastFrameDuration()));
		if (PsdRenderBatch.visible(buffers, PsdRenderBounds.leaf(entity.getBlockPos(), facing, !right, 1))) {
			boolean apg = entity instanceof MainApgDoorBlockEntity;
			boolean upper = state.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.UPPER;
			boolean end = !apg && state.getValue(BlockPSDAPGDoorBase.END);
			float slide = right ? -open : open;
			VertexConsumer out = buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
			poses.pushPose();
			poses.translate(0.5, 0, 0.5);
			//? if <1.19 {
			/*
			poses.mulPose(Vector3f.YP.rotationDegrees(-facing.toYRot()));
			*/
			//? } else {
			poses.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
			//? }
			poses.translate(-0.5, 0, -0.5);
			if (upper) renderLamp(entity, level, facing, right, apg, poses, out, light, overlay);
			// The secondary panel telescopes behind the primary at half speed.
			if (end) {
				poses.translate(slide / 2, 0, 0);
				draw(Leaf.PSD_DOOR_END_SECONDARY.select(right, upper), poses, out, light, overlay);
			}
			poses.translate(end ? slide / 2 : slide, 0, 0);
			Leaf primary = apg ? Leaf.APG_DOOR : end ? Leaf.PSD_DOOR_END : Leaf.PSD_DOOR;
			draw(primary.select(right, upper), poses, out, light, overlay);
			if (upper && !state.getValue(BlockPSDAPGDoorBase.UNLOCKED)) {
				poses.translate(end ? (right ? 0.25 : -0.25) : 0, apg ? 0 : 0.25, (apg ? 15 : 16) / 16.0 + 0.001);
				draw(LOCKED, poses, out, light, overlay);
			}
			poses.popPose();
		}
		GroundGuideRenderer.render(entity, poses, buffers, light, overlay);
	}

	private void renderLamp(T entity, Level level, Direction facing, boolean right, boolean apg,
			PoseStack poses, VertexConsumer out, int light, int overlay) {
		if (apg) {
			Direction outward = right ? facing.getClockWise() : facing.getCounterClockWise();
			Block neighbor = level.getBlockState(entity.getBlockPos().relative(outward)).getBlock();
			if (!(neighbor instanceof BlockAPGGlass || neighbor instanceof BlockAPGGlassEnd)) return;
		}
		//? if <1.20 {
		/*
		int value = ((dev.hibari.mixin.mtr.DoorAccessor) (Object) entity).hibarirail$open();
		*/
		//? } else {
		int value = entity.getOpenValue();
		//? }
		boolean lit = value > 0 && (value >= BlockPSDAPGDoorBase.MAX_OPEN_VALUE || (System.currentTimeMillis() / 500) % 2 == 0);
		var lower = entity.getBlockPos().below();
		lit = DoorLampClient.lit(level, right ? lower.relative(facing.getCounterClockWise()) : lower, lit);
		poses.pushPose();
		if (apg) {
			poses.translate(0.5 + (right ? -0.515625 : 0.515625), 0, 0);
			poses.scale(0.5F, 1, 1);
			poses.translate(-0.5, 0, 0);
		} else if (right) {
			poses.translate(15 / 16.0, 0, 0);
		}
		draw(apg ? (lit ? APG_ON : APG_OFF) : (lit ? PSD_ON : PSD_OFF), poses, out,
				lit ? LightTexture.FULL_BRIGHT : light, overlay);
		poses.popPose();
	}

	private static void draw(ResourceLocation id, PoseStack poses, VertexConsumer out, int light, int overlay) {
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.getBlockRenderer().getModelRenderer().renderModel(poses.last(), out, null,
				//? if <1.19 {
				/*
				((dev.hibari.client.mixin.DoorModelAccessor) minecraft.getModelManager()).hibarirail$models().getOrDefault(id, minecraft.getModelManager().getMissingModel()), 1, 1, 1, light, overlay);
				*/
				//? } else {
				minecraft.getModelManager().getModel(id), 1, 1, 1, light, overlay);
				//? }
	}

	@Override
	public boolean shouldRenderOffScreen(T entity) {
		return true;
	}
}
