package dev.hibari.door.waist;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Immutable standalone cuboid geometry. Coordinates and UVs in the JSON both use 0..16 units. */
public record DoorWaistGeometry(List<DoorWaistGeometry.Quad> quads, Map<String, String> textures) {

	public static final DoorWaistGeometry EMPTY = new DoorWaistGeometry(List.of());
	private static final Set<String> DIRECTIONS = Set.of("north", "east", "south", "west", "up", "down");

	public record Vertex(float x, float y, float z, float u, float v) { }
	public record Quad(List<Vertex> vertices, float normalX, float normalY, float normalZ, String material) {
		public Quad { vertices = List.copyOf(vertices); Objects.requireNonNull(material); }
		public Quad(List<Vertex> vertices, float normalX, float normalY, float normalZ) {
			this(vertices, normalX, normalY, normalZ, "waist");
		}
	}

	public DoorWaistGeometry { quads = List.copyOf(quads); textures = Map.copyOf(textures); }
	public DoorWaistGeometry(List<Quad> quads) { this(quads, Map.of()); }

	public static DoorWaistGeometry parse(Reader reader) throws IOException {
		StringBuilder text = new StringBuilder();
		char[] buffer = new char[2048];
		int count;
		while ((count = reader.read(buffer)) != -1) {
			if (text.length() + count > 262144) throw invalid("Model exceeds 256 KiB");
			text.append(buffer, 0, count);
		}
		//? if <1.18 {
		/*
		JsonObject root = object(new JsonParser().parse(text.toString()));
		*/
		//? } else {
		JsonObject root = object(JsonParser.parseString(text.toString()));
		//? }
		fields(root, Set.of("format_version", "elements", "textures"));
		if (number(root.get("format_version")) != 1) throw invalid("Unsupported format_version");
		Map<String, String> textures = new HashMap<>();
		if (root.has("textures")) {
			JsonObject fixed = object(root.get("textures"));
			if (fixed.size() > 16) throw invalid("At most 16 fixed decal textures");
			for (var entry : fixed.entrySet()) {
				String name = entry.getKey();
				JsonElement value = entry.getValue();
				if (!name.matches("[a-z][a-z0-9_]{0,63}") || "waist".equals(name)
						|| !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw invalid("Invalid fixed material");
				String path = value.getAsString();
				if (!path.matches("[a-z0-9_.-]+:textures/psd/[a-z0-9_./-]+[.]png") || path.contains("..")) {
					throw invalid("Fixed decals need a standalone psd PNG");
				}
				textures.put(name, path);
			}
		}
		JsonArray elements = array(root.get("elements"));
		if (elements.size() == 0 || elements.size() > 128) throw invalid("Expected 1..128 cubes");
		List<Quad> quads = new ArrayList<>();
		for (JsonElement entry : elements) {
			JsonObject element = object(entry);
			fields(element, Set.of("from", "to", "rotation", "faces"));
			double[] from = vector(element.get("from"), 3);
			double[] to = vector(element.get("to"), 3);
			for (int i = 0; i < 3; i++) if (from[i] > to[i]) throw invalid("Negative cube size");
			Rotation rotation = rotation(element.get("rotation"));
			JsonObject faces = object(element.get("faces"));
			fields(faces, DIRECTIONS);
			if (faces.size() == 0) throw invalid("Cube has no faces");
			for (var faceEntry : faces.entrySet()) {
				JsonObject face = object(faceEntry.getValue());
				fields(face, Set.of("uv", "rotation", "texture"));
				if (!face.has("texture") || !face.get("texture").isJsonPrimitive()
						|| !face.get("texture").getAsJsonPrimitive().isString()) throw invalid("Expected a material binding");
				String binding = face.get("texture").getAsString();
				if (!binding.startsWith("#") || binding.length() < 2) throw invalid("Expected a material binding");
				String material = binding.substring(1);
				if (!"waist".equals(material) && !textures.containsKey(material)) throw invalid("Undeclared material: " + binding);
				double[] uv = vector(face.get("uv"), 4);
				for (double value : uv) if (value < 0 || value > 16) throw invalid("UV must stay inside 0..16");
				double turns = face.has("rotation") ? number(face.get("rotation")) / 90 : 0;
				if (turns < 0 || turns > 3 || turns != Math.rint(turns)) throw invalid("Invalid UV rotation");
				quads.add(quad(faceEntry.getKey(), from, to, uv, (int) turns, rotation, material));
				if (quads.size() > 256) throw invalid("Model exceeds 256 faces");
			}
		}
		return new DoorWaistGeometry(quads, textures);
	}

	private static Quad quad(String face, double[] a, double[] b, double[] uv, int turns, Rotation rotation, String material) {
		double x0 = a[0], y0 = a[1], z0 = a[2], x1 = b[0], y1 = b[1], z1 = b[2];
		// Winding and UV axes match Java block models and Blockbench's per-face UV editor.
		double[][] points = switch (face) {
			case "north" -> new double[][]{{x1,y0,z0}, {x0,y0,z0}, {x0,y1,z0}, {x1,y1,z0}};
			case "south" -> new double[][]{{x0,y0,z1}, {x1,y0,z1}, {x1,y1,z1}, {x0,y1,z1}};
			case "east" -> new double[][]{{x1,y0,z1}, {x1,y0,z0}, {x1,y1,z0}, {x1,y1,z1}};
			case "west" -> new double[][]{{x0,y0,z0}, {x0,y0,z1}, {x0,y1,z1}, {x0,y1,z0}};
			case "up" -> new double[][]{{x0,y1,z1}, {x1,y1,z1}, {x1,y1,z0}, {x0,y1,z0}};
			case "down" -> new double[][]{{x0,y0,z0}, {x1,y0,z0}, {x1,y0,z1}, {x0,y0,z1}};
			default -> throw invalid("Unknown face: " + face);
		};
		for (double[] point : points) rotation.apply(point);
		double[] edge1 = subtract(points[1], points[0]), edge2 = subtract(points[2], points[0]);
		double nx = edge1[1] * edge2[2] - edge1[2] * edge2[1];
		double ny = edge1[2] * edge2[0] - edge1[0] * edge2[2];
		double nz = edge1[0] * edge2[1] - edge1[1] * edge2[0];
		double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (length < 1E-10) throw invalid("Face has zero area");
		double[][] corners = {{uv[0], uv[3]}, {uv[2], uv[3]}, {uv[2], uv[1]}, {uv[0], uv[1]}};
		List<Vertex> vertices = new ArrayList<>(4);
		for (int i = 0; i < 4; i++) {
			double[] point = points[i], tex = corners[(i + turns) % 4];
			vertices.add(new Vertex((float) (point[0] / 16), (float) (point[1] / 16),
					(float) (point[2] / 16), (float) (tex[0] / 16), (float) (tex[1] / 16)));
		}
		return new Quad(vertices, (float) (nx / length), (float) (ny / length), (float) (nz / length), material);
	}

	private record Rotation(double[] origin, int axis, double angle, boolean rescale) {
		void apply(double[] point) {
			double radians = Math.toRadians(angle), sin = Math.sin(radians), cos = Math.cos(radians);
			double[] local = subtract(point, origin);
			if (rescale) for (int i = 0; i < 3; i++) if (i != axis) local[i] /= cos;
			int a = (axis + 1) % 3, b = (axis + 2) % 3;
			double first = local[a];
			local[a] = first * cos - local[b] * sin;
			local[b] = first * sin + local[b] * cos;
			for (int i = 0; i < 3; i++) point[i] = local[i] + origin[i];
		}
	}

	private static Rotation rotation(JsonElement value) {
		if (value == null) return new Rotation(new double[3], 1, 0, false);
		JsonObject object = object(value);
		fields(object, Set.of("origin", "axis", "angle", "rescale"));
		String axis = object.has("axis") ? object.get("axis").getAsString() : "";
		if (!Set.of("x", "y", "z").contains(axis)) throw invalid("Invalid rotation axis");
		double angle = number(object.get("angle"));
		if (angle != 0 && angle != -45 && angle != -22.5 && angle != 22.5 && angle != 45) throw invalid("Unsupported cube angle");
		boolean rescale = false;
		if (object.has("rescale")) {
			JsonElement flag = object.get("rescale");
			if (!flag.isJsonPrimitive() || !flag.getAsJsonPrimitive().isBoolean()) throw invalid("Invalid rescale flag");
			rescale = flag.getAsBoolean();
		}
		return new Rotation(vector(object.get("origin"), 3), "xyz".indexOf(axis), angle, rescale);
	}

	private static double[] subtract(double[] a, double[] b) {
		return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
	}

	private static JsonObject object(JsonElement value) {
		if (value == null || !value.isJsonObject()) throw invalid("Expected JSON object");
		return value.getAsJsonObject();
	}

	private static JsonArray array(JsonElement value) {
		if (value == null || !value.isJsonArray()) throw invalid("Expected JSON array");
		return value.getAsJsonArray();
	}

	private static void fields(JsonObject object, Set<String> allowed) {
		//? if <1.18 {
		/*
		for (String key : object.entrySet().stream().map(java.util.Map.Entry::getKey).collect(java.util.stream.Collectors.toSet())) if (!allowed.contains(key)) throw invalid("Unsupported model field: " + key);
		*/
		//? } else {
		for (String key : object.keySet()) if (!allowed.contains(key)) throw invalid("Unsupported model field: " + key);
		//? }
	}

	private static double number(JsonElement value) {
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw invalid("Expected number");
		double number = value.getAsDouble();
		if (!Double.isFinite(number) || Math.abs(number) > 65536) throw invalid("Number out of range");
		return number;
	}

	private static double[] vector(JsonElement value, int size) {
		JsonArray array = array(value);
		if (array.size() != size) throw invalid("Unexpected vector length");
		double[] result = new double[size];
		for (int i = 0; i < size; i++) result[i] = number(array.get(i));
		return result;
	}

	private static IllegalArgumentException invalid(String message) {
		return new IllegalArgumentException("Invalid door waist geometry: " + message);
	}
}
