package dev.hibari.door.waist;

import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.HibariRailworksFacilities.CoverEntity;
import dev.hibari.door.HibariRailworksFacilities.DoorEntity;
import dev.hibari.door.PlatformDesign;
import dev.hibari.station.LinePowerSupply;
import dev.hibari.station.StationCodes;
import dev.hibari.station.TransitServerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;
import org.mtr.core.data.Data;
import org.mtr.core.data.Platform;
import org.mtr.core.data.Position;
import org.mtr.core.data.Route;
import org.mtr.mod.block.BlockPSDAPGBase;
import org.mtr.mod.block.IBlock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Server-owned Guangzhou waist rows, synced through the door entity update packet. */
public final class GuangzhouWaistLayouts extends SavedData {
	public static final String DATA_NAME = "hibarirail_guangzhou_waist_layouts";
	private static final int REFRESH_TICKS = 20, ROW_BUDGET = 64, WORLD_BUDGET = 512;

	public record Row(long platformId, int y, Direction facing, int line) {
		public static Row of(long platformId, BlockPos anchor, Direction facing) {
			return new Row(platformId, anchor.getY(), facing,
					facing.getAxis() == Direction.Axis.Z ? anchor.getZ() : anchor.getX());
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
			for (int offset = 0; offset < this.anchors.size(); offset++) indices.putIfAbsent(this.anchors.get(offset), offset + 1);
		}

		public long version() { return version; }
		public List<BlockPos> anchors() { return anchors; }
		public int index(BlockPos anchor) { return indices.getOrDefault(anchor, 0); }
	}

	private static final class Scan {
		final int start, end, step;
		final List<BlockPos> found = new ArrayList<>();
		int cursor;
		long dataCheckedAt = System.currentTimeMillis();
		long boundsCheckedAt;
		long lastStep = Long.MIN_VALUE, completedAt = Long.MIN_VALUE / 2, lastUsed;
		boolean complete;
		private BlockPos waitingAt;
		private long retryAt;

		Scan(int start, int end, int step) {
			this.start = start;
			this.end = end;
			this.step = step;
			cursor = start;
		}

		void restart() {
			cursor = start;
			found.clear();
			complete = false;
			waitingAt = null;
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

		void pause(BlockPos missing, long tick) {
			waitingAt = missing.immutable();
			retryAt = tick + 10;
		}
	}

	private final Map<Row, Layout> rows = new HashMap<>();
	private final Map<Row, Scan> scans = new HashMap<>();
	private final Set<Long> thirdRailPlatforms = new HashSet<>();
	private long version, powerTick = Long.MIN_VALUE / 2, powerRevision = -1, budgetTick = Long.MIN_VALUE;
	private int budget;

	public static GuangzhouWaistLayouts get(ServerLevel level) {
		//? if >=1.20.4 {
		/*
		return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(GuangzhouWaistLayouts::new, GuangzhouWaistLayouts::load, net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_COMMAND_STORAGE), DATA_NAME);
		*/
		//? } else {
		return level.getDataStorage().computeIfAbsent(GuangzhouWaistLayouts::load, GuangzhouWaistLayouts::new, DATA_NAME);
		//? }
	}

	public Layout confirm(Row row, List<BlockPos> anchors, boolean complete) {
		final Layout previous = rows.get(row);
		if (!complete) return previous;
		final List<BlockPos> sorted = anchors.stream().distinct().sorted(Comparator.comparingInt(
				pos -> coordinate(pos, row.facing().getClockWise()))).toList();
		if (previous != null && previous.anchors().equals(sorted)) return previous;
		final Layout next = new Layout(++version, sorted);
		if (sorted.isEmpty()) rows.remove(row); else rows.put(row, next);
		setDirty();
		return next;
	}

	public void tick(ServerLevel level, DoorEntity entity) {
		final BlockState state = entity.getBlockState();
		if (HibariRailworksFacilities.design(state.getBlock()) != PlatformDesign.GUANGZHOU
				|| HibariRailworksFacilities.part(state.getBlock()) != PlatformDesign.Part.DOOR
				|| state.getValue(IBlock.HALF.data) != IBlock.DoubleBlockHalf.LOWER
				|| state.getValue(IBlock.SIDE.data) != IBlock.EnumSide.LEFT) return;
		final Data data = TransitServerData.data(level);
		if (data == null) return;
		final long tick = level.getGameTime();
		if (budgetTick != tick) {
			budgetTick = tick;
			budget = WORLD_BUDGET;
			if (tick % 200 == 0) scans.values().removeIf(scan -> tick - scan.lastUsed > 200);
		}
		final StationCodes codes = StationCodes.get(level);
		if (tick - powerTick >= REFRESH_TICKS || powerRevision != codes.powerSupplyRevision()) {
			thirdRailPlatforms.clear();
			for (final Route route : data.routes) {
				if (codes.powerSupply(route.getId()) != LinePowerSupply.THIRD_RAIL) continue;
				for (final var entry : route.getRoutePlatforms()) {
					final Platform platform = entry.getPlatform();
					if (platform != null) thirdRailPlatforms.add(platform.getId());
				}
			}
			powerTick = tick;
			powerRevision = codes.powerSupplyRevision();
		}
		final BlockPos anchor = entity.getBlockPos();
		if (!level.hasChunkAt(anchor.above(2)) || !(level.getBlockEntity(anchor.above(2)) instanceof CoverEntity)) return;
		final long platformId = TransitServerData.closePlatform(level, anchor.below());
		final Platform platform = platform(data, platformId);
		if (platform == null) {
			if (!entity.waistSelection().equals(GuangzhouDoorWaist.DEFAULT_SELECTION) || refreshPair(tick, anchor)) {
				publish(level, anchor, GuangzhouDoorWaist.DEFAULT_SELECTION);
			}
			return;
		}
		final Direction facing = state.getValue(BlockPSDAPGBase.FACING.data), across = facing.getClockWise();
		final Row row = Row.of(platformId, anchor, facing);
		Scan scan = scans.get(row);
		if (scan == null || scan.boundsCheckedAt != powerTick) {
			final Position firstPos = platform.getRandomPosition();
			if (firstPos == null) return;
			final Position lastPos = platform.getOtherPosition(firstPos);
			if (lastPos == null) return;
			final int first = Math.min(coordinate(firstPos, across), coordinate(lastPos, across)) - 5;
			final int last = Math.max(coordinate(firstPos, across), coordinate(lastPos, across)) + 5;
			final int sign = across.getStepX() + across.getStepZ();
			final int start = sign > 0 ? first : -first, end = sign > 0 ? last : -last;
			if (scan == null || scan.start != start || scan.end != end) {
				scan = new Scan(start, end, sign);
				scans.put(row, scan);
			}
			scan.boundsCheckedAt = powerTick;
		}
		scan.lastUsed = tick;
		if (scan.complete && tick - scan.completedAt >= REFRESH_TICKS) scan.restart();
		if (!scan.complete && scan.lastStep != tick && budget > 0 && scan.ready(tick, level::hasChunkAt)) {
			scan.lastStep = tick;
			for (int count = 0; count < ROW_BUDGET && budget > 0; count++) {
				budget--;
				final BlockPos pos = row.at(scan.cursor), right = pos.relative(across);
				if (!level.hasChunkAt(pos)) { scan.pause(pos, tick); break; }
				if (!level.hasChunkAt(right)) { scan.pause(right, tick); break; }
				if (scan.cursor == scan.end) {
					final BlockPos missing = missingChunk(level, row, scan);
					if (missing != null) { scan.pause(missing, tick); break; }
				}
				if (isAnchor(level, pos, facing)) {
					if (!(level.getBlockEntity(pos.above(2)) instanceof CoverEntity)
							|| TransitServerData.closePlatform(level, pos.below()) == platformId) {
						if (!(level.getBlockEntity(pos.above(2)) instanceof CoverEntity)) {
							scan.pause(pos.above(2), tick);
							break;
						}
						scan.found.add(pos);
					}
				}
				if (scan.cursor == scan.end) {
					final Layout previous = rows.get(row);
					final Layout next = confirm(row, scan.found, true);
					scan.complete = true;
					scan.completedAt = tick;
					if (previous != next) {
						final LinePowerSupply supply = thirdRailPlatforms.contains(platformId)
								? LinePowerSupply.THIRD_RAIL : LinePowerSupply.OVERHEAD;
						for (final BlockPos member : next.anchors()) {
							publish(level, member, new GuangzhouDoorWaist.Selection(platformId, supply,
									next.index(member), next.version()));
						}
						if (next.index(anchor) != 0) return;
					}
					break;
				}
				scan.cursor += scan.step;
			}
		}
		final Layout layout = rows.get(row);
		final int index = layout == null ? 0 : layout.index(anchor);
		final long layoutVersion = layout == null ? 0 : layout.version();
		final LinePowerSupply supply = thirdRailPlatforms.contains(platformId)
				? LinePowerSupply.THIRD_RAIL : LinePowerSupply.OVERHEAD;
		final GuangzhouDoorWaist.Selection current = entity.waistSelection();
		if (current.platformId() != platformId || current.supply() != supply || current.index() != index
				|| current.layoutVersion() != layoutVersion) {
			publish(level, anchor, new GuangzhouDoorWaist.Selection(platformId, supply, index, layoutVersion));
		} else if (refreshPair(tick, anchor)) {
			publish(level, anchor, current);
		}
	}

	private static Platform platform(Data data, long id) {
		if (id == 0) return null;
		for (final Platform platform : data.platforms) if (platform.getId() == id) return platform;
		return null;
	}

	private static boolean refreshPair(long tick, BlockPos anchor) {
		return Math.floorMod(tick + anchor.getX() * 31L + anchor.getZ(), 20) == 0;
	}

	private static boolean isAnchor(ServerLevel level, BlockPos pos, Direction facing) {
		final BlockState first = level.getBlockState(pos);
		if (HibariRailworksFacilities.design(first.getBlock()) != PlatformDesign.GUANGZHOU
				|| HibariRailworksFacilities.part(first.getBlock()) != PlatformDesign.Part.DOOR
				|| first.getValue(IBlock.HALF.data) != IBlock.DoubleBlockHalf.LOWER
				|| first.getValue(IBlock.SIDE.data) != IBlock.EnumSide.LEFT
				|| first.getValue(BlockPSDAPGBase.FACING.data) != facing) return false;
		final BlockState second = level.getBlockState(pos.relative(facing.getClockWise()));
		return second.is(first.getBlock()) && second.getValue(IBlock.HALF.data) == IBlock.DoubleBlockHalf.LOWER
				&& second.getValue(IBlock.SIDE.data) == IBlock.EnumSide.RIGHT
				&& second.getValue(BlockPSDAPGBase.FACING.data) == facing;
	}

	private static void publish(ServerLevel level, BlockPos anchor, GuangzhouDoorWaist.Selection selection) {
		if (!level.hasChunkAt(anchor)) return;
		final BlockState first = level.getBlockState(anchor);
		if (HibariRailworksFacilities.design(first.getBlock()) != PlatformDesign.GUANGZHOU
				|| HibariRailworksFacilities.part(first.getBlock()) != PlatformDesign.Part.DOOR) return;
		final Direction across = first.getValue(BlockPSDAPGBase.FACING.data).getClockWise();
		for (int leaf = 0; leaf < 2; leaf++) for (int height = 0; height < 2; height++) {
			final BlockPos pos = anchor.relative(across, leaf).above(height);
			if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof DoorEntity door) door.setWaistSelection(selection);
		}
	}

	private static int coordinate(BlockPos pos, Direction direction) {
		return pos.getX() * direction.getStepX() + pos.getZ() * direction.getStepZ();
	}

	private static int coordinate(Position pos, Direction direction) {
		return (int) (pos.getX() * direction.getStepX() + pos.getZ() * direction.getStepZ());
	}

	private static BlockPos missingChunk(ServerLevel level, Row row, Scan scan) {
		for (int coordinate = scan.start; ; coordinate += scan.step * 16) {
			final BlockPos pos = row.at(coordinate);
			if (!level.hasChunkAt(pos)) return pos;
			if (Math.abs(scan.end - coordinate) < 16) return null;
		}
	}

	@Override public CompoundTag save(CompoundTag tag) {
		tag.putLong("version", version);
		final ListTag entries = new ListTag();
		rows.forEach((row, layout) -> {
			final CompoundTag entry = new CompoundTag();
			entry.putLong("platform", row.platformId());
			entry.putInt("y", row.y());
			entry.putString("facing", row.facing().getName());
			entry.putInt("line", row.line());
			entry.putLong("version", layout.version());
			entry.putLongArray("anchors", layout.anchors().stream().mapToLong(BlockPos::asLong).toArray());
			entries.add(entry);
		});
		tag.put("rows", entries);
		return tag;
	}

	public static GuangzhouWaistLayouts load(CompoundTag tag) {
		final GuangzhouWaistLayouts data = new GuangzhouWaistLayouts();
		data.version = Math.max(0, tag.getLong("version"));
		for (final Tag value : tag.getList("rows", Tag.TAG_COMPOUND)) {
			final CompoundTag entry = (CompoundTag) value;
			final Direction facing = Direction.byName(entry.getString("facing"));
			if (facing == null || !facing.getAxis().isHorizontal()) continue;
			final List<BlockPos> anchors = java.util.Arrays.stream(entry.getLongArray("anchors"))
					.mapToObj(BlockPos::of).toList();
			final long revision = Math.max(0, entry.getLong("version"));
			data.version = Math.max(data.version, revision);
			data.rows.put(new Row(entry.getLong("platform"), entry.getInt("y"), facing, entry.getInt("line")),
					new Layout(revision, anchors));
		}
		return data;
	}
}
