package dev.hibari.door.waist;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

/** Geometry/UV checks without starting Minecraft or depending on a graphics context. */
public final class DoorWaistGeometryRegression {
	private static int assertions;
	private static final String MODEL = """
		{"format_version":1,"elements":[{"from":[1,13,12.98],"to":[16,16.04,12.99],
		"faces":{"north":{"uv":[0,0,16,16],"texture":"#waist"},
		"south":{"uv":[0,0,16,16],"texture":"#waist"}}}]}
		""";

	public static void run() throws Exception {
		assertions = 0;
		DoorWaistGeometry model = read(MODEL);
		check(model.quads().size() == 2, "Front/back face count");
		var north = model.quads().get(0);
		var south = model.quads().get(1);
		close(-1, north.normalZ());
		close(1, south.normalZ());
		// Matches the former renderer, including independent readable front and back UVs.
		vertex(north.vertices().get(0), 1, 13 / 16F, 12.98F / 16F, 0, 1);
		vertex(north.vertices().get(1), 1 / 16F, 13 / 16F, 12.98F / 16F, 1, 1);
		vertex(north.vertices().get(2), 1 / 16F, 16.04F / 16F, 12.98F / 16F, 1, 0);
		vertex(north.vertices().get(3), 1, 16.04F / 16F, 12.98F / 16F, 0, 0);
		vertex(south.vertices().get(0), 1 / 16F, 13 / 16F, 12.99F / 16F, 0, 1);
		vertex(south.vertices().get(1), 1, 13 / 16F, 12.99F / 16F, 1, 1);
		vertex(south.vertices().get(2), 1, 16.04F / 16F, 12.99F / 16F, 1, 0);
		vertex(south.vertices().get(3), 1 / 16F, 16.04F / 16F, 12.99F / 16F, 0, 0);

		for (int turns = 0; turns < 4; turns++) {
			JsonObject edited = json();
			JsonObject face = first(edited).getAsJsonObject("faces").getAsJsonObject("north");
			face.addProperty("rotation", turns * 90);
			//? if <1.18 {
			/*
			face.add("uv", new JsonParser().parse("[2,3,14,15]"));
			*/
			//? } else {
			face.add("uv", JsonParser.parseString("[2,3,14,15]"));
			//? }
			var vertex = read(edited.toString()).quads().get(0).vertices().get(0);
			double[][] expected = {{2,15}, {14,15}, {14,3}, {2,3}};
			close(expected[turns][0] / 16, vertex.u());
			close(expected[turns][1] / 16, vertex.v());
		}
		JsonObject mirrored = json();
		//? if <1.18 {
		/*
		first(mirrored).getAsJsonObject("faces").getAsJsonObject("north").add("uv", new JsonParser().parse("[16,0,0,16]"));
		*/
		//? } else {
		first(mirrored).getAsJsonObject("faces").getAsJsonObject("north").add("uv", JsonParser.parseString("[16,0,0,16]"));
		//? }
		close(1, read(mirrored.toString()).quads().get(0).vertices().get(0).u());

		JsonObject cube = json();
		//? if <1.18 {
		/*
		first(cube).add("from", new JsonParser().parse("[0,0,0]"));
		first(cube).add("to", new JsonParser().parse("[16,16,16]"));
		*/
		//? } else {
		first(cube).add("from", JsonParser.parseString("[0,0,0]"));
		first(cube).add("to", JsonParser.parseString("[16,16,16]"));
		//? }
		JsonObject faces = new JsonObject();
		String[] directions = {"north", "east", "south", "west", "up", "down"};
		//? if <1.18 {
		/*
		for (String direction : directions) faces.add(direction, new JsonParser().parse("{\"uv\":[0,0,16,16],\"texture\":\"#waist\"}"));
		*/
		//? } else {
		for (String direction : directions) faces.add(direction, JsonParser.parseString("{\"uv\":[0,0,16,16],\"texture\":\"#waist\"}"));
		//? }
		first(cube).add("faces", faces);
		float[][] normals = {{0,0,-1}, {1,0,0}, {0,0,1}, {-1,0,0}, {0,1,0}, {0,-1,0}};
		var full = read(cube.toString());
		for (int i = 0; i < 6; i++) {
			var quad = full.quads().get(i);
			close(normals[i][0], quad.normalX()); close(normals[i][1], quad.normalY()); close(normals[i][2], quad.normalZ());
		}
		for (String axis : new String[]{"x", "y", "z"}) {
			for (double angle : new double[]{-45, -22.5, 0, 22.5, 45}) {
				//? if <1.18 {
				/*
				first(cube).add("rotation", new JsonParser().parse("{\"origin\":[8,8,8],\"axis\":\"" + axis + "\",\"angle\":" + angle + ",\"rescale\":true}"));
				*/
				//? } else {
				first(cube).add("rotation", JsonParser.parseString("{\"origin\":[8,8,8],\"axis\":\"" + axis + "\",\"angle\":" + angle + ",\"rescale\":true}"));
				//? }
				var quad = read(cube.toString()).quads().get(0);
				close(1, Math.sqrt(quad.normalX() * quad.normalX() + quad.normalY() * quad.normalY() + quad.normalZ() * quad.normalZ()));
			}
		}
		//? if <1.18 {
		/*
		first(cube).add("rotation", new JsonParser().parse("{\"origin\":[8,8,8],\"axis\":\"y\",\"angle\":45}"));
		*/
		//? } else {
		first(cube).add("rotation", JsonParser.parseString("{\"origin\":[8,8,8],\"axis\":\"y\",\"angle\":45}"));
		//? }
		var rotated = read(cube.toString()).quads().get(0);
		close(-Math.sqrt(0.5), rotated.normalX()); close(-Math.sqrt(0.5), rotated.normalZ());
		close(0.5, rotated.vertices().get(0).x()); close((8 - Math.sqrt(128)) / 16, rotated.vertices().get(0).z());
		first(cube).getAsJsonObject("rotation").addProperty("rescale", true);
		close(-0.5, read(cube.toString()).quads().get(0).vertices().get(0).z());

		for (String invalid : new String[]{
				MODEL.replace("format_version\":1", "format_version\":2"),
				MODEL.replace("[0,0,16,16]", "[0,0,17,16]"),
				MODEL.replace("#waist", "hibarirail:block/test"),
				MODEL.replace("[1,13,12.98]", "[17,13,12.98]"),
				MODEL.replace("[1,13,12.98]", "[16,13,12.98]"),
				MODEL.replace("[1,13,12.98]", "[\"NaN\",13,12.98]"),
				MODEL.replace("\"uv\":", "\"rotation\":45,\"uv\":"),
				MODEL.replace("\"faces\":", "\"shade\":false,\"faces\":"),
				"{\"format_version\":1,\"elements\":[]}",
				"{",
				" "}) {
			reject(invalid);
		}
		reject(" ".repeat(262145));
		JsonObject many = json();
		for (int i = 0; i < 128; i++) many.getAsJsonArray("elements").add(first(json()));
		reject(many.toString());
		//? if <1.18 {
		/*
		JsonObject manyFaces = new JsonParser().parse(cube.toString()).getAsJsonObject();
		for (int i = 0; i < 42; i++) manyFaces.getAsJsonArray("elements").add(new JsonParser().parse(first(cube).toString()).getAsJsonObject());
		*/
		//? } else {
		JsonObject manyFaces = cube.deepCopy();
		for (int i = 0; i < 42; i++) manyFaces.getAsJsonArray("elements").add(first(cube).deepCopy());
		//? }
		reject(manyFaces.toString());
		boolean immutable = false;
		try { model.quads().clear(); } catch (UnsupportedOperationException expected) { immutable = true; }
		check(immutable, "Geometry cache must be immutable");
		checkFixedMaterials();

		for (boolean right : new boolean[]{false, true}) {
			String resource = "/assets/hibarirail/" + GuangzhouDoorWaist.geometryPath(right);
			var stream = DoorWaistGeometryRegression.class.getResourceAsStream(resource);
			check(stream != null, "Missing exported resource " + resource);
			try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				DoorWaistGeometry exported = DoorWaistGeometry.parse(reader);
				check(!exported.quads().isEmpty(), "Exported geometry is empty");
				check(exported.quads().stream().anyMatch(q -> "waist".equals(q.material())), "Waist keeps its switchable material");
				check(exported.quads().stream().anyMatch(q -> !"waist".equals(q.material())), "Authored notices keep fixed materials");
				for (var quad : exported.quads()) {
					if ("waist".equals(quad.material())) continue;
					String path = exported.textures().get(quad.material());
					try (var png = DoorWaistGeometryRegression.class.getResourceAsStream("/assets/" + path.replace(':', '/'))) {
						check(png != null, "Fixed notice PNG must be packaged");
					}
				}
			}
		}
		System.out.println("Door waist geometry regressions passed: " + assertions + " assertions");
	}

	private static void checkFixedMaterials() throws Exception {
		JsonObject mixed = json();
		JsonObject textures = new JsonObject();
		String path = "hibarirail:textures/psd/guangzhou_2017/waist/door_notice_light_bell.png";
		textures.addProperty("notice", path); mixed.add("textures", textures);
		first(mixed).getAsJsonObject("faces").getAsJsonObject("south").addProperty("texture", "#notice");
		//? if <1.18 {
		/*
		first(mixed).getAsJsonObject("faces").getAsJsonObject("south").add("uv", new JsonParser().parse("[16,1,2,15]"));
		*/
		//? } else {
		first(mixed).getAsJsonObject("faces").getAsJsonObject("south").add("uv", JsonParser.parseString("[16,1,2,15]"));
		//? }
		DoorWaistGeometry model = read(mixed.toString());
		check("waist".equals(model.quads().get(0).material()) && "notice".equals(model.quads().get(1).material()),
				"Parsing preserves the distinction between switchable artwork and fixed decals");
		check(path.equals(model.textures().get("notice")), "Fixed texture path is preserved");
		vertex(model.quads().get(1).vertices().get(0), 1 / 16F, 13 / 16F, 12.99F / 16F, 1, 15 / 16F);
		boolean immutable = false;
		try { model.textures().clear(); } catch (UnsupportedOperationException expected) { immutable = true; }
		check(immutable, "Fixed materials are immutable");
		for (String invalidPath : new String[]{"hibarirail:block/foo", "https://example.com/a.png",
				"hibarirail:textures/psd/../foo.png", "hibarirail:textures/psd/a.txt"}) {
			//? if <1.18 {
			/*
			JsonObject invalid = new JsonParser().parse(mixed.toString()).getAsJsonObject(); invalid.getAsJsonObject("textures").addProperty("notice", invalidPath);
			*/
			//? } else {
			JsonObject invalid = mixed.deepCopy(); invalid.getAsJsonObject("textures").addProperty("notice", invalidPath);
			//? }
			reject(invalid.toString());
		}
		for (String key : new String[]{"waist", "BadName", "not-valid", ""}) {
			//? if <1.18 {
			/*
			JsonObject invalid = new JsonParser().parse(mixed.toString()).getAsJsonObject(); invalid.getAsJsonObject("textures").addProperty(key, path);
			*/
			//? } else {
			JsonObject invalid = mixed.deepCopy(); invalid.getAsJsonObject("textures").addProperty(key, path);
			//? }
			reject(invalid.toString());
		}
		//? if <1.18 {
		/*
		JsonObject invalid = new JsonParser().parse(mixed.toString()).getAsJsonObject(); invalid.remove("textures"); reject(invalid.toString());
		invalid = new JsonParser().parse(mixed.toString()).getAsJsonObject(); invalid.addProperty("textures", "invalid"); reject(invalid.toString());
		invalid = new JsonParser().parse(mixed.toString()).getAsJsonObject(); invalid.getAsJsonObject("textures").addProperty("notice", 42); reject(invalid.toString());
		invalid = new JsonParser().parse(mixed.toString()).getAsJsonObject();
		*/
		//? } else {
		JsonObject invalid = mixed.deepCopy(); invalid.remove("textures"); reject(invalid.toString());
		invalid = mixed.deepCopy(); invalid.addProperty("textures", "invalid"); reject(invalid.toString());
		invalid = mixed.deepCopy(); invalid.getAsJsonObject("textures").addProperty("notice", 42); reject(invalid.toString());
		invalid = mixed.deepCopy();
		//? }
		for (int i = 0; i < 17; i++) invalid.getAsJsonObject("textures").addProperty("notice_" + i, path);
		reject(invalid.toString());
	}

	//? if <1.18 {
	/*
	private static JsonObject json() { return new JsonParser().parse(MODEL).getAsJsonObject(); }
	*/
	//? } else {
	private static JsonObject json() { return JsonParser.parseString(MODEL).getAsJsonObject(); }
	//? }
	private static JsonObject first(JsonObject root) { return root.getAsJsonArray("elements").get(0).getAsJsonObject(); }
	private static DoorWaistGeometry read(String json) throws Exception { return DoorWaistGeometry.parse(new StringReader(json)); }
	private static void reject(String json) throws Exception {
		try { read(json); } catch (RuntimeException expected) { assertions++; return; }
		throw new AssertionError("Accepted invalid model");
	}
	private static void vertex(DoorWaistGeometry.Vertex vertex, double x, double y, double z, double u, double v) {
		close(x, vertex.x()); close(y, vertex.y()); close(z, vertex.z()); close(u, vertex.u()); close(v, vertex.v());
	}
	private static void close(double expected, double actual) { check(Math.abs(expected - actual) < 1E-5, expected + " != " + actual); }
	private static void check(boolean condition, String message) {
		assertions++;
		if (!condition) throw new AssertionError(message);
	}
}
