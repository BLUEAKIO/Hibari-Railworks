package dev.hibari.client.render;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

final class GuangzhouDoorBadge {
	private GuangzhouDoorBadge() { }

	static BufferedImage compose(String number, int lineColor, Font regular, Font latin, int scale) {
		BufferedImage image = new BufferedImage(56 * scale, 56 * scale, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		try {
			graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			graphics.scale(scale, scale);
			graphics.setColor(new Color(lineColor & 0xFFFFFF));
			graphics.fill(new RoundRectangle2D.Double(0, 0, 56, 56, 8, 8));
			graphics.setColor(Color.WHITE);
			center(graphics, number, regular.deriveFont(25.6F), 5, 21);
			center(graphics, "屏蔽门", regular.deriveFont(16F), 26, 18);
			center(graphics, "Screen Door", latin.deriveFont(9F), 43, 11);
		} finally {
			graphics.dispose();
		}
		return image;
	}

	private static void center(Graphics2D graphics, String value, Font font, int top, int height) {
		var ink = font.createGlyphVector(graphics.getFontRenderContext(), value).getVisualBounds();
		if (ink.isEmpty()) return;
		double scale = Math.min(1, Math.min(50 / ink.getWidth(), height / ink.getHeight()));
		Graphics2D text = (Graphics2D) graphics.create();
		text.translate(28 - ink.getCenterX() * scale, top + height / 2D - ink.getCenterY() * scale);
		text.scale(scale, scale);
		text.setFont(font);
		text.drawString(value, 0, 0);
		text.dispose();
	}
}
