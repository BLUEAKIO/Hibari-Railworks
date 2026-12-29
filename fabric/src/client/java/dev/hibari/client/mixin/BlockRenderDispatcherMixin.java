package dev.hibari.client.mixin;

import dev.hibari.client.render.PlatformArrowVisibility;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
//? if <1.19 {
/*
import java.util.Random;
*/
//? } else {
import net.minecraft.util.RandomSource;
//? }
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Suppresses only YMTR's platform-arrow model where a Hibari door supplies its own guide. */
@Mixin(BlockRenderDispatcher.class)
public abstract class BlockRenderDispatcherMixin {

	@ModifyVariable(method = "renderBatched", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private BlockState hibarirail$hidePlatformArrow(BlockState state, BlockState originalState,
			BlockPos pos, BlockAndTintGetter level, PoseStack poseStack, VertexConsumer vertices,
			//? if <1.19 {
			/*
			boolean checkSides, Random random) {
			*/
			//? } else {
			boolean checkSides, RandomSource random) {
			//? }
		return PlatformArrowVisibility.withoutNativeArrow(state, pos, level);
	}
}
