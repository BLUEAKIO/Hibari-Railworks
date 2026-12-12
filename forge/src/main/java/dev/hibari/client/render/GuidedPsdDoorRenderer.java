package dev.hibari.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.render.RenderPSDAPGDoor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;

/** Adds a ground guide to KR doors that otherwise use YMTR's native leaf renderer. */
final class GuidedPsdDoorRenderer<T extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase>
		extends RenderPSDAPGDoor<T> {
	GuidedPsdDoorRenderer(BlockEntityRenderDispatcher dispatcher, int type) {
		super(dispatcher, type);
	}

	@Override
	public void render(T entity, float partialTick, PoseStack poseStack,
			MultiBufferSource buffers, int light, int overlay) {
		super.render(entity, partialTick, poseStack, buffers, light, overlay);
		GroundGuideRenderer.render(entity, poseStack, buffers, light, overlay);
	}
}
