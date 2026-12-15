package dev.hibari.client.render;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.LinkedHashSet;
import java.util.Set;

final class PsdClientResources {
	private PsdClientResources() { }

	static void tick() {
		AsyncPsdTextureCache.uploadOne();
		GuangzhouPsdTextureCache.tick();
	}

	static void reload(ResourceManager manager) {
		PsdLampTexture.invalidate();
		LanzhouPsdSignTextureCache.invalidate();
		LanzhouPsdRouteTextureCache.invalidate();
		TokyuPsdTextureCache.invalidate();
		GuangzhouPsdTextureCache.invalidate();
		GuangzhouDoorWaistRenderer.invalidate();
		GuangzhouGlassWaistRenderer.invalidate();
		PsdRouteVisibility.invalidate();
		preloadDoorTextures(manager);
	}

	private static void preloadDoorTextures(ResourceManager manager) {
		Set<ResourceLocation> textures = new LinkedHashSet<>();
		GuangzhouDoorWaistRenderer.collectTextures(textures);
		GuangzhouGlassWaistRenderer.collectTextures(textures);
		GroundGuideRenderer.reload(textures);
		// Main and Tokyu use standalone textures selected by RenderPSDAPGDoorMixin.
		// Avoid decoding the block atlas again or scanning unrelated packs for every door.
		textures.addAll(manager.listResources("textures/block/railway", id -> {
			if (!id.getNamespace().equals("hibarirail")) return false;
			String path = id.getPath();
			return path.endsWith(".png") && (path.contains("_door_") || path.contains("_light_"))
					&& (path.startsWith("textures/block/railway/platform-door/kr_main_")
					|| path.startsWith("textures/block/railway/tokyu-railway-platform-door/tokyu_psd_"));
		}).keySet());
		// TextureManager owns both the asynchronous decode and the render-thread upload.
		// Its PreloadedTexture.reset also re-decodes overrides on later resource reloads.
		var textureManager = Minecraft.getInstance().getTextureManager();
		for (ResourceLocation id : textures) textureManager.preload(id, Util.backgroundExecutor());
	}
}
