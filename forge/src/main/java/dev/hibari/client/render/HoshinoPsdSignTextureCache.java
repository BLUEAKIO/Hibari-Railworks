package dev.hibari.client.render;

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

/** Composes a whole Hoshino cover face so its background, glyphs and badges share one depth plane. */
final class HoshinoPsdSignTextureCache {

	private static final String NOTO_SANS_SC_BLACK = "font/noto_sans_sc_black.ttf";
	private static final String NOTO_SANS_SC_MEDIUM = "font/noto_sans_sc_medium.ttf";
	private static final String NOTO_SANS_SC_REGULAR = "font/noto_sans_sc_regular.ttf";
	private static final String NOTO_SANS_BOLD = "font/noto_sans_bold.ttf";
	private static final String ARROW = "textures/block/railway/hoshino-railway-platform-door/hoshino_psd_sign_arrow.png";
	private static final String UPPER_BADGE = "textures/block/railway/hoshino-railway-platform-door/hoshino_psd_sign_upper_badge.png";
	private static final int SCALE = 2;
	private static final int HEIGHT = 256;
	private static final int MAX_ENTRIES = 32;
	private static final AsyncPsdTextureCache<SignSpec> TEXTURES =
			new AsyncPsdTextureCache<>("hoshino_sign_", MAX_ENTRIES, 48, HoshinoPsdSignTextureCache::compose);
	private static Font notoSansScBlack;
	private static Font notoSansScMedium;
	private static Font notoSansScRegular;
	private static Font notoSansBold;
	private static BufferedImage arrow;
	private static BufferedImage upperBadge;

	private HoshinoPsdSignTextureCache() {
	}

	static void invalidate(boolean keepTextures) {
		TEXTURES.invalidate(keepTextures, () -> {
			notoSansScBlack = null;
			notoSansScMedium = null;
			notoSansScRegular = null;
			notoSansBold = null;
			arrow = null;
			upperBadge = null;
		});
	}

	static ResourceLocation get(SignSpec spec) {
		return TEXTURES.get(spec);
	}

	private static BufferedImage compose(SignSpec spec) {
		final int width = spec.door() ? 512 : 256;
		final BufferedImage image = new BufferedImage(width * SCALE, HEIGHT * SCALE, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = image.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		graphics.scale(SCALE, SCALE);

		final Color lineColor = new Color(spec.lineColor() & 0xFFFFFF);
		if (spec.door()) {
			graphics.setColor(Color.WHITE);
			graphics.fillRect(0, 0, width, HEIGHT);
		}
		graphics.setColor(lineColor);
		graphics.fillRect(0, 240, width, 16);
		if (spec.door()) {
			drawDoor(graphics, spec, lineColor);
		}
		graphics.dispose();
		return image;
	}

	private static void drawDoor(Graphics2D graphics, SignSpec spec, Color lineColor) {
		final boolean leftward = spec.leftward();
		final Color upperTextColor = Color.WHITE;
		graphics.setColor(lineColor);
		graphics.fillRect(0, 0, 512, 128);

		// Figma: upper badge x=431/29, y=38, 52x52; only its number uses Noto Sans.
		graphics.drawImage(icon(UPPER_BADGE), leftward ? 29 : 431, 38, 52, 52, null);
		drawText(graphics, spec.platformCode(), notoSansBold(), 36,
				leftward ? 33 : 435, 49, 44, 30, Alignment.CENTER, lineColor);
		final TextPair destination = spec.destination();
		final String destinationCjk = destination.cjk().isEmpty() ? "" :
				(destination.cjk().startsWith("往") ? destination.cjk() : "往" + destination.cjk());
		drawText(graphics, destinationCjk, notoSansScBlack(), 40,
				leftward ? 101 : 10, 28, 401, 48, leftward ? Alignment.LEFT : Alignment.RIGHT, upperTextColor);
		drawText(graphics, destination.latin().isEmpty() ? "" : "To " + destination.latin(),
				notoSansScRegular(), 20,
				leftward ? 101 : 10, 76, 401, 24, leftward ? Alignment.LEFT : Alignment.RIGHT, upperTextColor);

		// All three station labels grow to their measured width. Only reduce their
		// widths together if the physical 512 px sign cannot hold their full names.
		final TextPair left = leftward ? spec.next() : spec.previous();
		final TextPair right = leftward ? spec.previous() : spec.next();
		final TextPair leftSecondary = leftward ? spec.secondaryNext() : spec.secondaryPrevious();
		final TextPair rightSecondary = leftward ? spec.secondaryPrevious() : spec.secondaryNext();
		// The fork-to-left layout starts directly after the 20 px arrows (Figma x=37).
		final float leftX = leftward && !spec.secondaryNext().equals(TextPair.EMPTY) ? 37 :
				leftward && spec.hasNext() ? 47.5F : 10;
		final float rightEdge = !leftward && spec.hasNext() ? 474.5F : 502;
		final float groupGap = 8;
		final float leftNatural = Math.max(Math.max(stationWidth(graphics, left), stationWidth(graphics, leftSecondary)),
				leftward && !leftSecondary.equals(TextPair.EMPTY) ? Math.max(
						branchDestinationWidth(graphics, spec.nextDestination()),
						branchDestinationWidth(graphics, spec.secondaryNextDestination())) : 0);
		final float rightNatural = Math.max(Math.max(stationWidth(graphics, right), stationWidth(graphics, rightSecondary)),
				!leftward && !rightSecondary.equals(TextPair.EMPTY) ? Math.max(
						branchDestinationWidth(graphics, spec.nextDestination()),
						branchDestinationWidth(graphics, spec.secondaryNextDestination())) : 0);
		final float currentNatural = Math.max(
				textWidth(graphics, spec.current().cjk(), notoSansScMedium(), 36),
				textWidth(graphics, spec.current().latin(), notoSansScRegular(), 18));
		final float availableText = rightEdge - leftX - 2 * groupGap;
		final float totalNatural = leftNatural + currentNatural + rightNatural;
		final float fit = totalNatural > availableText ? availableText / totalNatural : 1;
		final float leftWidth = leftNatural * fit;
		final float rightWidth = rightNatural * fit;
		final float currentWidth = currentNatural * fit;
		final float currentMinX = leftX + leftWidth + groupGap;
		final float currentMaxX = rightEdge - rightWidth - groupGap - currentWidth;
		final float currentX = Math.max(currentMinX, Math.min((512 - currentWidth) / 2, currentMaxX));
		if (leftSecondary.equals(TextPair.EMPTY)) {
			drawSmallStation(graphics, left, leftX, 172, leftWidth, Alignment.LEFT,
					leftward ? Color.BLACK : Color.GRAY);
		} else {
			drawForkStations(graphics, left, leftSecondary, leftward,
					spec.nextDestination(), spec.secondaryNextDestination(),
					leftX, leftWidth, Alignment.LEFT);
		}
		if (rightSecondary.equals(TextPair.EMPTY)) {
			drawSmallStation(graphics, right, rightEdge - rightWidth, 172, rightWidth, Alignment.RIGHT,
					leftward ? Color.GRAY : Color.BLACK);
		} else {
			drawForkStations(graphics, right, rightSecondary, !leftward,
					spec.nextDestination(), spec.secondaryNextDestination(),
					rightEdge - rightWidth, rightWidth, Alignment.RIGHT);
		}
		drawText(graphics, spec.current().cjk(), notoSansScMedium(), 36,
				currentX, 153, currentWidth, 43, Alignment.CENTER, Color.BLACK);
		drawText(graphics, spec.current().latin(), notoSansScRegular(), 18,
				currentX, 197, currentWidth, 22, Alignment.CENTER, Color.BLACK);

		if (spec.hasNext()) {
			final BufferedImage arrowImage = icon(ARROW);
			final boolean forkAhead = !spec.secondaryNext().equals(TextPair.EMPTY);
			if (leftward) {
				if (forkAhead) {
					drawArrow(graphics, arrowImage, 30, 155, true);
					drawArrow(graphics, arrowImage, 30, 207, true);
				} else {
					drawArrow(graphics, arrowImage, 30, 179, true);
				}
			} else {
				if (forkAhead) {
					drawArrow(graphics, arrowImage, 482, 155, false);
					drawArrow(graphics, arrowImage, 482, 207, false);
				} else {
					drawArrow(graphics, arrowImage, 482, 179, false);
				}
			}
		}
	}

	private static void drawForkStations(Graphics2D graphics, TextPair first, TextPair second,
			boolean ahead, TextPair firstDestination, TextPair secondDestination,
			float x, float width, Alignment alignment) {
		if (ahead) {
			drawBranchDestination(graphics, firstDestination, x, 133, width, alignment);
			drawSmallStation(graphics, first, x, 149, width, alignment, Color.BLACK);
			drawBranchDestination(graphics, secondDestination, x, 185, width, alignment);
			drawSmallStation(graphics, second, x, 201, width, alignment, Color.BLACK);
		} else {
			drawSmallStation(graphics, first, x, 145, width, alignment, Color.GRAY);
			drawSmallStation(graphics, second, x, 189, width, alignment, Color.GRAY);
		}
	}

	private static void drawBranchDestination(Graphics2D graphics, TextPair destination,
			float x, float y, float width, Alignment alignment) {
		final String cjk = destination.cjk().isEmpty() ? "" :
				(destination.cjk().startsWith("往") ? destination.cjk() : "往" + destination.cjk());
		final String latin = destination.latin().isEmpty() ? "" : "To " + destination.latin();
		final float latinNatural = textWidth(graphics, latin, notoSansScRegular(), 9);
		final float cjkNatural = textWidth(graphics, cjk, notoSansScMedium(), 12);
		final float gap = latinNatural > 0 && cjkNatural > 0 ? 3 : 0;
		final float natural = latinNatural + gap + cjkNatural;
		if (natural <= 0) return;
		final float fit = Math.min(1, width / natural);
		final float latinWidth = latinNatural * fit;
		final float cjkWidth = cjkNatural * fit;
		final float drawnWidth = natural * fit;
		final float startX = alignment == Alignment.RIGHT ? x + width - drawnWidth : x;
		if (alignment == Alignment.LEFT) {
			// Figma's leftward fork reads “往南江 To Nanjiang”, not the
			// rightward fork's English-first order.
			drawText(graphics, cjk, notoSansScMedium(), 12 * fit,
					startX, y, cjkWidth, 14, Alignment.LEFT, Color.GRAY);
			drawText(graphics, latin, notoSansScRegular(), 9 * fit,
					startX + cjkWidth + gap * fit, y + 3, latinWidth, 11, Alignment.LEFT, Color.GRAY);
		} else {
			drawText(graphics, latin, notoSansScRegular(), 9 * fit,
					startX, y + 3, latinWidth, 11, Alignment.LEFT, Color.GRAY);
			drawText(graphics, cjk, notoSansScMedium(), 12 * fit,
					startX + latinWidth + gap * fit, y, cjkWidth, 14, Alignment.LEFT, Color.GRAY);
		}
	}

	private static float branchDestinationWidth(Graphics2D graphics, TextPair destination) {
		final String cjk = destination.cjk().isEmpty() ? "" :
				(destination.cjk().startsWith("往") ? destination.cjk() : "往" + destination.cjk());
		final String latin = destination.latin().isEmpty() ? "" : "To " + destination.latin();
		return textWidth(graphics, latin, notoSansScRegular(), 9) +
				textWidth(graphics, cjk, notoSansScMedium(), 12) + 3;
	}

	private static void drawArrow(Graphics2D graphics, BufferedImage arrowImage, int x, int y, boolean leftward) {
		if (leftward) {
			graphics.drawImage(arrowImage, x, y, x - 20, y + 20,
					0, 0, arrowImage.getWidth(), arrowImage.getHeight(), null);
		} else {
			graphics.drawImage(arrowImage, x, y, 20, 20, null);
		}
	}

	private static void drawSmallStation(Graphics2D graphics, TextPair station,
			float x, float y, float width, Alignment alignment, Color color) {
		drawText(graphics, station.cjk(), notoSansScMedium(), 18,
				x, y, width, 22, alignment, color);
		drawText(graphics, station.latin(), notoSansScRegular(), 9,
				x, y + 23, width, 11, alignment, color);
	}

	private static float stationWidth(Graphics2D graphics, TextPair station) {
		return Math.max(textWidth(graphics, station.cjk(), notoSansScMedium(), 18),
				textWidth(graphics, station.latin(), notoSansScRegular(), 9));
	}

	private static float textWidth(Graphics2D graphics, String text, Font base, float size) {
		if (text == null || text.isBlank()) {
			return 0;
		}
		return (float) base.deriveFont(size).createGlyphVector(graphics.getFontRenderContext(), text)
				.getVisualBounds().getWidth();
	}

	private static void drawText(Graphics2D graphics, String text, Font base, float size,
			float x, float y, float maxWidth, float maxHeight, Alignment alignment, Color color) {
		if (text == null || text.isBlank()) {
			return;
		}
		final Font font = base.deriveFont(size);
		final GlyphVector glyphs = font.createGlyphVector(graphics.getFontRenderContext(), text);
		final Rectangle2D bounds = glyphs.getVisualBounds();
		if (bounds.isEmpty()) {
			return;
		}
		final double scale = Math.min(1, Math.min(maxWidth / bounds.getWidth(), maxHeight / bounds.getHeight()));
		final double drawnWidth = bounds.getWidth() * scale;
		final double drawnHeight = bounds.getHeight() * scale;
		final double drawX = alignment == Alignment.RIGHT ? x + maxWidth - drawnWidth :
				alignment == Alignment.CENTER ? x + (maxWidth - drawnWidth) / 2 : x;
		final Graphics2D layer = (Graphics2D) graphics.create();
		layer.translate(drawX, y + (maxHeight - drawnHeight) / 2);
		layer.scale(scale, scale);
		layer.setColor(color);
		layer.drawGlyphVector(glyphs, (float) -bounds.getX(), (float) -bounds.getY());
		layer.dispose();
	}

	private static BufferedImage icon(String path) {
		if (path.equals(ARROW) && arrow != null) return arrow;
		if (path.equals(UPPER_BADGE) && upperBadge != null) return upperBadge;
		//? if <1.19 {
		/*
		try (InputStream input = TEXTURES.resources().getResource(resource(path)).getInputStream()) {
		*/
		//? } else {
		try (InputStream input = TEXTURES.resources().getResource(resource(path)).orElseThrow().open()) {
		//? }
			final BufferedImage image = ImageIO.read(input);
			if (image == null) throw new IllegalStateException("Not a PNG: " + path);
			if (path.equals(ARROW)) arrow = image;
			if (path.equals(UPPER_BADGE)) upperBadge = image;
			return image;
		} catch (Exception exception) {
			throw new IllegalStateException("Missing Hoshino sign asset: " + path, exception);
		}
	}

	private static Font notoSansScBlack() {
		if (notoSansScBlack == null) notoSansScBlack = loadFont(NOTO_SANS_SC_BLACK, true);
		return notoSansScBlack;
	}

	private static Font notoSansScMedium() {
		if (notoSansScMedium == null) notoSansScMedium = loadFont(NOTO_SANS_SC_MEDIUM, false);
		return notoSansScMedium;
	}

	private static Font notoSansScRegular() {
		if (notoSansScRegular == null) notoSansScRegular = loadFont(NOTO_SANS_SC_REGULAR, false);
		return notoSansScRegular;
	}

	private static Font notoSansBold() {
		if (notoSansBold == null) notoSansBold = loadFont(NOTO_SANS_BOLD, true);
		return notoSansBold;
	}

	private static Font loadFont(String path, boolean fallbackBold) {
		//? if <1.19 {
		/*
		try (InputStream input = TEXTURES.resources().getResource(resource(path)).getInputStream()) {
		*/
		//? } else {
		try (InputStream input = TEXTURES.resources().getResource(resource(path)).orElseThrow().open()) {
		//? }
			return Font.createFont(Font.TRUETYPE_FONT, input);
		} catch (Exception exception) {
			return new Font(Font.SANS_SERIF, fallbackBold ? Font.BOLD : Font.PLAIN, 40);
		}
	}

	private static ResourceLocation resource(String path) {
		return new ResourceLocation("hibarirail", path);
	}

	private enum Alignment {LEFT, CENTER, RIGHT}

	record TextPair(String cjk, String latin) {
		static final TextPair EMPTY = new TextPair("", "");
	}

	record SignSpec(boolean door, int lineColor, String platformCode, boolean leftward, boolean hasNext,
			TextPair destination, TextPair previous, TextPair current, TextPair next,
			TextPair secondaryPrevious, TextPair secondaryNext, TextPair nextDestination, TextPair secondaryNextDestination) {
	}
}
