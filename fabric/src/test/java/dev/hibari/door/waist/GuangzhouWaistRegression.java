package dev.hibari.door.waist;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import dev.hibari.door.waist.GuangzhouDoorWaist.Artwork;
import dev.hibari.door.waist.GuangzhouDoorWaist.Mode;
import dev.hibari.door.waist.GuangzhouDoorWaist.ModeContents;
import dev.hibari.station.LinePowerSupply;
import mtr.data.Route;
import mtr.data.TransportMode;
import java.util.List;

/** A pair shares its mode; each mode keeps independently configured, distinct content. */
public final class GuangzhouWaistRegression {
	private static void checkPausedRow() {
		var scan = new GuangzhouWaistLayouts.Scan(40, -40, -1);
		BlockPos anchor = new BlockPos(35, 80, 4);
		scan.found.add(anchor);
		scan.cursor = 16;
		BlockPos missing = new BlockPos(15, 80, 4);
		scan.pause(missing, 80);
		check(!scan.ready(89, ignored -> { throw new AssertionError("Retried unloaded chunk early"); }), "No delay");
		check(!scan.ready(90, pos -> !pos.equals(missing)), "Advanced through missing neighbour");
		check(!scan.ready(91, ignored -> true), "Retried blocked row on next tick");
		check(scan.ready(100, missing::equals), "Row did not resume when neighbour loaded");
		check(scan.cursor == 16 && scan.found.equals(List.of(anchor)), "Lost confirmed prefix");
		scan.pause(missing, 101);
		scan.restart();
		check(scan.cursor == 40 && scan.found.isEmpty() && scan.ready(101, ignored -> false), "Reset kept stale scan");
	}

	public static void run() {
		checkPausedRow();
		int assertions = 0;
		BlockPos left = new BlockPos(-17, 80, 31);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			BlockPos right = left.relative(facing.getClockWise());
			if (!GuangzhouDoorWaist.groupAnchor(left, facing, false)
					.equals(GuangzhouDoorWaist.groupAnchor(right, facing, true))) {
				throw new AssertionError("Different waist group keys for facing " + facing);
			}
			assertions++;
		}
		System.out.println("Guangzhou waist pair regressions passed: " + assertions + " orientations");

		ModeContents defaults = GuangzhouDoorWaist.DEFAULT_CONTENTS;
		check(defaults.styleFor(Mode.MODE_1).equals(GuangzhouDoorWaist.DEFAULT_STYLE), "Default mode changed");
		check(defaults.styleFor(Mode.MODE_2).mode() == Mode.MODE_2, "Mode 2 lost its selection");
		check(defaults.styleFor(Mode.MODE_1).artwork() != defaults.styleFor(Mode.MODE_2).artwork(),
				"Both modes use the same content");
		ModeContents custom = new ModeContents(Artwork.RAIL_LIVE, Artwork.GAP);
		check(custom.styleFor(Mode.MODE_1).artwork() == Artwork.RAIL_LIVE, "Mode 1 ignored its content");
		check(custom.styleFor(Mode.MODE_2).artwork() == Artwork.GAP, "Mode 2 reused mode 1 content");
		expect(IllegalArgumentException.class, () -> new ModeContents(Artwork.GAP, Artwork.GAP));
		expect(NullPointerException.class, () -> new ModeContents(null, Artwork.GAP));
		expect(NullPointerException.class, () -> new ModeContents(Artwork.GAP, null));
		expect(NullPointerException.class, () -> defaults.styleFor(null));
		System.out.println("Guangzhou waist mode regressions passed: independent content, selection and invalid configuration");
		powerAndLayouts();
	}

	private static void powerAndLayouts() {
		Route overhead = new Route(10, TransportMode.TRAIN), third = new Route(20, TransportMode.TRAIN);
		overhead.platformIds.add(new Route.RoutePlatform(1));
		overhead.platformIds.add(new Route.RoutePlatform(2));
		third.platformIds.add(new Route.RoutePlatform(1)); third.isHidden = true;
		var supplies = new java.util.HashMap<Long, LinePowerSupply>(); supplies.put(20L, LinePowerSupply.THIRD_RAIL);
		java.util.function.LongFunction<LinePowerSupply> supply = id -> supplies.getOrDefault(id, LinePowerSupply.DEFAULT);
		check(GuangzhouWaistLayouts.thirdRailPlatforms(List.of(), supply).isEmpty(), "Empty platform default");
		check(GuangzhouWaistLayouts.thirdRailPlatforms(List.of(overhead), supply).isEmpty(), "Overhead default");
		check(GuangzhouWaistLayouts.thirdRailPlatforms(List.of(overhead, third), supply).equals(java.util.Set.of(1L)), "Hidden third rail must win only its platform");
		check(GuangzhouWaistLayouts.thirdRailPlatforms(List.of(third, overhead), supply).equals(java.util.Set.of(1L)), "Route order changed power");
		supplies.clear();
		check(GuangzhouWaistLayouts.thirdRailPlatforms(List.of(third, overhead), supply).isEmpty(), "Last third rail did not revert");
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			GuangzhouWaistLayouts data = new GuangzhouWaistLayouts();
			BlockPos first = new BlockPos(-37, 80, -19); Direction across = facing.getClockWise();
			var row = GuangzhouWaistLayouts.Row.of(1, first, facing);
			List<BlockPos> anchors = java.util.stream.IntStream.range(0, 6).mapToObj(i -> first.relative(across, i * 5)).toList();
			var reversed = new java.util.ArrayList<>(anchors); java.util.Collections.reverse(reversed);
			check(data.confirm(row, reversed.subList(0, 2), false) == null, "Partial first scan assigned indices");
			var layout = data.confirm(row, reversed, true);
			check(layout.anchors().equals(anchors), "Facing sort with gaps failed");
			for (int i = 0; i < 6; i++) {
				check(layout.index(anchors.get(i)) == i + 1, "One-based group index");
				var selection = new GuangzhouDoorWaist.Selection(1, LinePowerSupply.THIRD_RAIL, i + 1, layout.version());
				check(selection.style().artwork() == (i % 2 == 0 ? Artwork.EQUIPMENT_LIVE : Artwork.RAIL_LIVE), "Third rail does not alternate");
				check(new GuangzhouDoorWaist.Selection(1, LinePowerSupply.OVERHEAD, i + 1, layout.version()).style().artwork() == Artwork.GAP, "Overhead did not choose gap");
			}
			check(data.confirm(row, anchors.subList(3, 6), false).equals(layout), "Unloaded chunk renumbered row");
			check(data.confirm(row, anchors, true).version() == layout.version(), "Unchanged layout changed version");
			var loaded = GuangzhouWaistLayouts.load(data.save(new net.minecraft.nbt.CompoundTag()));
			check(loaded.layout(row).equals(layout), "Saved row changed after reload");
			check(loaded.layout(row).index(anchors.get(5).mutable()) == 6, "Saved index was not rebuilt");
			check(loaded.layout(row).index(first.relative(across)) == 0, "A gap acquired a door index");
			var shortened = loaded.confirm(row, anchors.subList(1, 6), true);
			check(shortened.index(first) == 0 && layout.index(first) == 1, "Removed door retained its index or changed the old layout");
			check(shortened.version() > layout.version() && shortened.index(anchors.get(1)) == 1, "Removal failed to reindex");
			check(loaded.layout(GuangzhouWaistLayouts.Row.of(2, first, facing)) == null, "Rows mixed platforms");
			check(loaded.layout(GuangzhouWaistLayouts.Row.of(1, first.relative(facing, 3), facing)) == null, "Rows mixed parallel lines");
		}
		check(new GuangzhouDoorWaist.Selection(1, LinePowerSupply.THIRD_RAIL, 0, 0).style().artwork() == Artwork.EQUIPMENT_LIVE, "Missing index removed electrical warning");
		System.out.println("Guangzhou waist power/layout regressions passed: mixed/hidden routes, six groups, four directions, incomplete scans and persistence");
	}

	private static void check(boolean valid, String message) {
		if (!valid) throw new AssertionError(message);
	}

	private static void expect(Class<? extends RuntimeException> type, Runnable action) {
		try { action.run(); } catch (RuntimeException failure) {
			if (type.isInstance(failure)) return;
			throw failure;
		}
		throw new AssertionError("Expected " + type.getSimpleName());
	}
}
