package com.kivotosrailway.client.mixin;

import net.fabricmc.fabric.impl.client.indigo.renderer.render.ChunkRenderInfo;
import net.minecraft.world.level.BlockAndTintGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ChunkRenderInfo.class, remap = false)
public interface KrChunkRenderInfoAccessor {
	@Accessor("blockView")
	BlockAndTintGetter kivotosrailway$getBlockView();
}
