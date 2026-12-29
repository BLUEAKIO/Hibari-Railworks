package dev.hibari.client.render;

import dev.hibari.client.StationCodeDisplay;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import javax.imageio.ImageIO;
import java.util.List;
import java.util.Map;

/** Composes the Tokyu sign layouts from YMTR route data and Hibari station codes. */
final class TokyuPsdTextureCache {
	private static final int PANEL_WIDTH = 384;
	private static final int HEIGHT = 384;
	private static final int DIRECTION_ARROW_SIZE = 165;
	private static final int TRANSFER_TOP = 346;
	private static final int TRANSFER_PITCH = 30; // 25 px square + 5 px gap, at half of the Figma size.
	private static final RoundRectangle2D TRANSFER_FRAME = new RoundRectangle2D.Double(0, 0, 25, 25, 12.5, 12.5);
	private static final RoundRectangle2D TRANSFER_FILL = new RoundRectangle2D.Double(1.5, 1.5, 22, 22, 9.5, 9.5);
	private static final int MAX_ENTRIES = 40;
	private static final Color DARK = new Color(0x3B3C3C);
	private static final AsyncPsdTextureCache<SignSpec> TEXTURES =
			new AsyncPsdTextureCache<>("tokyu_psd_", MAX_ENTRIES, 64, TokyuPsdTextureCache::compose);
	private static BufferedImage arrowImage;
	private static BufferedImage directionArrowImage;
	private static BufferedImage routeDividerImage;
	private static BufferedImage routeBeltImage;
	private static Font medium;
	private static Font sans;
	private static Font heavy;

	private TokyuPsdTextureCache() {
	}

	static void invalidate(boolean keepTextures) {
		TEXTURES.invalidate(keepTextures, () -> {
			arrowImage = null;
			directionArrowImage = null;
			routeDividerImage = null;
			routeBeltImage = null;
			medium = null;
			sans = null;
			heavy = null;
		});
	}

	static ResourceLocation get(SignSpec spec) {
		return TEXTURES.get(spec);
	}

	private static BufferedImage compose(SignSpec spec) {
		final int width = PANEL_WIDTH * Math.max(1, Math.min(8, spec.panels()));
		final BufferedImage image = new BufferedImage(width, HEIGHT, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setColor(DARK);
		g.fillRect(0, 0, width, HEIGHT);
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
			case DIRECTION -> drawDirection(g, spec, width, line);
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
	}

	private static void drawDirection(Graphics2D g, SignSpec s, int width, Color line) {
		// The reference frame includes empty glass. Anchor the group at the arrow end,
		// keeping the artwork at the same pixel density on every span.
		final boolean left = s.leftward();
		// A single glass uses END. Only the tail of an 8n+1 run can have a one-panel direction sign.
		if (width == PANEL_WIDTH) {
			g.translate(0, 108);
			g.scale(0.5, 0.5);
			width *= 2;
		}
		final int inset = 18;
		final int platformInset = 167;
		final int platformWidth = 84;
		final int gap = 16;
		final int badgeSize = 110;
		directionArrow(g, left ? inset : width - inset - DIRECTION_ARROW_SIZE, 134, !left);
		fitInk(g, s.platform(), sans(), 138, left ? platformInset : width - platformInset - platformWidth,
				162, platformWidth, 110);

		// The platform number is independent of Hibari codes. Only a visible line badge takes space.
		int textInset = platformInset + platformWidth + gap;
		if (!s.lineCode().isBlank()) {
			badge(g, s.lineCode(), "", left ? textInset : width - textInset - badgeSize, 162, badgeSize, line);
			textInset += badgeSize + gap;
		}
		final int textWidth = width - textInset - inset;
		final int textX = left ? textInset : inset;
		final String route = (s.routeName().cjk() + "  " + s.routeName().latin()).strip();
		final int routeWidth = text(g, route, sans(), Font.PLAIN, 16,
				textX, 162, textWidth, 23, Color.WHITE, false, !left);
		final int cjkWidth = text(g, s.destination().cjk().isBlank() ? "" : "往" + s.destination().cjk(),
				medium(), Font.PLAIN, 48, textX, 203, textWidth, 57, Color.WHITE, false, !left);
		final int latinWidth = text(g, s.destination().latin().isBlank() ? "" : "To " + s.destination().latin(),
				sans(), Font.PLAIN, 18, textX, 255, textWidth, 31, Color.WHITE, false, !left);
		final int divider = Math.max(330, Math.max(routeWidth, Math.max(cjkWidth, latinWidth)));
		g.setColor(Color.WHITE);
		g.fillRect(left ? textInset : width - textInset - divider, 187, divider, 1);
	}

	private static void drawRoute(Graphics2D g, SignSpec s, int width, Color line) {
		final List<Stop> stops = s.stops();
		if (stops.isEmpty()) return;
		final int totalWidth = Math.max(1, s.routePanels()) * PANEL_WIDTH;
		final float spacing = stops.size() == 1 ? totalWidth : (totalWidth - 140F) / (stops.size() - 1);
		// Each station owns one horizontal slot; scale its entire column when the
		// physical glass run is too short for the route's full station list.
		final double stationScale = Math.min(1, spacing / 56D);
		for (int i = 0; i < stops.size(); i++) {
			final Stop stop = stops.get(i);
			final int displayIndex = s.leftward() ? stops.size() - 1 - i : i;
			final int center = stops.size() == 1 ? totalWidth / 2 : Math.round(70 + displayIndex * spacing);
			final int x = center - s.routeSegmentStart() * PANEL_WIDTH;
			// A transfer group can straddle a texture boundary even when the station is in the next segment.
			final double slot = Math.min(spacing, 2D * Math.min(center, totalWidth - center));
			final double reach = Math.max(40, Math.min(slot, stop.transfers().size() * (double) TRANSFER_PITCH) / 2);
			if (x < -reach || x > width + reach) continue;
			final boolean named = !stop.name().cjk().isBlank() || !stop.name().latin().isBlank();
			final Graphics2D station = (Graphics2D) g.create();
			station.translate(x, 0);
			station.scale(stationScale, 1);
			station.translate(-x, 0);
			if (named && stop.current()) {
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
			if (named) verticalStation(station, stop.name(), x, stop.current() ? 164 : 166);
			badge(station, s.lineCode(), stop.code(), x - 19, 303, 38, line);
			station.dispose();
			if (!stop.transfers().isEmpty()) drawTransfers(g, stop.transfers(), x, slot);
		}
	}

	private static void drawTransfers(Graphics2D g, List<Transfer> transfers, int center, double slot) {
		// Prefer the single Figma row. Wrap only if the remaining height allows larger, square markers.
		final int count = transfers.size();
		int columns = count;
		double scale = Math.min(1, slot / (columns * (double) TRANSFER_PITCH));
		for (int rows = 2; rows <= count; rows++) {
			final double heightScale = (HEIGHT - TRANSFER_TOP) / (rows * (double) TRANSFER_PITCH);
			if (heightScale <= scale) break;
			final int perRow = (count + rows - 1) / rows;
			final double fit = Math.min(heightScale, slot / (perRow * (double) TRANSFER_PITCH));
			if (fit > scale) {
				columns = perRow;
				scale = fit;
			}
		}
		for (int start = 0; start < count; start += columns) {
			final int length = Math.min(columns, count - start);
			final Graphics2D row = (Graphics2D) g.create();
			row.translate(center, TRANSFER_TOP);
			row.scale(scale, scale);
			row.translate(-(length * TRANSFER_PITCH - 5) / 2D, start / columns * TRANSFER_PITCH);
			for (int i = start; i < start + length; i++) {
				final Transfer transfer = transfers.get(i);
				row.setColor(Color.WHITE);
				row.fill(TRANSFER_FRAME);
				row.setColor(new Color(transfer.color()));
				row.fill(TRANSFER_FILL);
				badgeText(row, transfer.code(), 12, 3, 3, 19, 19);
				row.translate(TRANSFER_PITCH, 0);
			}
			row.dispose();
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
		// The frame marks a stop even when neither code is set.
		g.setColor(line);
		g.fillRoundRect(x, y, size, size, size / 5, size / 5);
		g.setColor(Color.WHITE);
		g.setStroke(new java.awt.BasicStroke(size >= 100 ? 5 : 2));
		g.drawRoundRect(x + 2, y + 2, size - 4, size - 4, size / 5, size / 5);
		final StationCodeDisplay code = StationCodeDisplay.parse(lineCode, stationCode);
		if (code.number().isEmpty()) {
			badgeText(g, code.line(), size / 2, x + 5, y + size / 5, size - 10, size * 3 / 5);
		} else {
			final int inset = Math.max(3, size / 10);
			badgeText(g, code.line(), size * 32 / 100, x + inset - 1, y + size / 10 + 2,
					size - 2 * inset, size * 3 / 10);
			badgeText(g, code.number(), size * 52 / 100, x + inset, y + size * 4 / 10,
					size - 2 * inset, size * 5 / 10);
		}
	}

	private static void badgeText(Graphics2D g, String value, int size, int x, int y, int width, int height) {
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
		copy.setColor(Color.WHITE);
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
		final int size = DIRECTION_ARROW_SIZE;
		g.drawImage(directionArrowImage, right ? x + size : x, y, right ? -size : size, size, null);
	}

	private static BufferedImage loadImage(String file) {
		final ResourceLocation path = new ResourceLocation("hibarirail",
				"textures/block/railway/tokyu-railway-platform-door/" + file);
		//? if <1.19 {
		/*
		try (InputStream stream = TEXTURES.resources().getResource(path).getInputStream()) {
		*/
		//? } else {
		try (InputStream stream = TEXTURES.resources().getResource(path).orElseThrow().open()) {
		//? }
			return ImageIO.read(stream);
		} catch (Exception exception) {
			throw new IllegalStateException("Missing Tokyu sign asset " + file, exception);
		}
	}

	private static void text(Graphics2D g, String value, Font base, int weight, int size, int x, int y,
			int width, int height, Color color, boolean centered) {
		text(g, value, base, weight, size, x, y, width, height, color, centered, false);
	}

	private static int text(Graphics2D g, String value, Font base, int weight, int size, int x, int y,
			int width, int height, Color color, boolean centered, boolean right) {
		if (value == null || value.isBlank() || width <= 0) return 0;
		final Font font = base.deriveFont(weight, (float) size)
				.deriveFont(Map.of(TextAttribute.TRACKING, -0.02F));
		g.setFont(font);
		final FontMetrics metrics = g.getFontMetrics(font);
		final int advance = metrics.stringWidth(value);
		final int drawnWidth = Math.min(width, advance);
		final double scale = (double) drawnWidth / Math.max(1, advance);
		final Graphics2D copy = (Graphics2D) g.create();
		copy.translate(x + (centered ? (width - drawnWidth) / 2D : right ? width - drawnWidth : 0),
				y + (height - metrics.getHeight()) / 2);
		copy.scale(scale, 1);
		copy.setFont(font);
		copy.setColor(color);
		copy.drawString(value, 0, metrics.getAscent());
		copy.dispose();
		return drawnWidth;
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
		try (InputStream stream = TEXTURES.resources().getResource(
				//? if <1.19 {
				/*
				new ResourceLocation("hibarirail", path)).getInputStream()) {
				*/
				//? } else {
				new ResourceLocation("hibarirail", path)).orElseThrow().open()) {
				//? }
			return Font.createFont(Font.TRUETYPE_FONT, stream);
		} catch (Exception exception) {
			return new Font(fallback, Font.PLAIN, 20);
		}
	}

	enum Kind { DOOR, ROUTE, DIRECTION, END }
	record TextPair(String cjk, String latin) {
		static final TextPair EMPTY = new TextPair("", "");
	}
	record Transfer(int color, String code) { }
	record Stop(TextPair name, String code, boolean current, List<Transfer> transfers) {
		Stop(TextPair name, String code, boolean current) {
			this(name, code, current, List.of());
		}
		Stop {
			transfers = List.copyOf(transfers);
		}
	}
	record SignSpec(Kind kind, int panels, int routePanels, int routeSegmentStart,
			int lineColor, String lineCode, String stationCode,
			String previousCode, String nextCode, String platform,
			TextPair routeName, TextPair destination, TextPair previous, TextPair current, TextPair next,
			List<Stop> stops, boolean leftward) {
		SignSpec {
			stops = PsdDisplayCache.stops(stops);
		}
	}
}
