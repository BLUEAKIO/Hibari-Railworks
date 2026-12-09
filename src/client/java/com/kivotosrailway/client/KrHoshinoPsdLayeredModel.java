package com.kivotosrailway.client;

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
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Keeps opaque Hoshino frames out of the translucent pass while retaining the glass alpha. */
final class KrHoshinoPsdLayeredModel extends ForwardingBakedModel {

	private volatile Materials materials;

	KrHoshinoPsdLayeredModel(BakedModel model) {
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
		context.pushTransform(quad -> {
			quad.material(isPane(quad) ? layers.pane() : layers.frame());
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
		final Materials layers = getMaterials();
		if (layers == null) {
			wrapped.emitItemQuads(stack, randomSupplier, context);
			return;
		}
		context.pushTransform(quad -> {
			quad.material(isPane(quad) ? layers.pane() : layers.frame());
			return true;
		});
		try {
			wrapped.emitItemQuads(stack, randomSupplier, context);
		} finally {
			context.popTransform();
		}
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

	/** Legacy panes use half-voxel x/z coordinates; revised Guangzhou panes have voxel-aligned sides. */
	private static boolean isPane(QuadView quad) {
		float minY = Float.POSITIVE_INFINITY;
		float maxY = Float.NEGATIVE_INFINITY;
		for (int vertex = 0; vertex < 4; vertex++) {
			if (isHalfVoxel(quad.x(vertex)) || isHalfVoxel(quad.z(vertex))) {
				return true;
			}
			minY = Math.min(minY, quad.y(vertex));
			maxY = Math.max(maxY, quad.y(vertex));
		}
		return isVoxelAlignedPaneFace(minY, maxY);
	}

	private static boolean isPane(BakedQuad quad) {
		final int[] data = quad.getVertices();
		final int stride = data.length / 4;
		float minY = Float.POSITIVE_INFINITY;
		float maxY = Float.NEGATIVE_INFINITY;
		for (int vertex = 0; vertex < 4; vertex++) {
			final int offset = vertex * stride;
			if (isHalfVoxel(Float.intBitsToFloat(data[offset])) ||
					isHalfVoxel(Float.intBitsToFloat(data[offset + 2]))) {
				return true;
			}
			final float y = Float.intBitsToFloat(data[offset + 1]);
			minY = Math.min(minY, y);
			maxY = Math.max(maxY, y);
		}
		return isVoxelAlignedPaneFace(minY, maxY);
	}

	/** The revised Guangzhou panes use whole-voxel x/z coordinates and span y=1..31. */
	private static boolean isVoxelAlignedPaneFace(float minY, float maxY) {
		return Math.abs(minY - 1F / 16) < 0.001F && Math.abs(maxY - 31F / 16) < 0.001F;
	}

	private static boolean isHalfVoxel(float coordinate) {
		final float scaled = coordinate * 16;
		return Math.abs(scaled - Math.round(scaled)) > 0.25F;
	}

	/** Used by the animated leaf, whose frame and pane must be tessellated in separate passes. */
	static BakedModel leafPart(BakedModel source, boolean pane) {
		return new LeafPartModel(source, pane);
	}

	private static final class LeafPartModel extends ForwardingBakedModel {
		private final boolean pane;

		private LeafPartModel(BakedModel source, boolean pane) {
			wrapped = source;
			this.pane = pane;
		}

		@Override
		public @NotNull List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
			final List<BakedQuad> result = new ArrayList<>();
			for (final BakedQuad quad : wrapped.getQuads(state, side, random)) {
				if (isPane(quad) == pane) {
					result.add(quad);
				}
			}
			return result;
		}
	}
}
