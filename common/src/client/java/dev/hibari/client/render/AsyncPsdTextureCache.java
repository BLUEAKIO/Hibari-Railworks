package dev.hibari.client.render;

import com.mojang.blaze3d.platform.NativeImage;
//? if <1.18 {
/*
import org.slf4j.LoggerFactory;
*/
//? } else {
import com.mojang.logging.LogUtils;
//? }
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
	//? if mtr4 {
	/*
	private static final ResourceLocation TRANSPARENT = null;
	*/
	//? } else {
	private static final ResourceLocation TRANSPARENT = PsdRenderBatch.TRANSPARENT;
	//? }
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Hibari PSD textures");
		thread.setDaemon(true);
		return thread;
	});
	private static final UploadQueue SHARED = new UploadQueue(WORKER, 4);

	/** Each queue has its own upload budget. Its worker must serialize composition and asset cleanup. */
	static final class UploadQueue {
		private final ExecutorService worker;
		private final int maxPending;
		private final ArrayDeque<Upload> uploads = new ArrayDeque<>();

		UploadQueue(ExecutorService worker, int maxPending) {
			this.worker = worker;
			this.maxPending = maxPending;
		}

		void upload(int limit) {
			if (uploads.isEmpty()) return;
			uploads.removeIf(upload -> {
				//? if mtr4 {
				/*
				if (!(net.minecraft.Util.getMillis() - upload.lastSeen > 2000)) return false;
				*/
				//? } else {
				if (!PsdClientResources.expired(upload.lastSeen)) return false;
				//? }
				upload.discard();
				return true;
			});
			for (int i = 0; i < limit; i++) {
				Upload next = uploads.peekFirst();
				if (next == null || !next.image.isDone()) return;
				uploads.removeFirst();
				next.owner.pending.remove(next);
				NativeImage image = null;
				try {
					image = next.image.join();
				} catch (RuntimeException failure) {
					//? if <1.18 {
					/*
					LoggerFactory.getLogger(AsyncPsdTextureCache.class).error("Could not compose {} texture", next.owner.prefix, failure);
					*/
					//? } else {
					LogUtils.getLogger().error("Could not compose {} texture", next.owner.prefix, failure);
					//? }
				}
				next.register.accept(image);
			}
		}
	}

	private static final class Upload {
		final AsyncPsdTextureCache<?> owner;
		final Object spec;
		final Consumer<NativeImage> register;
		final CompletableFuture<NativeImage> image;
		//? if mtr4 {
		/*
		long lastSeen = net.minecraft.Util.getMillis();
		*/
		//? } else {
		long lastSeen = PsdClientResources.frame();
		//? }
		volatile boolean cancelled;

		<S> Upload(AsyncPsdTextureCache<S> cache, S key, ResourceManager manager) {
			owner = cache;
			spec = key;
			register = result -> cache.register(key, result);
			image = CompletableFuture.supplyAsync(() -> {
				if (cancelled) return null;
				cache.resources = manager;
				try {
					BufferedImage composed = cache.compose.apply(key);
					return cancelled ? null : NativeImageTransfer.copy(composed);
				} finally {
					cache.resources = null;
				}
			}, cache.queue.worker);
		}

		void discard() {
			cancelled = true;
			owner.pending.remove(this);
			// Cancelling the future itself can lose an already allocated native image.
			image.thenAccept(result -> { if (result != null) result.close(); });
		}
	}

	private record Entry(ResourceLocation id, long pixels, long generation) { }

	private final UploadQueue queue;
	private final String prefix;
	private final int maxEntries;
	private final long maxPixels;
	private final Function<Spec, BufferedImage> compose;
	private final Map<Spec, Entry> textures = new LinkedHashMap<>(16, 0.75F, true);
	private final Set<Upload> pending = new HashSet<>();
	private final Map<Spec, Long> retryAfter = new LinkedHashMap<>();
	private final ArrayDeque<ResourceLocation> freeIds = new ArrayDeque<>();
	private long generation;
	private long pixels;
	private int nextId;
	private ResourceManager resources;

	AsyncPsdTextureCache(String prefix, int maxEntries, int maxMiB, Function<Spec, BufferedImage> compose) {
		this(prefix, maxEntries, maxMiB, compose, SHARED);
	}

	AsyncPsdTextureCache(String prefix, int maxEntries, int maxMiB, Function<Spec, BufferedImage> compose,
			UploadQueue queue) {
		this.queue = queue;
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
		if (cached != null && cached.generation() == generation) return cached.id();
		ResourceLocation fallback = cached == null ? TRANSPARENT : cached.id();
		for (Upload upload : pending) {
			if (upload.spec.equals(spec)) {
				//? if mtr4 {
				/*
				upload.lastSeen = net.minecraft.Util.getMillis();
				*/
				//? } else {
				upload.lastSeen = PsdClientResources.frame();
				//? }
				return fallback;
			}
		}
		if (queue.uploads.size() >= queue.maxPending) return fallback;
		Long retry = retryAfter.get(spec);
		if (retry != null && System.nanoTime() - retry < 0) return fallback;
		retryAfter.remove(spec);
		Upload next = new Upload(this, spec, Minecraft.getInstance().getResourceManager());
		pending.add(next);
		queue.uploads.addLast(next);
		return fallback;
	}

	static void uploadOne() {
		SHARED.upload(1);
	}

	private void register(Spec spec, NativeImage image) {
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
			//? if <1.18 {
			/*
			LoggerFactory.getLogger(AsyncPsdTextureCache.class).error("Could not upload {} texture", prefix, failure);
			*/
			//? } else {
			LogUtils.getLogger().error("Could not upload {} texture", prefix, failure);
			//? }
			return;
		}
		// Publish first: a failed upload must not evict the last usable image.
		Entry old = textures.put(spec, new Entry(id, size, generation));
		pixels += size;
		if (old != null) release(old);
		while (textures.size() > maxEntries || pixels > maxPixels) {
			var oldest = textures.values().iterator();
			release(oldest.next());
			oldest.remove();
		}
	}

	private void release(Entry entry) {
		pixels -= entry.pixels();
		Minecraft.getInstance().getTextureManager().release(entry.id());
		freeIds.addLast(entry.id());
	}

	private void backoff(Spec spec) {
		if (retryAfter.size() >= maxEntries) retryAfter.remove(retryAfter.keySet().iterator().next());
		retryAfter.put(spec, System.nanoTime() + 30_000_000_000L);
	}

	void invalidate(boolean keepTextures, Runnable clearAssets) {
		generation++;
		queue.uploads.removeIf(upload -> {
			if (upload.owner != this) return false;
			upload.discard();
			return true;
		});
		queue.worker.execute(clearAssets);
		pending.clear();
		retryAfter.clear();
		if (keepTextures) return;
		textures.values().forEach(entry -> Minecraft.getInstance().getTextureManager().release(entry.id()));
		textures.clear();
		pixels = 0;
		freeIds.clear();
		nextId = 0;
	}
}
