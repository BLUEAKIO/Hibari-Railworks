package dev.hibari.client.render;

import dev.hibari.door.LanzhouPsdEndTopBlock;

import dev.hibari.door.LanzhouPsdEndTopBlockEntity;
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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Draws only the YMTR line color on the Lanzhou end cover. */
public final class LanzhouPsdEndTopRenderer extends RenderRouteBase<LanzhouPsdEndTopBlockEntity> {
	private static final float STRIP_START = 14.5F / 16;
	private static final float STRIP_END = 15F / 16;
	// RenderRouteBase flips the horizontal sign coordinate: the model's
	// x=10/16 left return is x=6/16 here, and the mirrored return vice versa.
	private static final float LEFT_CORNER = 6F / 16;
	private static final float RIGHT_CORNER = 10F / 16;
	private static final float RETURN_DEPTH = 10F / 16;

	public LanzhouPsdEndTopRenderer(BlockEntityRenderDispatcher dispatcher) {
		super(dispatcher, 2 - SMALL_OFFSET_16, 7.5F, 1.5F, 0.125F, true, BlockPSDTop.ARROW_DIRECTION);
	}

	@Override
	protected RenderType getRenderType(BlockGetter world, BlockPos pos, BlockState state) {
		return RenderType.NONE;
	}

	@Override
	protected void renderAdditional(StoredMatrixTransformations transformations, long platformId, BlockState state,
			int leftBlocks, int rightBlocks, Direction facing, int color, int light) {
		final boolean leftAir = IBlock.getStatePropertySafe(state, BlockPSDTop.AIR_LEFT);
		final boolean rightAir = IBlock.getStatePropertySafe(state, BlockPSDTop.AIR_RIGHT);
		final var texture = ClientData.DATA_CACHE.getColorStrip(platformId).resourceLocation;
		RenderTrains.scheduleRender(texture, false,
				RenderTrains.QueuedRenderLayer.EXTERIOR, (matrices, vertices) -> {
					transformations.transform(matrices);
					IDrawing.drawTexture(matrices, vertices, leftAir && !rightAir ? LEFT_CORNER : 0, STRIP_START, 0,
							rightAir && !leftAir ? RIGHT_CORNER : 1, STRIP_END, 0, facing, color, light);
					if (leftAir != rightAir) {
						final float sideX = (leftAir ? LEFT_CORNER : RIGHT_CORNER) + (leftAir ? SMALL_OFFSET : -SMALL_OFFSET);
						IDrawing.drawTexture(matrices, vertices, sideX, STRIP_START, leftAir ? -RETURN_DEPTH : 0,
								sideX, STRIP_END, leftAir ? 0 : -RETURN_DEPTH,
							leftAir ? Direction.EAST : Direction.WEST, -1, light);
					}
					matrices.popPose();
				});
	}
}
