package dev.hibari.door.waist;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mtr.block.BlockPSDAPGGlassEndBase.EnumPSDAPGGlassEndSide;
import mtr.block.IBlock.EnumSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Exercises real exported geometry, whole-run clipping and YMTR's reciprocal connection states. */
public final class GlassWaistRegression {
	private static int assertions;
	private static JsonObject source;

	public static void run() throws Exception {
		assertions = 0;
		try (var stream = GlassWaistRegression.class.getResourceAsStream("/assets/hibarirail/" + GlassWaistLayout.RESOURCE)) {
			check(stream != null, "Exported layout is available on the runtime classpath");
			try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				//? if <1.18 {
				/*
				source = new JsonParser().parse(reader).getAsJsonObject();
				*/
				//? } else {
				source = JsonParser.parseReader(reader).getAsJsonObject();
				//? }
			}
		}
		GlassWaistLayout layout = read(source);
		check(layout.texture().equals("hibarirail:textures/psd/guangzhou_2017/waist/glass_warning.png"), "Dedicated texture, outside block atlas");
		for (int panels : new int[]{1, 2, 3, 4, 5, 7, 16, 128, 1024}) {
			checkLayout(layout, panels, source);
		}
		checkEmergencyLeaves(layout);
		checkFaceVariants();
		for (int n : new int[]{-1, 0}) {
			check(layout.panel(n, 0).quads().isEmpty(), "Invalid run length is empty");
		}
		for (int n : new int[]{1, 2, 3}) {
			check(layout.panel(n, -1).quads().isEmpty() && layout.panel(n, n).quads().isEmpty(), "Invalid panel is empty");
		}
		checkConnections();
		checkEdits();
		checkEndBands(layout);
		checkColorStripModels();
		System.out.println("Glass waist regressions passed (" + assertions + " assertions)");
	}

	private static void checkEmergencyLeaves(GlassWaistLayout layout) throws Exception {
		for (boolean right : new boolean[]{false, true}) {
			for (int panels : new int[]{1, 2, 3}) {
				String model = (panels == 3 ? "wide_" : "") + (right ? "right" : "left");
				var body = resourceJson("/assets/hibarirail/models/block/railway/guangzhou-railway-platform-door/emergency/" + model + ".json");
				// Use the actual two-sided glass, not the fixed-glass layout's outer margins.
				JsonObject glass = null;
				for (var element : body.getAsJsonArray("elements")) {
					var cube = element.getAsJsonObject();
					//? if <1.18 {
					/*
					if (cube.getAsJsonObject("faces").entrySet().stream().map(java.util.Map.Entry::getKey).collect(java.util.stream.Collectors.toSet()).equals(java.util.Set.of("north", "south"))) glass = cube;
					*/
					//? } else {
					if (cube.getAsJsonObject("faces").keySet().equals(java.util.Set.of("north", "south"))) glass = cube;
					//? }
				}
				check(glass != null, "Missing pane: " + model);
				double min = glass.getAsJsonArray("from").get(0).getAsDouble() / 16;
				double max = glass.getAsJsonArray("to").get(0).getAsDouble() / 16;
				var leaf = layout.emergencyLeaf(panels, right);
				check(leaf.quads().size() == 2, "One band per side: " + model);
				for (var quad : leaf.quads()) {
					var vertices = quad.vertices();
					close(vertices.stream().mapToDouble(DoorWaistGeometry.Vertex::x).min().orElseThrow(), min);
					close(vertices.stream().mapToDouble(DoorWaistGeometry.Vertex::x).max().orElseThrow(), max);
					for (var v : vertices) {
						if (panels < 3) close(v.u(), source.get("background_u").getAsDouble());
						else if (v.x() == (right ? max : min)) {
							double pixel = v.u() * source.getAsJsonArray("texture_size").get(0).getAsInt();
							check(pixel >= 924 && pixel < 1050, "split between the English warning and triangle");
						} else close(v.u(), right ? 1 : 0);
					}
				}
			}
		}
	}

	private static void checkLayout(GlassWaistLayout layout, int panels, JsonObject reference) {
		var cube = reference.getAsJsonObject("geometry").getAsJsonArray("elements").get(0).getAsJsonObject();
		var from = cube.getAsJsonArray("from");
		var to = cube.getAsJsonArray("to");
		var referenceFaces = cube.getAsJsonObject("faces");
		double y0 = from.get(1).getAsDouble() / 16, y1 = to.get(1).getAsDouble() / 16;
		double width = (to.get(0).getAsDouble() - from.get(0).getAsDouble()) / 16;
		double center = panels / 2.0 + (from.get(0).getAsDouble() + to.get(0).getAsDouble() - 48) / 32;
		for (boolean north : new boolean[]{true, false}) {
			String direction = north ? "north" : "south";
			boolean enabled = referenceFaces.has(direction);
			double uLow = 0, uHigh = 0, vBottom = 0, vTop = 0;
			if (enabled) {
				var face = referenceFaces.getAsJsonObject(direction);
				var uv = face.getAsJsonArray("uv");
				double u0 = uv.get(0).getAsDouble() / 16, u1 = uv.get(2).getAsDouble() / 16;
				double v0 = uv.get(1).getAsDouble() / 16, v1 = uv.get(3).getAsDouble() / 16;
				if (face.has("rotation") && face.get("rotation").getAsInt() == 180) {
					double old = u0; u0 = u1; u1 = old;
					old = v0; v0 = v1; v1 = old;
				}
				uLow = north ? u1 : u0; uHigh = north ? u0 : u1; vBottom = v1; vTop = v0;
			}
			List<Span> spans = new ArrayList<>(), artwork = new ArrayList<>();
			for (int i = 0; i < panels; i++) {
				var geometry = layout.panel(panels, i);
				check(geometry.quads().size() <= referenceFaces.size() * 3, "At most three pieces per authored face");
				for (var q : geometry.quads()) {
					if ((q.normalZ() < 0) != north) continue;
					check(enabled, "Do not manufacture a disabled back/front face");
					for (int vertexIndex = 0; vertexIndex < 4; vertexIndex++) {
						var v = q.vertices().get(vertexIndex);
						check(v.x() >= 0 && v.x() <= 1 && v.u() >= 0 && v.u() <= 1, "Panel clipping and UV stay in range");
						close(v.y(), vertexIndex < 2 ? y0 : y1);
						close(v.v(), vertexIndex < 2 ? vBottom : vTop);
						close(v.z(), (north ? from : to).get(2).getAsDouble() / 16);
					}
					var left = q.vertices().get(north ? 1 : 0);
					var right = q.vertices().get(north ? 0 : 1);
					Span span = new Span(i + left.x(), i + right.x(), left.u(), right.u());
					spans.add(span);
					if (Math.abs(span.u1 - span.u0) > 1E-6) {
						artwork.add(span);
						close((span.u1 - span.u0) / (span.x1 - span.x0), (uHigh - uLow) / width);
					} else close(span.u0, reference.get("background_u").getAsDouble());
				}
			}
			if (!enabled) { check(spans.isEmpty(), "A single-face plane remains single-faced"); continue; }
			spans.sort(Comparator.comparingDouble(s -> s.x0));
			close(spans.get(0).x0, reference.getAsJsonArray("end_insets").get(0).getAsDouble() / 16);
			close(spans.get(spans.size() - 1).x1, panels - reference.getAsJsonArray("end_insets").get(1).getAsDouble() / 16);
			for (int i = 1; i < spans.size(); i++) close(spans.get(i - 1).x1, spans.get(i).x0);
			if (panels < 3) {
				check(artwork.isEmpty(), "One/two glass panels never sample text or warning icons, regardless of cover type");
				check(spans.size() == panels, "Each blank panel draws one continuous band per enabled face");
				continue;
			}
			artwork.sort(Comparator.comparingDouble(s -> s.x0));
			Span first = artwork.get(0), last = artwork.get(artwork.size() - 1);
			close((first.x0 + last.x1) / 2, center);
			close(last.x1 - first.x0, width);
			close(first.u0, uLow); close(last.u1, uHigh);
			for (int i = 1; i < artwork.size(); i++) {
				close(artwork.get(i - 1).x1, artwork.get(i).x0);
				close(artwork.get(i - 1).u1, artwork.get(i).u0);
			}
		}
	}

	private record Span(double x0, double x1, double u0, double u1) { }

	private static void checkFaceVariants() throws Exception {
		for (int faceMask = 1; faceMask <= 3; faceMask++) {
			for (boolean flat : new boolean[]{true, false}) {
				for (int flips = 0; flips < 16; flips++) {
					//? if <1.18 {
					/*
					JsonObject reference = new JsonParser().parse(source.toString()).getAsJsonObject();
					*/
					//? } else {
					JsonObject reference = source.deepCopy();
					//? }
					var cube = reference.getAsJsonObject("geometry").getAsJsonArray("elements").get(0).getAsJsonObject();
					cube.getAsJsonArray("from").set(2, new com.google.gson.JsonPrimitive(10.98));
					cube.getAsJsonArray("to").set(2, new com.google.gson.JsonPrimitive(flat ? 10.98 : 13.02));
					var faces = cube.getAsJsonObject("faces");
					for (int direction = 0; direction < 2; direction++) {
						String name = direction == 0 ? "north" : "south";
						if ((faceMask & 1 << direction) == 0) { faces.remove(name); continue; }
						JsonObject face = new JsonObject(); face.addProperty("texture", "#waist");
						boolean u = (flips & 1 << (direction * 2)) != 0, v = (flips & 2 << (direction * 2)) != 0;
						//? if <1.18 {
						/*
						face.add("uv", new JsonParser().parse("[" + (u ? 16 : 0) + "," + (v ? 16 : 0) + "," + (u ? 0 : 16) + "," + (v ? 0 : 16) + "]"));
						*/
						//? } else {
						face.add("uv", JsonParser.parseString("[" + (u ? 16 : 0) + "," + (v ? 16 : 0) + "," + (u ? 0 : 16) + "," + (v ? 0 : 16) + "]"));
						//? }
						faces.add(name, face);
					}
					GlassWaistLayout layout = read(reference);
					for (int panels : new int[]{1, 2, 3, 4, 7}) {
						checkLayout(layout, panels, reference);
					}
				}
			}
		}
		//? if <1.18 {
		/*
		JsonObject rotated = new JsonParser().parse(source.toString()).getAsJsonObject();
		*/
		//? } else {
		JsonObject rotated = source.deepCopy();
		//? }
		rotated.getAsJsonObject("geometry").getAsJsonArray("elements").get(0).getAsJsonObject()
				.getAsJsonObject("faces").getAsJsonObject("north").addProperty("rotation", 180);
		checkLayout(read(rotated), 7, rotated);
	}

	private static void checkColorStripModels() throws Exception {
		JsonObject blockstate = resourceJson("/assets/hibarirail/blockstates/guangzhou_psd_glass_color_strip_2017.json");
		for (EnumSide side : new EnumSide[]{EnumSide.SINGLE, EnumSide.LEFT, EnumSide.MIDDLE, EnumSide.RIGHT}) {
			for (Direction facing : new Direction[]{Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST}) {
				int matches = 0;
				for (var part : blockstate.getAsJsonArray("multipart")) {
					JsonObject when = part.getAsJsonObject().getAsJsonObject("when");
					if (!"lower".equals(when.get("half").getAsString()) || !when.has("facing")) continue;
					if (!facing.getSerializedName().equals(when.get("facing").getAsString())
							|| !side.name().toLowerCase(java.util.Locale.ROOT).equals(when.get("side").getAsString())) continue;
					JsonObject apply = part.getAsJsonObject().getAsJsonObject("apply");
					check(apply.get("model").getAsString().endsWith("glass_" + side.name().toLowerCase(java.util.Locale.ROOT) + "_full"),
							"Colour-strip-top glass uses the same authored straight-glass body");
					close(apply.has("y") ? apply.get("y").getAsDouble() : 0, facing.toYRot());
					matches++;
				}
				check(matches == 1, "Every colour-strip side and facing selects exactly one body model");
			}
		}
	}

	private static void checkConnections() {
		for (int panels : new int[]{1, 2, 3, 4, 7, GlassWaistRun.MAX_PANELS}) {
			for (int index : new int[]{0, panels / 2, panels - 1}) {
				final int at = index;
				GlassWaistRun run = GlassWaistRun.scan(offset -> side(at + offset, panels));
				check(run.complete() && run.panels() == panels && run.index() == index, "Every panel agrees on the whole run");
				check(run.visible(), "Every complete run participates, including one/two-panel blank bands");
			}
		}
		// Adjacent groups meet at closed endpoints and must never become one six-panel warning.
		EnumSide[] adjacent = {EnumSide.RIGHT, EnumSide.MIDDLE, EnumSide.LEFT, EnumSide.RIGHT, EnumSide.MIDDLE, EnumSide.LEFT};
		for (int i = 0; i < adjacent.length; i++) {
			final int at = i;
			var run = GlassWaistRun.scan(offset -> at + offset < 0 || at + offset >= adjacent.length ? null : adjacent[at + offset]);
			check(run.complete() && run.panels() == 3 && run.index() == i % 3, "Unconnected adjacent runs stay independent");
		}
		EnumSide[] shortRuns = {EnumSide.SINGLE, EnumSide.RIGHT, EnumSide.LEFT, EnumSide.SINGLE};
		int[] lengths = {1, 2, 2, 1}, indices = {0, 0, 1, 0};
		for (int i = 0; i < shortRuns.length; i++) {
			final int at = i;
			var run = GlassWaistRun.scan(offset -> at + offset < 0 || at + offset >= shortRuns.length ? null : shortRuns[at + offset]);
			check(run.visible() && run.panels() == lengths[i] && run.index() == indices[i], "Adjacent single/two-panel bands stay independent");
		}
		check(!GlassWaistRun.scan(offset -> offset == 0 ? EnumSide.MIDDLE : null).visible(), "Do not center on unloaded/missing ends");
		check(!GlassWaistRun.scan(offset -> offset == 0 ? EnumSide.RIGHT : EnumSide.RIGHT).visible(), "One-sided connection is not valid");
		check(!GlassWaistRun.scan(offset -> null).complete(), "Other glass IDs, corners, end glass and different facings are excluded by the probe");
		check(!GlassWaistRun.scan(offset -> EnumSide.MIDDLE).complete(), "Unbounded/corrupt middle chains stop at the scan limit");
		for (int panels : new int[]{1, 2, 3, 7}) {
			for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
				BlockPos origin = new BlockPos(15, 64, 15);
				Direction positive = facing.getCounterClockWise();
				// The same model-local order also works across positive/negative world and chunk boundaries.
				for (int i = 0; i < panels; i++) {
					BlockPos current = origin.relative(positive, i);
					var run = GlassWaistRun.scan(offset -> {
						BlockPos p = current.relative(positive, offset);
						int along = (p.getX() - origin.getX()) * positive.getStepX() + (p.getZ() - origin.getZ()) * positive.getStepZ();
						return side(along, panels);
					});
					check(run.visible() && run.panels() == panels && run.index() == i, "Four-facing model-local panel order");
				}
			}
		}
	}

	private static EnumSide side(int index, int panels) {
		return index < 0 || index >= panels ? null : panels == 1 ? EnumSide.SINGLE
				: index == 0 ? EnumSide.RIGHT : index == panels - 1 ? EnumSide.LEFT : EnumSide.MIDDLE;
	}

	private static void checkEdits() throws Exception {
		//? if <1.18 {
		/*
		JsonObject edited = new JsonParser().parse(source.toString()).getAsJsonObject();
		*/
		//? } else {
		JsonObject edited = source.deepCopy();
		//? }
		var cube = edited.getAsJsonObject("geometry").getAsJsonArray("elements").get(0).getAsJsonObject();
		//? if <1.18 {
		/*
		cube.add("from", new JsonParser().parse("[3," + (16.04 - 42.0 * 104 / 1840) + ",10.97]"));
		cube.add("to", new JsonParser().parse("[45,16.04,13.03]"));
		*/
		//? } else {
		cube.add("from", JsonParser.parseString("[3," + (16.04 - 42.0 * 104 / 1840) + ",10.97]"));
		cube.add("to", JsonParser.parseString("[45,16.04,13.03]"));
		//? }
		var geometry = read(edited).panel(4, 1);
		check(geometry.quads().stream().flatMap(q -> q.vertices().stream()).anyMatch(v -> Math.abs(v.z() - 10.97 / 16) < 1E-6), "Authored surface position reaches renderer");
		for (String key : new String[]{"format_version", "reference_panels", "background_u"}) {
			//? if <1.18 {
			/*
			JsonObject invalid = new JsonParser().parse(source.toString()).getAsJsonObject(); invalid.addProperty(key, -1); reject(invalid);
			*/
			//? } else {
			JsonObject invalid = source.deepCopy(); invalid.addProperty(key, -1); reject(invalid);
			//? }
		}
		for (String texture : new String[]{"hibarirail:block/foo", "hibarirail:textures/../foo.png", "bad texture"}) {
			//? if <1.18 {
			/*
			JsonObject invalid = new JsonParser().parse(source.toString()).getAsJsonObject(); invalid.addProperty("texture", texture); reject(invalid);
			*/
			//? } else {
			JsonObject invalid = source.deepCopy(); invalid.addProperty("texture", texture); reject(invalid);
			//? }
		}
		//? if <1.18 {
		/*
		JsonObject invalid = new JsonParser().parse(source.toString()).getAsJsonObject(); invalid.addProperty("unknown", 1); reject(invalid);
		invalid = new JsonParser().parse(source.toString()).getAsJsonObject(); invalid.add("end_insets", new JsonParser().parse("[-1,2]")); reject(invalid);
		invalid = new JsonParser().parse(source.toString()).getAsJsonObject(); invalid.add("texture_size", new JsonParser().parse("[0,104]")); reject(invalid);
		invalid = new JsonParser().parse(source.toString()).getAsJsonObject(); invalid.addProperty("background_u", 2); reject(invalid);
		invalid = new JsonParser().parse(source.toString()).getAsJsonObject(); invalid.addProperty("background_u", "NaN"); reject(invalid);
		*/
		//? } else {
		JsonObject invalid = source.deepCopy(); invalid.addProperty("unknown", 1); reject(invalid);
		invalid = source.deepCopy(); invalid.add("end_insets", JsonParser.parseString("[-1,2]")); reject(invalid);
		invalid = source.deepCopy(); invalid.add("texture_size", JsonParser.parseString("[0,104]")); reject(invalid);
		invalid = source.deepCopy(); invalid.addProperty("background_u", 2); reject(invalid);
		invalid = source.deepCopy(); invalid.addProperty("background_u", "NaN"); reject(invalid);
		//? }
		for (String edit : new String[]{"\"uv\":[1,0,16,16]", "\"rotation\":90,\"uv\":[0,0,16,16]"}) {
			String text = source.toString().replace("\"uv\":[0,0,16,16]", edit);
			//? if <1.18 {
			/*
			reject(new JsonParser().parse(text).getAsJsonObject());
			*/
			//? } else {
			reject(JsonParser.parseString(text).getAsJsonObject());
			//? }
		}
		//? if <1.18 {
		/*
		invalid = new JsonParser().parse(source.toString()).getAsJsonObject(); invalid.add("texture_size", new JsonParser().parse("[184,104]")); reject(invalid);
		invalid = new JsonParser().parse(source.toString()).getAsJsonObject(); invalid.getAsJsonObject("geometry").getAsJsonArray("elements").add(cube); reject(invalid);
		invalid = new JsonParser().parse(source.toString()).getAsJsonObject();
		invalid.getAsJsonObject("geometry").add("textures", new JsonParser().parse(
		*/
		//? } else {
		invalid = source.deepCopy(); invalid.add("texture_size", JsonParser.parseString("[184,104]")); reject(invalid);
		invalid = source.deepCopy(); invalid.getAsJsonObject("geometry").getAsJsonArray("elements").add(cube); reject(invalid);
		invalid = source.deepCopy();
		invalid.getAsJsonObject("geometry").add("textures", JsonParser.parseString(
		//? }
				"{\"notice\":\"hibarirail:textures/psd/guangzhou_2017/waist/door_notice_light_bell.png\"}"));
		reject(invalid);
		boolean oversized = false;
		try { GlassWaistLayout.parse(new StringReader(" ".repeat(65537))); } catch (IllegalArgumentException expected) { oversized = true; }
		check(oversized, "Oversized override is rejected");
	}

	private static void checkEndBands(GlassWaistLayout layout) throws Exception {
		for (GlassEndWaistShape shape : GlassEndWaistShape.values()) {
			JsonObject authored = resourceJson("/assets/hibarirail/" + shape.resource());
			for (boolean flip : new boolean[]{false, true}) {
				//? if <1.18 {
				/*
				JsonObject edited = new JsonParser().parse(authored.toString()).getAsJsonObject();
				*/
				//? } else {
				JsonObject edited = authored.deepCopy();
				//? }
				// Deliberately preview the entire artwork: runtime still samples only the blank column.
				for (var cube : edited.getAsJsonArray("elements")) {
					for (var entry : cube.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
						//? if <1.18 {
						/*
						entry.getValue().getAsJsonObject().add("uv", new JsonParser().parse(flip ? "[0,16,16,0]" : "[0,0,16,16]"));
						*/
						//? } else {
						entry.getValue().getAsJsonObject().add("uv", JsonParser.parseString(flip ? "[0,16,16,0]" : "[0,0,16,16]"));
						//? }
					}
				}
				DoorWaistGeometry input = DoorWaistGeometry.parse(new StringReader(edited.toString()));
				DoorWaistGeometry band = layout.plainBand(input);
				check(!band.quads().isEmpty() && band.quads().size() == input.quads().size(), "End band keeps exactly the authored faces");
				for (int q = 0; q < input.quads().size(); q++) {
					var before = input.quads().get(q);
					var after = band.quads().get(q);
					close(before.normalX(), after.normalX()); close(before.normalY(), after.normalY()); close(before.normalZ(), after.normalZ());
					for (int v = 0; v < 4; v++) {
						var a = before.vertices().get(v); var b = after.vertices().get(v);
						close(a.x(), b.x()); close(a.y(), b.y()); close(a.z(), b.z()); close(a.v(), b.v());
						close(b.u(), source.get("background_u").getAsDouble());
						check(a.u() == 0 || a.u() == 1, "Converting to a plain band does not mutate the source geometry");
					}
				}
			}
		}
		JsonObject blockstate = resourceJson("/assets/hibarirail/blockstates/guangzhou_psd_glass_end_2017.json");
		for (EnumPSDAPGGlassEndSide left : EnumPSDAPGGlassEndSide.values()) {
			for (EnumPSDAPGGlassEndSide right : EnumPSDAPGGlassEndSide.values()) {
				GlassEndWaistShape shape = GlassEndWaistShape.select(left == EnumPSDAPGGlassEndSide.AIR, right == EnumPSDAPGGlassEndSide.AIR);
				String suffix = switch (shape) {
					case LEFT -> "glass_end_left_full";
					case RIGHT -> "glass_end_right_full";
					case STRAIGHT -> "glass_single_full";
				};
				for (Direction facing : new Direction[]{Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST}) {
					int matches = 0;
					for (var part : blockstate.getAsJsonArray("multipart")) {
						JsonObject when = part.getAsJsonObject().getAsJsonObject("when");
						if (!"lower".equals(when.get("half").getAsString()) || !when.has("facing")) continue;
						if (!facing.getSerializedName().equals(when.get("facing").getAsString())) continue;
						if (!List.of(when.get("touching_left").getAsString().split("\\|"))
								.contains(left.name().toLowerCase(java.util.Locale.ROOT))
								|| !List.of(when.get("touching_right").getAsString().split("\\|"))
								.contains(right.name().toLowerCase(java.util.Locale.ROOT))) continue;
						JsonObject apply = part.getAsJsonObject().getAsJsonObject("apply");
						check(apply.get("model").getAsString().endsWith(suffix), "Waist shape follows the actual blockstate model");
						close(apply.has("y") ? apply.get("y").getAsDouble() : 0, facing.toYRot());
						matches++;
					}
					check(matches == 1, "Every touching-side pair and facing selects exactly one end model");
				}
			}
		}
	}

	private static JsonObject resourceJson(String path) throws Exception {
		try (var stream = GlassWaistRegression.class.getResourceAsStream(path)) {
			check(stream != null, "Required end resource is packaged: " + path);
			try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				//? if <1.18 {
				/*
				return new JsonParser().parse(reader).getAsJsonObject();
				*/
				//? } else {
				return JsonParser.parseReader(reader).getAsJsonObject();
				//? }
			}
		}
	}

	private static GlassWaistLayout read(JsonObject json) throws Exception { return GlassWaistLayout.parse(new StringReader(json.toString())); }
	private static void reject(JsonObject json) throws Exception {
		boolean rejected = false;
		try { read(json); } catch (IllegalArgumentException expected) { rejected = true; }
		check(rejected, "Invalid override rejected");
	}
	private static void close(double actual, double expected) { check(Math.abs(actual - expected) < 1E-5, "Expected " + expected + ", got " + actual); }
	private static void check(boolean valid, String message) { assertions++; if (!valid) throw new AssertionError(message); }
}
