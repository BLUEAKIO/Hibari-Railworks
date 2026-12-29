package dev.hibari.client.render;

import dev.hibari.client.StationCodeDisplay;
//? if <1.18 {
/*
import org.slf4j.LoggerFactory;
*/
//? } else {
import com.mojang.logging.LogUtils;
//? }
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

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
import java.awt.image.DataBufferInt;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Composes the four Guangzhou sign layouts from route and station data. */
final class GuangzhouPsdTextureCache {
	// Keep each panel at Figma's native 640 × 640 resolution.
	private static final int PANEL_WIDTH = 640;
	private static final int HEIGHT = 640;
	// Match Hoshino and Lanzhou's effective text density without changing Figma coordinates.
	private static final int SCALE = 2;
	// A one-column blank strip should not crowd out a long map; pixels remain the hard limit.
	private static final int MAX_ENTRIES = 48;
	private static final int MAX_PENDING = 2;
	private static final long MAX_CACHED_PIXELS = 24L * 4096 * 512;
	private static final int TILE_HEIGHT = HEIGHT * SCALE;
	// The divider begins at 231.5; leave a transparent filtering texel above the first ink.
	private static final int MAX_TRIM = (int) (231.5 * SCALE) - 1;
	private static final GuangzhouTileBudget<SignSpec> BUDGET = new GuangzhouTileBudget<>(
			MAX_ENTRIES, MAX_CACHED_PIXELS, 6L * PANEL_WIDTH * SCALE * TILE_HEIGHT, GuangzhouPsdTextureCache::evict);
	private static final Color CURRENT_STATION_RED = Color.RED;
	private static final Color PASSED_STATION_GRAY = new Color(0xAEAEAE);
	private static final Map<SignSpec, Tile[]> TEXTURES = new LinkedHashMap<>();
	private static final Map<SignSpec, Request> REQUESTS = new LinkedHashMap<>();
	private static final Set<SignSpec> STALE = new HashSet<>();
	private static final Map<SignSpec, Job> PENDING = new LinkedHashMap<>();
	private static final Map<SignSpec, Long> FAILED = new LinkedHashMap<>();
	private static final TextureIds TILES = new TextureIds("guangzhou_psd_");
	private static long tick;
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
		final Thread thread = new Thread(task, "Guangzhou PSD textures");
		thread.setDaemon(true);
		return thread;
	});
	// Use the sign worker for font ownership, but give small numbers their own upload budget.
	private static final AsyncPsdTextureCache.UploadQueue NUMBER_UPLOADS = new AsyncPsdTextureCache.UploadQueue(WORKER, 16);
	private static final AsyncPsdTextureCache<NumberSpec> NUMBERS = new AsyncPsdTextureCache<>(
			"guangzhou_door_number_", 128, 7, GuangzhouPsdTextureCache::composeNumber, NUMBER_UPLOADS);
	private static Font regular;
	private static Font arimo;
	private static Font inder;
	record Tile(ResourceLocation id, float top, float v) {
		Tile(ResourceLocation id, int height) {
			// Start at the transparent texel centre: linear filtering must not wrap the bottom band here.
			this(id, height == TILE_HEIGHT ? 0 : (TILE_HEIGHT - height + 0.5F) / TILE_HEIGHT,
					height == TILE_HEIGHT ? 0 : 0.5F / height);
		}
	}

	private static final class Request extends GuangzhouTileBudget.View {
		long minimum;
	}

	// RenderType caches layers by texture ID. Keep the number of keys bounded even across reloads.
	private static final class TextureIds {
		private final ArrayDeque<ResourceLocation> free = new ArrayDeque<>();
		private final String prefix;
		private int next;

		TextureIds(String prefix) { this.prefix = prefix; }

		ResourceLocation acquire() {
			return free.isEmpty() ? new ResourceLocation("hibarirail", "dynamic/" + prefix + next++) : free.removeFirst();
		}

		void release(ResourceLocation id) {
			Minecraft.getInstance().getTextureManager().release(id);
			free.addLast(id);
		}
	}

	private static final class Job {
		private final SignSpec spec;
		private final Tile[] tiles;
		private final CompletableFuture<NativeImage[]> result;
		private final Request request;
		private int nextIndex;
		private volatile boolean cancelled;

		Job(SignSpec spec, Request request, ResourceManager resources) {
			this.spec = spec;
			this.request = request;
			tiles = new Tile[spec.tileCount()];
			result = CompletableFuture.supplyAsync(() -> {
				if (cancelled) return null;
				NativeImage[] images = null;
				try {
					if (spec.kind() != Kind.BLANK) ensureFonts(resources);
					if (cancelled) return null;
					BufferedImage composed = compose(spec);
					int trim = transparentTop(composed);
					images = new NativeImage[tiles.length];
					for (int i = 0; i < images.length && !cancelled; i++) {
						int width = spec.tileWidth();
						images[i] = NativeImageTransfer.copyRegion(composed, i * width, width, trim);
					}
					return images;
				} catch (Error failure) {
					closeImages(images);
					throw failure;
				} catch (Exception failure) {
					closeImages(images);
					//? if <1.18 {
					/*
					LoggerFactory.getLogger(GuangzhouPsdTextureCache.class).error("Could not compose Guangzhou PSD texture", failure);
					*/
					//? } else {
					LogUtils.getLogger().error("Could not compose Guangzhou PSD texture", failure);
					//? }
					return null;
				}
			}, WORKER);
		}

		void discard() {
			cancelled = true;
			BUDGET.finish(spec, false);
			releaseTiles(tiles);
			// Already registered tiles have been detached from the array on the client thread.
			result.thenAccept(Job::closeImages);
		}

		private static void closeImages(NativeImage[] images) {
			if (images != null) for (NativeImage image : images) if (image != null) image.close();
		}
	}

	private GuangzhouPsdTextureCache() {
	}

	static void invalidate(boolean keepTextures) {
		PENDING.values().forEach(Job::discard);
		PENDING.clear();
		REQUESTS.clear();
		FAILED.clear();
		STALE.clear();
		if (keepTextures) {
			// Blank strips use only constants, not resource-pack fonts.
			for (SignSpec spec : TEXTURES.keySet()) if (spec.kind() != Kind.BLANK) STALE.add(spec);
		} else {
			TEXTURES.values().forEach(GuangzhouPsdTextureCache::releaseTiles);
			BUDGET.clear();
			TEXTURES.clear();
		}
		// Serialize cleanup with composition so a reload cannot change a font mid-image.
		NUMBERS.invalidate(keepTextures, () -> {
			regular = null;
			arimo = null;
			inder = null;
		});
	}

	// Scan the original, tightly packed ARGB canvas. Rotated branch names may reach above the divider.
	static int transparentTop(BufferedImage composed) {
		int[] pixels = ((DataBufferInt) composed.getRaster().getDataBuffer()).getData();
		int width = composed.getWidth();
		for (int i = 0; i < width * (MAX_TRIM + 1); i++) {
			if ((pixels[i] >>> 24) != 0) return Math.max(0, i / width - 1);
		}
		return MAX_TRIM;
	}

	static Tile get(SignSpec spec, int panelIndex, int band) {
		long frame = PsdClientResources.frame();
		BUDGET.touch(spec, frame, band);
		Tile[] cached = TEXTURES.get(spec);
		if (cached == null || STALE.contains(spec)) {
			Job pending = PENDING.get(spec);
			if (pending != null) {
				pending.request.touch(frame, band);
				// First load may appear progressively. A refresh must never mix generations.
				if (cached == null) cached = pending.tiles;
			} else if (!FAILED.containsKey(spec)) {
				REQUESTS.computeIfAbsent(spec, ignored -> new Request()).touch(frame, band);
			}
		}
		return cached != null && panelIndex >= 0 && panelIndex < cached.length ? cached[panelIndex] : null;
	}

	// Decide once per tick, after all visible signs had a chance to mark themselves used.
	private static void schedule() {
		var it = REQUESTS.entrySet().iterator();
		while (it.hasNext()) {
			var entry = it.next();
			SignSpec spec = entry.getKey();
			Request request = entry.getValue();
			if (Minecraft.getInstance().level == null || PsdClientResources.expired(request.seen)) {
				it.remove();
			} else if (PENDING.size() < MAX_PENDING) {
				long width = (long) spec.tileWidth() * spec.tileCount();
				long minimum = Math.max(request.minimum, width * (TILE_HEIGHT - MAX_TRIM));
				if (!BUDGET.reserve(spec, PsdClientResources.frame(), request.band, width * TILE_HEIGHT, minimum)) continue;
				it.remove();
				PENDING.put(spec, new Job(spec, request, Minecraft.getInstance().getResourceManager()));
			}
		}
	}

	// Up to eight 112 x 112 numbers and one large panel tile per tick.
	static void tick() {
		tick++;
		NUMBER_UPLOADS.upload(8);
		if (!FAILED.isEmpty()) FAILED.values().removeIf(deadline -> tick >= deadline);
		boolean uploaded = false;
		var it = PENDING.entrySet().iterator();
		while (it.hasNext()) {
			var entry = it.next();
			Job job = entry.getValue();
			SignSpec spec = entry.getKey();
			if (Minecraft.getInstance().level == null || PsdClientResources.expired(job.request.seen)) {
				it.remove();
				job.discard();
			} else if (!uploaded && job.result.isDone()) {
				uploaded = true;
				if (upload(spec, job)) it.remove();
			}
		}
		if (!REQUESTS.isEmpty()) schedule();
	}

	private static boolean upload(SignSpec spec, Job job) {
		NativeImage[] images;
		try {
			images = job.result.join();
		} catch (RuntimeException failure) {
			//? if <1.18 {
			/*
			LoggerFactory.getLogger(GuangzhouPsdTextureCache.class).error("Guangzhou PSD worker failed", failure);
			*/
			//? } else {
			LogUtils.getLogger().error("Guangzhou PSD worker failed", failure);
			//? }
			images = null;
		}
		if (images == null) {
			job.discard();
			FAILED.put(spec, tick + 100);
			return true;
		}
		int index = job.nextIndex;
		if (index == 0) {
			long pixels = (long) images[0].getWidth() * images[0].getHeight() * images.length;
			if (!BUDGET.measure(spec, pixels)) {
				// Keep the measured size so an unusually tall sign cannot repeatedly recompose.
				job.request.minimum = pixels;
				REQUESTS.put(spec, job.request);
				job.discard();
				return true;
			}
		}
		ResourceLocation id = TILES.acquire();
		NativeImage image = images[index];
		images[index] = null;
		DynamicTexture texture = null;
		try {
			texture = new DynamicTexture(image);
			texture.setFilter(true, false);
			Minecraft.getInstance().getTextureManager().register(id, texture);
		} catch (RuntimeException failure) {
			if (texture == null) image.close();
			else texture.close();
			TILES.release(id);
			job.discard();
			FAILED.put(spec, tick + 100);
			//? if <1.18 {
			/*
			LoggerFactory.getLogger(GuangzhouPsdTextureCache.class).error("Could not register Guangzhou PSD texture", failure);
			*/
			//? } else {
			LogUtils.getLogger().error("Could not register Guangzhou PSD texture", failure);
			//? }
			return true;
		}
		job.tiles[index] = new Tile(id, image.getHeight());
		if (++job.nextIndex < images.length) return false;
		Tile[] old = TEXTURES.put(spec, job.tiles);
		BUDGET.finish(spec, true);
		STALE.remove(spec);
		if (old != null) releaseTiles(old);
		return true;
	}

	private static void evict(SignSpec spec) {
		STALE.remove(spec);
		releaseTiles(TEXTURES.remove(spec));
	}

	private static void releaseTiles(Tile[] tiles) {
		for (Tile tile : tiles) if (tile != null) TILES.release(tile.id());
	}

	static ResourceLocation getDoorNumber(String number, int lineColor) {
		return NUMBERS.get(new NumberSpec(number, lineColor));
	}

	private static void ensureFonts(ResourceManager resources) {
		if (regular == null) regular = load(resources, "font/noto_sans_sc_regular.ttf");
		if (arimo == null) arimo = load(resources, "font/arimo_regular.ttf");
		if (inder == null) inder = load(resources, "font/inder_regular.ttf");
	}

	private static BufferedImage composeNumber(NumberSpec spec) {
		ensureFonts(NUMBERS.resources());
		final BufferedImage image = new BufferedImage(56 * SCALE, 56 * SCALE, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.scale(SCALE, SCALE);
			g.translate(-722, -544);
			drawDoorNumber(g, spec.number(), new Color(spec.lineColor() & 0xFFFFFF));
		} finally {
			g.dispose();
		}
		return image;
	}

	private static BufferedImage compose(SignSpec s) {
		final int panels = s.tileCount();
		final BufferedImage image = new BufferedImage(s.tileWidth() * panels, HEIGHT * SCALE, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.scale(SCALE, SCALE);
		final int width = panels * PANEL_WIDTH;
		final Color line = new Color(s.lineColor() & 0xFFFFFF);
		// The block model already supplies the panel surface; this texture only adds the sign graphics.
		g.setColor(Color.BLACK);
		g.fill(new Rectangle2D.Double(0, 231.5, width, 5));
		g.setColor(line);
		g.fillRect(0, 609, width, 31);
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
		final String cjk = s.current().cjk();
		final int characterCount = cjk.codePointCount(0, cjk.length());
		final boolean twoCharacters = characterCount == 2;
		final Font currentChineseFont = regular().deriveFont(90F);
		final Font currentLatinFont = arimo(40);
		final String currentChinese = twoCharacters ? spacedCjk(cjk) : cjk;
		// Figma's auto layout centers the station name at x=640, with 84 px of
		// balancing left padding for the 28 px gap and 56 px station-code badge.
		// Let names wider than four characters grow at 90 px; never shrink the font.
		final double currentNameWidth = twoCharacters ? 226 : Math.max(
				characterCount == 4 ? 366 : characterCount * 90D + 6,
				Math.ceil(Math.max(inkWidth(g, currentChinese, currentChineseFont),
						inkWidth(g, s.current().latin(), currentLatinFont))) + 4);
		final double currentNameX = 640 - currentNameWidth / 2;
		final double stationCodeX = 640 + currentNameWidth / 2 + 28;
		final boolean hasBranchNext = s.branchNext().size() >= 2;
		final boolean hasNext = !hasBranchNext && (!s.next().cjk().isBlank() || !s.next().latin().isBlank());
		final boolean wideNext = s.next().cjk().codePointCount(0, s.next().cjk().length()) > 2;
		final Font nextChinese = regular().deriveFont(34F);
		final Font nextLatin = latin(18);
		// Preserve Figma's short and four-character layouts; longer names grow at their
		// designed font size. The right-facing version keeps its right edge fixed.
		final double nameWidth = Math.max(wideNext ? 142 : 88,
				Math.ceil(Math.max(inkWidth(g, s.next().cjk(), nextChinese),
						inkWidth(g, s.next().latin(), nextLatin))) + 2);
		double nameX = left ? wideNext ? 134 : 150 : 1236 - nameWidth;
		double labelX = left ? 46 : nameX - (wideNext ? 88 : 104);
		double arrowX = 0;
		if (hasNext) {
			final double currentWidth = Math.max(
					fittedInkWidth(g, currentChinese, currentChineseFont, currentNameWidth, 108),
					fittedInkWidth(g, s.current().latin(), currentLatinFont, currentNameWidth, 46));
			final double currentLeft = currentNameX + (currentNameWidth - currentWidth) / 2;
			final double currentRight = Math.max(currentNameX + (currentNameWidth + currentWidth) / 2,
					stationCodeX + 56);
			double nextRight = nameX + Math.max(
					fittedInkWidth(g, s.next().cjk(), nextChinese, nameWidth, 41),
					fittedInkWidth(g, s.next().latin(), nextLatin, nameWidth, 23));
			final double labelWidth = Math.max(
					fittedInkWidth(g, "下站", nextChinese, 70, 41),
					fittedInkWidth(g, "Next", nextLatin, 70, 23));
			double nextLeft = labelX + (70 - labelWidth) / 2;
			// Keep the current station fixed. If the gap is tight, shift only the
			// next-station group toward the outside edge of the two-panel sign.
			final double minGap = 37 + 20;
			final double needed = left ? Math.max(0, minGap - (currentLeft - nextRight))
					: Math.max(0, minGap - (nextLeft - currentRight));
			final double outwardRoom = left ? Math.max(0, labelX)
					: Math.max(0, 1280 - (nameX + nameWidth));
			final double nextShift = (left ? -1 : 1) * Math.min(needed, outwardRoom);
			nameX += nextShift;
			labelX += nextShift;
			nextRight += nextShift;
			nextLeft += nextShift;
			// The arrow's Y position stays at 392; only X follows the gap midpoint.
			arrowX = left ? (nextRight + currentLeft - 37) / 2
					: (currentRight + nextLeft - 37) / 2;
		}
		fit(g, currentChinese, currentChineseFont,
				Color.BLACK, currentNameX, 329, currentNameWidth, 108, Align.CENTER);
		fit(g, s.current().latin(), currentLatinFont, Color.BLACK,
				currentNameX, 431, currentNameWidth, 46, Align.CENTER);
		drawPlatformBadge(g, s.platform(), left ? 1146 : 68, line);
		drawStationBadge(g, s.lineCode(), s.stationCode(), stationCodeX, 393, 56, 28, line);
		if (hasBranchNext) drawBranchNext(g, s.branchNext(), left, currentNameX);
		if (hasNext) {
			fit(g, "下站", regular().deriveFont(34F), Color.BLACK, labelX, 376, 70, 41, Align.CENTER);
			fit(g, "Next", latin(18), Color.BLACK, labelX, 413, 70, 23, Align.CENTER);
			fit(g, s.next().cjk(), nextChinese, Color.BLACK, nameX, 376, nameWidth, 41, Align.LEFT);
			fit(g, s.next().latin(), nextLatin, Color.BLACK, nameX, 413, nameWidth, 23, Align.LEFT);
			drawArrow(g, arrowX, 392, 37, 30, !left);
		}
	}

	private static void drawBranchNext(Graphics2D g, List<BranchNext> options,
			boolean leftward, double currentNameX) {
		final double baseLabelX = leftward ? 46 : 1091;
		final double valueRight = baseLabelX + 68 + 145;
		final double shift = leftward ? Math.min(baseLabelX,
				Math.max(0, 57 - (currentNameX - valueRight))) : 0;
		final double labelX = baseLabelX - shift;
		final double valueX = labelX + 68;
		final double top = leftward ? 322 : 320;
		for (int i = 0; i < 2; i++) {
			final BranchNext option = options.get(i);
			final double row = top + i * 110;
			fit(g, "下站", regular().deriveFont(26F), Color.BLACK,
					labelX, row + 29, 54, 31, Align.CENTER);
			fit(g, "Next", latin(14), Color.BLACK,
					labelX, row + 56, 54, 18, Align.CENTER);
			final String destinationChinese = option.destination().cjk().isBlank() ? ""
					: option.destination().cjk() + (option.destination().cjk().endsWith("方向") ? "" : "方向");
			final String destinationEnglish = option.destination().latin().isBlank() ? ""
					: option.destination().latin().startsWith("Towards ")
					? option.destination().latin() : "Towards " + option.destination().latin();
			fit(g, destinationChinese, regular().deriveFont(18F), Color.BLACK,
					valueX, row, 145, 22, Align.LEFT);
			fit(g, destinationEnglish, latin(10), Color.BLACK,
					valueX, row + 18, 145, 13, Align.LEFT);
			fit(g, option.next().cjk(), regular().deriveFont(26F), Color.BLACK,
					valueX, row + 29, 145, 31, Align.LEFT);
			fit(g, option.next().latin(), latin(14), Color.BLACK,
					valueX, row + 56, 145, 18, Align.LEFT);
		}
		final double arrowX = leftward
				? (valueRight - shift + currentNameX - 37) / 2 : 944;
		drawArrow(g, arrowX, 392, 37, 30, !leftward);
	}

	private static double inkWidth(Graphics2D g, String value, Font font) {
		return value == null || value.isBlank() ? 0
				: font.createGlyphVector(g.getFontRenderContext(), value).getVisualBounds().getWidth();
	}

	private static double fittedInkWidth(Graphics2D g, String value, Font font, double width, double height) {
		if (value == null || value.isBlank()) return 0;
		final Rectangle2D ink = font.createGlyphVector(g.getFontRenderContext(), value).getVisualBounds();
		return ink.getWidth() * Math.min(1, Math.min(width / ink.getWidth(), height / ink.getHeight()));
	}

	private static String spacedCjk(String text) {
		final int first = text.codePointAt(0);
		return new String(Character.toChars(first)) + "  " +
				new String(Character.toChars(text.codePointAt(Character.charCount(first))));
	}

	private static void drawPlatformBadge(Graphics2D g, String platform, double x, Color line) {
		if (platform == null || platform.isBlank()) return;
		g.setColor(line);
		g.fill(new Ellipse2D.Double(x, 375, 66, 66));
		fit(g, platform, regular().deriveFont(39.759F), Color.WHITE, x + 17, 379, 32, 32, Align.CENTER);
		fit(g, "站台", regular().deriveFont(12.723F), Color.WHITE, x + 13, 411, 40, 16, Align.CENTER);
		fit(g, "Platform", latin(9.542F), Color.WHITE, x + 11, 425, 44, 12, Align.CENTER);
	}

	private static void drawDoorNumber(Graphics2D g, String number, Color line) {
		g.setColor(line);
		g.fill(rounded(722, 544, 56, 56, 4));
		fit(g, number, regular().deriveFont(25.6F), Color.WHITE, 725, 549, 50, 21, Align.CENTER);
		fit(g, "屏蔽门", regular().deriveFont(16F), Color.WHITE, 725, 570, 50, 18, Align.CENTER);
		fit(g, "Screen Door", latin(9), Color.WHITE, 725, 587, 50, 11, Align.CENTER);
	}

	private static void drawRoute(Graphics2D g, SignSpec s, int localWidth, Color line) {
		if (s.branch() != null) {
			drawBranchRoute(g, s, localWidth, line);
			return;
		}
		final int totalWidth = Math.max(1, s.routePanels()) * 640;
		final int offset = s.routeSegmentStart() * 640;
		final List<Stop> stops = s.stops();
		final double lineStart = 77;
		final double lineEnd = Math.max(lineStart, totalWidth - 142D);
		final double spacing = stops.size() < 2 ? 0 : (lineEnd - lineStart) / (stops.size() - 1);
		final double scaleX = stops.size() < 2 ? 1 : Math.min(1, spacing / 76D);
		final List<Stop> displayed = displayStops(stops, s.leftward());
		for (int i = 0; i < displayed.size() - 1; i++) {
			final Stop first = displayed.get(i);
			final Stop second = displayed.get(i + 1);
			final boolean passed = first.passed() || second.passed();
			drawRouteLine(g,
					lineStart + i * spacing + badgeClearance(first, s.lineCode(), scaleX) - offset,
					lineStart + (i + 1) * spacing - badgeClearance(second, s.lineCode(), scaleX) - offset,
					passed ? PASSED_STATION_GRAY : line, passed);
		}
		for (int i = 0; i < stops.size(); i++) {
			final int displayIndex = s.leftward() ? stops.size() - i - 1 : i;
			final double center = stops.size() == 1 ? totalWidth / 2D : lineStart + displayIndex * spacing;
			final double x = center - offset;
			if (x < -250 || x > localWidth + 250) continue;
			final Graphics2D station = (Graphics2D) g.create();
			station.translate(x, 0);
			station.scale(scaleX, 1);
			station.translate(-x, 0);
			drawRouteStop(station, stops.get(i), s.lineCode(), x, line);
			station.dispose();
		}
		drawDirection(g, s.destination(), s.leftward(),
				totalWidth / 2D - offset + 64.566, 544, 1);
		drawRouteLabel(g, s, totalWidth - 123 - offset, line);
	}

	private static void drawBranchRoute(Graphics2D g, SignSpec s, int localWidth, Color line) {
		final BranchSpec branch = s.branch();
		final boolean right = branch.rightSide();
		final int totalWidth = s.routePanels() * PANEL_WIDTH;
		final int offset = s.routeSegmentStart() * PANEL_WIDTH;
		final List<Stop> main = displayStops(s.stops(), s.leftward());
		final List<Stop> arm = displayStops(branch.branchStops(), s.leftward());
		final int junction = branch.junctionMainIndex();
		if (junction < 1 || junction >= main.size() - 1 || arm.isEmpty()) return;
		final GuangzhouBranchLayout layout = GuangzhouBranchLayout.of(77, totalWidth - 142D,
				main.size(), junction, arm.size(), right);
		final int first = right ? 0 : arm.size() - 1;
		final var fork = layout.main().get(junction);
		final var entry = layout.branch().get(first);
		final int mainY = right ? 366 : 514;
		final int armY = right ? 514 : 366;
		final Graphics2D map = (Graphics2D) g.create();
		map.translate(-offset, 0);
		drawBranchLines(map, main, layout.main(), s.lineCode(), mainY, line);
		drawBranchLines(map, arm, layout.branch(), s.lineCode(), armY, line);
		final boolean gray = grayBranchSection(main.get(junction), arm.get(first));
		drawBranchConnector(map, fork.x(), mainY, entry.x(), armY,
				badgeClearance(arm.get(first), s.lineCode(), entry.scale()),
				badgeHeight(main.get(junction), s.lineCode(), fork.scale()), gray ? PASSED_STATION_GRAY : line, gray);
		// Compute these in whole-map coordinates so a badge on the next tile also protects its space.
		final List<Rectangle2D> transfers = right ? upperTransfers(main, layout.main(), junction)
				: upperTransfers(arm, layout.branch(), -1);
		drawBranchStops(map, main, layout.main(), s.lineCode(), mainY, line, junction, fork.x(), offset, localWidth,
				right ? List.of() : transfers);
		drawBranchStops(map, arm, layout.branch(), s.lineCode(), armY, line, -1, fork.x(), offset, localWidth,
				right ? transfers : List.of());
		map.dispose();

		if (!right) {
			if (s.leftward() && branch.sharedCurrent()) {
				drawLeftBranchDirections(g, branch, totalWidth, offset);
			} else {
				drawLeftBranchSingleDirection(g, s.destination(), s.leftward(), totalWidth, offset);
			}
			final Graphics2D label = (Graphics2D) g.create();
			label.translate(0, 87);
			drawRouteLabel(label, s, totalWidth - 123 - offset, line);
			label.dispose();
			return;
		}
		final boolean onBranchArm = main.get(main.size() - 1).inactive() && !arm.get(0).inactive();
		final boolean onMainArm = arm.get(0).inactive() && !main.get(main.size() - 1).inactive();
		if (!s.leftward() && branch.sharedCurrent()) {
			drawRightBranchDirections(g, branch, offset);
		} else {
			drawRightBranchSingleDirection(g, s.destination(), s.leftward(), offset);
		}
		final Graphics2D topLabel = (Graphics2D) g.create();
		topLabel.translate(0, -61);
		drawRouteLabel(topLabel, s, totalWidth - 118 - offset,
				onBranchArm ? PASSED_STATION_GRAY : line);
		topLabel.dispose();
		final Graphics2D lowerLabel = (Graphics2D) g.create();
		lowerLabel.translate(0, 87);
		drawRouteLabel(lowerLabel, s, layout.branch().get(arm.size() - 1).x() + 24 - offset,
				(onMainArm || branch.sharedCurrent() && s.leftward()) ? PASSED_STATION_GRAY : line);
		lowerLabel.dispose();
	}

	private static void drawRightBranchSingleDirection(Graphics2D g, TextPair destination,
			boolean leftward, int offset) {
		if (destination.cjk().isBlank() && destination.latin().isBlank()) return;
		final String chinese = destination.cjk().isBlank() ? "" : destination.cjk()
				+ (destination.cjk().endsWith("方向") ? "" : "方向");
		final String english = towards(destination.latin());
		final Font chineseFont = regular().deriveFont(28F);
		final Font englishFont = latin(14);
		final double textWidth = Math.max(inkWidth(g, chineseFont, chinese),
				inkWidth(g, englishFont, english));
		final double leftEdge = 100D - offset;
		final double arrowWidth = 50.566D;
		final double gap = 12D;
		final double top = 528D;
		// Figma's horizontal auto layout: the arrow and the measured two-line
		// destination form one row; neither may be placed under the other.
		final double textX = leftward ? leftEdge + arrowWidth + gap : leftEdge;
		final double arrowX = leftward ? leftEdge : leftEdge + textWidth + gap;
		drawInkText(g, chinese, chineseFont, textX, top + 4);
		drawInkText(g, english, englishFont, textX, top + 30);
		drawDirectionArrow(g, arrowX, top, arrowWidth, 40, !leftward);
	}

	private static void drawBranchLines(Graphics2D g, List<Stop> stops, List<GuangzhouBranchLayout.Point> points,
			String lineCode, int y, Color line) {
		for (int i = 1; i < stops.size(); i++) {
			final Stop first = stops.get(i - 1);
			final Stop second = stops.get(i);
			final var from = points.get(i - 1);
			final var to = points.get(i);
			final boolean gray = grayBranchSection(first, second);
			drawRouteLine(g, from.x() + badgeClearance(first, lineCode, from.scale()),
					to.x() - badgeClearance(second, lineCode, to.scale()), y,
					gray ? PASSED_STATION_GRAY : line, gray);
		}
	}

	private static void drawBranchConnector(Graphics2D g, double x, int y, double firstX, int firstY,
			double endClearance, double junctionClearance, Color color, boolean dotted) {
		final Graphics2D connector = (Graphics2D) g.create();
		connector.setColor(color);
		connector.setStroke(routeStroke(dotted));
		final double direction = Math.signum(firstX - x);
		final double end = firstX - direction * endClearance;
		final double bend = direction * Math.min(40, Math.abs(end - x));
		final Path2D path = new Path2D.Double();
		path.moveTo(x, y + direction * junctionClearance);
		path.lineTo(x, firstY - direction * 40);
		path.curveTo(x, firstY - direction * 18, x + bend * 0.45, firstY, x + bend, firstY);
		path.lineTo(end, firstY);
		connector.draw(path);
		connector.dispose();
	}

	private static void drawRightBranchDirections(Graphics2D g, BranchSpec branch, int offset) {
		final Font chineseFont = regular().deriveFont(28F);
		final Font englishFont = latin(14);
		final TextPair upper = branch.branchDestination();
		final TextPair lower = branch.mainDestination();
		final String upperChinese = withoutDirectionSuffix(upper.cjk());
		final String upperEnglish = towards(upper.latin());
		final String lowerChinese = withoutDirectionSuffix(lower.cjk());
		final String lowerEnglish = towards(lower.latin());
		final double groupWidth = Math.max(Math.max(
				inkWidth(g, chineseFont, upperChinese), inkWidth(g, englishFont, upperEnglish)),
				Math.max(inkWidth(g, chineseFont, lowerChinese), inkWidth(g, englishFont, lowerEnglish)));
		final double groupRight = 100 + groupWidth - offset;
		drawInkText(g, upperChinese, chineseFont,
				groupRight - inkWidth(g, chineseFont, upperChinese), 507);
		drawInkText(g, upperEnglish, englishFont,
				groupRight - inkWidth(g, englishFont, upperEnglish), 533);
		drawInkText(g, lowerChinese, chineseFont,
				groupRight - inkWidth(g, chineseFont, lowerChinese), 553);
		drawInkText(g, lowerEnglish, englishFont,
				groupRight - inkWidth(g, englishFont, lowerEnglish), 579);
		final double directionX = groupRight + 12;
		drawInkText(g, "方向", chineseFont, directionX, 537);
		drawDirectionArrow(g, directionX + inkWidth(g, chineseFont, "方向") + 12,
				528, 50.566, 40, true);
	}

	private static boolean grayBranchSection(Stop first, Stop second) {
		// The shared junction is active, but its edge into an unselected arm
		// belongs to that arm. Passed sections use the same gray dotted style.
		return first.passed() || second.passed() || first.inactive() || second.inactive();
	}

	private static List<Stop> displayStops(List<Stop> stops, boolean leftward) {
		if (!leftward) return stops;
		final List<Stop> reversed = new java.util.ArrayList<>(stops);
		java.util.Collections.reverse(reversed);
		return reversed;
	}

	private static double badgeClearance(Stop stop, String lineCode, double scaleX) {
		return (lineCode.isBlank() && stop.code().isBlank() ? 6 : 20) * scaleX + 2;
	}

	private static double badgeHeight(Stop stop, String lineCode, double scale) {
		return (lineCode.isBlank() && stop.code().isBlank() ? 5 : 10) * scale + 2;
	}

	private static final double UPPER_TRANSFER_HEIGHT = 48;

	private static List<Rectangle2D> upperTransfers(List<Stop> stops, List<GuangzhouBranchLayout.Point> points, int junction) {
		final List<Rectangle2D> boxes = new java.util.ArrayList<>();
		for (int i = 0; i < stops.size(); i++) {
			final int count = stops.get(i).transfers().size();
			// The right-hand junction puts its transfers above the upper rail.
			if (count == 0 || i == junction) continue;
			final var point = points.get(i);
			final double scale = Math.min(1, UPPER_TRANSFER_HEIGHT / (count * 28D));
			final double halfWidth = Math.max(count * 2D, 22 * scale) * point.scale();
			final double height = (23 + (count * 28 - 4) * scale) * point.scale();
			boxes.add(new Rectangle2D.Double(point.x() - halfWidth, 366, 2 * halfWidth, height));
		}
		return boxes;
	}

	private static void drawBranchStops(Graphics2D g, List<Stop> stops, List<GuangzhouBranchLayout.Point> points,
			String lineCode, int y, Color line, int junction, double forkX, int offset, int localWidth,
			List<Rectangle2D> upperTransfers) {
		// Stop before the vertical connector below, or the raised transfer stack above a right fork.
		final double beforeFork = y == 514 ? forkX - 6
				: junction >= 0 && !stops.get(junction).transfers().isEmpty()
				? forkX - 22 * points.get(junction).scale() - 4 : Double.POSITIVE_INFINITY;
		for (int i = 0; i < stops.size(); i++) {
			final var point = points.get(i);
			final double x = point.x();
			if (x < offset - 250 || x > offset + localWidth + 250) continue;
			final Stop stop = stops.get(i);
			final double scale = point.scale();
			final Graphics2D station = (Graphics2D) g.create();
			station.translate(x, y);
			station.scale(scale, scale);
			station.translate(0, -426);
			if (y == 366 && i == junction && !stop.transfers().isEmpty()) {
				final double gap = (x - points.get(i - 1).x()) / scale;
				drawRightJunctionTransferStop(station, stop, lineCode, 0, line, gap);
			} else {
				// Keep the left fork's label beyond the vertical stroke, even at small scales.
				final double shift = y == 514 && i == junction ? 24 + 4 / scale : 0;
				final double lift = shift == 0 ? 0 : Math.max(0, 64 + shift - (points.get(i + 1).x() - x) / scale);
				final double right = x < forkX ? beforeFork : Double.POSITIVE_INFINITY;
				final NameRoom room = new NameRoom(x + (shift - 24) * scale, y - (51 + lift) * scale,
						scale, y == 366 ? 241 : 381, right, upperTransfers);
				drawRouteStop(station, stop, lineCode, 0, line, shift, lift, room, y == 366 ? UPPER_TRANSFER_HEIGHT : 66);
			}
			station.dispose();
		}
	}

	private static void drawRightJunctionTransferStop(Graphics2D g, Stop stop,
			String lineCode, double x, Color line, double gap) {
		final boolean muted = stop.passed() || stop.inactive();
		final Color nameColor = muted ? PASSED_STATION_GRAY
				: stop.current() ? CURRENT_STATION_RED : Color.BLACK;
		final Font chineseFont = regular().deriveFont(18F);
		final Font englishFont = latin(12);
		final Graphics2D name = stationNameGraphics(g);
		// Keep both lines together in narrow columns; reserve 22 px for the previous transfer badge.
		final double maxWidth = Math.max(72, Math.min(128, (gap - 60) * Math.sqrt(2)));
		final double natural = Math.max(inkWidth(name, chineseFont, stop.name().cjk()),
				inkWidth(name, englishFont, stop.name().latin()));
		final double nameWidth = stop.express() ? expressNameWidth(natural, maxWidth) : Math.min(maxWidth, natural);
		final double groupWidth = stop.express() ? Math.min(maxWidth, nameWidth + EXPRESS_SPACE) : nameWidth;
		final double diagonal = groupWidth / Math.sqrt(2);
		// Figma 2638:6768 places this name left and below the badge. The
		// station transform shifts the upper route 60 px upward.
		final double nameScale = Math.min(1, (gap - 23) / (37 + diagonal));
		name.translate(x, 430);
		name.scale(nameScale, nameScale);
		name.translate(-37 - diagonal, diagonal);
		name.rotate(-Math.PI / 4);
		fit(name, stop.name().cjk(), chineseFont, nameColor, 0, 0, nameWidth, 27, Align.RIGHT);
		drawStationEnglish(name, stop.name().latin(), nameColor, Align.RIGHT, nameWidth, nameWidth, nameWidth);
		if (stop.express()) drawExpress(name, muted ? PASSED_STATION_GRAY : line, nameWidth, groupWidth);
		name.dispose();
		if (lineCode.isBlank() && stop.code().isBlank()) {
			g.setColor(muted ? PASSED_STATION_GRAY : line);
			g.fill(new Ellipse2D.Double(x - 5, 422, 10, 10));
		} else {
			drawStationBadge(g, lineCode, stop.code(), x - 19, 416, 38, 20,
					muted ? PASSED_STATION_GRAY : line);
		}
		final List<Transfer> transfers = stop.transfers();
		final double fullHeight = transfers.size() * 28D - 4;
		final double scale = Math.min(1, 108D / fullHeight);
		final double top = 405 - fullHeight * scale;
		for (int i = 0; i < transfers.size(); i++) {
			final Color color = muted ? PASSED_STATION_GRAY
					: new Color(transfers.get(i).color() & 0xFFFFFF);
			g.setColor(color);
			g.fill(new Rectangle2D.Double(x - transfers.size() * 2D + i * 4D, 405, 4, 11));
			final Graphics2D badge = (Graphics2D) g.create();
			badge.translate(x - 22 * scale, top + i * 28D * scale);
			badge.scale(scale, scale);
			drawTransfer(badge, transfers.get(i), muted);
			badge.dispose();
		}
	}

	private static void drawLeftBranchDirections(Graphics2D g, BranchSpec branch,
			int totalWidth, int offset) {
		final Font chineseFont = regular().deriveFont(28F);
		final Font englishFont = latin(14);
		final TextPair upper = branch.branchDestination();
		final TextPair lower = branch.mainDestination();
		final String upperChinese = withoutDirectionSuffix(upper.cjk());
		final String lowerChinese = withoutDirectionSuffix(lower.cjk());
		final String upperEnglish = towards(upper.latin());
		final String lowerEnglish = towards(lower.latin());
		final double groupWidth = Math.max(Math.max(
				inkWidth(g, chineseFont, upperChinese), inkWidth(g, englishFont, upperEnglish)),
				Math.max(inkWidth(g, chineseFont, lowerChinese), inkWidth(g, englishFont, lowerEnglish)));
		// The Figma auto-layout frame is anchored to the right edge. As names
		// grow, its arrow and destination group move left; the shared label stays put.
		final double directionX = totalWidth - 156 - offset;
		final double textX = directionX - 12 - groupWidth;
		drawDirectionArrow(g, textX - 12 - 50.566, 277, 50.566, 40, false);
		drawInkText(g, upperChinese, chineseFont, textX, 254);
		drawInkText(g, upperEnglish, englishFont, textX, 280);
		drawInkText(g, lowerChinese, chineseFont, textX, 300);
		drawInkText(g, lowerEnglish, englishFont, textX, 326);
		drawInkText(g, "方向", chineseFont, directionX, 284.5);
	}

	private static void drawLeftBranchSingleDirection(Graphics2D g, TextPair destination,
			boolean leftward, int totalWidth, int offset) {
		drawDirection(g, destination, leftward, totalWidth - 100D - offset,
				leftward ? 272D : 275D, 1);
	}

	private static String withoutDirectionSuffix(String name) {
		return name.endsWith("方向") ? name.substring(0, name.length() - 2) : name;
	}

	private static String towards(String name) {
		return name.isBlank() || name.startsWith("Towards ") ? name : "Towards " + name;
	}

	private static void drawRouteLine(Graphics2D g, double from, double to, Color color, boolean dotted) {
		drawRouteLine(g, from, to, 426, color, dotted);
	}

	private static void drawRouteLine(Graphics2D g, double from, double to, double y,
			Color color, boolean dotted) {
		if (to <= from) return;
		final Graphics2D segment = (Graphics2D) g.create();
		segment.setColor(color);
		segment.setStroke(routeStroke(dotted));
		segment.draw(new java.awt.geom.Line2D.Double(from, y, to, y));
		segment.dispose();
	}

	private static BasicStroke routeStroke(boolean dotted) {
		return dotted ? new BasicStroke(4F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
				10F, new float[]{0.1F, 6F}, 0) : new BasicStroke(4F);
	}

	// Local text coordinates (u,v) rotate to (u+v, v-u)/sqrt(2) around (x,y).
	// Test the actual band of each line, including the two different English baselines.
	private record NameRoom(double x, double y, double scale, double top, double right, List<Rectangle2D> badges) {
		double width(double first, double last) {
			final double k = Math.sqrt(2) / scale;
			double limit = Math.min(170, Math.min((y - top) * k + first, (right - x) * k - last));
			for (Rectangle2D badge : badges) {
				// At its bottom edge the label may already be entirely to the right of the badge.
				final double up = (y - badge.getMaxY() - 4) * k;
				if ((badge.getMaxX() + 4 - x) * k < up + 2 * first) continue;
				final double across = (badge.getMinX() - 4 - x) * k;
				if (across - last >= limit) break; // badges are ordered by station X
				// First contact with the bottom, left edge, or bottom-left corner respectively.
				limit = Math.min(limit, Math.max(Math.max(up + first, across - last), (up + across) / 2));
			}
			return limit;
		}
	}

	private static Graphics2D stationNameGraphics(Graphics2D g) {
		final Graphics2D name = (Graphics2D) g.create();
		// Per-glyph rounding after shrinking can push a long word beyond its measured bounds.
		name.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		return name;
	}

	private static void drawRouteStop(Graphics2D g, Stop stop, String lineCode, double x, Color line) {
		drawRouteStop(g, stop, lineCode, x, line, 0, 0,
				new NameRoom(x - 24, 375, 1, 241, Double.POSITIVE_INFINITY, List.of()), 150);
	}

	private static void drawRouteStop(Graphics2D g, Stop stop, String lineCode,
			double x, Color line, double nameOffsetX, double lift, NameRoom room, double transferHeight) {
		final Graphics2D name = stationNameGraphics(g);
		name.translate(x - 24 + nameOffsetX, 375 - lift);
		name.rotate(-Math.PI / 4);
		final Color nameColor = stop.passed() || stop.inactive() ? PASSED_STATION_GRAY
				: stop.current() ? CURRENT_STATION_RED : Color.BLACK;
		double nameWidth = Double.POSITIVE_INFINITY;
		if (stop.express()) {
			final double natural = Math.max(inkWidth(name, regular().deriveFont(18F), stop.name().cjk()),
					inkWidth(name, latin(12), stop.name().latin()));
			final double available = room.width(3.5, 34.5);
			nameWidth = expressNameWidth(natural, available);
			drawExpress(name, stop.passed() || stop.inactive() ? PASSED_STATION_GRAY : line, nameWidth, available);
		}
		fit(name, stop.name().cjk(), regular().deriveFont(18F), nameColor,
				0, 0, Math.min(nameWidth, room.width(0, 27)), 27, Align.LEFT);
		drawStationEnglish(name, stop.name().latin(), nameColor, Align.LEFT,
				Math.min(nameWidth, room.width(27, 45)), Math.min(nameWidth, room.width(24, 34)),
				Math.min(nameWidth, room.width(35, 45)));
		name.dispose();
		if (lineCode.isBlank() && stop.code().isBlank()) {
			g.setColor(stop.passed() || stop.inactive() ? PASSED_STATION_GRAY : line);
			g.fill(new Ellipse2D.Double(x - 5, 422, 10, 10));
		} else {
			drawStationBadge(g, lineCode, stop.code(), x - 19, 416, 38, 20,
					stop.passed() || stop.inactive() ? PASSED_STATION_GRAY : line);
		}
		final List<Transfer> transfers = stop.transfers();
		if (!transfers.isEmpty()) {
			final double scale = Math.min(1, transferHeight / (transfers.size() * 28D));
			for (int i = 0; i < transfers.size(); i++) {
				g.setColor(stop.passed() || stop.inactive() ? PASSED_STATION_GRAY
						: new Color(transfers.get(i).color() & 0xFFFFFF));
				g.fill(new Rectangle2D.Double(x - transfers.size() * 2D + i * 4D, 438, 4, 11));
				final Graphics2D badge = (Graphics2D) g.create();
				badge.translate(x - 22 * scale, 449 + i * 28D * scale);
				badge.scale(scale, scale);
				drawTransfer(badge, transfers.get(i), stop.passed() || stop.inactive());
				badge.dispose();
			}
		}
	}

	// Figma 2527:2149: the bilingual marker follows the wider name, with a four-pixel gap.
	private static final double EXPRESS_SPACE = 64;

	private static double expressNameWidth(double natural, double available) {
		return Math.min(natural, Math.max(available * 0.6, available - EXPRESS_SPACE));
	}

	private static void drawExpress(Graphics2D g, Color color, double nameWidth, double available) {
		double width = Math.min(EXPRESS_SPACE, available - nameWidth) - 4;
		fit(g, "快车停靠站", regular().deriveFont(12F), color, nameWidth + 4, 3.5, width, 19, Align.CENTER);
		fit(g, "Express Station", latin(8), color, nameWidth + 4, 22.5, width, 12, Align.CENTER);
	}

	private static void drawStationEnglish(Graphics2D g, String text, Color color, Align align,
			double single, double upper, double lower) {
		if (text.isBlank()) return;
		final Font font = latin(12);
		final double width = inkWidth(g, font, text);
		if (width > single) {
			// A break is useful only if both lines can be larger than the one-line fallback.
			final Font small = latin(11);
			double best = single / width * 12 / 11;
			int split = -1;
			for (int i = 1; i < text.length() - 1; i++) {
				if (text.charAt(i) != ' ' || text.charAt(i - 1) == ' ') continue;
				final double first = inkWidth(g, small, text.substring(0, i));
				final double second = inkWidth(g, small, text.substring(i + 1).stripLeading());
				if (first == 0 || second == 0) continue;
				final double score = Math.min(upper / first, lower / second);
				if (score > best) {
					best = score;
					split = i;
				}
			}
			if (split > 0) {
				final Font wrapped = small.deriveFont((float) (11 * Math.min(1, best)));
				fit(g, text.substring(0, split), wrapped, color, 0, 24, upper, 10, align);
				fit(g, text.substring(split + 1).stripLeading(), wrapped, color, 0, 35, lower, 10, align);
				return;
			}
		}
		fit(g, text, font, color, 0, 27, single, 18, align);
	}

	private static void drawTransfer(Graphics2D g, Transfer transfer, boolean passed) {
		final Color transferColor = passed ? PASSED_STATION_GRAY : new Color(transfer.color() & 0xFFFFFF);
		g.setColor(transferColor);
		g.fill(rounded(0, 0, 44, 24, 3.871));
		if (numberedLine(transfer.code(), transfer.name())) {
			fit(g, transfer.code(), regular().deriveFont(18.6F), Color.WHITE, 1, 0, 22, 24, Align.CENTER);
			fit(g, "号线", regular().deriveFont(9.3F), Color.WHITE, 23, 1, 20, 11, Align.LEFT);
			fit(g, "Line " + transfer.code(), latin(7), Color.WHITE, 23, 13, 20, 9, Align.LEFT);
		} else {
			fit(g, transfer.name().cjk().isBlank() ? transfer.code() : transfer.name().cjk(),
					regular().deriveFont(11.8F), Color.WHITE, 2, 2, 40, 11, Align.CENTER);
			fit(g, transfer.name().latin(), latin(7), Color.WHITE, 2, 14, 40, 8, Align.CENTER);
		}
	}

	static void drawDirection(Graphics2D g, TextPair destination, boolean leftward,
			double rightEdge, double top, double scale) {
		if (destination.cjk().isBlank() && destination.latin().isBlank()) return;
		final String chinese = destination.cjk().isBlank() ? "" : destination.cjk()
				+ (destination.cjk().endsWith("方向") ? "" : "方向");
		final String english = destination.latin().isBlank() ? "" : destination.latin().startsWith("Towards ")
				? destination.latin() : "Towards " + destination.latin();
		final Font chineseFont = regular().deriveFont((float) (28 * scale));
		final Font englishFont = latin((float) (14 * scale));
		final double textWidth = Math.max(inkWidth(g, chineseFont, chinese), inkWidth(g, englishFont, english));
		final double arrowWidth = 50.566 * scale;
		final double arrowHeight = 40 * scale;
		final double gap = 12 * scale;
		final double textX = leftward ? rightEdge - textWidth : rightEdge - arrowWidth - gap - textWidth;
		final double arrowX = leftward ? textX - gap - arrowWidth : rightEdge - arrowWidth;
		if (!chinese.isBlank()) {
			final double x = leftward ? textX : textX + textWidth - inkWidth(g, chineseFont, chinese);
			drawInkText(g, chinese, chineseFont, x, top + 4 * scale);
		}
		if (!english.isBlank()) {
			final double x = leftward ? textX : textX + textWidth - inkWidth(g, englishFont, english);
			drawInkText(g, english, englishFont, x, top + 30 * scale);
		}
		drawDirectionArrow(g, arrowX, top, arrowWidth, arrowHeight, !leftward);
	}

	private static double inkWidth(Graphics2D g, Font font, String value) {
		return value.isBlank() ? 0 : font.createGlyphVector(g.getFontRenderContext(), value).getVisualBounds().getWidth();
	}

	private static void drawInkText(Graphics2D g, String value, Font font, double x, double y) {
		final Rectangle2D ink = font.createGlyphVector(g.getFontRenderContext(), value).getVisualBounds();
		g.setColor(Color.BLACK);
		g.setFont(font);
		g.drawString(value, (float) (x - ink.getX()), (float) (y - ink.getY()));
	}

	private static void drawRouteLabel(Graphics2D g, SignSpec s, double x, Color line) {
		if (s.lineCode().isBlank() && s.routeName().cjk().isBlank() && s.routeName().latin().isBlank()) return;
		// Figma line badge: 68x34 at y=409. Scale its existing contents together.
		final Graphics2D badge = (Graphics2D) g.create();
		final double sx = 68D / 84D;
		final double sy = 34D / 45D;
		badge.translate(x + 6 - x * sx, 409 - 506 * sy);
		badge.scale(sx, sy);
		drawRouteLabelGeometry(badge, s, x, line);
		badge.dispose();
	}

	private static void drawRouteLabelGeometry(Graphics2D g, SignSpec s, double x, Color line) {
		g.setColor(line);
		// The 84x45 drawing is scaled to 68x34; 5.25 here yields a ~4px Figma radius.
		g.fill(rounded(x, 506, 84, 45, 5.25));
		if (!numberedLine(s.lineCode(), s.routeName())) {
			final String name = s.routeName().cjk().isBlank() ? s.lineCode() : s.routeName().cjk();
			fit(g, name, regular().deriveFont(20F), Color.WHITE, x + 3, 508, 78, 22, Align.CENTER);
			fit(g, s.routeName().latin(), latin(11), Color.WHITE, x + 3, 530, 78, 17, Align.CENTER);
		} else {
			fit(g, s.lineCode(), regular().deriveFont(36F), Color.WHITE, x + 3, 509, 41, 32, Align.CENTER);
			String lineName = s.routeName().cjk();
			if (lineName.startsWith(s.lineCode())) lineName = lineName.substring(s.lineCode().length()).trim();
			if (lineName.isBlank()) lineName = "号线";
			fit(g, lineName, regular().deriveFont(16F), Color.WHITE, x + 46, 509, 37, 21, Align.CENTER);
			fit(g, s.routeName().latin().isBlank() ? "Line " + s.lineCode() : s.routeName().latin(),
					latin(11), Color.WHITE, x + 46, 529, 37, 17, Align.CENTER);
		}
	}

	private static boolean numberedLine(String code, TextPair name) {
		return code.matches("[0-9]+") &&
				(name.cjk().isBlank() || name.cjk().equals(code) || name.cjk().matches(".*[0-9]+号线"));
	}

	private static void drawTerminal(Graphics2D g, SignSpec s) {
		final double center = Math.max(1, s.routePanels()) * 320D - s.routeSegmentStart() * 640D;
		final Font tracked = regular().deriveFont(86F).deriveFont(Map.of(TextAttribute.TRACKING, 0.32F));
		fit(g, "终点站", tracked, Color.BLACK, center - 230, 333, 460, 106, Align.CENTER);
		final Font terminalLatin = latin(40).deriveFont(Map.of(TextAttribute.TRACKING, -0.1F));
		fit(g, "Terminal", terminalLatin, Color.BLACK, center - 220, 423, 440, 50, Align.CENTER);
		g.setColor(Color.BLACK);
		g.fill(new Rectangle2D.Double(center - 319, 453, 159, 6));
		g.fill(new Rectangle2D.Double(center + 160, 453, 159, 6));
	}

	private static void drawStationBadge(Graphics2D g, String lineCode, String stationCode,
			double x, double y, double width, double height, Color line) {
		final StationCodeDisplay code = StationCodeDisplay.parse(lineCode, stationCode);
		if (code.line().isEmpty() && code.number().isEmpty()) return;
		g.setColor(line);
		g.setStroke(new BasicStroke(width > 50 ? 3F : 2F));
		g.draw(rounded(x + 1, y + 1, width - 2, height - 2, (height - 2) / 2));
		g.fill(new Rectangle2D.Double(x + width / 2 - 1, y + 2, 2, height - 4));
		final Color textColor = line.equals(PASSED_STATION_GRAY) ? PASSED_STATION_GRAY : Color.BLACK;
		fit(g, code.line(), regular().deriveFont((float) (height * 0.67)), textColor,
				x + 2, y + 2, width / 2 - 4, height - 4, Align.CENTER);
		fit(g, code.number(), regular().deriveFont((float) (height * 0.67)), textColor,
				x + width / 2 + 2, y + 2, width / 2 - 4, height - 4, Align.CENTER);
	}

	private static RoundRectangle2D.Double rounded(double x, double y, double width, double height, double radius) {
		// Java2D takes an arc diameter; Figma's border-radius is a radius.
		return new RoundRectangle2D.Double(x, y, width, height, radius * 2, radius * 2);
	}

	private static void drawArrow(Graphics2D g, double x, double y, double width, double height, boolean right) {
		// Scale the original 48 × 39 door arrow path.
		final Path2D.Double arrow = new Path2D.Double();
		arrow.moveTo(18.064, 39);
		arrow.lineTo(27.314, 39);
		arrow.lineTo(48, 19.5);
		arrow.lineTo(27.314, 0);
		arrow.lineTo(18.064, 0);
		arrow.lineTo(35.568, 16);
		arrow.lineTo(0, 16);
		arrow.lineTo(0, 23);
		arrow.lineTo(35.568, 23);
		arrow.closePath();
		final Graphics2D icon = (Graphics2D) g.create();
		icon.translate(right ? x : x + width, y);
		if (!right) icon.scale(-1, 1);
		icon.scale(width / 48, height / 39);
		icon.setColor(Color.BLACK);
		icon.fill(arrow);
		icon.dispose();
	}

	private static void drawDirectionArrow(Graphics2D g, double x, double y,
			double width, double height, boolean right) {
		// Exact SVG path from Figma 2529:3921; the left variant mirrors this arrow alone.
		final Path2D.Double arrow = new Path2D.Double();
		arrow.moveTo(19.403, 40);
		arrow.lineTo(30.0752, 40);
		arrow.lineTo(50.566, 20);
		arrow.lineTo(30.0752, 0);
		arrow.lineTo(19.403, 0);
		arrow.lineTo(36.7419, 16.5457);
		arrow.lineTo(0, 16.5457);
		arrow.lineTo(0, 23.4543);
		arrow.lineTo(36.7419, 23.4543);
		arrow.closePath();
		final Graphics2D icon = (Graphics2D) g.create();
		icon.translate(right ? x : x + width, y);
		if (!right) icon.scale(-1, 1);
		icon.scale(width / 50.566, height / 40);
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
		if (regular == null) regular = load(null, "font/noto_sans_sc_regular.ttf");
		return regular;
	}

	private static Font arimo(float size) {
		if (arimo == null) arimo = load(null, "font/arimo_regular.ttf");
		return arimo.deriveFont(size);
	}

	private static Font latin(float size) {
		if (inder == null) inder = load(null, "font/inder_regular.ttf");
		return inder.deriveFont(size);
	}

	private static Font load(ResourceManager resources, String path) {
		// The offline sign preview runs without a Minecraft resource manager.
		if (resources == null) return new Font(Font.SANS_SERIF, Font.PLAIN, 20);
		try (InputStream stream = resources.getResource(
				//? if <1.19 {
				/*
				new ResourceLocation("hibarirail", path)).getInputStream()) {
				*/
				//? } else {
				new ResourceLocation("hibarirail", path)).orElseThrow().open()) {
				//? }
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

	record Transfer(String code, TextPair name, int color) { }
	record NumberSpec(String number, int lineColor) { }

	record Stop(TextPair name, String code, boolean current, boolean passed,
			boolean express, List<Transfer> transfers, boolean inactive) {
		Stop(TextPair name, String code, boolean current, boolean passed,
				boolean express, List<Transfer> transfers) {
			this(name, code, current, passed, express, transfers, false);
		}
		Stop {
			transfers = List.copyOf(transfers);
		}
	}

	record BranchSpec(List<Stop> branchStops, int junctionMainIndex,
			boolean rightSide, boolean sharedCurrent,
			TextPair mainDestination, TextPair branchDestination) {
		BranchSpec {
			branchStops = PsdDisplayCache.stops(branchStops);
		}
	}

	record BranchNext(TextPair next, TextPair destination) { }

	record SignSpec(Kind kind, int panels, int routePanels, int routeSegmentStart,
			int lineColor, String lineCode, String stationCode, String platform,
			TextPair routeName, TextPair destination, TextPair current, TextPair next,
			List<Stop> stops, boolean leftward,
			BranchSpec branch, List<BranchNext> branchNext) {
		// Every column of the blank cap is identical. Keep its full vertical resolution
		// and reuse the same one-column tile across stations, sides and display modes.
		static SignSpec blank(int lineColor) {
			return new SignSpec(Kind.BLANK, 1, 0, 0, lineColor, "", "", "",
					TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, TextPair.EMPTY, List.of(), false);
		}

		int tileCount() { return Math.max(1, Math.min(6, panels)); }
		int tileWidth() { return kind == Kind.BLANK ? 1 : PANEL_WIDTH * SCALE; }

		SignSpec(Kind kind, int panels, int routePanels, int routeSegmentStart,
				int lineColor, String lineCode, String stationCode, String platform,
				TextPair routeName, TextPair destination, TextPair current, TextPair next,
				List<Stop> stops, boolean leftward) {
			this(kind, panels, routePanels, routeSegmentStart, lineColor, lineCode, stationCode,
					platform, routeName, destination, current, next, stops, leftward, null, List.of());
		}
		SignSpec {
			stops = PsdDisplayCache.stops(stops);
			branchNext = List.copyOf(branchNext);
		}
	}
}
