package dev.hibari.door.waist;

import dev.hibari.common.HibariSavedData;
import dev.hibari.door.GuangzhouPsdDoorBlock;
import dev.hibari.door.GuangzhouPsdDoorBlockEntity;
import dev.hibari.door.GuangzhouPsdTopBlockEntity;
import dev.hibari.station.LinePowerSupply;
import dev.hibari.station.StationCodes;
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.IBlock.EnumSide;
import mtr.data.Platform;
import mtr.data.RailwayData;
import mtr.data.Route;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Server-owned rows. Vanilla door-entity update packets carry the resulting selection on both loaders. */
public final class GuangzhouWaistLayouts extends SavedData {
	public static final String DATA_NAME = "hibarirail_guangzhou_waist_layouts";
	private static final int REFRESH_TICKS = 20, ROW_BUDGET = 64, WORLD_BUDGET = 512;
	public record Row(long platformId, int y, Direction facing, int line) {
		public static Row of(long platformId, BlockPos anchor, Direction facing) {
			return new Row(platformId, anchor.getY(), facing, facing.getAxis() == Direction.Axis.Z ? anchor.getZ() : anchor.getX());
		}
		BlockPos at(int coordinate) {
			return facing.getAxis() == Direction.Axis.Z ? new BlockPos(coordinate, y, line) : new BlockPos(line, y, coordinate);
		}
	}
	public static final class Layout {
		private final long version;
		private final List<BlockPos> anchors;
		private final Map<BlockPos, Integer> indices = new HashMap<>();

		public Layout(long version, List<BlockPos> anchors) {
			this.version = version;
			this.anchors = anchors.stream().map(BlockPos::immutable).toList();
			for (int offset = 0; offset < this.anchors.size(); offset++) {
				indices.putIfAbsent(this.anchors.get(offset), offset + 1);
			}
		}

		public long version() { return version; }
		public List<BlockPos> anchors() { return anchors; }
		public int index(BlockPos anchor) { return indices.getOrDefault(anchor, 0); }

		@Override public boolean equals(Object other) {
			return other instanceof Layout layout && version == layout.version && anchors.equals(layout.anchors);
		}

		@Override public int hashCode() { return 31 * Long.hashCode(version) + anchors.hashCode(); }
	}
	// Transient progress only. Saved layouts change only after a full, loaded pass.
	static final class Scan {
		final int start, end, step;
		final List<BlockPos> found = new ArrayList<>();
		int cursor;
		long boundsCheckedAt;
		private BlockPos waitingAt;
		private long retryAt;
		final long dataCheckedAt = System.currentTimeMillis();
		long lastStep = Long.MIN_VALUE, completedAt = Long.MIN_VALUE / 2, lastUsed;
		boolean complete;
		Scan(int start, int end, int step) { this.start = start; this.end = end; this.step = step; cursor = start; }
		void restart() { cursor = start; found.clear(); complete = false; waitingAt = null; }

		void pause(BlockPos missing, long tick) {
			waitingAt = missing.immutable();
			retryAt = tick + 10;
		}

		boolean ready(long tick, java.util.function.Predicate<BlockPos> loaded) {
			if (waitingAt == null) return true;
			if (tick < retryAt) return false;
			if (!loaded.test(waitingAt)) {
				retryAt = tick + 10;
				return false;
			}
			waitingAt = null;
			return true;
		}
	}
	private final Map<Row, Layout> rows = new HashMap<>();
	private final Map<Row, Scan> scans = new HashMap<>();
	private final Map<Long, Platform> platforms = new HashMap<>();
	private final Set<Long> thirdRailPlatforms = new HashSet<>();
	private long version, powerTick = Long.MIN_VALUE / 2, powerRevision = -1, budgetTick = Long.MIN_VALUE;
	private int budget;

	public static GuangzhouWaistLayouts get(ServerLevel level) {
		return HibariSavedData.get(level, GuangzhouWaistLayouts::load, GuangzhouWaistLayouts::new, DATA_NAME);
	}

	/** Publishes only a complete authoritative scan. Missing chunks leave the previous layout intact. */
	public Layout confirm(Row row, List<BlockPos> anchors, boolean complete) {
		Layout previous = rows.get(row);
		if (!complete) return previous;
		List<BlockPos> sorted = anchors.stream().distinct().sorted(java.util.Comparator.comparingInt(
				pos -> coordinate(pos, row.facing().getClockWise()))).toList();
		if (previous != null && previous.anchors().equals(sorted)) return previous;
		Layout next = new Layout(++version, sorted);
		if (sorted.isEmpty()) rows.remove(row); else rows.put(row, next);
		setDirty();
		return next;
	}

	public Layout layout(Row row) { return rows.get(row); }

	/** Only structural edits cancel scans; animation, power and lock state changes keep their order. */
	public void invalidate(BlockPos lower, Direction facing) {
		int line = facing.getAxis() == Direction.Axis.Z ? lower.getZ() : lower.getX();
		scans.keySet().removeIf(row -> row.y() == lower.getY() && row.facing() == facing && row.line() == line);
	}

	public static Set<Long> thirdRailPlatforms(Iterable<Route> routes, java.util.function.LongFunction<LinePowerSupply> supplies) {
		Set<Long> result = new HashSet<>();
		for (Route route : routes) if (supplies.apply(route.id) == LinePowerSupply.THIRD_RAIL) {
			for (var stop : route.platformIds) result.add(stop.platformId);
		}
		return result;
	}

	public void tick(ServerLevel level, GuangzhouPsdDoorBlockEntity entity) {
		var state = entity.getBlockState();
		if (state.getValue(BlockPSDAPGDoorBase.HALF) != DoubleBlockHalf.LOWER
				|| state.getValue(BlockPSDAPGDoorBase.SIDE) != EnumSide.LEFT) return;
		RailwayData railway = RailwayData.getInstance(level);
		if (railway == null) return; // A temporarily unavailable data owner is not a deletion.
		long tick = level.getGameTime();
		if (budgetTick != tick) {
			budgetTick = tick; budget = WORLD_BUDGET;
			if (tick % 200 == 0) scans.values().removeIf(scan -> tick - scan.lastUsed > 200);
		}
		StationCodes codes = StationCodes.get(level);
		if (tick - powerTick >= REFRESH_TICKS || powerRevision != codes.powerSupplyRevision()) {
			platforms.clear();
			for (Platform platform : railway.platforms) platforms.put(platform.id, platform);
			thirdRailPlatforms.clear();
			// Hidden and single-stop routes are still real electrical associations.
			thirdRailPlatforms.addAll(thirdRailPlatforms(railway.routes, codes::powerSupply));
			powerTick = tick; powerRevision = codes.powerSupplyRevision();
		}
		BlockPos anchor = entity.getBlockPos();
		if (!level.hasChunkAt(anchor.above(2))
				|| !(level.getBlockEntity(anchor.above(2)) instanceof GuangzhouPsdTopBlockEntity top)) return;
		long platformId = top.getPlatformId(railway.platforms, railway.dataCache);
		Platform platform = platforms.get(platformId);
		if (platform == null) {
			if (!entity.waistSelection().equals(GuangzhouDoorWaist.DEFAULT_SELECTION) || refreshPair(tick, anchor)) {
				publish(level, anchor, GuangzhouDoorWaist.DEFAULT_SELECTION);
			}
			return;
		}
		Direction facing = state.getValue(BlockPSDAPGDoorBase.FACING), across = facing.getClockWise();
		Row row = Row.of(platformId, anchor, facing);
		Scan scan = scans.get(row);
		if (scan != null && railway.dataCache.needsRefresh(scan.dataCheckedAt)) scan = null;
		if (scan == null || scan.boundsCheckedAt != powerTick) {
			List<BlockPos> ends = platform.getOrderedPositions(anchor, false);
			int first = Math.min(coordinate(ends.get(0), across), coordinate(ends.get(1), across)) - 5;
			int last = Math.max(coordinate(ends.get(0), across), coordinate(ends.get(1), across)) + 5;
			int sign = across.getStepX() + across.getStepZ();
			// Store the scan cursor in physical X/Z; sorting uses the signed facing direction.
			int start = sign > 0 ? first : -first, end = sign > 0 ? last : -last;
			if (scan == null || scan.start != start || scan.end != end) { scan = new Scan(start, end, sign); scans.put(row, scan); }
			scan.boundsCheckedAt = powerTick;
		}
		scan.lastUsed = tick;
		if (scan.complete && tick - scan.completedAt >= REFRESH_TICKS) scan.restart();
		if (!scan.complete && scan.lastStep != tick && budget > 0 && scan.ready(tick, level::hasChunkAt)) {
			scan.lastStep = tick;
			for (int count = 0; count < ROW_BUDGET && budget > 0; count++) {
				budget--;
				BlockPos pos = row.at(scan.cursor), right = pos.relative(across);
				if (!level.hasChunkAt(pos)) { scan.pause(pos, tick); break; }
				if (!level.hasChunkAt(right)) { scan.pause(right, tick); break; }
				if (scan.cursor == scan.end) {
					// Recheck the already traversed chunks before adding the last anchor.
					BlockPos missing = missingChunk(level, row, scan);
					if (missing != null) { scan.pause(missing, tick); break; }
				}
				if (isAnchor(level, pos, facing)) {
					if (!(level.getBlockEntity(pos.above(2)) instanceof GuangzhouPsdTopBlockEntity foundTop)) {
						scan.pause(pos.above(2), tick);
						break;
					}
					if (foundTop.getPlatformId(railway.platforms, railway.dataCache) == platformId) scan.found.add(pos);
				}
				if (scan.cursor == scan.end) {
					Layout previous = rows.get(row);
					Layout next = confirm(row, scan.found, true);
					scan.complete = true;
					scan.completedAt = tick;
					if (previous != next) {
						LinePowerSupply supply = supply(row);
						for (BlockPos member : next.anchors()) {
							publish(level, member, new GuangzhouDoorWaist.Selection(platformId, supply, next.index(member), next.version()));
						}
						if (next.index(anchor) != 0) return;
					}
					break;
				}
				scan.cursor += scan.step;
			}
		}
		Layout layout = rows.get(row);
		int index = layout == null ? 0 : layout.index(anchor);
		long layoutVersion = layout == null ? 0 : layout.version();
		LinePowerSupply supply = supply(row);
		GuangzhouDoorWaist.Selection current = entity.waistSelection();
		if (current.platformId() != platformId || current.supply() != supply || current.index() != index
				|| current.layoutVersion() != layoutVersion) {
			publish(level, anchor, new GuangzhouDoorWaist.Selection(platformId, supply, index, layoutVersion));
		} else if (refreshPair(tick, anchor)) {
			publish(level, anchor, current);
		}
	}

	private static boolean refreshPair(long tick, BlockPos anchor) {
		return Math.floorMod(tick + anchor.getX() * 31L + anchor.getZ(), REFRESH_TICKS) == 0;
	}

	private LinePowerSupply supply(Row row) {
		return thirdRailPlatforms.contains(row.platformId()) ? LinePowerSupply.THIRD_RAIL : LinePowerSupply.OVERHEAD;
	}

	private static boolean isAnchor(ServerLevel level, BlockPos pos, Direction facing) {
		var first = level.getBlockState(pos);
		if (!(first.getBlock() instanceof GuangzhouPsdDoorBlock)
				|| first.getValue(BlockPSDAPGDoorBase.HALF) != DoubleBlockHalf.LOWER
				|| first.getValue(BlockPSDAPGDoorBase.SIDE) != EnumSide.LEFT
				|| first.getValue(BlockPSDAPGDoorBase.FACING) != facing) return false;
		var second = level.getBlockState(pos.relative(facing.getClockWise()));
		return second.is(first.getBlock()) && second.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.LOWER
				&& second.getValue(BlockPSDAPGDoorBase.SIDE) == EnumSide.RIGHT
				&& second.getValue(BlockPSDAPGDoorBase.FACING) == facing;
	}

	private static void publish(ServerLevel level, BlockPos anchor, GuangzhouDoorWaist.Selection selection) {
		if (!level.hasChunkAt(anchor)) return;
		var first = level.getBlockState(anchor);
		if (!(first.getBlock() instanceof GuangzhouPsdDoorBlock)) return;
		Direction across = first.getValue(BlockPSDAPGDoorBase.FACING).getClockWise();
		for (int leaf = 0; leaf < 2; leaf++) for (int height = 0; height < 2; height++) {
			BlockPos pos = anchor.relative(across, leaf).above(height);
			if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof GuangzhouPsdDoorBlockEntity door) door.setWaistSelection(selection);
		}
	}

	private static int coordinate(BlockPos pos, Direction direction) {
		return pos.getX() * direction.getStepX() + pos.getZ() * direction.getStepZ();
	}

	private static BlockPos missingChunk(ServerLevel level, Row row, Scan scan) {
		// The caller just verified the last position and the adjacent right leaf.
		for (int coordinate = scan.start; ; coordinate += scan.step * 16) {
			BlockPos pos = row.at(coordinate);
			if (!level.hasChunkAt(pos)) return pos;
			if (Math.abs(scan.end - coordinate) < 16) return null;
		}
	}

	@Override public CompoundTag save(CompoundTag tag) {
		tag.putLong("version", version);
		ListTag entries = new ListTag();
		rows.forEach((row, layout) -> {
			CompoundTag entry = new CompoundTag();
			entry.putLong("platform", row.platformId()); entry.putInt("y", row.y());
			entry.putString("facing", row.facing().getName()); entry.putInt("line", row.line());
			entry.putLong("version", layout.version());
			entry.putLongArray("anchors", layout.anchors().stream().mapToLong(BlockPos::asLong).toArray());
			entries.add(entry);
		});
		tag.put("rows", entries); return tag;
	}

	public static GuangzhouWaistLayouts load(CompoundTag tag) {
		GuangzhouWaistLayouts data = new GuangzhouWaistLayouts();
		data.version = Math.max(0, tag.getLong("version"));
		for (Tag value : tag.getList("rows", Tag.TAG_COMPOUND)) {
			CompoundTag entry = (CompoundTag) value; Direction facing = Direction.byName(entry.getString("facing"));
			if (facing == null || !facing.getAxis().isHorizontal()) continue;
			List<BlockPos> anchors = java.util.Arrays.stream(entry.getLongArray("anchors")).mapToObj(BlockPos::of).toList();
			long revision = Math.max(0, entry.getLong("version")); data.version = Math.max(data.version, revision);
			data.rows.put(new Row(entry.getLong("platform"), entry.getInt("y"), facing, entry.getInt("line")), new Layout(revision, anchors));
		}
		return data;
	}
}
