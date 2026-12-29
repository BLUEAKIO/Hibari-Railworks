package dev.hibari.door.waist;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Short runs use blank bands; three-plus panels retain the authored artwork without stretching it. */
public final class GlassWaistLayout {
	public static final String RESOURCE = "psd/guangzhou_2017/waist/glass.json";
	// The English warning crosses the PNG's midpoint. Cut in the blank before the triangle.
	private static final float EMERGENCY_SPLIT_U = 0.51F;
	// Both stiles of every moving leaf are two model units wide (including the centre pair).
	private static final float EMERGENCY_FRAME = 2F / 16;
	private final String texture;
	private final float insetLow, insetHigh, centerOffset, width, y0, y1, backgroundU;
	private final List<Face> faces;
	private record Face(boolean north, float z, float uLow, float uHigh, float vBottom, float vTop) { }

	private GlassWaistLayout(String texture, float insetLow, float insetHigh, float centerOffset,
			float width, float y0, float y1, float backgroundU, List<Face> faces) {
		this.texture = texture; this.insetLow = insetLow; this.insetHigh = insetHigh;
		this.centerOffset = centerOffset; this.width = width; this.y0 = y0; this.y1 = y1;
		this.backgroundU = backgroundU; this.faces = List.copyOf(faces);
	}

	public String texture() { return texture; }

	/** Keep the authored surfaces and vertical UV, sampling only the texture's blank colour column. */
	public DoorWaistGeometry plainBand(DoorWaistGeometry geometry) {
		List<DoorWaistGeometry.Quad> quads = new ArrayList<>(geometry.quads().size());
		for (var quad : geometry.quads()) {
			List<DoorWaistGeometry.Vertex> vertices = new ArrayList<>(4);
			for (var vertex : quad.vertices()) {
				vertices.add(new DoorWaistGeometry.Vertex(vertex.x(), vertex.y(), vertex.z(), backgroundU, vertex.v()));
			}
			quads.add(new DoorWaistGeometry.Quad(vertices, quad.normalX(), quad.normalY(), quad.normalZ()));
		}
		return new DoorWaistGeometry(quads);
	}

	public static GlassWaistLayout parse(Reader reader) throws IOException {
		StringBuilder text = new StringBuilder();
		char[] buffer = new char[2048];
		int count;
		while ((count = reader.read(buffer)) != -1) {
			if (text.length() + count > 65536) throw invalid("Layout exceeds 64 KiB");
			text.append(buffer, 0, count);
		}
		//? if <1.18 {
		/*
		JsonObject root = new JsonParser().parse(text.toString()).getAsJsonObject();
		*/
		//? } else {
		JsonObject root = JsonParser.parseString(text.toString()).getAsJsonObject();
		//? }
		Set<String> allowed = Set.of("format_version", "reference_panels", "end_insets", "texture",
				"texture_size", "background_u", "geometry");
		//? if <1.18 {
		/*
		if (!root.entrySet().stream().map(java.util.Map.Entry::getKey).collect(java.util.stream.Collectors.toSet()).equals(allowed) || number(root.get("format_version")) != 1
		*/
		//? } else {
		if (!root.keySet().equals(allowed) || number(root.get("format_version")) != 1
		//? }
				|| number(root.get("reference_panels")) != 3) throw invalid("Unsupported glass waist layout");
		float[] insets = vector(root.get("end_insets")), size = vector(root.get("texture_size"));
		if (insets[0] < 0 || insets[0] > 16 || insets[1] < 0 || insets[1] > 16
				|| size[0] <= 0 || size[1] <= 0) throw invalid("Invalid margins or texture size");
		JsonElement textureValue = root.get("texture");
		if (!textureValue.isJsonPrimitive() || !textureValue.getAsJsonPrimitive().isString()) throw invalid("Invalid texture");
		String texture = textureValue.getAsString();
		if (!texture.matches("[a-z0-9_.-]+:textures/[a-z0-9_./-]+[.]png")
				|| texture.contains("..")) throw invalid("Expected a standalone PNG texture");
		float backgroundU = number(root.get("background_u"));
		if (backgroundU < 0 || backgroundU > 1) throw invalid("Background sample is outside the PNG");
		var model = DoorWaistGeometry.parse(new StringReader(root.get("geometry").toString()));
		if (!model.textures().isEmpty()) throw invalid("Adaptive glass uses only the shared waist texture");
		if (model.quads().isEmpty() || model.quads().size() > 2) throw invalid("Expected one or two upright faces");
		var first = model.quads().get(0).vertices();
		float x0 = (float) first.stream().mapToDouble(DoorWaistGeometry.Vertex::x).min().orElseThrow();
		float x1 = (float) first.stream().mapToDouble(DoorWaistGeometry.Vertex::x).max().orElseThrow();
		float y0 = (float) first.stream().mapToDouble(DoorWaistGeometry.Vertex::y).min().orElseThrow();
		float y1 = (float) first.stream().mapToDouble(DoorWaistGeometry.Vertex::y).max().orElseThrow();
		if (x0 < insets[0] / 16 - 1E-6 || x1 > 3 - insets[1] / 16 + 1E-6
				|| y0 < 0 || y1 > 2 || y1 <= y0 || x1 <= x0) throw invalid("Waist must fit inside the three-panel reference");
		if (Math.abs((x1 - x0) / (y1 - y0) - size[0] / size[1]) > 0.001) throw invalid("Artwork must keep the PNG aspect ratio");
		List<Face> faces = new ArrayList<>(2);
		Set<Boolean> directions = new HashSet<>();
		for (var quad : model.quads()) {
			if (!close(quad.normalX(), 0) || !close(quad.normalY(), 0) || !close(Math.abs(quad.normalZ()), 1)) {
				throw invalid("Only axis-aligned north/south faces are supported");
			}
			boolean north = quad.normalZ() < 0;
			if (!directions.add(north)) throw invalid("Duplicate glass waist face");
			faces.add(validateFace(quad, x0, x1, y0, y1, north));
		}
		if (faces.size() == 2) {
			float nz = faces.stream().filter(Face::north).findFirst().orElseThrow().z();
			float sz = faces.stream().filter(f -> !f.north()).findFirst().orElseThrow().z();
			if (nz > sz) throw invalid("Glass waist face depths are reversed");
		}
		return new GlassWaistLayout(texture, insets[0] / 16, insets[1] / 16, (x0 + x1 - 3) / 2,
				x1 - x0, y0, y1, backgroundU, faces);
	}

	/** Panel index increases along model +X, not the front-facing reading direction. */
	public DoorWaistGeometry panel(int panels, int index) {
		if (panels < 1 || index < 0 || index >= panels) return DoorWaistGeometry.EMPTY;
		float low = index, high = index + 1;
		List<DoorWaistGeometry.Quad> quads = new ArrayList<>(faces.size() * 3);
		for (Face face : faces) {
			if (panels < 3) {
				segment(quads, low, high, index, insetLow, panels - insetHigh, backgroundU, backgroundU, face);
				continue;
			}
			float art0 = panels / 2F + centerOffset - width / 2;
			float art1 = art0 + width;
			segment(quads, low, high, index, insetLow, art0, backgroundU, backgroundU, face);
			segment(quads, low, high, index, art0, art1, face.uLow(), face.uHigh(), face);
			segment(quads, low, high, index, art1, panels - insetHigh, backgroundU, backgroundU, face);
		}
		return new DoorWaistGeometry(quads);
	}

	/** The wide leaves each extend half a block into the centre column, in opposite directions. */
	public DoorWaistGeometry emergencyLeaf(int panels, boolean right) {
		if (panels < 1 || panels > 3) return DoorWaistGeometry.EMPTY;
		boolean wide = panels == 3;
		float x0 = EMERGENCY_FRAME - (wide && !right ? 0.5F : 0);
		float x1 = 1 - EMERGENCY_FRAME + (wide && right ? 0.5F : 0);
		List<DoorWaistGeometry.Quad> quads = new ArrayList<>(faces.size());
		for (Face face : faces) {
			// Fit each complete warning to its pane rather than cropping text at the posts.
			float u0 = wide ? (right ? face.uLow() : EMERGENCY_SPLIT_U) : backgroundU;
			float u1 = wide ? (right ? EMERGENCY_SPLIT_U : face.uHigh()) : backgroundU;
			band(quads, x0, x1, u0, u1, face);
		}
		return new DoorWaistGeometry(quads);
	}

	private void segment(List<DoorWaistGeometry.Quad> quads, float low, float high, int origin,
			float start, float end,
			float uStart, float uEnd, Face face) {
		float from = Math.max(start, low), to = Math.min(end, high);
		if (to - from <= 1E-6F) return;
		float u0 = uStart + (uEnd - uStart) * ((from - start) / (end - start));
		float u1 = uStart + (uEnd - uStart) * ((to - start) / (end - start));
		band(quads, from - origin, to - origin, u0, u1, face);
	}

	private void band(List<DoorWaistGeometry.Quad> quads, float x0, float x1, float u0, float u1, Face face) {
		float z = face.z(), vb = face.vBottom(), vt = face.vTop();
		List<DoorWaistGeometry.Vertex> vertices = face.north() ? List.of(
				v(x1, y0, z, u1, vb), v(x0, y0, z, u0, vb), v(x0, y1, z, u0, vt), v(x1, y1, z, u1, vt)) : List.of(
				v(x0, y0, z, u0, vb), v(x1, y0, z, u1, vb), v(x1, y1, z, u1, vt), v(x0, y1, z, u0, vt));
		quads.add(new DoorWaistGeometry.Quad(vertices, 0, 0, face.north() ? -1 : 1));
	}

	private static DoorWaistGeometry.Vertex v(float x, float y, float z, float u, float v) {
		return new DoorWaistGeometry.Vertex(x, y, z, u, v);
	}

	private static Face validateFace(DoorWaistGeometry.Quad face, float x0, float x1, float y0, float y1, boolean north) {
		float[] xs = north ? new float[]{x1, x0, x0, x1} : new float[]{x0, x1, x1, x0};
		var a = face.vertices().get(0);
		var b = face.vertices().get(1);
		var c = face.vertices().get(2);
		float z = a.z(), ua = a.u(), ub = b.u(), vb = a.v(), vt = c.v();
		if (z < -0.1 || z > 1.1 || !fullSpan(ua, ub) || !fullSpan(vb, vt)) {
			throw invalid("Use full-PNG UVs, optionally flipped horizontally or vertically");
		}
		float[] ys = {y0, y0, y1, y1}, us = {ua, ub, ub, ua}, vs = {vb, vb, vt, vt};
		for (int i = 0; i < 4; i++) {
			var p = face.vertices().get(i);
			if (!close(p.x(), xs[i]) || !close(p.y(), ys[i]) || !close(p.z(), z)
					|| !close(p.u(), us[i]) || !close(p.v(), vs[i])) throw invalid("Use an axis-aligned face with full-PNG UVs");
		}
		return new Face(north, z, north ? ub : ua, north ? ua : ub, vb, vt);
	}

	private static boolean fullSpan(float a, float b) { return close(a, 0) && close(b, 1) || close(a, 1) && close(b, 0); }
	private static boolean close(float a, float b) { return Math.abs(a - b) < 1E-6F; }
	private static float number(JsonElement value) {
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw invalid("Expected a number");
		double n = value.getAsDouble();
		if (!Double.isFinite(n) || Math.abs(n) > 65536) throw invalid("Number out of range");
		return (float) n;
	}
	private static float[] vector(JsonElement value) {
		if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() != 2) throw invalid("Expected two numbers");
		return new float[]{number(value.getAsJsonArray().get(0)), number(value.getAsJsonArray().get(1))};
	}
	private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }
}
