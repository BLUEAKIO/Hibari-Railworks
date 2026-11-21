package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdGlassColorStripTopBlockEntity;
import com.kivotosrailway.KrPsdDisplayStyle;
import mtr.block.BlockPSDTop;
import mtr.client.ClientData;
import mtr.client.IDrawing;
import mtr.render.RenderRouteBase;
import mtr.render.RenderTrains;
import mtr.render.StoredMatrixTransformations;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Renders only the platform line color on a full-height PSD glass top. */
public final class KrPsdGlassColorStripTopRenderer extends RenderRouteBase<KrPsdGlassColorStripTopBlockEntity> {

	private static final float COLOR_STRIP_START = 14.5F / 16;
	private static final float COLOR_STRIP_END = 15F / 16;

	public KrPsdGlassColorStripTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		super(dispatcher, 2 - SMALL_OFFSET_16, 7.5F, 1.5F, 0.125F, true, BlockPSDTop.ARROW_DIRECTION);
	}

	@Override
	protected RenderType getRenderType(BlockGetter world, BlockPos pos, BlockState state) {
		return RenderType.NONE;
	}

	@Override
	protected void renderAdditional(StoredMatrixTransformations transformations, long platformId, BlockState state, int leftBlocks, int rightBlocks, Direction facing, int color, int light) {
		final var manual = KrPsdDisplaySelection.manualRoutes(KrPsdDisplayStyle.MAIN_PSD, platformId, facing);
		if (manual != null && manual.isEmpty()) return;
		final var texture = manual == null ? ClientData.DATA_CACHE.getColorStrip(platformId).resourceLocation
				: KrBasicPsdRouteTextureCache.whitePixel();
		final int tint = manual == null ? color : 0xFF000000 | manual.get(0).color;
		RenderTrains.scheduleRender(texture, false, RenderTrains.QueuedRenderLayer.EXTERIOR, (matrices, vertices) -> {
			transformations.transform(matrices);
			IDrawing.drawTexture(matrices, vertices, 0, COLOR_STRIP_START, 0, 1, COLOR_STRIP_END, 0, facing, tint, light);
			matrices.popPose();
		});
	}
}
