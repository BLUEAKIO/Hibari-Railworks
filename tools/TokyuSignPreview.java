package dev.hibari.client.render;

import dev.hibari.client.render.TokyuPsdTextureCache.Transfer;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/** Local preview of the Tokyu sign layouts without starting Minecraft. */
public final class TokyuSignPreview {
	public static void main(String[] args) throws Exception {
		final Class<TokyuPsdTextureCache> cache = TokyuPsdTextureCache.class;
		set(cache, "arrowImage", ImageIO.read(new File(args[1])));
		set(cache, "directionArrowImage", ImageIO.read(new File(args[5])));
		set(cache, "routeDividerImage", ImageIO.read(new File(args[6])));
		set(cache, "routeBeltImage", ImageIO.read(new File(args[7])));
		set(cache, "medium", Font.createFont(Font.TRUETYPE_FONT, new File(args[2])));
		set(cache, "sans", Font.createFont(Font.TRUETYPE_FONT, new File(args[3])));
		set(cache, "heavy", Font.createFont(Font.TRUETYPE_FONT, new File(args[4])));
		final Method compose = cache.getDeclaredMethod("compose", TokyuPsdTextureCache.SignSpec.class);
		compose.setAccessible(true);
		final var current = new TokyuPsdTextureCache.TextPair("莫拉曼尔克镇", "Mulmanrk Town");
		final var adjacent = new TokyuPsdTextureCache.TextPair("长平", "Mountain View Residence");
		final var routeCurrent = new TokyuPsdTextureCache.TextPair("莫拉曼尔克镇", "Mountain View Residence");
		final var route = new TokyuPsdTextureCache.TextPair("远郊线", "Exurban Line");
		final var stops = List.of(
				new TokyuPsdTextureCache.Stop(new TokyuPsdTextureCache.TextPair("网谷", "Amiya"), "08", false),
				new TokyuPsdTextureCache.Stop(new TokyuPsdTextureCache.TextPair("金杰路", "Jinjie Road"), "09", false,
						List.of(new Transfer(0xFF8000, "XB"))),
				new TokyuPsdTextureCache.Stop(routeCurrent, "10", true,
						List.of(new Transfer(0xBA9887, "MK"), new Transfer(0xC7E6DE, "HK"))),
				new TokyuPsdTextureCache.Stop(new TokyuPsdTextureCache.TextPair("针林码头", "Sprucehaven"), "11", false,
						List.of(new Transfer(0xFF0000, "C"), new Transfer(0xA20000, "S1"), new Transfer(0xC7E6DE, "HK"))),
				new TokyuPsdTextureCache.Stop(new TokyuPsdTextureCache.TextPair("碎云工业园", "Suiyun Industrial Park"), "12", false),
				new TokyuPsdTextureCache.Stop(new TokyuPsdTextureCache.TextPair("长平", "Changping"), "13", false));
		for (final var kind : TokyuPsdTextureCache.Kind.values()) {
			for (final boolean leftward : new boolean[]{true, false}) {
				final var spec = new TokyuPsdTextureCache.SignSpec(kind,
						kind == TokyuPsdTextureCache.Kind.ROUTE || kind == TokyuPsdTextureCache.Kind.DIRECTION
								? 3 : kind == TokyuPsdTextureCache.Kind.END ? 1 : 2,
						kind == TokyuPsdTextureCache.Kind.ROUTE ? 3 : 0, 0,
						new Color(0x1B92CD).getRGB(), "ME", "07", "06", "08", "2",
						route, current, adjacent, current, adjacent, stops, leftward);
				final BufferedImage image = (BufferedImage) compose.invoke(null, spec);
				if ((image.getRGB(0, 308) & 0xFFFFFF) != 0xFFFFFF ||
						(image.getRGB(0, 320) & 0xFFFFFF) != 0x1B92CD) {
					throw new AssertionError("Missing Tokyu belt edge for " + kind);
				}
				ImageIO.write(image, "png", new File(args[0], kind.name().toLowerCase()
						+ (leftward ? "-left" : "-right") + ".png"));
				if (kind == TokyuPsdTextureCache.Kind.DIRECTION) {
					// This group fits on two panels. The third panel adds space, not scale.
					final var pair = new TokyuPsdTextureCache.SignSpec(kind, 2, 0, 0, spec.lineColor(),
							"ME", "07", "06", "08", "2", route, current, adjacent, current, adjacent, stops, leftward);
					final BufferedImage two = (BufferedImage) compose.invoke(null, pair);
					final int offset = leftward ? 0 : image.getWidth() - two.getWidth();
					if (two.getWidth() != 768 || !Arrays.equals(two.getRGB(0, 0, 768, 384, null, 0, 768),
							image.getRGB(offset, 0, 768, 384, null, 0, 768))) {
						throw new AssertionError("Two-panel direction sign changed scale or alignment: left=" + leftward);
					}
					ImageIO.write(two, "png", new File(args[0], "direction-two-" + (leftward ? "left" : "right") + ".png"));
					for (int panels : new int[]{2, 3}) {
						final var noCodes = new TokyuPsdTextureCache.SignSpec(kind, panels, 0, 0, spec.lineColor(),
								"", "", "", "", spec.platform(), route, current, adjacent, current, adjacent, List.of(), leftward);
						final BufferedImage plain = (BufferedImage) compose.invoke(null, noCodes);
						checkUncodedDirection(panels == 2 ? two : image, plain, leftward);
						ImageIO.write(plain, "png", new File(args[0], "direction-no-codes-" + panels
								+ (leftward ? "-left" : "-right") + ".png"));
					}
				}
				if (kind == TokyuPsdTextureCache.Kind.DOOR) {
					// Offline composite of the separate lit face; this is not a game screenshot.
					final BufferedImage lit = new BufferedImage(image.getWidth(), image.getHeight(),
							BufferedImage.TYPE_INT_ARGB);
					final Graphics2D graphics = lit.createGraphics();
					graphics.drawImage(image, 0, 0, null);
					graphics.setColor(new Color(PsdLampRenderer.TOKYU.litRgb));
					graphics.fillRect(image.getWidth() / 2 - 25, 371, 50, 13);
					graphics.dispose();
					ImageIO.write(lit, "png", new File(args[0], "door-lit"
							+ (leftward ? "-left" : "-right") + ".png"));
				}
			}
		}
		for (final boolean leftward : new boolean[]{true, false}) {
			for (final boolean start : new boolean[]{true, false}) {
				final var spec = new TokyuPsdTextureCache.SignSpec(TokyuPsdTextureCache.Kind.DOOR,
						2, 0, 0, new Color(0x1B92CD).getRGB(), "ME", "07",
						start ? "" : "06", start ? "08" : "", "2", route, current,
						start ? TokyuPsdTextureCache.TextPair.EMPTY : adjacent, current,
						start ? adjacent : TokyuPsdTextureCache.TextPair.EMPTY,
						List.of(), leftward);
				ImageIO.write((BufferedImage) compose.invoke(null, spec), "png",
						new File(args[0], "door-" + (start ? "start" : "terminal")
								+ (leftward ? "-left" : "-right") + ".png"));
			}
		}
		final var reference = new TokyuPsdTextureCache.SignSpec(TokyuPsdTextureCache.Kind.ROUTE,
				3, 3, 0, new Color(0x1B92CD).getRGB(), "ME", "10", "09", "11", "2",
				route, current, adjacent, current, adjacent,
				List.of(stops.get(1), stops.get(2), stops.get(3), stops.get(4)), false);
		final BufferedImage referenceImage = (BufferedImage) compose.invoke(null, reference);
		ImageIO.write(referenceImage, "png",
				new File(args[0], "route-reference.png"));
		final var reverse = new TokyuPsdTextureCache.SignSpec(TokyuPsdTextureCache.Kind.ROUTE,
				3, 3, 0, new Color(0x1B92CD).getRGB(), "ME", "10", "09", "11", "2",
				route, current, adjacent, current, adjacent,
				List.of(stops.get(1), stops.get(2), stops.get(3), stops.get(4)), true);
		final BufferedImage reverseImage = (BufferedImage) compose.invoke(null, reverse);
		ImageIO.write(reverseImage, "png", new File(args[0], "route-reference-left.png"));
		if (!isRed(referenceImage, 390, 180) || !isRed(reverseImage, 727, 180)
				|| isRed(reverseImage, 390, 180)) {
			throw new AssertionError("Route stations did not reverse with the arrow");
		}
		final var many = List.of(new Transfer(0xFF8000, "02"), new Transfer(0xBA9887, ""), new Transfer(0x048C67, "4"),
				new Transfer(0xA20000, "S1"), new Transfer(0x7455B5, ""), new Transfer(0x127FBA, "12"));
		final var interchange = new TokyuPsdTextureCache.Stop(routeCurrent, "", true, many);
		final var sample = new TokyuPsdTextureCache.SignSpec(TokyuPsdTextureCache.Kind.ROUTE,
				2, 2, 0, reference.lineColor(), "", "", "", "", "2", route, current, adjacent, current, adjacent,
				List.of(stops.get(1), interchange, stops.get(4)), false);
		final BufferedImage sampleImage = (BufferedImage) compose.invoke(null, sample);
		ImageIO.write(sampleImage, "png", new File(args[0], "route-mixed-transfers.png"));
		if (hasBadgeInk(sampleImage, 384) || (sampleImage.getRGB(384, 321) & 0xFFFFFF) != 0x1B92CD
				|| (sampleImage.getRGB(339, 358) & 0xFFFFFF) != 0xBA9887
				|| (sampleImage.getRGB(429, 358) & 0xFFFFFF) != 0x7455B5) {
			throw new AssertionError("Uncoded station and transfer frames must keep their own colors");
		}
		final var unnamed = new TokyuPsdTextureCache.SignSpec(TokyuPsdTextureCache.Kind.ROUTE,
				2, 2, 0, reference.lineColor(), "", "", "", "", "2", route, current, adjacent, current, adjacent,
				List.of(new TokyuPsdTextureCache.Stop(TokyuPsdTextureCache.TextPair.EMPTY, "", true, many)), true);
		final BufferedImage unnamedImage = (BufferedImage) compose.invoke(null, unnamed);
		if (!Arrays.equals(sampleImage.getRGB(292, 300, 184, 84, null, 0, 184),
				unnamedImage.getRGB(292, 300, 184, 84, null, 0, 184))) {
			throw new AssertionError("A single unnamed stop lost its station or transfer frames");
		}
		final var shortCurrent = new TokyuPsdTextureCache.SignSpec(TokyuPsdTextureCache.Kind.ROUTE,
				3, 3, 0, new Color(0x1B92CD).getRGB(), "ME", "09", "08", "10", "2",
				route, current, adjacent, current, adjacent,
				List.of(new TokyuPsdTextureCache.Stop(stops.get(1).name(), "09", true),
						new TokyuPsdTextureCache.Stop(stops.get(2).name(), "10", false),
						stops.get(3), stops.get(4)), false);
		final BufferedImage shortImage = (BufferedImage) compose.invoke(null, shortCurrent);
		ImageIO.write(shortImage, "png", new File(args[0], "route-short-current.png"));
		if (isRed(shortImage, 54, 180) || !isRed(shortImage, 54, 230)) {
			throw new AssertionError("Current-station box did not follow the station name height");
		}
		final var longRoute = IntStream.range(0, 24).mapToObj(index ->
				new TokyuPsdTextureCache.Stop(
						new TokyuPsdTextureCache.TextPair("车站" + (index + 1), "Station " + (index + 1)),
						String.format("%02d", index + 1), index == 12, index % 5 == 2 ? many : List.of())).toList();
		final BufferedImage[] routeSegments = new BufferedImage[2];
		for (int segment = 0; segment < 2; segment++) {
			final var spec = new TokyuPsdTextureCache.SignSpec(TokyuPsdTextureCache.Kind.ROUTE,
					segment == 0 ? 8 : 1, 9, segment * 8, new Color(0x1B92CD).getRGB(),
					"ME", "07", "06", "08", "2", route, current, adjacent, current, adjacent,
					longRoute, true);
			routeSegments[segment] = (BufferedImage) compose.invoke(null, spec);
			ImageIO.write(routeSegments[segment], "png",
					new File(args[0], "route-segment-" + segment + ".png"));
		}
		for (int index = 0; index < longRoute.size(); index++) {
			final int absoluteX = Math.round(70 + (longRoute.size() - 1 - index)
					* (9 * 384 - 140F) / (longRoute.size() - 1));
			final int segment = absoluteX / (8 * 384);
			final int localX = absoluteX - segment * 8 * 384;
			if (!hasBadgeInk(routeSegments[segment], localX)) {
				throw new AssertionError("Missing route stop " + (index + 1) + " in segment " + segment);
			}
		}
		final var compact = new TokyuPsdTextureCache.SignSpec(TokyuPsdTextureCache.Kind.ROUTE,
				3, 3, 0, new Color(0x1B92CD).getRGB(), "ME", "07", "06", "08", "2",
				route, current, adjacent, current, adjacent, longRoute, true);
		final BufferedImage compactImage = (BufferedImage) compose.invoke(null, compact);
		ImageIO.write(compactImage, "png", new File(args[0], "route-compact.png"));
		for (int index = 0; index < longRoute.size(); index++) {
			final int x = Math.round(70 + (longRoute.size() - 1 - index)
					* (3 * 384 - 140F) / (longRoute.size() - 1));
			if (!hasBadgeInk(compactImage, x)) {
				throw new AssertionError("Missing compact route stop " + (index + 1));
			}
		}
	}

	private static void checkUncodedDirection(BufferedImage coded, BufferedImage plain, boolean left) {
		// In the reference pair the arrow and platform stay put, and the entire label moves 252/2 px.
		final int symbols = left ? 0 : coded.getWidth() - 260;
		final int label = left ? 390 : coded.getWidth() - 730;
		if (!Arrays.equals(coded.getRGB(symbols, 140, 260, 160, null, 0, 260),
				plain.getRGB(symbols, 140, 260, 160, null, 0, 260)) ||
				!Arrays.equals(coded.getRGB(label, 140, 340, 160, null, 0, 340),
						plain.getRGB(label + (left ? -126 : 126), 140, 340, 160, null, 0, 340))) {
			throw new AssertionError("Unexpected uncoded direction layout: width=" + plain.getWidth() + ", left=" + left);
		}
	}

	private static boolean isRed(BufferedImage image, int x, int y) {
		return (image.getRGB(x, y) & 0xFFFFFF) == 0xFF0000;
	}

	private static boolean hasBadgeInk(BufferedImage image, int centerX) {
		for (int x = Math.max(0, centerX - 16); x <= Math.min(image.getWidth() - 1, centerX + 16); x++) {
			for (int y = 317; y < 337; y++) {
				if ((image.getRGB(x, y) & 0xFFFFFF) == 0xFFFFFF) return true;
			}
		}
		return false;
	}

	private static void set(Class<?> owner, String name, Object value) throws Exception {
		final Field field = owner.getDeclaredField(name);
		field.setAccessible(true);
		field.set(null, value);
	}
}
