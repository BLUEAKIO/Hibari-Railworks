package dev.hibari.client.render;

//? if mtr4 {
/*
import org.mtr.mod.block.BlockPSDAPGBase;
*/
//? } else {
import mtr.block.BlockPSDAPGBase;
//? }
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
//? if mtr4 {
/*
import org.mtr.mod.block.IBlock.DoubleBlockHalf;
*/
//? } else {
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
//? }

import java.util.function.Supplier;

/** Sends wide glass panels to the translucent pass and their narrow frames to cutout. */
final class LanzhouPsdLayeredModel extends ForwardingBakedModel {
	private volatile Materials materials;

	LanzhouPsdLayeredModel(BakedModel model) {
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
		//? if mtr4 {
		/*
		final boolean upper = state.getValue(BlockPSDAPGBase.HALF.data) == DoubleBlockHalf.UPPER;
		*/
		//? } else {
		final boolean upper = state.getValue(BlockPSDAPGBase.HALF) == DoubleBlockHalf.UPPER;
		//? }
		context.pushTransform(quad -> {
			quad.material(isPane(quad, upper) ? layers.pane() : layers.frame());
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
		((net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel) wrapped).emitItemQuads(stack, randomSupplier, context);
	*/
	//? } else {
	public void emitItemQuads(ItemStack stack, Supplier<RandomSource> randomSupplier, RenderContext context) {
		wrapped.emitItemQuads(stack, randomSupplier, context);
	//? }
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
}
