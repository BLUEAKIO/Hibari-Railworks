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
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** A legible manual-mode fallback when the original single-route artwork cannot contain every service. */
final class KrPsdMultiServiceTextureCache {
	private static final int MAX_ENTRIES = 12;
	private static final Map<Spec, ResourceLocation> TEXTURES = new LinkedHashMap<>(MAX_ENTRIES, 0.75F, true);
	private static int nextId;

	private KrPsdMultiServiceTextureCache() {
	}

	static void invalidate() {
		TEXTURES.values().forEach(Minecraft.getInstance().getTextureManager()::release);
		TEXTURES.clear();
	}

	/** The supplied dimensions are the source artwork dimensions of this physical door face. */
	static ResourceLocation get(KrPsdDisplayStyle style, KrPsdDisplaySnapshot display, int width, int height) {
		final var config = display.config();
		final List<Row> rows = display.routes().stream().map(route -> {
			final var meta = config.meta(route.id());
			if (!meta.enabled()) return null;
			final int boarding = route.boardingIndex();
			final int next = route.nextIndex(boarding, true);
			if (boarding < 0 || next < 0) return null;
			final List<String> remaining = new java.util.ArrayList<>();
			for (int i = next; i >= 0; i = route.nextIndex(i, true)) {
				final var stop = route.stop(i);
				if (stop != null) remaining.add(firstName(stop.name()));
			}
			final String name = route.serviceName();
			return new Row(route.id(), name.isBlank() ? firstName(route.name()) : name,
					firstName(meta.typeZh().isBlank() ? meta.typeEn() : meta.typeZh()), firstName(meta.marker()),
					firstName(meta.lineGroupZh().isBlank() ? meta.lineGroupEn() : meta.lineGroupZh()),
					firstName(meta.branchZh().isBlank() ? meta.branchEn() : meta.branchZh()),
					meta.showDestination() ? firstName(route.destination(boarding)) : "",
					firstName(route.stop(next).name()),
					meta.showStops() ? remaining.stream().distinct().toList() : List.of(),
					0xFF000000 | route.color());
		}).filter(Objects::nonNull).toList();
		final List<Long> invalidIds = config.routeIds().stream().filter(id -> config.meta(id).enabled())
				.filter(id -> display.routes().stream().noneMatch(route -> route.id() == id)).toList();
		final Spec spec = new Spec(style, Math.max(256, Math.min(4096, width)), Math.max(128, Math.min(1024, height)),
				firstName(display.stationName()), rows, invalidIds);
		final ResourceLocation cached = TEXTURES.get(spec);
		return cached == null ? create(spec) : cached;
	}

	/** Capacity comes from the canvas height and the minimum readable line height. */
	static int capacity(int height) {
		return Math.max(1, (height - header(height) - 16) / rowHeight(height));
	}

	static int visibleCount(int height, int selectedCount) {
		final int capacity = capacity(height);
		return Math.min(selectedCount, capacity);
	}

	static int canvasHeight(KrPsdDisplayStyle style) {
		return switch (style) {
			case MAIN_PSD, MAIN_APG -> KrBasicPsdRouteTextureCache.HEIGHT;
			case LANZHOU -> KrLanzhouPsdSignTextureCache.HEIGHT;
			case TOKYU -> Math.round(KrTokyuPsdTextureCache.HEIGHT * 0.9F);
		};
	}

	static int pixelWidth(KrPsdDisplayStyle style, int width) {
		return Math.min(KrPsdTextureQuality.MAX_TEXTURE_WIDTH,
				Math.max(256, Math.min(4096, width)) * rasterScale(style));
	}

	static int pixelHeight(KrPsdDisplayStyle style, int height) {
		return Math.min(KrPsdTextureQuality.MAX_TEXTURE_HEIGHT,
				Math.max(128, Math.min(1024, height)) * rasterScale(style));
	}

	private static int rasterScale(KrPsdDisplayStyle style) {
		return KrPsdTextureQuality.scale(384, 1);
	}

	private static int header(int height) {
		return Math.max(24, Math.min(42, height / 5));
	}

	private static int rowHeight(int height) {
		return Math.max(30, Math.min(58, height / 7));
	}

	private static String firstName(String value) {
		return value == null ? "" : value.split("\\|", 2)[0].trim();
	}

	private static ResourceLocation create(Spec spec) {
		final int width = spec.width();
		final int height = spec.height();
		// Match the remaining layouts at their final text density before the long-route cap.
		final int pixelWidth = pixelWidth(spec.style(), width);
		final int pixelHeight = pixelHeight(spec.style(), height);
		final BufferedImage image = new BufferedImage(pixelWidth, pixelHeight, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = image.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		graphics.scale((double) pixelWidth / width, (double) pixelHeight / height);
		final boolean lanzhou = spec.style() == KrPsdDisplayStyle.LANZHOU;
		final boolean tokyu = spec.style() == KrPsdDisplayStyle.TOKYU;
		graphics.setColor(Color.WHITE);
		graphics.fillRect(0, 0, width, height);
		final int header = header(height);
		final int rowHeight = rowHeight(height);
		final int visible = visibleCount(height, spec.rows().size());
		if (tokyu && !spec.rows().isEmpty()) {
			graphics.setColor(new Color(spec.rows().get(0).color(), true));
			graphics.fillRect(0, 0, width, 5);
		}
		if (lanzhou && !spec.rows().isEmpty()) {
			graphics.setColor(new Color(spec.rows().get(0).color(), true));
			graphics.fillRect(0, header - 2, width, 2);
		}
		graphics.setColor(new Color(0x202020));
		drawFit(graphics, spec.station(), 12, header - 7, width - 24, Math.min(24, header - 8));
		for (int i = 0; i < visible; i++) {
			final Row row = spec.rows().get(i);
			final int y = header + i * rowHeight;
			graphics.setColor(new Color(row.color(), true));
			graphics.fillRect(0, y, 8, rowHeight - 2);
			if (lanzhou) {
				graphics.setColor(Color.WHITE);
				graphics.fillOval(0, y + rowHeight / 2 - 4, 8, 8);
				graphics.setColor(new Color(row.color(), true));
				graphics.drawOval(0, y + rowHeight / 2 - 4, 8, 8);
			}
			graphics.setColor(Color.BLACK);
			final String title = (row.line().isBlank() ? "" : row.line() + " · ") + row.serviceName()
					+ (row.type().isBlank() ? "" : " [" + row.type() + "]")
					+ (row.marker().isBlank() ? "" : " " + row.marker());
			drawFit(graphics, title,
					16, y + Math.max(13, rowHeight / 2), width - 28, Math.min(20, rowHeight / 2));
			final String detail = (row.branch().isBlank() ? "" : row.branch() + " · ")
					+ (row.destination().isBlank() ? "" : row.destination() + " → ")
					+ row.next() + (row.stops().isEmpty() ? "" : " · " + String.join(" / ", row.stops()));
			drawFit(graphics, detail,
					16, y + rowHeight - 5, width - 28, Math.min(14, rowHeight / 3));
			if (tokyu) {
				graphics.setColor(new Color(0xC9C9C9));
				graphics.fillRect(16, y + rowHeight - 2, width - 28, 1);
			}
		}
		if (visible < spec.rows().size() || !spec.invalidIds().isEmpty()) {
			// Existing saves may exceed a changed physical face. Never hide that silently.
			graphics.setColor(new Color(0x9F0000));
			graphics.fillRect(0, height - 16, width, 16);
			graphics.setColor(Color.WHITE);
			final String warning = (spec.invalidIds().isEmpty() ? ""
					: "INVALID Route ID: " + spec.invalidIds().stream().limit(3).toList()
						+ (spec.invalidIds().size() > 3 ? " +" + (spec.invalidIds().size() - 3) : ""))
					+ (visible == spec.rows().size() ? "" : " OVERFLOW: +" + (spec.rows().size() - visible))
					+ " · KR console";
			drawFit(graphics, warning,
					8, height - 4, width - 16, 12);
		}
		if (visible == spec.rows().size() && spec.invalidIds().isEmpty() && !spec.rows().isEmpty()) {
			if (tokyu) {
				graphics.setColor(Color.WHITE);
				graphics.fillRect(0, height - 11, width, 2);
			}
			graphics.setColor(new Color(spec.rows().get(0).color(), true));
			graphics.fillRect(0, height - 9, width, 9);
		}
		graphics.dispose();
		final NativeImage nativeImage = new NativeImage(NativeImage.Format.RGBA, image.getWidth(), image.getHeight(), false);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				final int argb = image.getRGB(x, y);
				nativeImage.setPixelRGBA(x, y, argb & 0xFF00FF00 | (argb & 0x00FF0000) >>> 16 | (argb & 0x000000FF) << 16);
			}
		}
		final ResourceLocation id = new ResourceLocation("hibarirail", "dynamic/psd_services_" + nextId++);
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

	private static void drawFit(Graphics2D graphics, String text, int x, int baseline, int width, int size) {
		if (text.isBlank()) return;
		graphics.setFont(new Font("SansSerif", Font.BOLD, Math.max(10, size)));
		FontMetrics metrics = graphics.getFontMetrics();
		while (metrics.stringWidth(text) > width && graphics.getFont().getSize() > 10) {
			graphics.setFont(graphics.getFont().deriveFont((float) graphics.getFont().getSize() - 1));
			metrics = graphics.getFontMetrics();
		}
		if (metrics.stringWidth(text) > width) {
			while (!text.isEmpty() && metrics.stringWidth(text + "…") > width) text = text.substring(0, text.length() - 1);
			text += "…";
		}
		graphics.drawString(text, x, baseline);
	}

	private record Row(long routeId, String serviceName, String type, String marker, String line, String branch,
			String destination, String next, List<String> stops, int color) {
	}

	private record Spec(KrPsdDisplayStyle style, int width, int height, String station,
			List<Row> rows, List<Long> invalidIds) {
	}
}
