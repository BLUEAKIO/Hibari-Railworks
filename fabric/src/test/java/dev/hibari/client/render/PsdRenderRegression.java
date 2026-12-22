package dev.hibari.client.render;

import dev.hibari.client.render.GroundGuideRows.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.HashMap;
import java.util.List;
import java.util.function.Function;

/** No window or world: clip against small visible regions and probe synthetic loaded chunks. */
public final class PsdRenderRegression {
	private static final BlockPos BASE = new BlockPos(-17, 64, -35);

	private PsdRenderRegression() { }

	public static void run() {
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			bounds(facing);
			guides(facing);
			longRow(facing);
			boundaries(facing);
			emergencyGuides(facing);
		}
		surfaces();
		System.out.println("PSD culling: four facings, sliding leaves, split cover/waist, 513 glass cells, chunk recovery, ground UV and surfaces passed");
	}

	private static void bounds(Direction facing) {
		Direction right = facing.getClockWise();
		BlockPos top = BASE.above(2);
		Vec3 second = Vec3.atCenterOf(top.relative(right));
		check(PsdRenderBounds.cover(top, facing, true).contains(second), "only right half of sign visible");
		check(!PsdRenderBounds.cover(top, facing, false).contains(second), "single cover width");
		Vec3 band = Vec3.atCenterOf(BASE).add(0, 0.5, 0);
		check(PsdRenderBounds.waist(top).contains(band) && !PsdRenderBounds.cover(top, facing, false).contains(band), "waist only");
		check(!PsdRenderBounds.waist(top).contains(Vec3.atCenterOf(top)), "cover only");
		for (boolean left : new boolean[]{true, false}) {
			AABB leaf = PsdRenderBounds.leaf(BASE, facing, left, 2);
			BlockPos open = BASE.relative(left ? right.getOpposite() : right);
			check(leaf.contains(Vec3.atCenterOf(open.above())) && leaf.contains(Vec3.atCenterOf(BASE)), "full slide");
			check(!PsdRenderBounds.leaf(BASE, facing, left, 1).contains(Vec3.atCenterOf(open.above())), "split leaf");
		}
	}

	private static void guides(Direction facing) {
		Direction right = facing.getClockWise(), platform = facing.getOpposite();
		float[][] uv = {{0, .5F}, {.5F, 1}, {1, .5F}, {.5F, 0}, {0, 1}, {0, 1}};
		int i = 0;
		for (GroundGuideQuad guide : GroundGuideQuad.values()) {
			var quad = guide.facing(facing);
			var bounds = PsdRenderBounds.guide(BASE, platform, guide.extraDepth);
			int vertex = 0;
			for (var p : List.of(quad.a(), quad.b(), quad.c(), quad.d())) {
				float x = p.x() - .5F, z = p.z() - .5F;
				boolean far = vertex == 1 || vertex == 2;
				float depth = guide == GroundGuideQuad.DOOR ? 158F / 128 : 1;
				check(x * platform.getStepX() + z * platform.getStepZ() == (far ? depth : 0) - .5F, "platform extension");
				check(x * right.getStepX() + z * right.getStepZ() == (vertex < 2 ? -.5F : .5F), "quad winding");
				check(p.u() == uv[i][vertex / 2] && p.v() == (far ? 1 : 0), "mirrored arrow UV");
				check(bounds.contains(BASE.getX() + p.x(), BASE.getY() + .0125, BASE.getZ() + p.z()), "cropped corner");
				vertex++;
			}
			i++;
		}
	}

	private static void longRow(Direction facing) {
		Direction step = facing.getClockWise();
		var rows = new GroundGuideRows();
		int[] probes = {0};
		Function<BlockPos, Cell> read = pos -> {
			probes[0]++;
			int column = pos.distManhattan(BASE);
			return column == 0 ? Cell.RIGHT_DOOR : column == 514 ? Cell.LEFT_DOOR : Cell.GLASS;
		};
		BlockPos center = BASE.relative(step, 257);
		var row = rows.get(center, facing, 10, read);
		check(row.claim(1) && row.betweenDoors && row.glass.length == 513, "middle without door dispatch");
		for (int i : new int[]{513, 1, 17, 256}) {
			check(!rows.get(BASE.relative(step, i), facing, 10, read).claim(1), "duplicate ground draw");
		}
		check(probes[0] == 515 && row.claim(2), "one scan for all anchors");
		int cells = 0, visible = 0;
		for (var part : row.segments) {
			BlockPos a = row.glass[part.from()], b = row.glass[part.to() - 1];
			check(part.from() == cells && part.to() - cells <= 16, "segment coverage");
			check(a.getX() >> 4 == b.getX() >> 4 && a.getZ() >> 4 == b.getZ() >> 4, "cross-chunk slice");
			if (part.bounds().contains(Vec3.atCenterOf(center))) visible += part.to() - part.from();
			cells = part.to();
		}
		check(cells == 513 && visible > 0 && visible <= 16, "middle segment isolation");
		for (int tick = 11; tick <= 18; tick++) rows.get(center, facing, tick, read);
		check(probes[0] <= 515 + 513 + 16 + 14, "repeated full scans");

		// Drop the chunk in the middle, with both doors still loaded. Neither side
		// should get an end arrow or suppress the other side's draw.
		Function<BlockPos, Cell> split = pos -> pos.getX() >> 4 == center.getX() >> 4
				&& pos.getZ() >> 4 == center.getZ() >> 4 ? Cell.UNLOADED : read.apply(pos);
		var first = rows.get(BASE.relative(step), facing, 19, split);
		var last = rows.get(BASE.relative(step, 513), facing, 19, split);
		check(first.incomplete && last.incomplete && first.claim(3) && last.claim(3), "middle unload");
		check(first.glass.length + last.glass.length == 513 - 16, "unloaded cells retained");
		check(material(first, first.glass.length - 1).endsWith("_middle.png")
				&& material(last, 0).endsWith("_middle.png"), "false end at chunk boundary");
		var joined = rows.get(BASE.relative(step, 513), facing, 20, read);
		check(joined.glass.length == 513 && joined.claim(4)
				&& !rows.get(BASE.relative(step), facing, 20, read).claim(4), "joined row submitted twice");
	}

	private static void boundaries(Direction facing) {
		Direction step = facing.getClockWise();
		var rows = new GroundGuideRows();
		BlockPos glass = BASE.relative(step);
		Cell[] line = {Cell.RIGHT_DOOR, Cell.GLASS, Cell.UNLOADED, Cell.GLASS, Cell.LEFT_DOOR};
		Function<BlockPos, Cell> read = pos -> line[pos.distManhattan(BASE)];
		var partial = rows.get(glass, facing, 1, read);
		check(material(partial, 0).endsWith("_glass_right.png"), "unknown boundary became end arrow");
		line[2] = Cell.GLASS;
		var row = rows.get(glass, facing, 2, read);
		check(row.glass.length == 3 && material(row, 0).endsWith("_glass_right.png")
				&& material(row, 2).endsWith("_glass_left.png"), "loaded continuation");
		line[2] = Cell.GAP;
		for (int tick = 3; tick <= 10; tick++) row = rows.get(glass, facing, tick, read);
		check(material(row, 0).endsWith("_end_right_arrow.png"), "real end after removal");
		line[2] = Cell.LEFT_DOOR;
		check(material(rows.get(glass, facing, 11, read), 0).endsWith("_middle.png"), "single between doors");
		line[0] = line[2] = Cell.GAP;
		check(!rows.get(glass, facing, 12, read).claim(42), "orphan glass");
		line[0] = Cell.RIGHT_DOOR;
		line[2] = Cell.EMERGENCY;
		check(material(rows.get(glass, facing, 13, read), 0).endsWith("_glass_right.png"), "no end gap before exit");
		line[0] = Cell.EMERGENCY;
		var bridge = rows.get(glass, facing, 14, read);
		check(bridge.claim(43) && !bridge.claim(43) && bridge.owner == null, "one plain stripe between exits");
		line[2] = Cell.LEFT_DOOR;
		check(material(rows.get(glass, facing, 15, read), 0).endsWith("_glass_left.png"), "no end gap after exit");
	}

	private static String material(GroundGuideRows.Row row, int i) {
		return GroundGuideRenderer.glassMaterial(row.materialIndex(i), row.materialLength(), row.betweenDoors, row.left).getPath();
	}

	private static void emergencyGuides(Direction facing) {
		Direction step = facing.getClockWise();
		var line = new HashMap<BlockPos, Cell>();
		Function<BlockPos, Cell> read = pos -> line.getOrDefault(pos, Cell.GAP);
		Function<Integer, String> decal = i -> GroundGuideRenderer.emergencyMaterial(BASE.relative(step, i), facing, read).getPath();
		line.put(BASE, Cell.RIGHT_DOOR);
		for (int i = 1; i <= 3; i++) line.put(BASE.relative(step, i), Cell.EMERGENCY);
		line.put(BASE.relative(step, 4), Cell.LEFT_DOOR);
		check(decal.apply(1).endsWith("_glass_right.png") && decal.apply(2).endsWith("_middle.png")
				&& decal.apply(3).endsWith("_glass_left.png"), "wide exit between sliding doors " + facing);
		line.put(BASE.relative(step, 2), Cell.LEFT_DOOR);
		check(decal.apply(1).endsWith("_middle.png"), "single exit shared by two doors");
		line.put(BASE, Cell.UNLOADED);
		check(decal.apply(1).endsWith("_glass_left.png"), "only the loaded entrance has an arrow");
		line.put(BASE, Cell.LEFT_DOOR);
		line.put(BASE.relative(step, 2), Cell.OTHER_DOOR);
		check(decal.apply(1).endsWith("_middle.png"), "no boarding arrow for mismatched doors");
	}

	private static void surfaces() {
		var front = Shapes.box(0, 0, 0, 1, .875, .9375);
		var lip = Shapes.box(0, .75, .9375, 1, .875, 1);
		var platform = Shapes.or(front, lip);
		check(Float.isNaN(GroundGuideRenderer.surfaceHeight(front)), "missing lip");
		check(GroundGuideRenderer.surfaceHeight(platform) == .875F, "indented platform");
		check(GroundGuideRenderer.surfaceHeight(Shapes.block()) == 1, "replacement block");
		check(Float.isNaN(GroundGuideRenderer.surfaceHeight(Shapes.empty())), "removed floor");
		check(GroundGuideRenderer.surfaceHeight(platform) == .875F, "restored platform");
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
