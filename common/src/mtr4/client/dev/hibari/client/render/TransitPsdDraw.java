package dev.hibari.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;

/** Small quad helper matching YMTR's IDrawing.drawTexture vertex layout for MTR 4 sign overlays. */
final class TransitPsdDraw {
	private TransitPsdDraw() { }

	static void texture(PoseStack.Pose pose, VertexConsumer vertices,
			float x1, float y1, float z1, float x2, float y2, float z2,
			float u1, float v1, float u2, float v2, Direction facing, int color, int light) {
		vertex(vertices, pose, x1, y2, z1, u1, v2, facing, color, light);
		vertex(vertices, pose, x2, y2, z2, u2, v2, facing, color, light);
		vertex(vertices, pose, x2, y1, z2, u2, v1, facing, color, light);
		vertex(vertices, pose, x1, y1, z1, u1, v1, facing, color, light);
	}

	private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float z,
			float u, float v, Direction facing, int color, int light) {
		vertices.vertex(pose.pose(), x, y, z)
				.color((color >> 16) & 255, (color >> 8) & 255, color & 255, (color >>> 24) & 255)
				.uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
				.normal(pose.normal(), facing.getStepX(), facing.getStepY(), facing.getStepZ()).endVertex();
	}
}
