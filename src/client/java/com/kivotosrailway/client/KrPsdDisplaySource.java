package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdDisplayStyle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Client display-source contract. A future integration can translate its own network data here. */
interface KrPsdDisplaySource {
	KrPsdDisplaySnapshot read(KrPsdDisplayStyle style, long platformId, Direction front, BlockPos displayPos);

	KrPsdDisplaySnapshot withAllRoutes(KrPsdDisplaySnapshot display);

	boolean needsRefresh(long lastRefreshTime);
}
