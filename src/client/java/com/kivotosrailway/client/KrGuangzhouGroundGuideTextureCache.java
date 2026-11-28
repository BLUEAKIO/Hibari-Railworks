package com.kivotosrailway.client;

import com.kivotosrailway.client.KrGuangzhouPsdTextureCache.TextPair;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

/** One direction indicator across the four floor squares around a Guangzhou door. */
final class KrGuangzhouGroundGuideTextureCache {
	private static final int WIDTH = 512;
	private static final int HEIGHT = 128;
	private static final int SCALE = 2;
	private static final int MAX_ENTRIES = 32;
	private static final Map<GuideKey, ResourceLocation> TEXTURES = new LinkedHashMap<>(32, 0.75F, true);
	private static int nextId;

	private KrGuangzhouGroundGuideTextureCache() {
	}

	static void invalidate() {
		TEXTURES.values().forEach(Minecraft.getInstance().getTextureManager()::release);
		TEXTURES.clear();
	}

	static ResourceLocation get(TextPair destination, boolean leftward) {
		final GuideKey key = new GuideKey(destination, leftward);
		final ResourceLocation cached = TEXTURES.get(key);
		if (cached != null) return cached;
		final BufferedImage image = compose(destination, leftward);
		final NativeImage nativeImage = new NativeImage(NativeImage.Format.RGBA, image.getWidth(), image.getHeight(), false);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				final int argb = image.getRGB(x, y);
				nativeImage.setPixelRGBA(x, y,
						argb & 0xFF00FF00 | (argb & 0x00FF0000) >>> 16 | (argb & 0x000000FF) << 16);
			}
		}
		final ResourceLocation id = new ResourceLocation("hibarirail", "dynamic/guangzhou_ground_guide_" + nextId++);
		final DynamicTexture texture = new DynamicTexture(nativeImage);
		texture.setFilter(true, false);
		Minecraft.getInstance().getTextureManager().register(id, texture);
		TEXTURES.put(key, id);
		while (TEXTURES.size() > MAX_ENTRIES) {
			final GuideKey oldest = TEXTURES.keySet().iterator().next();
			Minecraft.getInstance().getTextureManager().release(TEXTURES.remove(oldest));
		}
		return id;
	}

	static BufferedImage compose(TextPair destination, boolean leftward) {
		final BufferedImage image = new BufferedImage(WIDTH * SCALE, HEIGHT * SCALE, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.scale(SCALE, SCALE);
		// The glass artwork uses a 40 px high group. Half size keeps its proportions on the floor.
		KrGuangzhouPsdTextureCache.drawDirection(g, destination, leftward,
				WIDTH / 2D + 32, 51, 0.5);
		g.dispose();
		return image;
	}

	private record GuideKey(TextPair destination, boolean leftward) {
	}
}
