package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayFacilities;
import com.kivotosrailway.KrPsdDisplayStyle;
import mtr.block.BlockPSDTop;
import mtr.client.ClientData;
import mtr.client.IDrawing;
import mtr.data.Route;
import mtr.render.RenderPSDTop;
import mtr.render.RenderTrains;
import mtr.render.StoredMatrixTransformations;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Preserves YMTR's normal cover rendering and replaces only KR manual route content. */
public final class KrMainPsdTopRenderer extends RenderPSDTop {
	private List<Route> manualRoutes;
	private com.kivotosrailway.KrPsdDisplayData.Config manualConfig;

	public KrMainPsdTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		super(dispatcher);
	}

	@Override
	protected RenderType getRenderType(BlockGetter world, BlockPos pos, BlockState state) {
		manualRoutes = null;
		manualConfig = null;
		final Block below = world.getBlockState(pos.below()).getBlock();
		if (state.getValue(BlockPSDTop.PERSISTENT) == BlockPSDTop.EnumPersistent.NONE
				&& (below == KivotosRailwayFacilities.PSD_DOOR_BLOCK
				|| below == KivotosRailwayFacilities.PSD_GLASS_BLOCK)) {
			if (world.getBlockEntity(pos) instanceof BlockPSDTop.TileEntityRouteBase entity) {
				final long platformId = entity.getPlatformId(ClientData.PLATFORMS, ClientData.DATA_CACHE);
				manualRoutes = KrPsdDisplaySelection.manualRoutes(KrPsdDisplayStyle.MAIN_PSD,
						platformId, state.getValue(BlockPSDTop.FACING).getOpposite(), pos);
				manualConfig = KrPsdDisplaySelection.config(KrPsdDisplayStyle.MAIN_PSD,
						platformId, state.getValue(BlockPSDTop.FACING).getOpposite(), pos);
			}
		}
		return manualRoutes == null ? super.getRenderType(world, pos, state) : RenderType.NONE;
	}

	@Override
	protected void renderAdditional(StoredMatrixTransformations transformations, long platformId,
			BlockState state, int leftBlocks, int rightBlocks, Direction facing, int color, int light) {
		if (manualRoutes == null) {
			super.renderAdditional(transformations, platformId, state, leftBlocks, rightBlocks, facing, color, light);
			return;
		}
		if (manualRoutes.isEmpty() && !KrPsdDisplaySelection.needsServiceBoard(manualRoutes, manualConfig)) return;
		final ResourceLocation texture = KrBasicPsdRouteTextureCache.get(KrPsdDisplayStyle.MAIN_PSD,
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
	}
}
