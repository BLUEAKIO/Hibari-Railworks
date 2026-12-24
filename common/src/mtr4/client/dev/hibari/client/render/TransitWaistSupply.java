package dev.hibari.client.render;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.PlatformDesign;
import dev.hibari.door.waist.GuangzhouDoorWaist;
import dev.hibari.station.LinePowerSupply;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Position;
import org.mtr.core.data.Route;
import org.mtr.core.data.RoutePlatformData;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.IBlock;
import org.mtr.mod.client.MinecraftClientData;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Client-side Guangzhou waist supply selection, including pair ordering along each platform row. */
final class TransitWaistSupply {
	private record Row(long platformId, int y, Direction facing, int line) { }
	private record Scan(long tick, Map<BlockPos, Integer> indices, boolean complete) { }
	private static final Map<Long, LinePowerSupply> SUPPLIES = new HashMap<>();
	private static final Map<Row, Scan> SCANS = new HashMap<>();
	private static WeakReference<Level> world = new WeakReference<>(null);
	private static long supplyTick = Long.MIN_VALUE;
	private static int supplyRevision = -1;

	private TransitWaistSupply() { }

	static GuangzhouDoorWaist.Selection selection(Level level, BlockPos lowerAnchor, Direction facing) {
		if (level == null) return GuangzhouDoorWaist.DEFAULT_SELECTION;
		final long platformId = TransitPlatformLookup.platformId(level, lowerAnchor.below());
		if (platformId == 0) return GuangzhouDoorWaist.DEFAULT_SELECTION;
		final LinePowerSupply supply = supply(level, platformId);
		final int index = rowIndex(level, lowerAnchor, facing, platformId);
		return new GuangzhouDoorWaist.Selection(platformId, supply, index, 0);
	}

	private static LinePowerSupply supply(Level level, long platformId) {
		final long tick = level.getGameTime();
		final int revision = StationCodeClient.codes().revision();
		if (world.get() != level || tick < supplyTick || tick - supplyTick >= 20 || revision != supplyRevision) {
			if (world.get() != level) SCANS.clear();
			world = new WeakReference<>(level);
			supplyTick = tick;
			supplyRevision = revision;
			SUPPLIES.clear();
			for (final Route route : MinecraftClientData.getInstance().routes) {
				if (StationCodeClient.powerSupply(route.getId()) != LinePowerSupply.THIRD_RAIL) continue;
				for (final RoutePlatformData entry : route.getRoutePlatforms()) {
					final Platform platform = entry.getPlatform();
					if (platform != null) SUPPLIES.put(platform.getId(), LinePowerSupply.THIRD_RAIL);
				}
			}
		}
		return SUPPLIES.getOrDefault(platformId, LinePowerSupply.DEFAULT);
	}

	private static int rowIndex(Level level, BlockPos anchor, Direction facing, long platformId) {
		if (world.get() != level) SCANS.clear();
		final Row row = new Row(platformId, anchor.getY(), facing,
				facing.getAxis() == Direction.Axis.Z ? anchor.getZ() : anchor.getX());
		final long tick = level.getGameTime();
		Scan scan = SCANS.get(row);
		if (scan == null || tick < scan.tick() || tick - scan.tick() >= 20) {
			scan = scan(level, row, anchor, facing, platformId, tick);
			SCANS.put(row, scan);
		}
		return scan.indices().getOrDefault(anchor, 0);
	}

	private static Scan scan(Level level, Row row, BlockPos anchor, Direction facing, long platformId, long tick) {
		final Platform platform = MinecraftClientData.getInstance().platformIdMap.get(platformId);
		if (platform == null) return new Scan(tick, Map.of(), false);
		final Position first = platform.getRandomPosition();
		if (first == null) return new Scan(tick, Map.of(), false);
		final Position second = platform.getOtherPosition(first);
		if (second == null) return new Scan(tick, Map.of(), false);
		final Direction across = facing.getClockWise();
		final int minX = (int) Math.min(first.getX(), second.getX()) - 5;
		final int maxX = (int) Math.max(first.getX(), second.getX()) + 5;
		final int maxZ = (int) Math.max(first.getZ(), second.getZ()) + 5;
		final int minZ = (int) Math.min(first.getZ(), second.getZ()) - 5;
		final int line = row.line();
		final List<BlockPos> found = new ArrayList<>();
		final boolean alongX = across.getAxis() == Direction.Axis.X;
		final int from = alongX ? minX : minZ;
		final int to = alongX ? maxX : maxZ;
		for (int coordinate = from; coordinate <= to; coordinate++) {
			final BlockPos pos = alongX ? new BlockPos(coordinate, row.y(), line) : new BlockPos(line, row.y(), coordinate);
			final BlockPos right = pos.relative(across);
			if (!level.hasChunkAt(pos) || !level.hasChunkAt(right)) return new Scan(tick, Map.of(), false);
			if (isAnchor(level, pos, facing)) found.add(pos.immutable());
		}
		found.sort(Comparator.comparingInt(pos -> pos.getX() * across.getStepX() + pos.getZ() * across.getStepZ()));
		final Map<BlockPos, Integer> indices = new HashMap<>();
		for (int i = 0; i < found.size(); i++) indices.put(found.get(i), i + 1);
		return new Scan(tick, indices, true);
	}

	private static boolean isAnchor(Level level, BlockPos pos, Direction facing) {
		final var state = level.getBlockState(pos);
		if (HibariRailworksFacilities.design(state.getBlock()) != PlatformDesign.GUANGZHOU
				|| state.getValue(IBlock.HALF.data) != IBlock.DoubleBlockHalf.LOWER
				|| state.getValue(IBlock.SIDE.data) != IBlock.EnumSide.LEFT
				|| state.getValue(BlockPSDAPGBase.FACING.data) != facing) return false;
		final var right = level.getBlockState(pos.relative(facing.getClockWise()));
		return right.is(state.getBlock()) && right.getValue(IBlock.HALF.data) == IBlock.DoubleBlockHalf.LOWER
				&& right.getValue(IBlock.SIDE.data) == IBlock.EnumSide.RIGHT
				&& right.getValue(BlockPSDAPGBase.FACING.data) == facing;
	}

	static void clear() {
		SUPPLIES.clear();
		SCANS.clear();
		world.clear();
		supplyTick = Long.MIN_VALUE;
		supplyRevision = -1;
	}
}
