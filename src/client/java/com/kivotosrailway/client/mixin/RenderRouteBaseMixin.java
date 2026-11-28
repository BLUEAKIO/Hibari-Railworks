package com.kivotosrailway.client.mixin;

import com.kivotosrailway.client.KrPsdRouteVisibility;
import mtr.block.BlockPSDTop;
import mtr.data.DataCache;
import mtr.data.Platform;
import mtr.render.RenderRouteBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Set;

/** Preserve YMTR's cover geometry while suppressing unassigned KR dynamic signs. */
@Mixin(RenderRouteBase.class)
public abstract class RenderRouteBaseMixin {
	@Redirect(method = "render(Lmtr/block/BlockPSDTop$TileEntityRouteBase;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At(value = "INVOKE",
			target = "Lmtr/block/BlockPSDTop$TileEntityRouteBase;getPlatformId(Ljava/util/Set;Lmtr/data/DataCache;)J"))
	private long kivotosrailway$hideUnassigned(BlockPSDTop.TileEntityRouteBase entity, Set<Platform> platforms, DataCache cache) {
		final long platformId = entity.getPlatformId(platforms, cache);
		return KrPsdRouteVisibility.isKrTop(entity) && !KrPsdRouteVisibility.hasRoute(platformId) ? 0 : platformId;
	}
}
