package com.kivotosrailway.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Composes the four Guangzhou sign layouts from current YMTR and KR data. */
final class KrGuangzhouPsdTextureCache {
	// Keep each panel at Figma's native 640 × 640 resolution.
	private static final int PANEL_WIDTH = 640;
	private static final int HEIGHT = 640;
	private static final double DESIGN_SCALE = PANEL_WIDTH / 640D;
	private static final int MAX_ENTRIES = 24;
	private static final long MAX_CACHED_PIXELS = 24L * 4096 * 512;
	private static final Color CURRENT_STATION_RED = new Color(0xB71924);
	private static final Map<SignSpec, ResourceLocation> TEXTURES = new LinkedHashMap<>(32, 0.75F, true);
	private static final Map<NumberSpec, ResourceLocation> NUMBERS = new LinkedHashMap<>(128, 0.75F, true);
	private static Font regular;
	private static int nextId;
	private static long cachedPixels;

	private KrGuangzhouPsdTextureCache() {
	}

	static void invalidate() {
		TEXTURES.values().forEach(Minecraft.getInstance().getTextureManager()::release);
		TEXTURES.clear();
		cachedPixels = 0;
		NUMBERS.values().forEach(Minecraft.getInstance().getTextureManager()::release);
		NUMBERS.clear();
		regular = null;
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
		final ResourceLocation id = new ResourceLocation("hibarirail", "dynamic/guangzhou_psd_" + nextId++);
		final DynamicTexture texture = new DynamicTexture(nativeImage);
		texture.setFilter(true, false);
		Minecraft.getInstance().getTextureManager().register(id, texture);
		TEXTURES.put(spec, id);
		cachedPixels += (long) image.getWidth() * image.getHeight();
		while (TEXTURES.size() > MAX_ENTRIES || cachedPixels > MAX_CACHED_PIXELS) {
			final SignSpec oldest = TEXTURES.keySet().iterator().next();
			Minecraft.getInstance().getTextureManager().release(TEXTURES.remove(oldest));
			cachedPixels -= (long) Math.max(1, Math.min(8, oldest.panels())) * PANEL_WIDTH * HEIGHT;
		}
		return id;
	}

	static ResourceLocation getDoorNumber(String number, int lineColor) {
		final NumberSpec spec = new NumberSpec(number, lineColor);
		final ResourceLocation cached = NUMBERS.get(spec);
		if (cached != null) return cached;
		final BufferedImage image = new BufferedImage(70, 72, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.scale(DESIGN_SCALE, DESIGN_SCALE);
		g.translate(-742.5, -518);
		drawDoorNumber(g, number, new Color(lineColor & 0xFFFFFF));
		g.dispose();
		final NativeImage nativeImage = new NativeImage(NativeImage.Format.RGBA, image.getWidth(), image.getHeight(), false);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				final int argb = image.getRGB(x, y);
				nativeImage.setPixelRGBA(x, y,
						argb & 0xFF00FF00 | (argb & 0x00FF0000) >>> 16 | (argb & 0x000000FF) << 16);
			}
		}
		final ResourceLocation id = new ResourceLocation("hibarirail", "dynamic/guangzhou_door_number_" + nextId++);
		final DynamicTexture texture = new DynamicTexture(nativeImage);
		texture.setFilter(true, false);
		Minecraft.getInstance().getTextureManager().register(id, texture);
		NUMBERS.put(spec, id);
		if (NUMBERS.size() > 128) {
			final NumberSpec oldest = NUMBERS.keySet().iterator().next();
			Minecraft.getInstance().getTextureManager().release(NUMBERS.remove(oldest));
		}
		return id;
	}

	private static BufferedImage compose(SignSpec s) {
		final int panels = Math.max(1, Math.min(8, s.panels()));
		final BufferedImage image = new BufferedImage(PANEL_WIDTH * panels, HEIGHT, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.scale(DESIGN_SCALE, DESIGN_SCALE);
		final int width = panels * 640;
		final Color line = new Color(s.lineColor() & 0xFFFFFF);
		// The block model already supplies the panel surface; this texture only adds the sign graphics.
		g.setColor(Color.BLACK);
		g.fill(new Rectangle2D.Double(0, 231.5, width, 5));
		g.setColor(line);
		g.fillRect(0, 602, width, 38);
		switch (s.kind()) {
			case DOOR -> drawDoor(g, s, line);
			case ROUTE -> drawRoute(g, s, width, line);
			case TERMINAL -> drawTerminal(g, s);
			case BLANK -> { /* Only the Figma divider and route-color strip. */ }
		}
		g.dispose();
		return image;
	}

	private static void drawDoor(Graphics2D g, SignSpec s, Color line) {
		final boolean left = s.leftward();
		// Java2D's fit() positions glyph ink; Figma's y=305 positions the text line box.
		fit(g, s.current().cjk(), regular().deriveFont(113F), Color.BLACK, 414, 320, 452, 113, Align.CENTER);
		fit(g, s.current().latin(), latin(48), Color.BLACK, 414, 433, 452, 59, Align.CENTER);
		drawPlatformBadge(g, s.platform(), left ? 1113 : 84, line);
		drawStationBadge(g, s.lineCode(), s.stationCode(), left ? 903 : 306, 381.5, 71, 36, line);
		if (!s.next().cjk().isBlank() || !s.next().latin().isBlank()) {
			final double labelX = left ? 58.5 : 982;
			final double nameX = left ? 188 : 1111.5;
			fit(g, "下站", regular().deriveFont(42F), Color.BLACK, labelX, 361, 84, 45, Align.CENTER);
			fit(g, "Next", latin(20), Color.BLACK, labelX, 407, 84, 25, Align.CENTER);
			fit(g, s.next().cjk(), regular().deriveFont(42F), Color.BLACK, nameX, 361, 110, 45, Align.LEFT);
			fit(g, s.next().latin(), latin(20), Color.BLACK, nameX, 407, 110, 25, Align.LEFT);
			drawArrow(g, left ? 317 : 915, 380, 48, 39, !left);
		}
		g.setColor(s.lampOn() ? new Color(0xFF8000) : new Color(0x702500));
		g.fill(new Ellipse2D.Double(594, 545, 92, 45));
	}

	private static void drawPlatformBadge(Graphics2D g, String platform, double x, Color line) {
		if (platform == null || platform.isBlank()) return;
		g.setColor(line);
		g.fill(new Ellipse2D.Double(x, 358, 83, 83));
		fit(g, platform, regular().deriveFont(50F), Color.WHITE, x + 5, 352, 73, 60, Align.CENTER);
		fit(g, "站台", regular().deriveFont(16F), Color.WHITE, x + 13, 405, 57, 19, Align.CENTER);
		fit(g, "Platform", latin(12), Color.WHITE, x + 11, 422, 61, 14, Align.CENTER);
	}

	private static void drawDoorNumber(Graphics2D g, String number, Color line) {
		g.setColor(line);
		g.fill(new RoundRectangle2D.Double(742.5, 520, 70, 70, 5, 5));
		fit(g, number, regular().deriveFont(32F), Color.WHITE, 746.5, 518, 62, 38, Align.CENTER);
		fit(g, "屏蔽门", regular().deriveFont(20F), Color.WHITE, 746.5, 553, 62, 24, Align.CENTER);
		fit(g, "Screen Door", latin(11), Color.WHITE, 746.5, 576, 62, 13, Align.CENTER);
	}

	private static void drawRoute(Graphics2D g, SignSpec s, int localWidth, Color line) {
		final int totalWidth = Math.max(1, s.routePanels()) * 640;
		final int offset = s.routeSegmentStart() * 640;
		g.setColor(line);
		g.fill(new Rectangle2D.Double(77 - offset, 424, Math.max(0, totalWidth - 235), 6));
		final List<Stop> stops = s.stops();
		final double spacing = stops.size() < 2 ? 0 : (totalWidth - 235D) / (stops.size() - 1);
		final double scaleX = stops.size() < 2 ? 1 : Math.min(1, spacing / 76D);
		for (int i = 0; i < stops.size(); i++) {
			final int displayIndex = s.leftward() ? stops.size() - i - 1 : i;
			final double center = stops.size() == 1 ? totalWidth / 2D
					: stops.size() == 3 && totalWidth == 1920 && displayIndex == 1 ? 875
					: 77 + displayIndex * spacing;
			final double x = center - offset;
			if (x < -250 || x > localWidth + 250) continue;
			final Graphics2D station = (Graphics2D) g.create();
			station.translate(x, 0);
			station.scale(scaleX, 1);
			station.translate(-x, 0);
			drawRouteStop(station, stops.get(i), s.lineCode(), x, line);
			station.dispose();
		}
		drawDirection(g, s.destination(), s.leftward(), totalWidth / 2D - offset);
		drawRouteLabel(g, s, totalWidth - 119 - offset, line);
	}

	private static void drawRouteStop(Graphics2D g, Stop stop, String lineCode, double x, Color line) {
		final Graphics2D name = (Graphics2D) g.create();
		name.translate(x - 24, 375);
		name.rotate(-Math.PI / 4);
		final Color nameColor = stop.current() ? CURRENT_STATION_RED : Color.BLACK;
		fit(name, stop.name().cjk(), regular().deriveFont(20F), nameColor, 0, 0, 170, 27, Align.LEFT);
		fit(name, stop.name().latin(), latin(12), nameColor, 0, 27, 170, 18, Align.LEFT);
		name.dispose();
		if (lineCode.isBlank() && stop.code().isBlank()) {
			g.setColor(line);
			g.fill(new Ellipse2D.Double(x - 5, 422, 10, 10));
		} else {
			drawStationBadge(g, lineCode, stop.code(), x - 24, 414, 48, 25, line);
		}
		if (stop.transfer() != null) {
			g.setColor(new Color(stop.transfer().color() & 0xFFFFFF));
			g.fill(new Rectangle2D.Double(x - 3, 439, 6, 13));
			drawTransfer(g, stop.transfer(), x - 28, 455);
		}
	}

	private static void drawTransfer(Graphics2D g, Transfer transfer, double x, double y) {
		final Color transferColor = new Color(transfer.color() & 0xFFFFFF);
		g.setColor(transferColor);
		g.fill(new RoundRectangle2D.Double(x, y, 56, 31, 5, 5));
		fit(g, transfer.code(), regular().deriveFont(24F), Color.WHITE, x + 2, y, 29, 30, Align.CENTER);
		fit(g, "号线", regular().deriveFont(12F), Color.WHITE, x + 30, y + 1, 25, 15, Align.CENTER);
		fit(g, "Line " + transfer.code(), latin(8), Color.WHITE, x + 29, y + 16, 26, 12, Align.CENTER);
	}

	private static void drawDirection(Graphics2D g, TextPair destination, boolean leftward, double center) {
		if (destination.cjk().isBlank() && destination.latin().isBlank()) return;
		final double textX = leftward ? center - 86 : center - 170;
		final double arrowX = leftward ? center - 170 : center + 55;
		fit(g, destination.cjk() + (destination.cjk().endsWith("方向") ? "" : "方向"),
				regular().deriveFont(33F), Color.BLACK, textX, 537, 220, 42, Align.LEFT);
		if (!destination.latin().isBlank())
			fit(g, "Towards " + destination.latin(), latin(17), Color.BLACK, textX, 578, 220, 21, Align.LEFT);
		drawArrow(g, arrowX, 547, 67, 53, !leftward);
	}

	private static void drawRouteLabel(Graphics2D g, SignSpec s, double x, Color line) {
		if (s.lineCode().isBlank() && s.routeName().cjk().isBlank() && s.routeName().latin().isBlank()) return;
		g.setColor(line);
		g.fill(new RoundRectangle2D.Double(x, 404, 84, 45, 7, 7));
		if (s.lineCode().isBlank()) {
			fit(g, s.routeName().cjk(), regular().deriveFont(20F), Color.WHITE, x + 3, 406, 78, 23, Align.CENTER);
			fit(g, s.routeName().latin(), latin(11), Color.WHITE, x + 3, 429, 78, 17, Align.CENTER);
		} else {
			fit(g, s.lineCode(), regular().deriveFont(36F), Color.WHITE, x + 3, 407, 41, 32, Align.CENTER);
			String lineName = s.routeName().cjk();
			if (lineName.startsWith(s.lineCode())) lineName = lineName.substring(s.lineCode().length()).trim();
			if (lineName.isBlank()) lineName = "号线";
			fit(g, lineName, regular().deriveFont(16F), Color.WHITE, x + 46, 407, 37, 21, Align.CENTER);
			fit(g, s.routeName().latin().isBlank() ? "Line " + s.lineCode() : s.routeName().latin(),
					latin(11), Color.WHITE, x + 46, 427, 37, 17, Align.CENTER);
		}
	}

	private static void drawTerminal(Graphics2D g, SignSpec s) {
		final double center = Math.max(1, s.routePanels()) * 320D - s.routeSegmentStart() * 640D;
		final Font tracked = regular().deriveFont(110F).deriveFont(Map.of(TextAttribute.TRACKING, 0.32F));
		fit(g, "终点站", tracked, Color.BLACK, center - 250, 317, 500, 125, Align.CENTER);
		fit(g, "Terminal", latin(46), Color.BLACK, center - 220, 434, 440, 60, Align.CENTER);
		g.setColor(Color.BLACK);
		g.fill(new Rectangle2D.Double(center - 405, 467.5, 203, 10));
		g.fill(new Rectangle2D.Double(center + 202, 467.5, 203, 10));
	}

	private static void drawStationBadge(Graphics2D g, String lineCode, String stationCode,
			double x, double y, double width, double height, Color line) {
		if (lineCode.isBlank() && stationCode.isBlank()) return;
		final double arc = height;
		g.setColor(Color.WHITE);
		g.fill(new RoundRectangle2D.Double(x, y, width, height, arc, arc));
		g.setColor(line);
		g.setStroke(new BasicStroke(width > 50 ? 3F : 2F));
		g.draw(new RoundRectangle2D.Double(x + 1, y + 1, width - 2, height - 2, arc, arc));
		g.fill(new Rectangle2D.Double(x + width / 2 - 1, y + 2, 2, height - 4));
		fit(g, lineCode, regular().deriveFont((float) (height * 0.67)), Color.BLACK,
				x + 2, y + 2, width / 2 - 4, height - 4, Align.CENTER);
		fit(g, stationCode, regular().deriveFont((float) (height * 0.67)), Color.BLACK,
				x + width / 2 + 2, y + 2, width / 2 - 4, height - 4, Align.CENTER);
	}

	private static void drawArrow(Graphics2D g, double x, double y, double width, double height, boolean right) {
		// Figma's filled door/direction arrow paths, mirrored for the left variant.
		final boolean large = height > 40;
		final double shoulder = large ? 25.709 : 18.064;
		final double outer = large ? 39.8496 : 27.314;
		final double inner = large ? 48.683 : 35.568;
		final double shaftTop = large ? 21.9231 : 16;
		final double shaftBottom = large ? 31.0769 : 23;
		final Path2D.Double arrow = new Path2D.Double();
		arrow.moveTo(shoulder, height);
		arrow.lineTo(outer, height);
		arrow.lineTo(width, height / 2);
		arrow.lineTo(outer, 0);
		arrow.lineTo(shoulder, 0);
		arrow.lineTo(inner, shaftTop);
		arrow.lineTo(0, shaftTop);
		arrow.lineTo(0, shaftBottom);
		arrow.lineTo(inner, shaftBottom);
		arrow.closePath();
		final Graphics2D icon = (Graphics2D) g.create();
		icon.translate(right ? x : x + width, y);
		if (!right) icon.scale(-1, 1);
		icon.setColor(Color.BLACK);
		icon.fill(arrow);
		icon.dispose();
	}

	private static void fit(Graphics2D g, String value, Font font, Color color,
			double x, double y, double width, double height, Align align) {
		if (value == null || value.isBlank() || width <= 0 || height <= 0) return;
		final Rectangle2D ink = font.createGlyphVector(g.getFontRenderContext(), value).getVisualBounds();
		if (ink.isEmpty()) return;
		final double scale = Math.min(1, Math.min(width / ink.getWidth(), height / ink.getHeight()));
		final double offset = align == Align.CENTER ? (width - ink.getWidth() * scale) / 2
				: align == Align.RIGHT ? width - ink.getWidth() * scale : 0;
		final Graphics2D text = (Graphics2D) g.create();
		text.translate(x + offset - ink.getX() * scale,
				y + (height - ink.getHeight() * scale) / 2 - ink.getY() * scale);
		text.scale(scale, scale);
		text.setFont(font);
		text.setColor(color);
		text.drawString(value, 0, 0);
		text.dispose();
	}

	private static Font regular() {
		if (regular == null) regular = load("font/noto_sans_sc_regular.ttf");
		return regular;
	}

	private static Font latin(float size) {
		return new Font("Helvetica", Font.PLAIN, Math.round(size));
	}

	private static Font load(String path) {
		try (InputStream stream = Minecraft.getInstance().getResourceManager().getResource(
				new ResourceLocation("hibarirail", path)).orElseThrow().open()) {
			return Font.createFont(Font.TRUETYPE_FONT, stream);
		} catch (Exception exception) {
			return new Font(Font.SANS_SERIF, Font.PLAIN, 20);
		}
	}

	private enum Align { LEFT, CENTER, RIGHT }

	enum Kind { DOOR, ROUTE, TERMINAL, BLANK }

	record TextPair(String cjk, String latin) {
		static final TextPair EMPTY = new TextPair("", "");
	}

	record Transfer(String code, int color) { }
	record NumberSpec(String number, int lineColor) { }

	record Stop(TextPair name, String code, boolean current, Transfer transfer) { }

	record SignSpec(Kind kind, int panels, int routePanels, int routeSegmentStart,
			int lineColor, String lineCode, String stationCode, String platform,
			TextPair routeName, TextPair destination, TextPair current, TextPair next,
			List<Stop> stops, boolean leftward, boolean lampOn) {
		SignSpec {
			stops = List.copyOf(stops);
		}
	}
}
