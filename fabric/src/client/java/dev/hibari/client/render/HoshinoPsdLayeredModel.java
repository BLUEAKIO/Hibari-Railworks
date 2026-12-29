package dev.hibari.client.render;

import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
//? if <1.19 {
/*
import java.util.Random;
*/
//? } else {
import net.minecraft.util.RandomSource;
//? }
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

/** Keeps opaque Hoshino frames out of the translucent pass while retaining the glass alpha. */
final class HoshinoPsdLayeredModel extends ForwardingBakedModel {

	private volatile Materials materials;

	HoshinoPsdLayeredModel(BakedModel model) {
		wrapped = model;
	}

	@Override
	public boolean isVanillaAdapter() {
		return false;
	}

	@Override
	public void emitBlockQuads(BlockAndTintGetter view, BlockState state, BlockPos pos,
			//? if <1.19 {
			/*
			Supplier<Random> randomSupplier, RenderContext context) {
			*/
			//? } else {
			Supplier<RandomSource> randomSupplier, RenderContext context) {
			//? }
		final Materials layers = getMaterials();
		if (layers == null) {
			//? if <1.19 {
			/*
			((net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel) wrapped).emitBlockQuads(view, state, pos, randomSupplier, context);
			*/
			//? } else {
			wrapped.emitBlockQuads(view, state, pos, randomSupplier, context);
			//? }
			return;
		}
		context.pushTransform(quad -> {
			quad.material(isPane(quad) ? layers.pane() : layers.frame());
			return true;
		});
		try {
			//? if <1.19 {
			/*
			((net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel) wrapped).emitBlockQuads(view, state, pos, randomSupplier, context);
			*/
			//? } else {
			wrapped.emitBlockQuads(view, state, pos, randomSupplier, context);
			//? }
		} finally {
			context.popTransform();
		}
	}

	@Override
	//? if <1.19 {
	/*
	public void emitItemQuads(ItemStack stack, Supplier<Random> randomSupplier, RenderContext context) {
	*/
	//? } else {
	public void emitItemQuads(ItemStack stack, Supplier<RandomSource> randomSupplier, RenderContext context) {
	//? }
		final Materials layers = getMaterials();
		if (layers == null) {
			//? if <1.19 {
			/*
			((net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel) wrapped).emitItemQuads(stack, randomSupplier, context);
			*/
			//? } else {
			wrapped.emitItemQuads(stack, randomSupplier, context);
			//? }
			return;
		}
		context.pushTransform(quad -> {
			quad.material(isPane(quad) ? layers.pane() : layers.frame());
			return true;
		});
		try {
			//? if <1.19 {
			/*
			((net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel) wrapped).emitItemQuads(stack, randomSupplier, context);
			*/
			//? } else {
			wrapped.emitItemQuads(stack, randomSupplier, context);
			//? }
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
					//? if <1.19 {
					/*
					renderer.materialFinder().blendMode(0, BlendMode.CUTOUT).find(),
					renderer.materialFinder().blendMode(0, BlendMode.TRANSLUCENT).find());
					*/
					//? } else {
					renderer.materialFinder().blendMode(BlendMode.CUTOUT).find(),
					renderer.materialFinder().blendMode(BlendMode.TRANSLUCENT).find());
					//? }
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

	/** The revised Guangzhou panes use whole-voxel x/z coordinates and span y=1..31. */
	private static boolean isVoxelAlignedPaneFace(float minY, float maxY) {
		return Math.abs(minY - 1F / 16) < 0.001F && Math.abs(maxY - 31F / 16) < 0.001F;
	}

	private static boolean isHalfVoxel(float coordinate) {
		final float scaled = coordinate * 16;
		return Math.abs(scaled - Math.round(scaled)) > 0.25F;
	}
}
