package dev.hibari.client.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import org.mtr.mod.block.IBlock.EnumSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.function.Function;

/** One scan per visible glass run per client tick, independent of panel render order. */
final class LanzhouGlassRuns {
	private static final int MAX_POSITIONS = 4096;
	private final Long2ObjectOpenHashMap<Run> positions = new Long2ObjectOpenHashMap<>();

	record Run(Direction right, int start, int count) {
		int index(BlockPos pos) {
			return coordinate(pos, right) - start;
		}
	}

	void clear() {
		positions.clear();
	}

	Run get(BlockPos pos, Direction facing, EnumSide side, Function<BlockPos, EnumSide> sideAt) {
		Direction right = facing.getClockWise();
		Run cached = positions.get(pos.asLong());
		if (cached != null && cached.right() == right) return cached;

		BlockPos.MutableBlockPos cursor = pos.mutable();
		int left = span(cursor, side, right.getOpposite(), EnumSide.LEFT, EnumSide.RIGHT, sideAt);
		int count = left + 1 + span(cursor.set(pos), side, right, EnumSide.RIGHT, EnumSide.LEFT, sideAt);
		Run run = new Run(right, coordinate(pos, right) - left, count);
		// Bound the index, not the sign width: a long run must have the same UVs from either end.
		if (positions.size() + count > MAX_POSITIONS) clear();
		cursor.set(pos).move(right, -left);
		for (int i = 0; i < count && i < MAX_POSITIONS; i++) {
			positions.put(cursor.asLong(), run);
			cursor.move(right);
		}
		return run;
	}

	private static int coordinate(BlockPos pos, Direction right) {
		return pos.getX() * right.getStepX() + pos.getZ() * right.getStepZ();
	}

	// Glass and doors use the same cover. Stop before the opposite edge of a neighboring pair.
	private static int span(BlockPos.MutableBlockPos cursor, EnumSide side, Direction step,
			EnumSide end, EnumSide opposite, Function<BlockPos, EnumSide> sideAt) {
		int length = 0;
		while (side != end && side != EnumSide.SINGLE) {
			side = sideAt.apply(cursor.move(step));
			if (side == null || side == opposite || side == EnumSide.SINGLE) break;
			length++;
		}
		return length;
	}
}
