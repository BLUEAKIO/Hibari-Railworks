package com.kivotosrailway.client;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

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
		for (int segment = 0; segment < 2; segment++) {
			final var spec = new KrTokyuPsdTextureCache.SignSpec(KrTokyuPsdTextureCache.Kind.ROUTE,
					segment == 0 ? 8 : 1, 9, segment * 8, new Color(0x1B92CD).getRGB(),
					"ME", "07", "06", "08", "2", route, current, adjacent, current, adjacent,
					stops, true, true);
			ImageIO.write((BufferedImage) compose.invoke(null, spec), "png",
					new File(args[0], "route-segment-" + segment + ".png"));
		}
	}

	private static void set(Class<?> owner, String name, Object value) throws Exception {
		final Field field = owner.getDeclaredField(name);
		field.setAccessible(true);
		field.set(null, value);
	}
}
