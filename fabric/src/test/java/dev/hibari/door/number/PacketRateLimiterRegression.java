package dev.hibari.door.number;

import dev.hibari.common.PacketRateLimiter;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Check actual burst, refill, player isolation and concurrent network-thread accounting. */
final class PacketRateLimiterRegression {
	static void run() throws Exception {
		AtomicLong time = new AtomicLong();
		PacketRateLimiter limit = new PacketRateLimiter(1024, 512, time::get);
		UUID first = UUID.randomUUID();
		for (int i = 0; i < 8; i++) check(limit.allow(first, 128), "initial query burst");
		check(!limit.allow(first, 1), "flood is rejected before server work");
		check(limit.allow(UUID.randomUUID(), 128), "another player keeps an independent budget");
		time.set(250_000_000L);
		check(limit.allow(first, 128) && !limit.allow(first, 1), "normal five-tick query interval refills");
		time.set(10_000_000_000L);
		check(limit.allow(first, 1024) && !limit.allow(first, 1), "idle time cannot accumulate an unlimited burst");
		limit.remove(first);
		check(limit.allow(first, 1024), "disconnect removes player state");
		check(!limit.allow(first, 0) && !limit.allow(first, -1) && !limit.allow(first, 1025), "invalid costs are rejected");
		limit.clear();
		check(limit.allow(first, 1024), "server stop clears limiter state");

		PacketRateLimiter concurrent = new PacketRateLimiter(1024, 512, () -> 0L);
		AtomicInteger accepted = new AtomicInteger();
		var executor = Executors.newFixedThreadPool(8);
		try {
			var jobs = new java.util.ArrayList<java.util.concurrent.Future<?>>();
			for (int i = 0; i < 32; i++) jobs.add(executor.submit(() -> {
				for (int j = 0; j < 128; j++) if (concurrent.allow(first, 1)) accepted.incrementAndGet();
			}));
			for (var job : jobs) job.get();
		} finally { executor.shutdownNow(); }
		check(accepted.get() == 1024, "concurrent packets cannot overspend their budget");
	}

	private static void check(boolean valid, String message) { if (!valid) throw new AssertionError(message); }
}
