package com.kivotosrailway.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.GlyphVector;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Generates the complete Lanzhou glass route map from YMTR station and route data. */
final class KrLanzhouPsdRouteTextureCache {
	private static final int BLOCK_WIDTH = 384;
	private static final int HEIGHT = 384;
	private static final int SCALE = KrPsdTextureQuality.scale(BLOCK_WIDTH, 1);
	private static final int PIXEL_HEIGHT = HEIGHT * SCALE;
	private static final int MAX_PIXEL_WIDTH = KrPsdTextureQuality.MAX_TEXTURE_WIDTH;
	private static final int MAX_ENTRIES = 8;
	private static final Color PAST_BLUE = new Color(0x758EB8);
	private static final Color AHEAD_BROWN = new Color(0x503C32);
	private static final Color CURRENT_BLUE = new Color(0x586F92);
	private static final Map<RouteSpec, ResourceLocation> TEXTURES = new LinkedHashMap<>(8, 0.75F, true);
	private static BufferedImage base;
	private static Font font;
	private static int nextTextureId;

	private KrLanzhouPsdRouteTextureCache() {
	}

	static void invalidate() {
		TEXTURES.values().forEach(Minecraft.getInstance().getTextureManager()::release);
		TEXTURES.clear();
		base = null;
		font = null;
	}

	static ResourceLocation get(RouteSpec spec) {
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
		final ResourceLocation id = new ResourceLocation("hibarirail", "dynamic/lanzhou_psd_route_" + nextTextureId++);
		final DynamicTexture texture = new DynamicTexture(nativeImage);
		texture.setFilter(true, false);
		Minecraft.getInstance().getTextureManager().register(id, texture);
		TEXTURES.put(spec, id);
		if (TEXTURES.size() > MAX_ENTRIES) {
			final RouteSpec oldest = TEXTURES.keySet().iterator().next();
			Minecraft.getInstance().getTextureManager().release(TEXTURES.remove(oldest));
		}
		return id;
	}

	static BufferedImage compose(RouteSpec spec) {
		final int width = BLOCK_WIDTH * Math.max(1, spec.panelCount());
		final int pixelWidth = Math.min(MAX_PIXEL_WIDTH, width * SCALE);
		final BufferedImage image = new BufferedImage(pixelWidth, PIXEL_HEIGHT, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.scale((double) pixelWidth / width, SCALE);
		g.drawImage(base(), 0, 0, width, HEIGHT, null);
		g.setColor(PAST_BLUE);
		g.fillRect(0, 368, width, 16);
		if (!spec.stops().isEmpty()) drawRoute(g, spec, width);
		g.dispose();
		return image;
	}

	private static void drawRoute(Graphics2D g, RouteSpec spec, int width) {
		final List<Stop> stops = new ArrayList<>(spec.stops());
		if (spec.flip()) Collections.reverse(stops);
		final int count = stops.size();
		final float barLeft = Math.min(170, width * 0.22F);
		final float barRight = width - Math.min(235, width * 0.30F);
		final float firstX = count == 1 ? width / 2F : barLeft + Math.min(70, (barRight - barLeft) * 0.20F);
		final float lastX = count == 1 ? firstX : barRight;
		final float spacing = count == 1 ? 72 : (lastX - firstX) / (count - 1);
		final float scale = Math.min(1, Math.max(0.001F, spacing / 72F));
		final float trackLeft = count == 1 ? firstX - 40 : firstX - Math.min(70, spacing);
		final float trackRight = count == 1 ? firstX + 40 : lastX;
		int currentIndex = 0;
		for (int i = 0; i < count; i++) {
			if (stops.get(i).current()) {
				currentIndex = i;
				break;
			}
		}
		final float currentX = firstX + currentIndex * spacing;
		final float split = currentX - 8 * scale;
		if (spec.flip()) {
			drawTrack(g, trackLeft, Math.min(trackRight, split), AHEAD_BROWN, true);
			drawTrack(g, Math.max(trackLeft, split), trackRight, PAST_BLUE, false);
		} else {
			drawTrack(g, trackLeft, Math.min(trackRight, split), PAST_BLUE, true);
			drawTrack(g, Math.max(trackLeft, split), trackRight, AHEAD_BROWN, false);
		}
		for (int i = 0; i < count; i++) {
			final Stop stop = stops.get(i);
			final float x = firstX + i * spacing;
			drawNotch(g, x, scale);
			drawStationMarker(g, x, stop.current(), scale);
			drawStationName(g, stop.name(), x, scale);
			if (!stop.transfers().isEmpty()) drawTransfers(g, stop.transfers(), x, spacing, scale);
		}
	}

	private static void drawTrack(Graphics2D g, float left, float right, Color color, boolean leftCap) {
		if (right <= left) return;
		final Path2D path = new Path2D.Float();
		path.moveTo(leftCap ? left + Math.min(17, (right - left) / 3) : left, 279);
		path.lineTo(right, 279);
		path.lineTo(right, 296);
		path.lineTo(left, 296);
		path.closePath();
		g.setColor(color);
		g.fill(path);
	}

	private static void drawNotch(Graphics2D g, float x, float scale) {
		final Path2D notch = new Path2D.Float();
		notch.moveTo(x - 10 * scale, 279);
		notch.lineTo(x - 4 * scale, 279);
		notch.lineTo(x - 13 * scale, 297);
		notch.lineTo(x - 19 * scale, 297);
		notch.closePath();
		g.setColor(Color.WHITE);
		g.fill(notch);
	}

	private static void drawStationMarker(Graphics2D g, float x, boolean current, float scale) {
		final Graphics2D marker = (Graphics2D) g.create();
		marker.translate(x, 269);
		marker.scale(scale, scale);
		final Color color = current ? CURRENT_BLUE : new Color(0x756A60);
		marker.setStroke(new BasicStroke(1.3F));
		for (int arm = 0; arm < 4; arm++) {
			final double angle = Math.PI * arm / 2;
			final double cx = Math.cos(angle) * 4.2;
			final double cy = Math.sin(angle) * 4.2;
			final Ellipse2D petal = new Ellipse2D.Double(cx - 4.4, cy - 4.4, 8.8, 8.8);
			marker.setColor(current ? color : Color.WHITE);
			marker.fill(petal);
			marker.setColor(color);
			marker.draw(petal);
		}
		marker.setColor(current ? color : Color.WHITE);
		marker.fill(new Ellipse2D.Double(-3, -3, 6, 6));
		marker.dispose();
	}

	private static void drawStationName(Graphics2D g, KrLanzhouPsdSignTextureCache.TextPair name,
			float x, float scale) {
		final Graphics2D label = (Graphics2D) g.create();
		label.translate(x - 14 * scale, 259);
		label.scale(scale, scale);
		label.rotate(-Math.PI / 4);
		drawText(label, name.cjk(), 13, 0, -39, 116, 21, Color.BLACK);
		drawText(label, name.latin(), 8.5F, 0, -18, 119, 15, Color.BLACK);
		label.dispose();
	}

	private static void drawTransfers(Graphics2D g, List<Transfer> transfers, float x,
			float spacing, float stationScale) {
		final float scale = Math.min(stationScale, Math.max(0.001F, spacing / (26F * transfers.size())));
		final float badgeSpacing = 25 * scale;
		final float firstBadgeX = x - (transfers.size() - 1) * badgeSpacing / 2 - 30 * scale;
		g.setColor(new Color(transfers.get(0).color() | 0xFF000000, true));
		g.setStroke(new BasicStroke(Math.max(0.7F, 5 * scale)));
		g.drawLine(Math.round(x - 3 * scale), 291, Math.round(firstBadgeX), Math.round(315 - 5 * scale));
		for (int i = 0; i < transfers.size(); i++) {
			final Transfer transfer = transfers.get(i);
			final float badgeX = firstBadgeX + i * badgeSpacing;
			g.setColor(new Color(transfer.color() | 0xFF000000, true));
			g.fill(new Ellipse2D.Float(badgeX - 11 * scale, 315 - 11 * scale, 22 * scale, 22 * scale));
			if (transfer.numbered()) {
				final Graphics2D badge = (Graphics2D) g.create();
				badge.translate(badgeX - 8 * scale, 307);
				badge.scale(scale, scale);
				drawText(badge, transfer.label(), 17, 0, 0, 16, 18,
						KrSignTextContrast.on(new Color(transfer.color() & 0xFFFFFF)));
				badge.dispose();
			}
			final String chinese = transfer.numbered() ? "换乘" + transfer.label() + "号线" : "换乘" + transfer.label();
			final String english = transfer.numbered() ? "Transfer to Line " + transfer.label() : "Transfer to " + transfer.label();
			final Graphics2D label = (Graphics2D) g.create();
			label.translate(badgeX - 45 * scale, 358);
			label.scale(scale, scale);
			label.rotate(-Math.PI / 4);
			drawText(label, chinese, 7, 0, -13, 48, 11, Color.BLACK);
			drawText(label, english, 5, 0, -2, 52, 8, Color.BLACK);
			label.dispose();
		}
	}

	private static void drawText(Graphics2D g, String text, float size, float x, float y,
			float maxWidth, float maxHeight, Color color) {
		if (text == null || text.isBlank()) return;
		final GlyphVector glyphs = font().deriveFont(size).createGlyphVector(g.getFontRenderContext(), text);
		final Rectangle2D bounds = glyphs.getVisualBounds();
		if (bounds.isEmpty()) return;
		final double scale = Math.min(1, Math.min(maxWidth / bounds.getWidth(), maxHeight / bounds.getHeight()));
		final Graphics2D layer = (Graphics2D) g.create();
		layer.translate(x, y + (maxHeight - bounds.getHeight() * scale) / 2);
		layer.scale(scale, scale);
		layer.setColor(color);
		layer.drawGlyphVector(glyphs, (float) -bounds.getX(), (float) -bounds.getY());
		layer.dispose();
	}

	private static BufferedImage base() {
		if (base == null) {
			try (InputStream input = Minecraft.getInstance().getResourceManager().getResource(
					new ResourceLocation("hibarirail", "textures/block/railway/lanzhou-railway-platform-door/empty.png"))
					.orElseThrow().open()) {
				base = ImageIO.read(input);
			} catch (Exception exception) {
				throw new IllegalStateException("Missing Lanzhou glass cover base", exception);
			}
		}
		return base;
	}

	private static Font font() {
		if (font == null) {
			try (InputStream input = Minecraft.getInstance().getResourceManager().getResource(
					new ResourceLocation("hibarirail", "font/noto_sans_sc_regular.ttf"))
					.orElseThrow().open()) {
				font = Font.createFont(Font.TRUETYPE_FONT, input);
			} catch (Exception exception) {
				font = new Font(Font.SANS_SERIF, Font.PLAIN, 16);
			}
		}
		return font;
	}

	record Transfer(String label, int color, boolean numbered) {
	}

	record Stop(KrLanzhouPsdSignTextureCache.TextPair name, boolean current, List<Transfer> transfers) {
		Stop {
			transfers = List.copyOf(transfers);
		}
	}

	record RouteSpec(List<Stop> stops, boolean flip, int panelCount) {
		RouteSpec {
			stops = List.copyOf(stops);
		}
	}
}
