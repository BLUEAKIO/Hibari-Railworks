package dev.hibari.client.render;

import java.util.HashSet;
import java.util.Set;

/** Exercise admission independently of GL and the speed of the composition worker. */
public final class GuangzhouTileBudgetRegression {
	private static final long LIMIT = 24L * 4096 * 512;
	private static final long FULL = 1280L * 1280;
	private static final long TRIMMED = 1280L * 818;

	private GuangzhouTileBudgetRegression() { }

	public static void run() {
		for (int count : new int[]{31, 36, 48}) stable(count);
		Set<Integer> evicted = new HashSet<>();
		var budget = new GuangzhouTileBudget<Integer>(2, LIMIT, 6 * FULL, evicted::add);
		for (int i = 0; i < 2; i++) check(budget.reserve(i, 0, 4, FULL, TRIMMED), "parallel reservations");
		check(budget.used() == 2 * FULL && !budget.reserve(2, 3, 4, FULL, TRIMMED), "protect pending");
		budget.finish(1, false);
		check(budget.measure(0, TRIMMED), "refund trimmed rows");
		budget.finish(0, true);
		check(budget.used() == TRIMMED && budget.reserve(0, 4, 4, FULL, TRIMMED), "reload");
		check(budget.used() == TRIMMED + FULL && budget.measure(0, TRIMMED + 1280), "old + new");
		budget.finish(0, false);
		check(budget.used() == TRIMMED, "failed upload keeps old");
		check(budget.reserve(0, 5, 4, FULL, TRIMMED) && budget.measure(0, TRIMMED + 1280), "retry");
		budget.finish(0, true);
		check(budget.used() == TRIMMED + 1280, "replace once");
		check(budget.reserve(1, 5, 8, FULL, TRIMMED) && budget.measure(1, TRIMMED), "far resident");
		budget.finish(1, true);
		budget.touch(0, 6, 0);
		budget.touch(0, 6, 9);
		budget.touch(1, 6, 8);
		check(!budget.reserve(2, 6, 7, FULL, TRIMMED), "adjacent band stays stable");
		check(budget.reserve(2, 6, 2, FULL, TRIMMED) && evicted.equals(Set.of(1)), "closer visible sign wins");
		budget.finish(2, false);
		budget.clear();
		check(budget.used() == 0, "world reset");
		System.out.println("Guangzhou: 31/36 tiles resident, 48-tile overload stable for 100 ticks; station switch, cancellation and reload passed");
	}

	private static void stable(int count) {
		Set<Integer> resident = new HashSet<>();
		var budget = new GuangzhouTileBudget<Integer>(48, LIMIT, 6 * FULL, resident::remove);
		for (int frame = 0; frame <= 100; frame++) {
			for (int i : resident) budget.touch(i, frame, 4);
			for (int i = 0; i < count; i += 6) {
				int n = Math.min(6, count - i);
				if (resident.contains(i) || !budget.reserve(i, frame, 4, n * FULL, n * TRIMMED)) continue;
				check(frame == 0, "repeated submission for unchanged visible set");
				check(budget.used() <= LIMIT && budget.measure(i, n * TRIMMED), "pending budget");
				budget.finish(i, true);
				resident.add(i);
			}
		}
		check(budget.used() == Math.min(count, 36) * TRIMMED, "resident pixels for " + count);
		if (count == 31) {
			check(budget.reserve(98, 100, 4, 6 * FULL, 6 * TRIMMED) && budget.measure(98, 6 * TRIMMED), "spare room");
			budget.finish(98, true);
		}
		check(!budget.reserve(99, 101, 4, 6 * FULL, 6 * TRIMMED), "one-frame gap");
		check(budget.reserve(99, 102, 4, 6 * FULL, 6 * TRIMMED), "change stations");
		check(!resident.contains(0) && budget.used() <= LIMIT, "oldest left view");
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
