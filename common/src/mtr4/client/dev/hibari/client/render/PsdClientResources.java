package dev.hibari.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

/** MTR 4 client tick bridge for the shared Guangzhou sign and texture caches. */
public final class PsdClientResources {
	private static long frame;
	private static long lastTick = Long.MIN_VALUE;
	private static long dataRevision;
	private static java.lang.ref.WeakReference<Level> world = new java.lang.ref.WeakReference<>(null);

	private PsdClientResources() { }

	static void tick(Level level) {
		if (level == null) return;
		if (world.get() != level) {
			clear();
			world = new java.lang.ref.WeakReference<>(level);
		}
		final long gameTime = level.getGameTime();
		if (gameTime == lastTick) return;
		lastTick = gameTime;
		frame = gameTime;
		AsyncPsdTextureCache.uploadOne();
		GuangzhouPsdTextureCache.tick();
	}

	static long frame() { return frame; }

	static boolean expired(long lastSeen) { return frame - lastSeen >= 2; }

	static long dataRevision() { return dataRevision; }

	public static void dataChanged() {
		dataRevision++;
	}

	static void reload() {
		reload(world.get() != null && world.get() == Minecraft.getInstance().level);
	}

	private static void reload(boolean keepTextures) {
		TransitCoverRenderer.clearRenderState();
		GuangzhouPsdTextureCache.invalidate(keepTextures);
		HoshinoPsdSignTextureCache.invalidate(keepTextures);
		TokyuPsdTextureCache.invalidate(keepTextures);
		LanzhouPsdSignTextureCache.invalidate(keepTextures);
		LanzhouPsdRouteTextureCache.invalidate(keepTextures);
		TransitColorStripCache.invalidate(keepTextures);
		TransitTokyuSigns.clearRuns();
		TransitLanzhouSigns.clearRuns();
		if (keepTextures) {
			PsdDisplayCache.reloadSigns();
		} else {
			PsdDisplayCache.invalidate();
			PsdRouteVisibility.invalidate();
		}
		TransitPlatformLookup.clear();
		TransitWaistSupply.clear();
	}

	static void clear() {
		world.clear();
		reload(false);
		frame = 0;
		lastTick = Long.MIN_VALUE;
	}
}
