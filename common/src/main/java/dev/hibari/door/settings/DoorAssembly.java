package dev.hibari.door.settings;

import dev.hibari.door.number.DoorNumbering;
//? if mtr4 {
/*
import org.mtr.mod.block.BlockPSDAPGDoorBase;
import org.mtr.mod.block.BlockPSDTop;
*/
//? } else {
import mtr.block.BlockPSDAPGDoorBase;
import mtr.block.BlockPSDTop;
//? }
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
//? if <1.19 {
/*
import net.minecraft.core.Registry;
*/
//? } else {
import net.minecraft.core.registries.BuiltInRegistries;
//? }
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
//? if mtr4 {
/*
import org.mtr.mod.block.IBlock.DoubleBlockHalf;
*/
//? } else {
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
//? }

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/** A continuous row of one door design; fixed glass joins pairs but has no settings of its own. */
public final class DoorAssembly {
	private static final int MAX_COLUMNS = 512;
	private static final String[] DESIGNS = {
		"mtr_psd_", "hoshino_psd_", "lanzhou_psd_", "tokyu_psd_", "guangzhou_psd_",
		"mtr_apg_", "hoshino_apg_"
	};
	private static final String[] PARTS = {"door", "glass", "glass_end", "glass_color_strip"};
	/** Emergency doors keep no settings, but a properly paired one still joins the continuous row. */
	private record Emergency(String path, int design) { }
	private static final Emergency[] EMERGENCY = {
		new Emergency("mtr_emergency_full", 0), new Emergency("hoshino_emergency", 1),
		new Emergency("lanzhou_emergency", 2), new Emergency("tokyu_emergency", 3),
		new Emergency("guangzhou_emergency_2017", 4), new Emergency("mtr_emergency_half", 5)
	};

	public record Door(BlockPos anchor, WeakReference<DoorSettings.Target> reference, DoorSettings original) {
		DoorSettings.Target target() { return reference.get(); }
	}

	public record Group(List<Door> doors, DoorSettings settings) {
		public Group(List<Door> doors) { this(doors, doors.get(0).original()); }
		public boolean byDefault() { return doors.get(0).target().warningByDefault(); }
		public boolean mixed() { return doors.stream().anyMatch(door -> !door.original().equals(settings())); }
		public boolean unchanged(Group current) {
			if (current == null || doors.size() != current.doors.size()) return false;
			for (int i = 0; i < doors.size(); i++) {
				Door before = doors.get(i), after = current.doors.get(i);
				if (!before.anchor.equals(after.anchor) || before.target() == null || before.target() != after.target()
						|| !before.original.equals(after.original)) return false;
			}
			return true;
		}
		public void apply(DoorSettings settings) {
			for (Door door : doors) door.target().setSettings(settings);
		}
	}

	record Style(int design, boolean half, boolean door, boolean emergency) { }
	private record Column(BlockPos lower, DoorSettings.Target target, BlockPos anchor) { }
	private enum Boundary { END, INVALID }
	private record Read(Column column, Boundary boundary) {
		static Read end() { return new Read(null, Boundary.END); }
		static Read invalid() { return new Read(null, Boundary.INVALID); }
	}

	private DoorAssembly() { }

	/** Client-side interception only needs the clicked column; the server resolves the entire row. */
	public static boolean mayOpen(Level level, BlockPos clicked) {
		if (!level.hasChunkAt(clicked)) return false;
		BlockState hit = level.getBlockState(clicked);
		boolean half = !(hit.getBlock() instanceof BlockPSDTop);
		BlockPos lower = clicked.below(half ? 1 : 2);
		if (!level.hasChunkAt(lower)) return false;
		BlockState support = level.getBlockState(lower);
		Style style = style(support.getBlock());
		return style != null && !style.emergency && style.half == half && (!half || style.door && hit.getBlock() == support.getBlock()
				//? if mtr4 {
				/*
				&& hit.hasProperty(BlockPSDAPGDoorBase.HALF.data)
				&& hit.getValue(BlockPSDAPGDoorBase.HALF.data) == DoubleBlockHalf.UPPER);
				*/
				//? } else {
				&& hit.hasProperty(BlockPSDAPGDoorBase.HALF)
				&& hit.getValue(BlockPSDAPGDoorBase.HALF) == DoubleBlockHalf.UPPER);
				//? }
	}

	public static Group at(Level level, BlockPos clicked) {
		if (!mayOpen(level, clicked)) return null;
		BlockState hit = level.getBlockState(clicked);
		boolean half = !(hit.getBlock() instanceof BlockPSDTop);
		BlockPos lower = clicked.below(half ? 1 : 2);
		if (!level.hasChunkAt(lower)) return null;
		Style style = style(level.getBlockState(lower).getBlock());
		if (style == null || style.half != half || half && !style.door) return null;
		BlockState first = level.getBlockState(lower);
		//? if mtr4 {
		/*
		if (!first.hasProperty(BlockPSDAPGDoorBase.FACING.data)) return null;
		Direction facing = first.getValue(BlockPSDAPGDoorBase.FACING.data);
		*/
		//? } else {
		if (!first.hasProperty(BlockPSDAPGDoorBase.FACING)) return null;
		Direction facing = first.getValue(BlockPSDAPGDoorBase.FACING);
		//? }
		Read center = read(level, lower, style.design, facing, half);
		if (center.boundary != null) return null;
		List<Column> left = new ArrayList<>(), right = new ArrayList<>();
		Direction across = facing.getClockWise();
		for (int sign : new int[]{-1, 1}) {
			List<Column> columns = sign < 0 ? left : right;
			boolean ended = false;
			for (int distance = 1; distance <= MAX_COLUMNS; distance++) {
				Read next = read(level, lower.relative(across, sign * distance), style.design, facing, half);
				if (next.boundary == Boundary.INVALID) return null;
				if (next.boundary == Boundary.END) { ended = true; break; }
				columns.add(next.column);
				if (1 + left.size() + right.size() > MAX_COLUMNS) return null;
			}
			if (!ended) return null;
		}
		Collections.reverse(left);
		List<Column> row = new ArrayList<>(left.size() + 1 + right.size());
		row.addAll(left);
		row.add(center.column);
		row.addAll(right);
		var positions = new HashSet<BlockPos>();
		for (Column column : row) positions.add(column.lower);
		List<Door> doors = new ArrayList<>();
		for (Column column : row) {
			if (column.target == null) continue;
			if (!positions.contains(column.anchor)) return null;
			if (column.lower.equals(column.anchor)) {
				doors.add(new Door(column.anchor.immutable(), new WeakReference<>(column.target), column.target.settings()));
			}
		}
		if (doors.isEmpty()) return null;
		Door nearest = doors.stream().min(Comparator.comparingInt(door ->
				Math.abs(door.anchor.getX() - lower.getX()) + Math.abs(door.anchor.getZ() - lower.getZ()))).orElseThrow();
		return new Group(List.copyOf(doors), nearest.original());
	}

	private static Read read(Level level, BlockPos lower, int design, Direction facing, boolean half) {
		BlockPos upper = lower.above(), top = lower.above(2);
		if (!level.hasChunkAt(lower) || !level.hasChunkAt(upper) || !half && !level.hasChunkAt(top)) return Read.invalid();
		BlockState state = level.getBlockState(lower);
		Style actual = style(state.getBlock());
		if (actual == null || actual.design != design || actual.half != half) return Read.end();
		if (actual.emergency) return readEmergency(level, state, lower, facing, half);
		//? if mtr4 {
		/*
		if (!state.hasProperty(BlockPSDAPGDoorBase.FACING.data) || state.getValue(BlockPSDAPGDoorBase.FACING.data) != facing) return Read.end();
		if (!state.hasProperty(BlockPSDAPGDoorBase.HALF.data)) return Read.invalid();
		if (state.getValue(BlockPSDAPGDoorBase.HALF.data) != DoubleBlockHalf.LOWER) return Read.end();
		*/
		//? } else {
		if (!state.hasProperty(BlockPSDAPGDoorBase.FACING) || state.getValue(BlockPSDAPGDoorBase.FACING) != facing) return Read.end();
		if (!state.hasProperty(BlockPSDAPGDoorBase.HALF)) return Read.invalid();
		if (state.getValue(BlockPSDAPGDoorBase.HALF) != DoubleBlockHalf.LOWER) return Read.end();
		//? }
		BlockState upperState = level.getBlockState(upper);
		if (upperState.getBlock() != state.getBlock()
				//? if mtr4 {
				/*
				|| upperState.getValue(BlockPSDAPGDoorBase.HALF.data) != DoubleBlockHalf.UPPER
				|| upperState.getValue(BlockPSDAPGDoorBase.FACING.data) != facing) return Read.invalid();
				*/
				//? } else {
				|| upperState.getValue(BlockPSDAPGDoorBase.HALF) != DoubleBlockHalf.UPPER
				|| upperState.getValue(BlockPSDAPGDoorBase.FACING) != facing) return Read.invalid();
				//? }
		if (!half) {
			BlockState cover = level.getBlockState(top);
			//? if mtr4 {
			/*
			if (!(cover.getBlock() instanceof BlockPSDTop) || cover.getValue(BlockPSDTop.FACING.data) != facing) return Read.invalid();
			*/
			//? } else {
			if (!(cover.getBlock() instanceof BlockPSDTop) || cover.getValue(BlockPSDTop.FACING) != facing) return Read.invalid();
			//? }
		}
		if (!actual.door) return new Read(new Column(lower, null, null), null);
		BlockPos anchor = DoorNumbering.anchor(level, lower);
		DoorSettings.Target target = DoorPair.clicked(level, half ? upper : top);
		if (anchor == null || target == null) return Read.invalid();
		return new Read(new Column(lower, target, anchor), null);
	}

	/** Emergency doors use vanilla facing and never carry settings; a broken one only bounds the row. */
	private static Read readEmergency(Level level, BlockState state, BlockPos lower, Direction facing, boolean half) {
		if (!state.hasProperty(HorizontalDirectionalBlock.FACING)
				|| state.getValue(HorizontalDirectionalBlock.FACING) != facing) return Read.end();
		BlockState upper = level.getBlockState(lower.above());
		if (upper.getBlock() != state.getBlock()
				|| !upper.hasProperty(HorizontalDirectionalBlock.FACING)
				|| upper.getValue(HorizontalDirectionalBlock.FACING) != facing) return Read.end();
		if (!half) {
			BlockState cover = level.getBlockState(lower.above(2));
			//? if mtr4 {
			/*
			if (!(cover.getBlock() instanceof BlockPSDTop) || cover.getValue(BlockPSDTop.FACING.data) != facing) return Read.end();
			*/
			//? } else {
			if (!(cover.getBlock() instanceof BlockPSDTop) || cover.getValue(BlockPSDTop.FACING) != facing) return Read.end();
			//? }
		}
		return new Read(new Column(lower, null, null), null);
	}

	private static Style style(Block block) {
		//? if <1.19 {
		/*
		ResourceLocation id = Registry.BLOCK.getKey(block);
		*/
		//? } else {
		ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
		//? }
		return style(id.getNamespace(), id.getPath());
	}

	static Style style(String namespace, String registeredPath) {
		if (!namespace.equals("hibarirail")) return null;
		String path = registeredPath;
		if (path.startsWith("legacy_main_")) path = "mtr_" + path.substring("legacy_main_".length());
		for (int design = 0; design < DESIGNS.length; design++) {
			String prefix = DESIGNS[design], suffix = design == 4 ? "_2017" : "";
			for (String part : PARTS) {
				if (path.equals(prefix + part + suffix)) return new Style(design, design >= 5, part.equals("door"), false);
			}
		}
		for (Emergency emergency : EMERGENCY) {
			if (path.equals(emergency.path)) return new Style(emergency.design, emergency.design >= 5, false, true);
		}
		return null;
	}
}
