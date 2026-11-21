package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdDisplayStyle;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

/** Compact manual-service panel for KR doors that normally use YMTR signs. */
final class KrBasicPsdRouteTextureCache {
	private static final int WIDTH = 512;
	static final int HEIGHT = 128;
	private static final int SCALE = KrPsdTextureQuality.scale(384, 1);
	private static final int MAX_ENTRIES = 64;
	private static final Map<Spec, ResourceLocation> TEXTURES = new LinkedHashMap<>(MAX_ENTRIES, 0.75F, true);
	private static int nextId;
	private static ResourceLocation whitePixel;

	private KrBasicPsdRouteTextureCache() {
	}

	static void invalidate() {
		TEXTURES.values().forEach(Minecraft.getInstance().getTextureManager()::release);
		TEXTURES.clear();
		if (whitePixel != null) Minecraft.getInstance().getTextureManager().release(whitePixel);
		whitePixel = null;
	}

	static ResourceLocation whitePixel() {
		if (whitePixel == null) {
			final NativeImage image = new NativeImage(NativeImage.Format.RGBA, 1, 1, false);
			image.setPixelRGBA(0, 0, 0xFFFFFFFF);
			whitePixel = new ResourceLocation("hibarirail", "dynamic/psd_white_pixel");
			Minecraft.getInstance().getTextureManager().register(whitePixel, new DynamicTexture(image));
		}
		return whitePixel;
	}

	static ResourceLocation get(KrPsdDisplayStyle style, KrPsdDisplaySnapshot display) {
		if (display.needsServiceBoard())
			return KrPsdMultiServiceTextureCache.get(style, display, WIDTH, HEIGHT);
		final KrPsdDisplaySnapshot.RouteView route = display.primary();
		final int index = route == null ? -1 : route.boardingIndex();
		final int nextIndex = route == null ? -1 : route.nextIndex(index, true);
		final KrPsdDisplaySnapshot.Stop next = route == null ? null : route.stop(nextIndex);
		final Spec spec = new Spec(route == null ? "" : primaryName(route.name()),
				primaryName(display.stationName()),
				next == null ? "" : primaryName(next.name()),
				route == null ? "" : primaryName(route.destination(index)),
				display.routes().size(), route == null ? 0xFF888888 : 0xFF000000 | route.color());
		final ResourceLocation cached = TEXTURES.get(spec);
		return cached == null ? create(spec) : cached;
	}

	private static String primaryName(String name) {
		return name == null ? "" : name.split("\\|", 2)[0].trim();
	}

	private static ResourceLocation create(Spec spec) {
		final BufferedImage image = new BufferedImage(WIDTH * SCALE, HEIGHT * SCALE, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = image.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		graphics.scale(SCALE, SCALE);
		graphics.setColor(Color.WHITE);
		graphics.fillRect(0, 0, WIDTH, HEIGHT);
		if (spec.count() > 0) {
			graphics.setColor(new Color(spec.color(), true));
			graphics.fillRect(0, HEIGHT - 12, WIDTH, 12);
			graphics.setColor(Color.BLACK);
			drawFit(graphics, spec.routeName(), 18, 28, 360, 27);
			drawFit(graphics, spec.station() + "  →  " + spec.next(), 18, 69, 470, 30);
			drawFit(graphics, spec.destination(), 18, 105, 470, 23);
		}
		graphics.dispose();
		final NativeImage nativeImage = new NativeImage(NativeImage.Format.RGBA, image.getWidth(), image.getHeight(), false);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				final int argb = image.getRGB(x, y);
				nativeImage.setPixelRGBA(x, y, argb & 0xFF00FF00 | (argb & 0x00FF0000) >>> 16 | (argb & 0x000000FF) << 16);
			}
		}
		final ResourceLocation id = new ResourceLocation("hibarirail", "dynamic/basic_psd_route_" + nextId++);
		final DynamicTexture texture = new DynamicTexture(nativeImage);
		texture.setFilter(true, false);
		Minecraft.getInstance().getTextureManager().register(id, texture);
		TEXTURES.put(spec, id);
		if (TEXTURES.size() > MAX_ENTRIES) {
			final Spec oldest = TEXTURES.keySet().iterator().next();
			Minecraft.getInstance().getTextureManager().release(TEXTURES.remove(oldest));
		}
		return id;
	}

	private static void drawFit(Graphics2D graphics, String text, int x, int baseline, int maxWidth, int maxSize) {
		if (text.isBlank()) return;
		int size = maxSize;
		Font font;
		FontMetrics metrics;
		do {
			font = new Font("SansSerif", Font.BOLD, size--);
			graphics.setFont(font);
			metrics = graphics.getFontMetrics();
		} while (metrics.stringWidth(text) > maxWidth && size > 11);
		graphics.drawString(text, x, baseline);
	}

	private record Spec(String routeName, String station, String next, String destination, int count, int color) {
	}
}
