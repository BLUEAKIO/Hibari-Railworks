package dev.hibari.client.render;

import dev.hibari.door.PlatformDesign.Part;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.BlockPSDTop;

/** Dynamic line-color strips for default end / color-strip covers and Lanzhou end covers. */
final class TransitColorStrip {
	private static final float SMALL_OFFSET = 0.003125F;
	private static final float STRIP_START = 14.5F / 16;
	private static final float STRIP_END = 15F / 16;
	private static final float END_CORNER_LEFT = 6F / 16;
	private static final float END_CORNER_RIGHT = 10F / 16;
	private static final float END_DEPTH = 10F / 16;
	private static final float END_FRONT_OFFSET = (float) (1D / (Math.sqrt(2D) * 16D));
	private static final float RENDER_Z = 0.125F;

	private TransitColorStrip() { }

	static void renderDefault(Level level, BlockPos pos, BlockState topState, Part part,
			PoseStack matrices, MultiBufferSource buffers, int light) {
		if (part != Part.GLASS_END && part != Part.GLASS_COLOR_STRIP) return;
		final long platformId = TransitPlatformLookup.platformId(level, pos.below(3));
		final ResourceLocation texture = TransitColorStripCache.get(platformId);
		if (texture == null) return;
		final Direction facing = topState.getValue(BlockPSDAPGBase.FACING.data);
		final var pose = prepare(matrices, facing);
		final var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
		final int color = shade(level, facing);
		if (part == Part.GLASS_COLOR_STRIP) {
			TransitPsdDraw.texture(pose, vertices, 0, STRIP_START, 0, 1, STRIP_END, 0,
					0, 0, 1, 1, Direction.NORTH, color, light);
			matrices.popPose();
			return;
		}
		final boolean normalTop = topState.getValue(BlockPSDTop.PERSISTENT.data) == BlockPSDTop.EnumPersistent.NONE;
		final boolean airLeft = normalTop && topState.getValue(BlockPSDTop.AIR_LEFT.data);
		final boolean airRight = normalTop && topState.getValue(BlockPSDTop.AIR_RIGHT.data);
		if (airLeft != airRight) {
			TransitPsdDraw.texture(pose, vertices,
					airLeft ? END_CORNER_LEFT : 0, STRIP_START, 0,
					airRight ? END_CORNER_RIGHT : 1, STRIP_END, 0,
					0, 0, 1, 1, Direction.NORTH, color, light);
			if (airLeft) {
				final float sideX = END_CORNER_LEFT + SMALL_OFFSET;
				TransitPsdDraw.texture(pose, vertices,
						sideX, STRIP_START, -END_DEPTH, sideX, STRIP_END, 0,
						0, 0, 1, 1, Direction.EAST, color, light);
			} else {
				final float sideX = END_CORNER_RIGHT - SMALL_OFFSET;
				TransitPsdDraw.texture(pose, vertices,
						sideX, STRIP_START, 0, sideX, STRIP_END, -END_DEPTH,
						0, 0, 1, 1, Direction.WEST, color, light);
			}
		} else {
			TransitPsdDraw.texture(pose, vertices,
					airLeft ? 0.625F : 0, STRIP_START, 0,
					airRight ? 0.375F : 1, STRIP_END, 0,
					0, 0, 1, 1, Direction.NORTH, color, light);
			if (airLeft) {
				TransitPsdDraw.texture(pose, vertices,
						END_FRONT_OFFSET, STRIP_START, -0.625F - END_FRONT_OFFSET,
						0.75F + END_FRONT_OFFSET, STRIP_END, 0.125F - END_FRONT_OFFSET,
						0, 0, 1, 1, Direction.NORTH, color, light);
			}
			if (airRight) {
				TransitPsdDraw.texture(pose, vertices,
						0.25F - END_FRONT_OFFSET, STRIP_START, 0.125F - END_FRONT_OFFSET,
						1 - END_FRONT_OFFSET, STRIP_END, -0.625F - END_FRONT_OFFSET,
						0, 0, 1, 1, Direction.NORTH, color, light);
			}
		}
		matrices.popPose();
	}

	static void renderLanzhouEnd(Level level, BlockPos pos, BlockState topState,
			PoseStack matrices, MultiBufferSource buffers, int light) {
		final long platformId = TransitPlatformLookup.platformId(level, pos.below(3));
		final ResourceLocation texture = TransitColorStripCache.get(platformId);
		if (texture == null) return;
		final Direction facing = topState.getValue(BlockPSDAPGBase.FACING.data);
		final var pose = prepare(matrices, facing);
		final var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
		final int color = shade(level, facing);
		final boolean leftAir = topState.getValue(BlockPSDTop.AIR_LEFT.data);
		final boolean rightAir = topState.getValue(BlockPSDTop.AIR_RIGHT.data);
		TransitPsdDraw.texture(pose, vertices,
				leftAir && !rightAir ? END_CORNER_LEFT : 0, STRIP_START, 0,
				rightAir && !leftAir ? END_CORNER_RIGHT : 1, STRIP_END, 0,
				0, 0, 1, 1, Direction.NORTH, color, light);
		if (leftAir != rightAir) {
			final float sideX = (leftAir ? END_CORNER_LEFT : END_CORNER_RIGHT)
					+ (leftAir ? SMALL_OFFSET : -SMALL_OFFSET);
			TransitPsdDraw.texture(pose, vertices,
					sideX, STRIP_START, leftAir ? -END_DEPTH : 0,
					sideX, STRIP_END, leftAir ? 0 : -END_DEPTH,
					0, 0, 1, 1, leftAir ? Direction.EAST : Direction.WEST, color, light);
		}
		matrices.popPose();
	}

	private static PoseStack.Pose prepare(PoseStack matrices, Direction facing) {
		matrices.pushPose();
		matrices.translate(0.5, 1, 0.5);
		matrices.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
		matrices.mulPose(Axis.ZP.rotationDegrees(180));
		matrices.translate(-0.5, 0, RENDER_Z);
		return matrices.last();
	}

	private static int shade(Level level, Direction facing) {
		final int value = Math.max(64, Math.min(255, (int) (level.getShade(facing.getOpposite(), true) * 255)));
		return 0xFF000000 | (value << 16) | (value << 8) | value;
	}
}
