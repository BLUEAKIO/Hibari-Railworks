package dev.hibari.client.render;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashSet;
import java.util.Set;

final class PsdClientResources {
	private static ClientLevel world;
	private static long frame;

	private PsdClientResources() { }

	static void beginFrame() {
		checkWorld();
		frame++;
		GroundGuideRenderer.beginFrame();
	}

	static long frame() { return frame; }

	// Use rendered frames: multiple catch-up ticks during a long frame are not a station change.
	static boolean expired(long lastSeen) { return frame - lastSeen >= 2; }

	private static void checkWorld() {
		ClientLevel level = Minecraft.getInstance().level;
		if (world == level) return;
		if (world != null) resetDynamic(false);
		world = level;
	}

	static void tick() {
		checkWorld();
		LanzhouPsdTopRenderer.clearRuns();
		AsyncPsdTextureCache.uploadOne();
		GuangzhouPsdTextureCache.tick();
	}

	private static void resetDynamic(boolean keepTextures) {
		PsdRenderBatch.reset();
		GroundGuideRenderer.clearRuns();
		GuangzhouGlassWaistRenderer.clearRuns();
		TokyuPsdTopRenderer.clearRuns();
		LanzhouPsdTopRenderer.clearRuns();
		if (keepTextures) {
			PsdDisplayCache.reloadSigns();
		} else {
			PsdRouteVisibility.invalidate();
		}
		HoshinoPsdSignTextureCache.invalidate(keepTextures);
		LanzhouPsdSignTextureCache.invalidate(keepTextures);
		LanzhouPsdRouteTextureCache.invalidate(keepTextures);
		TokyuPsdTextureCache.invalidate(keepTextures);
		GuangzhouPsdTextureCache.invalidate(keepTextures);
	}

	static void reload() {
		// DynamicTexture survives TextureManager.reload. Only a matching spec in this world may reuse it.
		resetDynamic(world != null && world == Minecraft.getInstance().level);
		GuangzhouDoorWaistRenderer.invalidate();
		GuangzhouGlassWaistRenderer.invalidate();
		preloadDoorTextures();
	}

	private static void preloadDoorTextures() {
		Set<ResourceLocation> textures = new LinkedHashSet<>();
		GuangzhouDoorWaistRenderer.collectTextures(textures);
		GuangzhouGlassWaistRenderer.collectTextures(textures);
		GroundGuideRenderer.reload(textures);
		// TextureManager owns both the asynchronous decode and the render-thread upload.
		// Its PreloadedTexture.reset also re-decodes overrides on later resource reloads.
		var textureManager = Minecraft.getInstance().getTextureManager();
		for (ResourceLocation id : textures) textureManager.preload(id, Util.backgroundExecutor());
	}
}
