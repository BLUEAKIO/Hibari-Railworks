package dev.hibari.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.mtr.mod.InitClient;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;

/** Cached client-side replacement for YMTR's block-entity platform lookup. */
final class TransitPlatformLookup {
	private record Binding(long platformId, long expires) { }
	private static final Map<BlockPos, Binding> BINDINGS = new HashMap<>();
	private static WeakReference<Level> world = new WeakReference<>(null);

	private TransitPlatformLookup() { }

	static long platformId(Level level, BlockPos floorPos) {
		if (level == null || !level.hasChunkAt(floorPos)) return 0;
		if (world.get() != level) {
			BINDINGS.clear();
			world = new WeakReference<>(level);
		}
		final long tick = level.getGameTime();
		final Binding binding = BINDINGS.get(floorPos);
		if (binding != null && tick < binding.expires() && tick >= binding.expires() - 20) return binding.platformId();
		BINDINGS.put(floorPos, new Binding(0, tick + 20));
		InitClient.findClosePlatform(new org.mtr.mapping.holder.BlockPos(floorPos), 5, platform ->
				BINDINGS.put(floorPos, new Binding(platform.getId(), tick + 20)));
		return BINDINGS.get(floorPos).platformId();
	}

	static void clear() {
		BINDINGS.clear();
		world.clear();
	}
}
