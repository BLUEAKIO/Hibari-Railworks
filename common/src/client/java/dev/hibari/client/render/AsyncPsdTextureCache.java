package dev.hibari.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;

final class AsyncPsdTextureCache<Spec> {
	private static final ResourceLocation TRANSPARENT = new ResourceLocation("mtr", "textures/block/transparent.png");
	private static final int MAX_PENDING = 4;
	private static final ArrayDeque<Upload> UPLOADS = new ArrayDeque<>();
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Hibari PSD textures");
		thread.setDaemon(true);
		return thread;
	});
	private record Upload(AsyncPsdTextureCache<?> owner, CompletableFuture<NativeImage> image,
			Consumer<NativeImage> register) { }
	private record Entry(ResourceLocation id, long pixels) { }

	private final String prefix;
	private final int maxEntries;
	private final long maxPixels;
	private final Function<Spec, BufferedImage> compose;
	private final Map<Spec, Entry> textures = new LinkedHashMap<>(16, 0.75F, true);
	private final Set<Spec> pending = new HashSet<>();
	private final Map<Spec, Long> retryAfter = new LinkedHashMap<>();
	private final ArrayDeque<ResourceLocation> freeIds = new ArrayDeque<>();
	private long pixels;
	private int nextId;
	private ResourceManager resources;

	AsyncPsdTextureCache(String prefix, int maxEntries, int maxMiB, Function<Spec, BufferedImage> compose) {
		this.prefix = prefix;
		this.maxEntries = maxEntries;
		this.maxPixels = maxMiB * 1024L * 1024 / 4;
		this.compose = compose;
	}

	ResourceManager resources() {
		return resources;
	}

	ResourceLocation get(Spec spec) {
		Entry cached = textures.get(spec);
		if (cached != null) return cached.id();
		if (UPLOADS.size() >= MAX_PENDING || pending.contains(spec)) return TRANSPARENT;
		Long retry = retryAfter.get(spec);
		if (retry != null && System.nanoTime() - retry < 0) return TRANSPARENT;
		retryAfter.remove(spec);
		pending.add(spec);
		ResourceManager manager = Minecraft.getInstance().getResourceManager();
		CompletableFuture<NativeImage> image = CompletableFuture.supplyAsync(() -> {
			resources = manager;
			try {
				return NativeImageTransfer.copy(compose.apply(spec));
			} finally {
				resources = null;
			}
		}, WORKER);
		UPLOADS.addLast(new Upload(this, image, result -> register(spec, result)));
		return TRANSPARENT;
	}

	static void uploadOne() {
		Upload next = UPLOADS.peekFirst();
		if (next == null || !next.image().isDone()) return;
		UPLOADS.removeFirst();
		NativeImage image = null;
		try {
			image = next.image().join();
		} catch (RuntimeException failure) {
			LogUtils.getLogger().error("Could not compose {} texture", next.owner().prefix, failure);
		}
		next.register().accept(image);
	}

	private void register(Spec spec, NativeImage image) {
		pending.remove(spec);
		if (image == null) {
			backoff(spec);
			return;
		}
		long size = (long) image.getWidth() * image.getHeight();
		if (size > maxPixels) {
			image.close();
			backoff(spec);
			return;
		}
		var manager = Minecraft.getInstance().getTextureManager();
		while (textures.size() >= maxEntries || pixels + size > maxPixels) {
			var oldest = textures.values().iterator();
			Entry entry = oldest.next();
			oldest.remove();
			pixels -= entry.pixels();
			manager.release(entry.id());
			freeIds.addLast(entry.id());
		}
		ResourceLocation id = freeIds.isEmpty()
				? new ResourceLocation("hibarirail", "dynamic/" + prefix + nextId++) : freeIds.removeFirst();
		DynamicTexture texture = null;
		try {
			texture = new DynamicTexture(image);
			texture.setFilter(true, false);
			manager.register(id, texture);
		} catch (RuntimeException failure) {
			if (texture == null) image.close();
			else texture.close();
			freeIds.addLast(id);
			backoff(spec);
			LogUtils.getLogger().error("Could not upload {} texture", prefix, failure);
			return;
		}
		textures.put(spec, new Entry(id, size));
		pixels += size;
	}

	private void backoff(Spec spec) {
		if (retryAfter.size() >= maxEntries) retryAfter.remove(retryAfter.keySet().iterator().next());
		retryAfter.put(spec, System.nanoTime() + 30_000_000_000L);
	}

	void invalidate(Runnable clearAssets) {
		UPLOADS.removeIf(upload -> {
			if (upload.owner() != this) return false;
			upload.image().thenAccept(NativeImage::close);
			return true;
		});
		WORKER.execute(clearAssets);
		pending.clear();
		retryAfter.clear();
		textures.values().forEach(entry -> Minecraft.getInstance().getTextureManager().release(entry.id()));
		textures.clear();
		pixels = 0;
		freeIds.clear();
		nextId = 0;
	}
}
