package dev.hibari.mtr4;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** The custom signs draw directly into Minecraft's block entity buffer. */
public final class IDrawing {
	private IDrawing() {}
	public static void drawTexture(PoseStack stack, VertexConsumer out, float x, float y, float z, float x2, float y2,
			float z2, float u, float v, float u2, float v2, Direction face, int color, int light) {
		var pose = stack.last();
		vertex(pose,out,x,y,z,u,v,face,color,light);
		vertex(pose,out,x,y2,z,u,v2,face,color,light);
		vertex(pose,out,x2,y2,z2,u2,v2,face,color,light);
		vertex(pose,out,x2,y,z2,u2,v,face,color,light);
	}
	private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v, Direction face, int color, int light) {
		out.vertex(pose.pose(), x, y, z).color(color).uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
			.normal(pose.normal(),face.getStepX(),face.getStepY(),face.getStepZ()).endVertex();
	}
}
