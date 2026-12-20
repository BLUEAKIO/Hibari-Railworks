package dev.hibari.client.render;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Render-thread ownership of whole signs, including every tile still in the upload queue. */
final class GuangzhouTileBudget<K> {
	static class View {
		long seen = -1;
		int band;

		// Several visible blocks can share a single sign. The closest one wins, in any draw order.
		void touch(long frame, int distanceBand) {
			band = seen == frame ? Math.min(band, distanceBand) : distanceBand;
			seen = frame;
		}
	}

	private static final class Slot extends View {
		long pixels, pending, growth;

		int rank(long frame) {
			return frame - seen >= 2 ? Integer.MAX_VALUE : band;
		}
	}

	private final Map<K, Slot> slots = new LinkedHashMap<>();
	private final int capacity;
	private final long limit, residentLimit;
	private final Consumer<K> evict;
	// used counts resident + in-flight pixels; projected counts the larger of old/new per group.
	private long used, projected;

	GuangzhouTileBudget(int capacity, long limit, long largestGroup, Consumer<K> evict) {
		this.capacity = capacity;
		this.limit = limit;
		// Leave room for one atomic replacement even when every resident is still visible.
		residentLimit = limit - largestGroup;
		this.evict = evict;
	}

	void touch(K key, long frame, int band) {
		Slot slot = slots.get(key);
		if (slot != null) slot.touch(frame, band);
	}

	// Reserve the uncropped group before starting work. A transient staging shortage
	// should wait for the other upload to finish, never displace another resident.
	boolean reserve(K key, long frame, int band, long full, long minimum) {
		Slot slot = slots.get(key);
		if ((slot != null && slot.pending != 0) || used + full > limit) return false;
		long old = slot == null ? 0 : slot.pixels;
		long growth = Math.max(0, minimum - old);
		long required = projected + growth - residentLimit;
		boolean needSlot = slot == null && slots.size() >= capacity;
		if (required > 0 || needSlot) {
			// Off-screen first, then the farthest signs. Leave a band of hysteresis so a
			// small camera movement cannot swap two equally useful signs back and forth.
			long available = 0;
			for (Slot candidate : slots.values()) {
				if (candidate != slot && candidate.pending == 0 && candidate.rank(frame) > band + 1) {
					available += candidate.pixels;
				}
			}
			if (available < required || available == 0) return false;
			while (required > 0 || needSlot) {
				Map.Entry<K, Slot> victim = null;
				for (var entry : slots.entrySet()) {
					Slot candidate = entry.getValue();
					if (candidate == slot || candidate.pending != 0 || candidate.rank(frame) <= band + 1) continue;
					if (victim == null || farther(candidate, victim.getValue(), frame)) victim = entry;
				}
				K removed = victim.getKey();
				long pixels = slots.remove(removed).pixels;
				used -= pixels;
				projected -= pixels;
				required -= pixels;
				needSlot = false;
				evict.accept(removed);
			}
		}
		if (slot == null) {
			slot = new Slot();
			slots.put(key, slot);
		}
		slot.touch(frame, band);
		slot.pending = full;
		slot.growth = growth;
		projected += growth;
		used += full;
		return true;
	}

	private static boolean farther(Slot a, Slot b, long frame) {
		return a.rank(frame) == b.rank(frame) ? a.seen < b.seen : a.rank(frame) > b.rank(frame);
	}

	boolean measure(K key, long pixels) {
		Slot slot = slots.get(key);
		if (pixels <= 0 || pixels > slot.pending) throw new IllegalArgumentException("Invalid sign size");
		used += pixels - slot.pending;
		slot.pending = pixels;
		projected -= slot.growth;
		slot.growth = Math.max(0, pixels - slot.pixels);
		projected += slot.growth;
		return projected <= residentLimit;
	}

	void finish(K key, boolean publish) {
		Slot slot = slots.get(key);
		used -= publish ? slot.pixels : slot.pending;
		projected -= slot.growth;
		if (publish) {
			projected += slot.pending - slot.pixels;
			slot.pixels = slot.pending;
		}
		slot.pending = 0;
		if (slot.pixels == 0) slots.remove(key);
	}

	long used() { return used; }

	void clear() {
		slots.clear();
		used = projected = 0;
	}
}
