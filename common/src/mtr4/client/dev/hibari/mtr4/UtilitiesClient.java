package dev.hibari.mtr4;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

public final class UtilitiesClient {
	private UtilitiesClient() {}
	public static void rotateYDegrees(PoseStack pose, float angle) { pose.mulPose(Axis.YP.rotationDegrees(angle)); }
	public static void rotateZDegrees(PoseStack pose, float angle) { pose.mulPose(Axis.ZP.rotationDegrees(angle)); }
}
