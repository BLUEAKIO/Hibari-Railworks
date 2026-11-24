package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

/** Draws PSD artwork off-thread; only texture registration and eviction touch the render thread. */
final class KrAsyncPsdTextureCache<S> {
	private static final ResourceLocation PENDING = new ResourceLocation("mtr", "textures/block/transparent.png");
	private static final ExecutorService DRAWER = Executors.newSingleThreadExecutor(task -> {
		final Thread thread = new Thread(task, "kr-psd-texture");
		thread.setDaemon(true);
		return thread;
	});
	private final Map<S, ResourceLocation> ready = new LinkedHashMap<>(16, 0.75F, true);
	private final Map<S, Long> pending = new HashMap<>();
	private final Set<S> failed = new HashSet<>();
	private final String prefix;
	private final int capacity;
	private final Runnable prepare;
	private final Function<S, BufferedImage> draw;
	private volatile long revision;
	private long nextId;

	KrAsyncPsdTextureCache(String prefix, int capacity, Runnable prepare, Function<S, BufferedImage> draw) {
		this.prefix = prefix;
		this.capacity = capacity;
		this.prepare = prepare;
		this.draw = draw;
	}

	ResourceLocation get(S spec) {
		final ResourceLocation cached = ready.get(spec);
		if (cached != null) return cached;
		if (pending.containsKey(spec) || failed.contains(spec)) return PENDING;
		if (pending.size() >= Math.min(capacity, 16)) return PENDING;
		// Resource-manager reads and font loading stay on the client thread.
		prepare.run();
		final long requestedRevision = revision;
		pending.put(spec, requestedRevision);
		CompletableFuture.supplyAsync(() -> requestedRevision == revision ? pixels(draw.apply(spec)) : null, DRAWER)
				.whenComplete((image, error) -> Minecraft.getInstance().execute(() -> {
					pending.remove(spec, requestedRevision);
					if (requestedRevision != revision) {
						if (image != null) image.close();
						return;
					}
					if (error != null || image == null) {
						failed.add(spec);
						KivotosRailwayMod.LOGGER.error("Failed to draw KR platform-door texture {}", prefix, error);
						return;
					}
					final ResourceLocation id = new ResourceLocation(KivotosRailwayMod.MOD_ID, prefix + nextId++);
					final DynamicTexture texture = new DynamicTexture(image);
					texture.setFilter(true, false);
					Minecraft.getInstance().getTextureManager().register(id, texture);
					ready.put(spec, id);
					if (ready.size() > capacity) {
						final S oldest = ready.keySet().iterator().next();
						Minecraft.getInstance().getTextureManager().release(ready.remove(oldest));
					}
				}));
		return PENDING;
	}

	void invalidate() {
		revision++;
		ready.values().forEach(Minecraft.getInstance().getTextureManager()::release);
		ready.clear();
		pending.clear();
		failed.clear();
	}

	private static NativeImage pixels(BufferedImage image) {
		final NativeImage result = new NativeImage(NativeImage.Format.RGBA, image.getWidth(), image.getHeight(), false);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				final int argb = image.getRGB(x, y);
				result.setPixelRGBA(x, y, argb & 0xFF00FF00 | (argb & 0x00FF0000) >>> 16 | (argb & 0x000000FF) << 16);
			}
		}
		image.flush();
		return result;
	}
}
