package com.kivotosrailway.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.GlyphVector;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Live text composed over the local, text-free Lanzhou Figma cover artwork. */
final class KrLanzhouPsdSignTextureCache {
	private static final int WIDTH = 768;
	static final int HEIGHT = 384;
	// The 768 px artwork spans two blocks, matching Tokyu's 768 texels per block.
	private static final int SCALE = KrPsdTextureQuality.scale(WIDTH, 2);
	private static final int MAX_ENTRIES = 48;
	private static final Color LINE_BLUE = new Color(0x758EB8);
	private static final Color MARKER_RED = new Color(0xC92100);
	private static final Map<SignSpec, ResourceLocation> TEXTURES = new LinkedHashMap<>(48, 0.75F, true);
	private static BufferedImage base;
	private static BufferedImage arrow;
	private static Font scRegular;
	private static Font scMedium;
	private static int nextTextureId;

	private KrLanzhouPsdSignTextureCache() {
	}

	static void invalidate() {
		TEXTURES.values().forEach(Minecraft.getInstance().getTextureManager()::release);
		TEXTURES.clear();
		base = null;
		arrow = null;
		scRegular = null;
		scMedium = null;
	}

	static ResourceLocation get(SignSpec spec) {
		final ResourceLocation cached = TEXTURES.get(spec);
		if (cached != null) return cached;
		final BufferedImage image = compose(spec);
		final NativeImage nativeImage = new NativeImage(NativeImage.Format.RGBA, image.getWidth(), image.getHeight(), false);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				final int argb = image.getRGB(x, y);
				nativeImage.setPixelRGBA(x, y, argb & 0xFF00FF00 | (argb & 0x00FF0000) >>> 16 | (argb & 0x000000FF) << 16);
			}
		}
		final ResourceLocation id = resource("dynamic/lanzhou_psd_sign_" + nextTextureId++);
		final DynamicTexture texture = new DynamicTexture(nativeImage);
		texture.setFilter(true, false);
		Minecraft.getInstance().getTextureManager().register(id, texture);
		TEXTURES.put(spec, id);
		if (TEXTURES.size() > MAX_ENTRIES) {
			final SignSpec oldest = TEXTURES.keySet().iterator().next();
			Minecraft.getInstance().getTextureManager().release(TEXTURES.remove(oldest));
		}
		return id;
	}

	private static BufferedImage compose(SignSpec spec) {
		final BufferedImage image = new BufferedImage(WIDTH * SCALE, HEIGHT * SCALE, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.scale(SCALE, SCALE);
		g.drawImage(base(), 0, 0, WIDTH, HEIGHT, null);
		g.setColor(LINE_BLUE);
		g.fillRect(0, 368, WIDTH, 16);
		g.setColor(MARKER_RED);
		g.fillRect(359, 327, 50, 21);
		if (spec.nextMode()) drawNext(g, spec);
		else drawCurrent(g, spec);
		g.dispose();
		return image;
	}

	private static void drawCurrent(Graphics2D g, SignSpec spec) {
		if (!spec.lineNumber().isBlank()) {
			drawLineBadge(g, spec.lineNumber(), 62);
			drawLineBadge(g, spec.lineNumber(), 599);
		}
		drawText(g, spec.current().cjk(), scRegular(), 32, 170, 207, 420, 43, Align.CENTER, Color.BLACK);
		final String latin = spec.current().latin();
		final int split = latin.indexOf('(');
		if (split > 0) {
			drawText(g, latin.substring(0, split).trim(), scRegular(), 22, 170, 250, 420, 28, Align.CENTER, Color.BLACK);
			drawText(g, latin.substring(split).trim(), scRegular(), 22, 170, 278, 420, 28, Align.CENTER, Color.BLACK);
		} else {
			drawText(g, latin, scRegular(), 22, 170, 250, 420, 54, Align.CENTER, Color.BLACK);
		}
	}

	private static void drawLineBadge(Graphics2D g, String number, int x) {
		g.setColor(LINE_BLUE);
		g.fillRect(x, 234, 37, 55);
		drawText(g, number, scRegular(), 48, x + 2, 234, 33, 55, Align.CENTER, Color.WHITE);
		drawText(g, "号线", scRegular(), 32, x + 41, 231, 71, 42, Align.LEFT, Color.BLACK);
		drawText(g, "Line " + number, scRegular(), 24, x + 41, 264, 95, 31, Align.LEFT, Color.BLACK);
	}

	private static void drawNext(Graphics2D g, SignSpec spec) {
		g.drawImage(arrow(), 88, 235, 96, 49, null);
		final String destinationCjk = spec.destination().cjk();
		final String heading = destinationCjk.isBlank() ? "" : destinationCjk.startsWith("开往") ? destinationCjk :
				destinationCjk.startsWith("往") ? "开" + destinationCjk : "开往" + destinationCjk;
		drawText(g, heading, scRegular(), 50, 218, 203, 292, 63, Align.LEFT, Color.BLACK);
		drawText(g, spec.destination().latin().isBlank() ? "" : "To " +
				spec.destination().latin().replaceFirst("(?i)^To\\s+", "").toUpperCase(Locale.ROOT),
				scRegular(), 32, 218, 267, 292, 40, Align.LEFT, Color.BLACK);
		if (!spec.next().equals(TextPair.EMPTY)) {
			drawText(g, "下一站", scMedium(), 20, 558, 235, 120, 24, Align.LEFT, Color.BLACK);
			drawText(g, "Next Station", scRegular(), 10, 558, 257, 119, 13, Align.LEFT, Color.BLACK);
			drawText(g, spec.next().cjk(), scMedium(), 20, 558, 272, 146, 24, Align.LEFT, Color.BLACK);
			drawText(g, spec.next().latin(), scRegular(), 10, 558, 294, 146, 13, Align.LEFT, Color.BLACK);
		} else {
			drawText(g, "终点站", scMedium(), 20, 558, 245, 120, 24, Align.LEFT, Color.BLACK);
			drawText(g, "Terminal", scRegular(), 10, 558, 267, 119, 13, Align.LEFT, Color.BLACK);
		}
	}

	private static void drawText(Graphics2D g, String text, Font baseFont, float fontSize,
			float x, float y, float maxWidth, float maxHeight, Align align, Color color) {
		if (text == null || text.isBlank()) return;
		final GlyphVector glyphs = baseFont.deriveFont(fontSize).createGlyphVector(g.getFontRenderContext(), text);
		final Rectangle2D bounds = glyphs.getVisualBounds();
		if (bounds.isEmpty()) return;
		final double scale = Math.min(1, Math.min(maxWidth / bounds.getWidth(), maxHeight / bounds.getHeight()));
		final double drawnWidth = bounds.getWidth() * scale;
		final double drawnHeight = bounds.getHeight() * scale;
		final double drawX = align == Align.CENTER ? x + (maxWidth - drawnWidth) / 2 : x;
		final Graphics2D layer = (Graphics2D) g.create();
		layer.translate(drawX, y + (maxHeight - drawnHeight) / 2);
		layer.scale(scale, scale);
		layer.setColor(color);
		layer.drawGlyphVector(glyphs, (float) -bounds.getX(), (float) -bounds.getY());
		layer.dispose();
	}

	private static BufferedImage base() {
		if (base == null) base = loadImage("textures/block/railway/lanzhou-railway-platform-door/empty.png");
		return base;
	}

	private static BufferedImage arrow() {
		if (arrow == null) {
			// The arrow is copied at its exact Figma coordinates from the local export.
			arrow = loadImage("textures/block/railway/lanzhou-railway-platform-door/next.png")
					.getSubimage(88 * SCALE, 235 * SCALE, 96 * SCALE, 49 * SCALE);
		}
		return arrow;
	}

	private static BufferedImage loadImage(String path) {
		try (InputStream input = Minecraft.getInstance().getResourceManager().getResource(resource(path)).orElseThrow().open()) {
			final BufferedImage image = ImageIO.read(input);
			if (image == null) throw new IllegalStateException("Not a PNG: " + path);
			return image;
		} catch (Exception exception) {
			throw new IllegalStateException("Missing Lanzhou cover asset: " + path, exception);
		}
	}

	private static Font scRegular() {
		if (scRegular == null) scRegular = loadFont("font/noto_sans_sc_regular.ttf");
		return scRegular;
	}

	private static Font scMedium() {
		if (scMedium == null) scMedium = loadFont("font/noto_sans_sc_medium.ttf");
		return scMedium;
	}

	private static Font loadFont(String path) {
		try (InputStream input = Minecraft.getInstance().getResourceManager().getResource(resource(path)).orElseThrow().open()) {
			return Font.createFont(Font.TRUETYPE_FONT, input);
		} catch (Exception exception) {
			return new Font(Font.SANS_SERIF, Font.PLAIN, 32);
		}
	}

	private static ResourceLocation resource(String path) {
		return new ResourceLocation("hibarirail", path);
	}

	private enum Align {LEFT, CENTER}

	record TextPair(String cjk, String latin) {
		static final TextPair EMPTY = new TextPair("", "");
	}

	record SignSpec(boolean nextMode, TextPair current, TextPair destination, TextPair next, String lineNumber) {
	}
}
