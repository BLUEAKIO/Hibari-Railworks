package com.kivotosrailway;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** An official code is a shared storage key, so reusing it may share station metadata. */
public final class KrLineCodeCollision {
	public record Assignment(long routeId, int color, String code) { }

	private KrLineCodeCollision() {
	}

	public static String key(String code) {
		return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
	}

	public static List<Assignment> find(Collection<Assignment> assignments, Collection<Long> editedRoutes,
			String proposedCode) {
		final String proposed = key(proposedCode);
		if (proposed.isEmpty()) return List.of();
		final Set<Long> edited = Set.copyOf(editedRoutes);
		return assignments.stream().filter(assignment -> !edited.contains(assignment.routeId())
				&& proposed.equals(key(assignment.code())))
				.sorted(Comparator.comparingLong(Assignment::routeId)).toList();
	}
}
