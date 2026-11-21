package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdDisplayStyle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.Objects;

/** One source-facing gateway for KR's world-space platform-door renderers. */
final class KrPsdDisplaySources {
	private static volatile KrPsdDisplaySource active = new KrYmtrPsdDisplayAdapter();

	private KrPsdDisplaySources() {
	}

	static void use(KrPsdDisplaySource source) {
		active = Objects.requireNonNull(source);
	}

	static KrPsdDisplaySnapshot read(KrPsdDisplayStyle style, long platformId, Direction front, BlockPos pos) {
		return active.read(style, platformId, front, pos);
	}

	static KrPsdDisplaySnapshot withAllRoutes(KrPsdDisplaySnapshot display) {
		return active.withAllRoutes(display);
	}

	static boolean needsRefresh(long lastRefreshTime) {
		return active.needsRefresh(lastRefreshTime);
	}
}
