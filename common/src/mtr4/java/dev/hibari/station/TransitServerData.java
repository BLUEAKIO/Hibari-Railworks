package dev.hibari.station;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import org.mtr.core.data.Data;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Position;
import org.mtr.core.simulation.Simulator;
import org.mtr.mapping.holder.World;

import java.lang.reflect.Field;

/** Reads MTR 4's live server-side route/station data through its stable private holder without touching its serialization. */
public final class TransitServerData {
	private static Field mainField;
	private static Field simulatorsField;
	private static boolean failed;

	private TransitServerData() { }

	public static Data data(ServerLevel level) {
		if (failed) return null;
		try {
			if (mainField == null) {
				mainField = Class.forName("org.mtr.mod.Init").getDeclaredField("main");
				mainField.setAccessible(true);
			}
			final Object main = mainField.get(null);
			if (main == null) return null;
			if (simulatorsField == null) {
				simulatorsField = main.getClass().getDeclaredField("simulators");
				simulatorsField.setAccessible(true);
			}
			final Object simulators = simulatorsField.get(main);
			if (!(simulators instanceof Iterable<?> iterable)) return null;
			final String worldId = org.mtr.mod.Init.getWorldId(new World(level));
			Data first = null;
			for (final Object value : iterable) {
				if (!(value instanceof Simulator simulator)) continue;
				if (first == null) first = simulator;
				if (worldId.equals(simulator.dimension)) return simulator;
			}
			return first;
		} catch (ReflectiveOperationException | RuntimeException failure) {
			failed = true;
			return null;
		}
	}

	public static long closePlatform(ServerLevel level, BlockPos pos) {
		final Data data = data(level);
		if (data == null) return 0;
		Platform best = null;
		double bestDistance = Double.MAX_VALUE;
		for (final Platform platform : data.platforms) {
			final Position first = platform.getRandomPosition();
			if (first == null) continue;
			final Position second = platform.getOtherPosition(first);
			if (second == null) continue;
			final double distance = distanceToSegment(pos, first, second);
			if (distance <= 5 * 5 && distance < bestDistance) {
				best = platform;
				bestDistance = distance;
			}
		}
		return best == null ? 0 : best.getId();
	}

	private static double distanceToSegment(BlockPos pos, Position first, Position second) {
		final double ax = Math.min(first.getX(), second.getX()), bx = Math.max(first.getX(), second.getX());
		final double ay = Math.min(first.getY(), second.getY()), by = Math.max(first.getY(), second.getY());
		final double az = Math.min(first.getZ(), second.getZ()), bz = Math.max(first.getZ(), second.getZ());
		final double dx = Math.max(Math.max(ax - pos.getX(), 0), pos.getX() - bx);
		final double dy = Math.max(Math.max(ay - pos.getY(), 0), pos.getY() - by);
		final double dz = Math.max(Math.max(az - pos.getZ(), 0), pos.getZ() - bz);
		return dx * dx + dy * dy + dz * dz;
	}
}
