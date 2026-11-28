package com.kivotosrailway.client.mixin;

import com.kivotosrailway.KrMainApgDoorBlockEntity;
import com.kivotosrailway.KrPsdDoorBlockEntity;
import com.kivotosrailway.KrTokyuPsdDoorBlockEntity;
import com.kivotosrailway.KrGuangzhouPsdDoorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.render.RenderPSDAPGDoor;
import mtr.render.RenderTrains;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.BiConsumer;

/** Keeps YMTR's door geometry and animation while using KR's own door textures. */
@Mixin(RenderPSDAPGDoor.class)
public abstract class RenderPSDAPGDoorMixin {

	@Redirect(method = "render(Lmtr/block/BlockPSDAPGDoorBase$TileEntityPSDAPGDoorBase;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At(value = "INVOKE",
			target = "Lmtr/render/RenderTrains;scheduleRender(Lnet/minecraft/resources/ResourceLocation;ZLmtr/render/RenderTrains$QueuedRenderLayer;Ljava/util/function/BiConsumer;)V"))
	private void kivotosrailway$useLocalDoorTexture(ResourceLocation texture, boolean priority, RenderTrains.QueuedRenderLayer layer,
			BiConsumer<PoseStack, VertexConsumer> callback, BlockPSDAPGDoorBase.TileEntityPSDAPGDoorBase entity,
			float tickDelta, PoseStack matrices, MultiBufferSource vertexConsumers, int light, int overlay) {
		// Tokyu draws its own lamp on the cover texture. YMTR's upper-door lamp
		// adds a separate cube below it and has no matching Tokyu light texture.
		if ((entity instanceof KrTokyuPsdDoorBlockEntity || entity instanceof KrGuangzhouPsdDoorBlockEntity)
				&& "mtr".equals(texture.getNamespace())
				&& texture.getPath().startsWith("textures/block/light_")) return;
		final ResourceLocation selectedTexture = entity instanceof KrGuangzhouPsdDoorBlockEntity
				? kivotosrailway$namedDoorTexture(texture, "guangzhou")
				: entity instanceof KrTokyuPsdDoorBlockEntity
				? kivotosrailway$namedDoorTexture(texture, "tokyu")
				: entity instanceof KrPsdDoorBlockEntity || entity instanceof KrMainApgDoorBlockEntity
				? kivotosrailway$localDoorTexture(texture) : texture;
		RenderTrains.scheduleRender(selectedTexture, priority, layer, callback);
	}

	@Unique
	private static ResourceLocation kivotosrailway$namedDoorTexture(ResourceLocation texture, String name) {
		final ResourceLocation local = kivotosrailway$localDoorTexture(texture);
		return local.getNamespace().equals("hibarirail")
				? new ResourceLocation("hibarirail", local.getPath()
						.replace("railway/platform-door/kr_main_", "railway/" + name + "-railway-platform-door/" + name + "_"))
				: local;
	}

	@Unique
	private static ResourceLocation kivotosrailway$localDoorTexture(ResourceLocation texture) {
		if (!"mtr".equals(texture.getNamespace())) {
			return texture;
		}

		final String path = texture.getPath();
		final String fileName;
		if ("textures/block/sign/door_not_in_use.png".equals(path)) {
			fileName = "kr_main_door_not_in_use.png";
		} else if (path.startsWith("textures/block/psd_door_") || path.startsWith("textures/block/apg_door_")
				|| path.startsWith("textures/block/light_")) {
			fileName = "kr_main_" + path.substring("textures/block/".length());
		} else {
			return texture;
		}
		return new ResourceLocation("hibarirail", "textures/block/railway/platform-door/" + fileName);
	}
}
