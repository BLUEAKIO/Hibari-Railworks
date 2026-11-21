package com.kivotosrailway.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import javax.imageio.ImageIO;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Composes the Tokyu sign layouts from YMTR route data and KR station codes. */
final class KrTokyuPsdTextureCache {
	private static final int PANEL_WIDTH = 384;
	static final int HEIGHT = 384;
	private static final int SCALE = KrPsdTextureQuality.scale(PANEL_WIDTH, 1);
	private static final int MAX_PIXEL_WIDTH = KrPsdTextureQuality.MAX_TEXTURE_WIDTH;
	private static final int MAX_ENTRIES = 12;
	private static final Map<SignSpec, ResourceLocation> TEXTURES = new LinkedHashMap<>(MAX_ENTRIES, 0.75F, true);
	private static BufferedImage arrowImage;
	private static BufferedImage directionArrowImage;
	private static BufferedImage routeDividerImage;
	private static BufferedImage routeBeltImage;
	private static Font medium;
	private static Font sans;
	private static Font heavy;
	private static int nextId;

	private KrTokyuPsdTextureCache() {
	}

	static void invalidate() {
		TEXTURES.values().forEach(Minecraft.getInstance().getTextureManager()::release);
		TEXTURES.clear();
		arrowImage = null;
		directionArrowImage = null;
		routeDividerImage = null;
		routeBeltImage = null;
		medium = null;
		sans = null;
		heavy = null;
	}

	static ResourceLocation get(SignSpec spec) {
		final ResourceLocation cached = TEXTURES.get(spec);
		if (cached != null) return cached;
		final BufferedImage image = compose(spec);
		final NativeImage nativeImage = new NativeImage(NativeImage.Format.RGBA, image.getWidth(), image.getHeight(), false);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				final int argb = image.getRGB(x, y);
				final int abgr = argb & 0xFF00FF00 | (argb & 0x00FF0000) >>> 16 | (argb & 0x000000FF) << 16;
				nativeImage.setPixelRGBA(x, y, abgr);
			}
		}
		final ResourceLocation id = new ResourceLocation("hibarirail", "dynamic/tokyu_psd_" + nextId++);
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
		final int width = PANEL_WIDTH * Math.max(1, Math.min(8, spec.panels()));
		final int pixelWidth = Math.min(MAX_PIXEL_WIDTH, width * SCALE);
		final BufferedImage image = new BufferedImage(pixelWidth, HEIGHT * SCALE, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		g.scale((double) pixelWidth / width, SCALE);
		// The cover model already owns the dark face; leave untouched pixels transparent.
		final Color line = new Color(spec.lineColor() & 0xFFFFFF);
		if (spec.kind() == Kind.ROUTE) {
			drawRouteBands(g, width, line);
		} else {
			g.setColor(Color.BLACK);
			g.fill(new Rectangle2D.Double(0,
					spec.kind() == Kind.DIRECTION && spec.leftward() ? 128.5 : 125.5, width, 5));
			g.setColor(line);
			g.fill(new Rectangle2D.Double(0, 306.5, width, 30));
			g.setColor(Color.WHITE);
			g.fill(new Rectangle2D.Double(0, 306.5, width, 3.931));
		}
		switch (spec.kind()) {
			case DOOR -> drawDoor(g, spec, width, line);
			case ROUTE -> drawRoute(g, spec, width, line);
			case DIRECTION -> {
				final Graphics2D content = (Graphics2D) g.create();
				content.scale(width / 1152D, 1);
				drawDirection(content, spec, line);
				content.dispose();
			}
			case END -> { /* Blank Tokyu cover for end panels and color-strip-only glass. */ }
		}
		g.dispose();
		return image;
	}

	private static void drawRouteBands(Graphics2D g, int width, Color line) {
		if (routeDividerImage == null) routeDividerImage = loadImage("tokyu_route_divider.png");
		if (routeBeltImage == null) routeBeltImage = loadImage("tokyu_route_belt.png");
		// The SVG's divider and belt begin on half-pixel coordinates at this scale.
		g.drawImage(routeDividerImage, new AffineTransform(
				width / (double) routeDividerImage.getWidth(), 0, 0,
				5D / routeDividerImage.getHeight(), 0, 125.5), null);
		g.setColor(line);
		g.fill(new Rectangle2D.Double(0, 306.5, width, 30));
		final BufferedImage beltEdge = routeBeltImage.getSubimage(0, 0, routeBeltImage.getWidth(), 8);
		g.drawImage(beltEdge, new AffineTransform(
				width / (double) beltEdge.getWidth(), 0, 0, 0.5, 0, 306.5), null);
	}

	private static void drawDoor(Graphics2D g, SignSpec s, int width, Color line) {
		final Graphics2D content = (Graphics2D) g.create();
		content.scale(width / 768D, 1);
		final TextPair leftStation = s.leftward() ? s.next() : s.previous();
		final TextPair rightStation = s.leftward() ? s.previous() : s.next();
		final String leftCode = s.leftward() ? s.nextCode() : s.previousCode();
		final String rightCode = s.leftward() ? s.previousCode() : s.nextCode();
		station(content, leftStation, 0);
		station(content, rightStation, 558);
		textTracked(content, s.current().cjk(), medium(), 64, 0, 160, 768, 87, 19.2F);
		text(content, s.current().latin(), sans(), Font.PLAIN, 32, 267, 236, 233, 47, Color.WHITE, true);
		badge(content, s.lineCode(), s.stationCode(), 347, 284, 75, line);
		if (!leftStation.cjk().isBlank() || !leftStation.latin().isBlank()) {
			badge(content, s.lineCode(), leftCode, 80, 297, 50, line);
			if (s.leftward()) arrow(content, 160, 340, false, 40);
		}
		if (!rightStation.cjk().isBlank() || !rightStation.latin().isBlank()) {
			badge(content, s.lineCode(), rightCode, 638, 297, 50, line);
			if (!s.leftward()) arrow(content, 568, 340, true, 40);
		}
		content.dispose();
		g.setColor(s.lampOn() ? new Color(0xFF8000) : new Color(0x702500));
		g.fillRect(width / 2 - 25, 371, 50, 13);
	}

	private static void drawDirection(Graphics2D g, SignSpec s, Color line) {
		final boolean left = s.leftward();
		final int arrowX = left ? 18 : 969;
		final int platformX = left ? 167 : 901;
		final int badgeX = left ? 267 : 775;
		final int textX = left ? 393 : 428;
		final int routeX = left ? textX : textX + 174;
		directionArrow(g, arrowX, 134, !left);
		fitInk(g, s.platform(), sans(), 138, platformX, 162, 85, 110);
		badge(g, s.lineCode(), "", badgeX, 162, 110, line);
		text(g, s.routeName().cjk() + "  " + s.routeName().latin(), sans(), Font.PLAIN, 16, routeX, 162, 156, 23, Color.WHITE, false, !left);
		g.setColor(Color.WHITE);
		g.fillRect(textX, 187, 330, 1);
		text(g, s.destination().cjk().isBlank() ? "" : "往" + s.destination().cjk(), medium(), Font.PLAIN, 48, textX, 203, 330, 57, Color.WHITE, false, !left);
		text(g, s.destination().latin().isBlank() ? "" : "To " + s.destination().latin(), sans(), Font.PLAIN, 18, textX, 255, 330, 31, Color.WHITE, false, !left);
	}

	private static void drawRoute(Graphics2D g, SignSpec s, int width, Color line) {
		final List<Stop> stops = s.stops();
		if (stops.isEmpty()) return;
		final int totalWidth = Math.max(1, s.routePanels()) * PANEL_WIDTH;
		final float spacing = stops.size() == 1 ? 0 : (totalWidth - 140F) / (stops.size() - 1);
		// Each station owns one horizontal slot; scale its entire column when the
		// physical glass run is too short for the route's full station list.
		final double stationScale = Math.min(1, spacing / 56D);
		for (int i = 0; i < stops.size(); i++) {
			final Stop stop = stops.get(i);
			final int displayIndex = s.leftward() ? stops.size() - 1 - i : i;
			final int x = Math.round((stops.size() == 1 ? totalWidth / 2F : 70 + displayIndex * spacing)
					- s.routeSegmentStart() * PANEL_WIDTH);
			if (x < -40 || x > width + 40) continue;
			if (stop.name().cjk().isBlank() && stop.name().latin().isBlank()) continue;
			final Graphics2D station = (Graphics2D) g.create();
			station.translate(x, 0);
			station.scale(stationScale, 1);
			station.translate(-x, 0);
			if (stop.current()) {
				final int glyphCount = stop.name().cjk().codePointCount(0, stop.name().cjk().length());
				final int chineseHeight = glyphCount == 0 ? 0 : glyphCount * Math.min(21, 126 / glyphCount);
				final Rectangle2D latinInk = sans().deriveFont(10F)
						.createGlyphVector(station.getFontRenderContext(), stop.name().latin()).getVisualBounds();
				final int latinHeight = (int) Math.ceil(Math.min(126, latinInk.getWidth()) * 0.95);
				final int boxHeight = Math.max(chineseHeight, latinHeight) + 14;
				final int boxTop = 298 - boxHeight;
				station.setColor(Color.RED);
				station.fillRoundRect(x - 20, boxTop, 40, boxHeight, 5, 5);
				station.setColor(Color.WHITE);
				station.setStroke(new java.awt.BasicStroke(1));
				station.drawRoundRect(x - 20, boxTop, 40, boxHeight, 5, 5);
			}
			verticalStation(station, stop.name(), x, stop.current() ? 164 : 166);
			badge(station, s.lineCode(), stop.code(), x - 19, 303, 38, line);
			station.dispose();
		}
	}

	private static void station(Graphics2D g, TextPair name, int x) {
		text(g, name.cjk(), sans(), Font.PLAIN, 24, x, 248, 210, 30, Color.WHITE, true);
		text(g, name.latin(), sans(), Font.PLAIN, 16, x, 273, 210, 23, Color.WHITE, true);
	}

	private static void verticalStation(Graphics2D g, TextPair name, int x, int top) {
		final int[] glyphs = name.cjk().codePoints().toArray();
		final int step = glyphs.length == 0 ? 20 : Math.min(21, 126 / glyphs.length);
		final int chineseTop = top + 126 - glyphs.length * step;
		for (int i = 0; i < glyphs.length; i++)
			routeText(g, new String(Character.toChars(glyphs[i])), medium(), 20,
					x - 3, chineseTop + i * step, 21, step, true, 1);
		final Graphics2D vertical = (Graphics2D) g.create();
		vertical.translate(x - 17.5, top);
		vertical.rotate(Math.PI / 2);
		// Match the slightly tighter Latin advance in the outlined SVG reference.
		routeText(vertical, name.latin(), sans(), 10, 0, -12, 126, 12, false, 0.95);
		vertical.dispose();
	}

	/** Align the visible ink rather than the font's ascent/descent padding. */
	private static void routeText(Graphics2D g, String value, Font base, int size,
			int x, int y, int width, int height, boolean centered, double advanceScale) {
		if (value == null || value.isBlank()) return;
		final Font font = base.deriveFont((float) size);
		final Rectangle2D ink = font.createGlyphVector(g.getFontRenderContext(), value).getVisualBounds();
		if (ink.isEmpty()) return;
		final double scaleX = Math.min(1, width / ink.getWidth()) * advanceScale;
		final double scaleY = Math.min(1, height / ink.getHeight());
		final Graphics2D copy = (Graphics2D) g.create();
		copy.translate(x + (centered ? (width - ink.getWidth() * scaleX) / 2
				: width - ink.getWidth() * scaleX) - ink.getX() * scaleX,
				y + (height - ink.getHeight() * scaleY) / 2 - ink.getY() * scaleY);
		copy.scale(scaleX, scaleY);
		copy.setFont(font);
		copy.setColor(Color.WHITE);
		copy.drawString(value, 0, 0);
		copy.dispose();
	}

	private static void badge(Graphics2D g, String lineCode, String stationCode, int x, int y, int size, Color line) {
		if (lineCode.isBlank() && stationCode.isBlank()) return;
		final Color lettering = KrSignTextContrast.on(line);
		g.setColor(line);
		g.fillRoundRect(x, y, size, size, size / 5, size / 5);
		g.setColor(Color.WHITE);
		g.setStroke(new java.awt.BasicStroke(size >= 100 ? 5 : 2));
		g.drawRoundRect(x + 2, y + 2, size - 4, size - 4, size / 5, size / 5);
		if (stationCode.isBlank()) {
			badgeText(g, lineCode, size / 2, x + 5, y + size / 5, size - 10, size * 3 / 5, lettering);
		} else {
			final int inset = Math.max(3, size / 10);
			badgeText(g, lineCode, size * 32 / 100, x + inset - 1, y + size / 10 + 2,
					size - 2 * inset, size * 3 / 10, lettering);
			badgeText(g, stationCode, size * 52 / 100, x + inset, y + size * 4 / 10,
					size - 2 * inset, size * 5 / 10, lettering);
		}
	}

	private static void badgeText(Graphics2D g, String value, int size, int x, int y, int width, int height, Color color) {
		if (value == null || value.isBlank()) return;
		final Font font = heavy().deriveFont((float) size);
		final Rectangle2D ink = font.createGlyphVector(g.getFontRenderContext(), value).getVisualBounds();
		if (ink.isEmpty()) return;
		final double scale = Math.min(1, Math.min(width / ink.getWidth(), height / ink.getHeight()));
		final Graphics2D copy = (Graphics2D) g.create();
		copy.translate(x + (width - ink.getWidth() * scale) / 2 - ink.getX() * scale,
				y + (height - ink.getHeight() * scale) / 2 - ink.getY() * scale);
		copy.scale(scale, scale);
		copy.setFont(font);
		copy.setColor(color);
		copy.drawString(value, 0, 0);
		copy.dispose();
	}

	/** Fit the configured platform label without distorting its aspect ratio. */
	private static void fitInk(Graphics2D g, String value, Font base, int size,
			int x, int y, int width, int height) {
		if (value == null || value.isBlank()) return;
		final Font font = base.deriveFont((float) size);
		final Rectangle2D ink = font.createGlyphVector(g.getFontRenderContext(), value).getVisualBounds();
		if (ink.isEmpty()) return;
		final double scale = Math.min(1, Math.min(width / ink.getWidth(), height / ink.getHeight()));
		final Graphics2D copy = (Graphics2D) g.create();
		copy.translate(x + (width - ink.getWidth() * scale) / 2 - ink.getX() * scale,
				y + (height - ink.getHeight() * scale) / 2 - ink.getY() * scale);
		copy.scale(scale, scale);
		copy.setFont(font);
		copy.setColor(Color.WHITE);
		copy.drawString(value, 0, 0);
		copy.dispose();
	}

	private static void arrow(Graphics2D g, int x, int y, boolean right, int size) {
		if (arrowImage == null) {
			arrowImage = loadImage("tokyu_arrow_left.png");
		}
		if (right) g.drawImage(arrowImage, x + size, y, -size, size, null);
		else g.drawImage(arrowImage, x, y, size, size, null);
	}

	private static void directionArrow(Graphics2D g, int x, int y, boolean right) {
		if (directionArrowImage == null) directionArrowImage = loadImage("tokyu_direction_arrow.png");
		if (right) g.drawImage(directionArrowImage, x + 165, y, -165, 165, null);
		else g.drawImage(directionArrowImage, x, y, 165, 165, null);
	}

	private static BufferedImage loadImage(String file) {
		final ResourceLocation path = new ResourceLocation("hibarirail",
				"textures/block/railway/tokyu-railway-platform-door/" + file);
		try (InputStream stream = Minecraft.getInstance().getResourceManager().getResource(path).orElseThrow().open()) {
			return ImageIO.read(stream);
		} catch (Exception exception) {
			throw new IllegalStateException("Missing Tokyu sign asset " + file, exception);
		}
	}

	private static void text(Graphics2D g, String value, Font base, int weight, int size, int x, int y,
			int width, int height, Color color, boolean centered) {
		text(g, value, base, weight, size, x, y, width, height, color, centered, false);
	}

	private static void text(Graphics2D g, String value, Font base, int weight, int size, int x, int y,
			int width, int height, Color color, boolean centered, boolean right) {
		if (value == null || value.isBlank() || width <= 0) return;
		final Font font = base.deriveFont(weight, (float) size)
				.deriveFont(Map.of(TextAttribute.TRACKING, -0.02F));
		g.setFont(font);
		final FontMetrics metrics = g.getFontMetrics(font);
		final double scale = Math.min(1, (double) width / Math.max(1, metrics.stringWidth(value)));
		final Graphics2D copy = (Graphics2D) g.create();
		copy.translate(x + (centered ? (width - metrics.stringWidth(value) * scale) / 2
				: right ? width - metrics.stringWidth(value) * scale : 0),
				y + (height - metrics.getHeight()) / 2);
		copy.scale(scale, 1);
		copy.setFont(font);
		copy.setColor(color);
		copy.drawString(value, 0, metrics.getAscent());
		copy.dispose();
	}

	private static void textTracked(Graphics2D g, String value, Font base, int size, int x, int y,
			int width, int height, float tracking) {
		if (value == null || value.isBlank()) return;
		final Font font = base.deriveFont((float) size);
		final int[] glyphs = value.codePoints().toArray();
		g.setFont(font);
		final FontMetrics metrics = g.getFontMetrics(font);
		float advance = Math.max(0, glyphs.length - 1) * tracking;
		for (int glyph : glyphs) advance += metrics.stringWidth(new String(Character.toChars(glyph)));
		final double scale = Math.min(1, width / Math.max(1D, advance));
		final Graphics2D copy = (Graphics2D) g.create();
		copy.translate(x + (width - advance * scale) / 2, y + (height - metrics.getHeight()) / 2);
		copy.scale(scale, 1);
		copy.setColor(Color.WHITE);
		copy.setFont(font);
		float cursor = 0;
		for (int glyph : glyphs) {
			final String letter = new String(Character.toChars(glyph));
			copy.drawString(letter, cursor, metrics.getAscent());
			cursor += metrics.stringWidth(letter) + tracking;
		}
		copy.dispose();
	}

	private static Font medium() {
		if (medium == null) medium = load("font/source_han_sans_cn_medium.otf", Font.SANS_SERIF);
		return medium;
	}

	private static Font sans() {
		if (sans == null) sans = load("font/source_han_sans_cn_regular.otf", Font.SANS_SERIF);
		return sans;
	}

	private static Font heavy() {
		if (heavy == null) heavy = load("font/source_han_sans_cn_heavy.otf", Font.SANS_SERIF);
		return heavy;
	}

	private static Font load(String path, String fallback) {
		try (InputStream stream = Minecraft.getInstance().getResourceManager().getResource(
				new ResourceLocation("hibarirail", path)).orElseThrow().open()) {
			return Font.createFont(Font.TRUETYPE_FONT, stream);
		} catch (Exception exception) {
			return new Font(fallback, Font.PLAIN, 20);
		}
	}

	enum Kind { DOOR, ROUTE, DIRECTION, END }
	record TextPair(String cjk, String latin) {
		static final TextPair EMPTY = new TextPair("", "");
	}
	record Stop(TextPair name, String code, boolean current) {
	}
	record SignSpec(Kind kind, int panels, int routePanels, int routeSegmentStart,
			int lineColor, String lineCode, String stationCode,
			String previousCode, String nextCode, String platform,
			TextPair routeName, TextPair destination, TextPair previous, TextPair current, TextPair next,
			List<Stop> stops, boolean leftward, boolean lampOn) {
		SignSpec {
			stops = List.copyOf(stops);
		}
	}
}
