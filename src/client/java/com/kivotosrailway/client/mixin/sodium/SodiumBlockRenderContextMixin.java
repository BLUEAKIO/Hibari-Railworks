package com.kivotosrailway.client.mixin.sodium;

import com.kivotosrailway.client.KrPlatformArrowVisibility;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderContext;
import me.jellysquid.mods.sodium.client.world.WorldSlice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Replaces YMTR's arrow platform model before Sodium builds the chunk mesh. */
@Mixin(value = BlockRenderContext.class, remap = false)
public abstract class SodiumBlockRenderContextMixin {
	@Shadow @Final private WorldSlice world;

	@WrapMethod(method = "update", remap = false)
	private void kivotosrailway$hideNativeArrow(BlockPos pos, BlockPos origin, BlockState state,
			BakedModel model, long seed, Operation<Void> original) {
		final BlockState clean = KrPlatformArrowVisibility.withoutNativeArrow(state, pos, this.world);
		if (clean == state) {
			original.call(pos, origin, state, model, seed);
			return;
		}
		final BakedModel cleanModel = Minecraft.getInstance().getBlockRenderer().getBlockModel(clean);
		original.call(pos, origin, clean, cleanModel, seed);
	}
}
