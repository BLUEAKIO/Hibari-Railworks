package dev.hibari.common;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/** Per-player token bucket; safe to check on network threads before scheduling server work. */
public final class PacketRateLimiter {
	private final ConcurrentHashMap<UUID, Budget> players = new ConcurrentHashMap<>();
	private final int capacity;
	private final double tokensPerNano;
	private final LongSupplier clock;

	public PacketRateLimiter(int capacity, int tokensPerSecond) {
		this(capacity, tokensPerSecond, System::nanoTime);
	}

	public PacketRateLimiter(int capacity, int tokensPerSecond, LongSupplier clock) {
		if (capacity <= 0 || tokensPerSecond <= 0) throw new IllegalArgumentException("Invalid packet budget");
		this.capacity = capacity;
		this.tokensPerNano = tokensPerSecond / 1_000_000_000.0;
		this.clock = clock;
	}

	public boolean allow(UUID player, int cost) {
		if (cost <= 0 || cost > capacity) return false;
		long now = clock.getAsLong();
		Budget budget = players.computeIfAbsent(player, ignored -> new Budget(capacity, now));
		synchronized (budget) {
			long elapsed = now - budget.updated;
			if (elapsed > 0) {
				budget.tokens = Math.min(capacity, budget.tokens + elapsed * tokensPerNano);
				budget.updated = now;
			}
			if (budget.tokens < cost) return false;
			budget.tokens -= cost;
			return true;
		}
	}

	public void remove(UUID player) { players.remove(player); }
	public void clear() { players.clear(); }

	private static final class Budget {
		private double tokens;
		private long updated;
		private Budget(double tokens, long updated) { this.tokens = tokens; this.updated = updated; }
	}
}
