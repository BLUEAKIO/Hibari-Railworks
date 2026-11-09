package com.kivotosrailway.client;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.stream.IntStream;

/** Local preview of the three Figma-sized sign layouts without starting Minecraft. */
public final class TokyuSignPreview {
	public static void main(String[] args) throws Exception {
		final Class<KrTokyuPsdTextureCache> cache = KrTokyuPsdTextureCache.class;
		set(cache, "arrowImage", ImageIO.read(new File(args[1])));
		set(cache, "directionArrowImage", ImageIO.read(new File(args[5])));
		set(cache, "routeDividerImage", ImageIO.read(new File(args[6])));
		set(cache, "routeBeltImage", ImageIO.read(new File(args[7])));
		set(cache, "medium", Font.createFont(Font.TRUETYPE_FONT, new File(args[2])));
		set(cache, "sans", Font.createFont(Font.TRUETYPE_FONT, new File(args[3])));
		set(cache, "heavy", Font.createFont(Font.TRUETYPE_FONT, new File(args[4])));
		final Method compose = cache.getDeclaredMethod("compose", KrTokyuPsdTextureCache.SignSpec.class);
		compose.setAccessible(true);
		final var current = new KrTokyuPsdTextureCache.TextPair("莫拉曼尔克镇", "Mulmanrk Town");
		final var adjacent = new KrTokyuPsdTextureCache.TextPair("长平", "Mountain View Residence");
		final var routeCurrent = new KrTokyuPsdTextureCache.TextPair("莫拉曼尔克镇", "Mountain View Residence");
		final var route = new KrTokyuPsdTextureCache.TextPair("远郊线", "Exurban Line");
		final var stops = List.of(
				new KrTokyuPsdTextureCache.Stop(new KrTokyuPsdTextureCache.TextPair("网谷", "Amiya"), "08", false),
				new KrTokyuPsdTextureCache.Stop(new KrTokyuPsdTextureCache.TextPair("金杰路", "Jinjie Road"), "09", false),
				new KrTokyuPsdTextureCache.Stop(routeCurrent, "10", true),
				new KrTokyuPsdTextureCache.Stop(new KrTokyuPsdTextureCache.TextPair("针林码头", "Sprucehaven"), "11", false),
				new KrTokyuPsdTextureCache.Stop(new KrTokyuPsdTextureCache.TextPair("碎云工业园", "Suiyun Industrial Park"), "12", false),
				new KrTokyuPsdTextureCache.Stop(new KrTokyuPsdTextureCache.TextPair("长平", "Changping"), "13", false));
		for (final var kind : KrTokyuPsdTextureCache.Kind.values()) {
			for (final boolean leftward : new boolean[]{true, false}) {
				final var spec = new KrTokyuPsdTextureCache.SignSpec(kind,
						kind == KrTokyuPsdTextureCache.Kind.ROUTE ? 3 : kind == KrTokyuPsdTextureCache.Kind.END ? 1 : 2,
						kind == KrTokyuPsdTextureCache.Kind.ROUTE ? 3 : 0, 0,
						new Color(0x1B92CD).getRGB(), "ME", "07", "06", "08", "2",
						route, current, adjacent, current, adjacent, stops, leftward, true);
				final BufferedImage image = (BufferedImage) compose.invoke(null, spec);
				ImageIO.write(image, "png", new File(args[0], kind.name().toLowerCase()
						+ (leftward ? "-left" : "-right") + ".png"));
			}
		}
		final var longRoute = IntStream.range(0, 24).mapToObj(index ->
				new KrTokyuPsdTextureCache.Stop(
						new KrTokyuPsdTextureCache.TextPair("车站" + (index + 1), "Station " + (index + 1)),
						String.format("%02d", index + 1), index == 12)).toList();
		final BufferedImage[] routeSegments = new BufferedImage[2];
		for (int segment = 0; segment < 2; segment++) {
			final var spec = new KrTokyuPsdTextureCache.SignSpec(KrTokyuPsdTextureCache.Kind.ROUTE,
					segment == 0 ? 8 : 1, 9, segment * 8, new Color(0x1B92CD).getRGB(),
					"ME", "07", "06", "08", "2", route, current, adjacent, current, adjacent,
					longRoute, true, true);
			routeSegments[segment] = (BufferedImage) compose.invoke(null, spec);
			ImageIO.write(routeSegments[segment], "png",
					new File(args[0], "route-segment-" + segment + ".png"));
		}
		for (int index = 0; index < longRoute.size(); index++) {
			final int absoluteX = Math.round(70 + index * (9 * 384 - 140F) / (longRoute.size() - 1));
			final int segment = absoluteX / (8 * 384);
			final int localX = absoluteX - segment * 8 * 384;
			if (!hasBadgeInk(routeSegments[segment], localX)) {
				throw new AssertionError("Missing route stop " + (index + 1) + " in segment " + segment);
			}
		}
		final var compact = new KrTokyuPsdTextureCache.SignSpec(KrTokyuPsdTextureCache.Kind.ROUTE,
				3, 3, 0, new Color(0x1B92CD).getRGB(), "ME", "07", "06", "08", "2",
				route, current, adjacent, current, adjacent, longRoute, true, true);
		final BufferedImage compactImage = (BufferedImage) compose.invoke(null, compact);
		ImageIO.write(compactImage, "png", new File(args[0], "route-compact.png"));
		for (int index = 0; index < longRoute.size(); index++) {
			final int x = Math.round(70 + index * (3 * 384 - 140F) / (longRoute.size() - 1));
			if (!hasBadgeInk(compactImage, x)) {
				throw new AssertionError("Missing compact route stop " + (index + 1));
			}
		}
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
