package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdGlassEndTopBlockEntity;
import com.kivotosrailway.KrPsdDisplayStyle;
import mtr.block.BlockPSDTop;
import mtr.block.IBlock;
import mtr.client.ClientData;
import mtr.client.IDrawing;
import mtr.render.RenderRouteBase;
import mtr.render.RenderTrains;
import mtr.render.StoredMatrixTransformations;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Draws the line color around an end top without station names or arrows. */
public final class KrPsdGlassEndTopRenderer extends RenderRouteBase<KrPsdGlassEndTopBlockEntity> {

	private static final float END_FRONT_OFFSET = 1 / (Mth.SQRT_OF_TWO * 16);
	private static final float COLOR_STRIP_START = 14.5F / 16;
	private static final float COLOR_STRIP_END = 15F / 16;
	private static final float END_CORNER_LEFT = 6F / 16;
	private static final float END_CORNER_RIGHT = 10F / 16;
	private static final float END_DEPTH = 10F / 16;

	public KrPsdGlassEndTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		super(dispatcher, 2 - SMALL_OFFSET_16, 7.5F, 1.5F, 0.125F, true, BlockPSDTop.ARROW_DIRECTION);
	}

	@Override
	protected RenderType getRenderType(BlockGetter world, BlockPos pos, BlockState state) {
		return RenderType.NONE;
	}

	@Override
	protected void renderAdditional(StoredMatrixTransformations transformations, long platformId, BlockState state, int leftBlocks, int rightBlocks, Direction facing, int color, int light) {
		final boolean normalTop = IBlock.getStatePropertySafe(state, BlockPSDTop.PERSISTENT) == BlockPSDTop.EnumPersistent.NONE;
		final boolean airLeft = normalTop && IBlock.getStatePropertySafe(state, BlockPSDTop.AIR_LEFT);
		final boolean airRight = normalTop && IBlock.getStatePropertySafe(state, BlockPSDTop.AIR_RIGHT);
		final var manual = KrPsdDisplaySelection.manualRoutes(KrPsdDisplayStyle.MAIN_PSD, platformId, facing);
		if (manual != null && manual.isEmpty()) return;
		final var texture = manual == null ? ClientData.DATA_CACHE.getColorStrip(platformId).resourceLocation
				: KrBasicPsdRouteTextureCache.whitePixel();
		final int tint = manual == null ? color : 0xFF000000 | manual.get(0).color;
		RenderTrains.scheduleRender(texture, false, RenderTrains.QueuedRenderLayer.EXTERIOR, (matrices, vertices) -> {
			transformations.transform(matrices);
			if (airLeft != airRight) {
				// The custom top is L-shaped: the color strip turns at a square corner, not a diagonal.
				IDrawing.drawTexture(matrices, vertices, airLeft ? END_CORNER_LEFT : 0, COLOR_STRIP_START, 0,
						airRight ? END_CORNER_RIGHT : 1, COLOR_STRIP_END, 0, facing, tint, light);
				if (airLeft) {
					final float sideX = END_CORNER_LEFT + SMALL_OFFSET;
					IDrawing.drawTexture(matrices, vertices, sideX, COLOR_STRIP_START, -END_DEPTH,
								sideX, COLOR_STRIP_END, 0, Direction.EAST, manual == null ? -1 : tint, light);
				} else {
					final float sideX = END_CORNER_RIGHT - SMALL_OFFSET;
					IDrawing.drawTexture(matrices, vertices, sideX, COLOR_STRIP_START, 0,
								sideX, COLOR_STRIP_END, -END_DEPTH, Direction.WEST, manual == null ? -1 : tint, light);
				}
			} else {
				// Keep the YMTR strip for straight tops and the original two-ended shape.
				IDrawing.drawTexture(matrices, vertices, airLeft ? 0.625F : 0, COLOR_STRIP_START, 0,
							airRight ? 0.375F : 1, COLOR_STRIP_END, 0, facing, tint, light);
				if (airLeft) {
					IDrawing.drawTexture(matrices, vertices, END_FRONT_OFFSET, COLOR_STRIP_START, -0.625F - END_FRONT_OFFSET,
								0.75F + END_FRONT_OFFSET, COLOR_STRIP_END, 0.125F - END_FRONT_OFFSET, facing, manual == null ? -1 : tint, light);
				}
				if (airRight) {
					IDrawing.drawTexture(matrices, vertices, 0.25F - END_FRONT_OFFSET, COLOR_STRIP_START, 0.125F - END_FRONT_OFFSET,
								1 - END_FRONT_OFFSET, COLOR_STRIP_END, -0.625F - END_FRONT_OFFSET, facing, manual == null ? -1 : tint, light);
				}
			}
			matrices.popPose();
		});
	}
}
