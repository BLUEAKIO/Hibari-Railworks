package dev.hibari.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
//? if mtr4 {
/*
import org.mtr.mod.block.BlockPSDAPGDoorBase;
import net.minecraft.client.renderer.LightTexture;
import com.mojang.math.Axis;
*/
//? } else {
import mtr.block.BlockPSDAPGDoorBase;
import mtr.data.IGui;
import mtr.mappings.UtilitiesClient;
//? }
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.function.Consumer;

/** One fixed lens per door pair. The left cover owns it, independently of sign textures. */
enum PsdLampRenderer {
	TOKYU("tokyu", 0xFF8000, 0x702500),
	HOSHINO("hoshino", 0xFFFF00, 0x702500),
	LANZHOU("lanzhou", 0xFF8800, 0xC92100),
	GUANGZHOU(null, 0xFF8C00, 0x702500);

	private static final ResourceLocation WHITE = new ResourceLocation("hibarirail", "block/railway/common/mtr_door_lamp");
	private final ResourceLocation model;
	final int litRgb;
	private final int unlitRgb;

	PsdLampRenderer(String style, int litRgb, int unlitRgb) {
		this.litRgb = litRgb;
		this.unlitRgb = unlitRgb;
		model = style == null ? null : new ResourceLocation("hibarirail",
				"block/railway/" + style + "-railway-platform-door/" + style + "_psd_top_door_lamp");
	}

	static void registerModels(Consumer<ResourceLocation> register) {
		for (var lamp : values()) if (lamp.model != null) register.accept(lamp.model);
	}

	//? if mtr4 {
	/*
	static boolean lit(double open) {
		return open >= 1.0 || open > 0 && (System.currentTimeMillis() / 500) % 2 == 0;
	*/
	//? } else {
	static boolean lit(int open) {
		return open >= BlockPSDAPGDoorBase.MAX_OPEN_VALUE || open > 0 && (System.currentTimeMillis() / 500) % 2 == 0;
	//? }
	}

	void render(Direction facing, boolean lit, PoseStack matrices, MultiBufferSource buffers, int light, int overlay) {
		int rgb = lit ? litRgb : unlitRgb;
		//? if mtr4 {
		/*
		int packed = lit ? LightTexture.FULL_BRIGHT : light;
		*/
		//? } else {
		int packed = lit ? IGui.MAX_LIGHT_GLOWING : light;
		//? }
		Minecraft minecraft = Minecraft.getInstance();
		//? if mtr4 {
		/*
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
		*/
		//? } else {
		VertexConsumer out = PsdRenderBatch.buffer(buffers, RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
		//? }
		matrices.pushPose();
		matrices.translate(0.5, 0, 0.5);
		//? if mtr4 {
		/*
		matrices.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		*/
		//? } else {
		UtilitiesClient.rotateYDegrees(matrices, -facing.toYRot());
		//? }
		// Model x=8 is the seam, z=10 the cover surface. The lens extends towards -Z.
		matrices.translate(-1, 0, -0.5);
		if (this == GUANGZHOU) {
			var sprite = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WHITE);
			float u = sprite.getU(8), v = sprite.getV(8);
			var pose = matrices.last();
			for (Corner point : ELLIPSE) {
				out.vertex(pose.pose(), point.x, point.y, point.z)
						.color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).uv(u, v)
						.overlayCoords(overlay).uv2(packed).normal(pose.normal(), point.nx, point.ny, point.nz).endVertex();
			}
		} else {
			minecraft.getBlockRenderer().getModelRenderer().renderModel(matrices.last(), out, null,
					//? if <1.19 {
					/*
					((dev.hibari.client.mixin.DoorModelAccessor) minecraft.getModelManager()).hibarirail$models().getOrDefault(model, minecraft.getModelManager().getMissingModel()),
					*/
					//? } else {
					minecraft.getModelManager().getModel(model),
					//? }
					(rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, packed, overlay);
		}
		matrices.popPose();
	}

	// Guangzhou's 72 x 37 ellipse on a 1280 x 640 sign. Build the closed rim and front
	// once; the front uses the same vertices as the sides, so there are no alpha seams.
	private record Corner(float x, float y, float z, float nx, float ny, float nz) {
		Corner front() { return new Corner(x, y, z, 0, 0, -1); }
		Corner back() { return new Corner(x, y, 10F / 16, nx, ny, nz); }
	}

	private static final Corner[] ELLIPSE = ellipse();

	private static Corner[] ellipse() {
		final int segments = 32;
		final float cx = 0.5F, cy = (640 - 581.5F) / 640, z = 9.5F / 16;
		final float rx = 36F / 640, ry = 18.5F / 640;
		Corner[] rim = new Corner[segments];
		for (int i = 0; i < segments; i++) {
			double angle = -2 * Math.PI * i / segments;
			float x = (float) Math.cos(angle), y = (float) Math.sin(angle);
			float length = (float) Math.hypot(x * ry, y * rx);
			rim[i] = new Corner(cx + rx * x, cy + ry * y, z, x * ry / length, y * rx / length, 0);
		}
		Corner center = new Corner(cx, cy, z, 0, 0, -1);
		Corner[] quads = new Corner[segments * 6];
		int index = 0;
		for (int i = 0; i < segments; i++) {
			Corner a = rim[i], b = rim[(i + 1) % segments];
			quads[index++] = a;
			quads[index++] = a.back();
			quads[index++] = b.back();
			quads[index++] = b;
			if (i % 2 == 0) {
				quads[index++] = center;
				quads[index++] = a.front();
				quads[index++] = b.front();
				quads[index++] = rim[(i + 2) % segments].front();
			}
		}
		return quads;
	}
}
