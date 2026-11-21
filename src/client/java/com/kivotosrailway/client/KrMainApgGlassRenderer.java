package com.kivotosrailway.client;

import com.kivotosrailway.KrMainApgGlassBlockEntity;
import com.kivotosrailway.KrPsdDisplayStyle;
import mtr.block.BlockAPGGlass;
import mtr.block.IBlock;
import mtr.client.ClientData;
import mtr.client.IDrawing;
import mtr.data.Route;
import mtr.render.RenderRouteBase;
import mtr.render.RenderTrains;
import mtr.render.StoredMatrixTransformations;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.List;

/** KR entity-type variant of YMTR's APG route and arrow renderer. */
public final class KrMainApgGlassRenderer extends RenderRouteBase<KrMainApgGlassBlockEntity> {

	private static final float COLOR_STRIP_START = 0.75F;
	private static final float COLOR_STRIP_END = 0.78125F;
	private List<Route> manualRoutes;
	private com.kivotosrailway.KrPsdDisplayData.Config manualConfig;

	public KrMainApgGlassRenderer(BlockEntityRenderDispatcher dispatcher) {
		super(dispatcher, 4, 8, 4, 8, false, BlockAPGGlass.ARROW_DIRECTION);
	}

	@Override
	protected RenderType getRenderType(BlockGetter world, BlockPos pos, BlockState state) {
		manualRoutes = null;
		manualConfig = null;
		if (IBlock.getStatePropertySafe(state, HALF) == DoubleBlockHalf.LOWER) return RenderType.NONE;
		if (world.getBlockEntity(pos) instanceof KrMainApgGlassBlockEntity entity) {
			final long platformId = entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
			manualRoutes = KrPsdDisplaySelection.manualRoutes(KrPsdDisplayStyle.MAIN_APG,
					platformId, state.getValue(BlockAPGGlass.FACING).getOpposite(), pos);
			manualConfig = KrPsdDisplaySelection.config(KrPsdDisplayStyle.MAIN_APG,
					platformId, state.getValue(BlockAPGGlass.FACING).getOpposite(), pos);
		}
		if (manualRoutes != null) return RenderType.NONE;
		return (Math.floorMod(pos.getX(), 8) < 4) == (Math.floorMod(pos.getZ(), 8) < 4) ? RenderType.ARROW : RenderType.ROUTE;
	}

	@Override
	protected void renderAdditional(StoredMatrixTransformations transformations, long platformId, BlockState state, int leftBlocks, int rightBlocks, Direction facing, int color, int light) {
		if (IBlock.getStatePropertySafe(state, HALF) != DoubleBlockHalf.UPPER || IBlock.getStatePropertySafe(state, SIDE_EXTENDED) == EnumSide.SINGLE) return;
		if (manualRoutes != null) {
			if (manualRoutes.isEmpty() && !KrPsdDisplaySelection.needsServiceBoard(manualRoutes, manualConfig)) return;
			final var texture = KrBasicPsdRouteTextureCache.get(KrPsdDisplayStyle.MAIN_APG,
					KrYmtrPsdDisplayAdapter.fromRoutes(platformId, manualRoutes, manualConfig));
			final float width = leftBlocks + rightBlocks + 1 - sidePadding * 2;
			RenderTrains.scheduleRender(texture, false, RenderTrains.QueuedRenderLayer.EXTERIOR, (matrices, vertices) -> {
				transformations.transform(matrices);
				IDrawing.drawTexture(matrices, vertices,
						leftBlocks == 0 ? sidePadding : 0, topPadding, 0,
						1 - (rightBlocks == 0 ? sidePadding : 0), 1 - bottomPadding, 0,
						(leftBlocks - (leftBlocks == 0 ? 0 : sidePadding)) / width, 0,
						(width - rightBlocks + (rightBlocks == 0 ? 0 : sidePadding)) / width, 1,
						facing, 0xFFFFFFFF, light);
				matrices.popPose();
			});
			return;
		}
		final boolean isLeft = isLeft(state);
		final boolean isRight = isRight(state);
		RenderTrains.scheduleRender(ClientData.DATA_CACHE.getColorStrip(platformId).resourceLocation, false, RenderTrains.QueuedRenderLayer.EXTERIOR, (matrices, vertices) -> {
			transformations.transform(matrices);
			IDrawing.drawTexture(matrices, vertices, isLeft ? sidePadding : 0, COLOR_STRIP_START, 0, isRight ? 1 - sidePadding : 1, COLOR_STRIP_END, 0, facing, color, light);
			IDrawing.drawTexture(matrices, vertices, isRight ? 1 - sidePadding : 1, COLOR_STRIP_START, 0.125F, isLeft ? sidePadding : 0, COLOR_STRIP_END, 0.125F, facing, color, light);
			matrices.popPose();
		});
		final float width = leftBlocks + rightBlocks + 1 - sidePadding * 2;
		final float height = 1 - topPadding - bottomPadding;
		RenderTrains.scheduleRender(ClientData.DATA_CACHE.getSingleRowStationName(platformId, width / height).resourceLocation, false, RenderTrains.QueuedRenderLayer.EXTERIOR, (matrices, vertices) -> {
			transformations.transform(matrices);
			IDrawing.drawTexture(matrices, vertices, 1 - (rightBlocks == 0 ? sidePadding : 0), topPadding, 0.125F, leftBlocks == 0 ? sidePadding : 0, 1 - bottomPadding, 0.125F, (rightBlocks - (rightBlocks == 0 ? 0 : sidePadding)) / width, 0, (width - leftBlocks + (leftBlocks == 0 ? 0 : sidePadding)) / width, 1, facing, color, light);
			matrices.popPose();
		});
	}
}
