package com.kivotosrailway.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.kivotosrailway.KrGuangzhouPsdDoorBlockEntity;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.render.RenderPSDAPGDoor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;

/** Adds a ground guide to KR doors that otherwise use YMTR's native leaf renderer. */
final class KrGuidedPsdDoorRenderer<T extends BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase>
		extends RenderPSDAPGDoor<T> {
	KrGuidedPsdDoorRenderer(BlockEntityRenderDispatcher dispatcher, int type) {
		super(dispatcher, type);
	}

	@Override
	public void render(T entity, float partialTick, PoseStack poseStack,
			MultiBufferSource buffers, int light, int overlay) {
		super.render(entity, partialTick, poseStack, buffers, light, overlay);
		if (entity instanceof KrGuangzhouPsdDoorBlockEntity guangzhou)
			KrGuangzhouWaistRenderer.renderDoor(guangzhou, poseStack, buffers, light);
		KrGroundGuideRenderer.render(entity, poseStack, buffers, light, overlay);
	}
}
