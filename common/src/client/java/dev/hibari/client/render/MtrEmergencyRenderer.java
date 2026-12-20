package dev.hibari.client.render;

import dev.hibari.door.ApgEmergencyDoorBlock;
import dev.hibari.door.PsdGlassColorStripTopBlockEntity;
import dev.hibari.door.SwingEmergencyDoorBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;

/** The YMTR strip renderer has a final render method; draw the door before delegating to it. */
final class MtrEmergencyRenderer implements BlockEntityRenderer<PsdGlassColorStripTopBlockEntity> {
	private final PsdGlassColorStripTopRenderer strip;

	MtrEmergencyRenderer(BlockEntityRenderDispatcher dispatcher) {
		strip = new PsdGlassColorStripTopRenderer(dispatcher);
	}

	@Override
	public void render(PsdGlassColorStripTopBlockEntity top, float partial, PoseStack poses,
			MultiBufferSource buffers, int light, int overlay) {
		var level = top.getLevel();
		if (level == null) return;
		var support = level.getBlockState(top.getBlockPos().below());
		if (SwingEmergencyDoorBlock.supports(support, top.getBlockState())) {
			SwingEmergencyRenderer.MTR_PSD.draw(top, support, level, partial, poses, buffers, overlay);
		}
		strip.render(top, partial, poses, buffers, light, overlay);
	}

	@Override
	public boolean shouldRenderOffScreen(PsdGlassColorStripTopBlockEntity top) { return true; }

	static final class HalfHeight implements BlockEntityRenderer<ApgEmergencyDoorBlock.Anchor> {
		@Override
		public void render(ApgEmergencyDoorBlock.Anchor anchor, float partial, PoseStack poses,
				MultiBufferSource buffers, int light, int overlay) {
			var level = anchor.getLevel();
			if (level != null) SwingEmergencyRenderer.MTR_APG.draw(anchor, anchor.getBlockState(), level, partial, poses, buffers, overlay);
		}

		@Override
		public boolean shouldRenderOffScreen(ApgEmergencyDoorBlock.Anchor anchor) { return true; }
	}
}
