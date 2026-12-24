package dev.hibari.client.render;

import net.minecraft.resources.ResourceLocation;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Route;
import org.mtr.core.data.RoutePlatformData;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Platform route-color strip texture, mirroring MTR's one-pixel-wide color strip. */
final class TransitColorStripCache {
	record Spec(List<Integer> colors) {
		Spec {
			colors = List.copyOf(colors);
		}
	}

	private static final AsyncPsdTextureCache<Spec> TEXTURES =
			new AsyncPsdTextureCache<>("transit_color_strip_", 64, 4, TransitColorStripCache::compose);

	private TransitColorStripCache() { }

	static void invalidate(boolean keepTextures) {
		TEXTURES.invalidate(keepTextures, () -> { });
	}

	static ResourceLocation get(long platformId) {
		if (platformId == 0) return null;
		final List<Route> routes = new ArrayList<>();
		for (final Route route : dev.hibari.client.screen.TransitStationData.routes()) {
			boolean serves = false;
			for (final RoutePlatformData entry : route.getRoutePlatforms()) {
				final Platform platform = entry.getPlatform();
				if (platform != null && platform.getId() == platformId) {
					serves = true;
					break;
				}
			}
			if (serves) routes.add(route);
		}
		if (routes.isEmpty()) return null;
		routes.sort(Comparator.comparingLong(Route::getId));
		final List<Integer> colors = new ArrayList<>(routes.size());
		for (final Route route : routes) colors.add(route.getColor());
		return TEXTURES.get(new Spec(colors));
	}

	private static BufferedImage compose(Spec spec) {
		final BufferedImage image = new BufferedImage(1, Math.max(1, spec.colors().size()), BufferedImage.TYPE_INT_ARGB);
		for (int index = 0; index < spec.colors().size(); index++) {
			image.setRGB(0, index, 0xFF000000 | spec.colors().get(index));
		}
		return image;
	}
}
