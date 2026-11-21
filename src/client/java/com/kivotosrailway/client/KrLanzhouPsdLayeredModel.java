package com.kivotosrailway.client;

import mtr.block.BlockPSDAPGBase;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Sends wide glass panels to the translucent pass and their narrow frames to cutout. */
final class KrLanzhouPsdLayeredModel extends ForwardingBakedModel {
	private volatile Materials materials;

	KrLanzhouPsdLayeredModel(BakedModel model) {
		wrapped = model;
	}

	@Override
	public boolean isVanillaAdapter() {
		return false;
	}

	@Override
	public void emitBlockQuads(BlockAndTintGetter view, BlockState state, BlockPos pos,
			Supplier<RandomSource> randomSupplier, RenderContext context) {
		final Materials layers = getMaterials();
		if (layers == null) {
			wrapped.emitBlockQuads(view, state, pos, randomSupplier, context);
			return;
		}
		final boolean upper = state.getValue(BlockPSDAPGBase.HALF) == DoubleBlockHalf.UPPER;
		context.pushTransform(quad -> {
			quad.material(isPane(quad, upper) ? layers.pane() : layers.frame());
			return true;
		});
		try {
			wrapped.emitBlockQuads(view, state, pos, randomSupplier, context);
		} finally {
			context.popTransform();
		}
	}

	@Override
	public void emitItemQuads(ItemStack stack, Supplier<RandomSource> randomSupplier, RenderContext context) {
		wrapped.emitItemQuads(stack, randomSupplier, context);
	}

	private Materials getMaterials() {
		Materials result = materials;
		if (result == null) {
			final Renderer renderer = RendererAccess.INSTANCE.getRenderer();
			if (renderer == null) {
				return null;
			}
			result = new Materials(
					renderer.materialFinder().blendMode(BlendMode.CUTOUT).find(),
					renderer.materialFinder().blendMode(BlendMode.TRANSLUCENT).find());
			materials = result;
		}
		return result;
	}

	private record Materials(RenderMaterial frame, RenderMaterial pane) {
	}

	// The exported panes span most of a block horizontally. The short vertical
	// posts and bottom/top rails do not; this works after Y rotation as well.
	private static boolean isPane(QuadView quad, boolean upper) {
		float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
		float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
		float minZ = Float.POSITIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
		for (int i = 0; i < 4; i++) {
			minX = Math.min(minX, quad.x(i));
			maxX = Math.max(maxX, quad.x(i));
			minY = Math.min(minY, quad.y(i));
			maxY = Math.max(maxY, quad.y(i));
			minZ = Math.min(minZ, quad.z(i));
			maxZ = Math.max(maxZ, quad.z(i));
		}
		return Math.max(maxX - minX, maxZ - minZ) > 0.49F
				&& (upper ? maxY <= 15F / 16 + 0.001F : minY >= 2F / 16 - 0.001F);
	}

	private static boolean isPane(BakedQuad quad, boolean upper) {
		final int[] data = quad.getVertices();
		final int stride = data.length / 4;
		float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
		float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
		float minZ = Float.POSITIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
		for (int i = 0; i < 4; i++) {
			final int offset = i * stride;
			final float x = Float.intBitsToFloat(data[offset]);
			final float y = Float.intBitsToFloat(data[offset + 1]);
			final float z = Float.intBitsToFloat(data[offset + 2]);
			minX = Math.min(minX, x);
			maxX = Math.max(maxX, x);
			minY = Math.min(minY, y);
			maxY = Math.max(maxY, y);
			minZ = Math.min(minZ, z);
			maxZ = Math.max(maxZ, z);
		}
		return Math.max(maxX - minX, maxZ - minZ) > 0.49F
				&& (upper ? maxY <= 15F / 16 + 0.001F : minY >= 2F / 16 - 0.001F);
	}

	static BakedModel leafPart(BakedModel source, boolean upper, boolean pane) {
		return new LeafPartModel(source, upper, pane);
	}

	private static final class LeafPartModel extends ForwardingBakedModel {
		private final boolean upper;
		private final boolean pane;

		private LeafPartModel(BakedModel source, boolean upper, boolean pane) {
			wrapped = source;
			this.upper = upper;
			this.pane = pane;
		}

		@Override
		public @NotNull List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
			final List<BakedQuad> result = new ArrayList<>();
			for (final BakedQuad quad : wrapped.getQuads(state, side, random)) {
				if (isPane(quad, upper) == pane) {
					result.add(quad);
				}
			}
			return result;
		}
	}
}
