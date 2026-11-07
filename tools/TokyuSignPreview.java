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
		set(cache, "medium", Font.createFont(Font.TRUETYPE_FONT, new File(args[2])));
		set(cache, "sans", Font.createFont(Font.TRUETYPE_FONT, new File(args[3])));
		final Method compose = cache.getDeclaredMethod("compose", KrTokyuPsdTextureCache.SignSpec.class);
		compose.setAccessible(true);
		final var current = new KrTokyuPsdTextureCache.TextPair("莫拉曼尔克镇", "Mulmanrk Town");
		final var adjacent = new KrTokyuPsdTextureCache.TextPair("长平", "Mountain View Residence");
		final var route = new KrTokyuPsdTextureCache.TextPair("远郊线", "Exurban Line");
		final var stops = List.of(
				new KrTokyuPsdTextureCache.Stop(new KrTokyuPsdTextureCache.TextPair("网谷", "Amiya"), "11", false),
				new KrTokyuPsdTextureCache.Stop(new KrTokyuPsdTextureCache.TextPair("金杰路", "Jinjie Road"), "10", false),
				new KrTokyuPsdTextureCache.Stop(current, "09", true),
				new KrTokyuPsdTextureCache.Stop(new KrTokyuPsdTextureCache.TextPair("针林码头", "Sprucehaven"), "08", false),
				new KrTokyuPsdTextureCache.Stop(new KrTokyuPsdTextureCache.TextPair("碎云工业园", "Suiyun Industrial Park"), "07", false));
		for (final var kind : KrTokyuPsdTextureCache.Kind.values()) {
			final var spec = new KrTokyuPsdTextureCache.SignSpec(kind,
					kind == KrTokyuPsdTextureCache.Kind.ROUTE ? 3 : kind == KrTokyuPsdTextureCache.Kind.END ? 1 : 2,
					new Color(0x1B92CD).getRGB(), "ME", "07", "06", "08", "2",
					route, current, adjacent, current, adjacent, stops, true, true);
			final BufferedImage image = (BufferedImage) compose.invoke(null, spec);
			ImageIO.write(image, "png", new File(args[0], kind.name().toLowerCase() + ".png"));
		}
	}

	private static void set(Class<?> owner, String name, Object value) throws Exception {
		final Field field = owner.getDeclaredField(name);
		field.setAccessible(true);
		field.set(null, value);
	}
}
