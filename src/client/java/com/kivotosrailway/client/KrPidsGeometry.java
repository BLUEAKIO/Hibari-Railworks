package com.kivotosrailway.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.kivotosrailway.KivotosRailwayMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Draws the existing Blockbench/Bedrock PIDS geometry without flattening its angled bones. */
final class KrPidsGeometry {
    private static final ResourceLocation MODEL = new ResourceLocation(KivotosRailwayMod.MOD_ID,
            "models/block/appliance/pids/pids.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(KivotosRailwayMod.MOD_ID,
            "textures/block/appliance/pids/vision_6_se.png");
    private static final String[] FACES = {"north", "south", "east", "west", "up", "down"};
    private static List<Quad> quads;

    private KrPidsGeometry() {
    }

    static void invalidate() {
        quads = null;
    }

    static void render(PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (quads == null) quads = load();
        final VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        final PoseStack.Pose pose = poseStack.last();
        for (final Quad quad : quads) {
            for (int i = 0; i < 4; i++) {
                consumer.vertex(pose.pose(), quad.xyz[i * 3], quad.xyz[i * 3 + 1], quad.xyz[i * 3 + 2])
                        .color(255, 255, 255, 255)
                        .uv(quad.uv[i * 2], quad.uv[i * 2 + 1])
                        .overlayCoords(overlay).uv2(light)
                        .normal(pose.normal(), quad.normal.x, quad.normal.y, quad.normal.z).endVertex();
            }
        }
    }

    private static List<Quad> load() {
        final List<Quad> result = new ArrayList<>();
        try (final InputStreamReader reader = new InputStreamReader(
                Minecraft.getInstance().getResourceManager().getResource(MODEL).orElseThrow().open(),
                StandardCharsets.UTF_8)) {
            final JsonObject geometry = JsonParser.parseReader(reader).getAsJsonObject()
                    .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            final Map<String, Bone> bones = new HashMap<>();
            final JsonArray boneArray = geometry.getAsJsonArray("bones");
            for (int i = 0; i < boneArray.size(); i++) {
                final JsonObject json = boneArray.get(i).getAsJsonObject();
                final Bone bone = new Bone(json.get("name").getAsString(),
                        json.has("parent") ? json.get("parent").getAsString() : null,
                        vector(json, "pivot"), vector(json, "rotation"), json);
                bones.put(bone.name, bone);
            }
            for (final Bone bone : bones.values()) {
                if (!bone.json.has("cubes")) continue;
                final JsonArray cubes = bone.json.getAsJsonArray("cubes");
                for (int i = 0; i < cubes.size(); i++) {
                    addCube(result, cubes.get(i).getAsJsonObject(), bone, bones);
                }
            }
        } catch (Exception exception) {
            KivotosRailwayMod.LOGGER.error("Could not load the KR PIDS geometry", exception);
        }
        return List.copyOf(result);
    }

    private static void addCube(List<Quad> output, JsonObject cube, Bone bone, Map<String, Bone> bones) {
        final Vector3f origin = vector(cube, "origin");
        final Vector3f size = vector(cube, "size");
        final Vector3f pivot = vector(cube, "pivot");
        final Vector3f rotation = vector(cube, "rotation");
        final float inflate = cube.has("inflate") ? cube.get("inflate").getAsFloat() : 0;
        final float x0 = origin.x - inflate, y0 = origin.y - inflate, z0 = origin.z - inflate;
        final float x1 = origin.x + size.x + inflate;
        final float y1 = origin.y + size.y + inflate;
        final float z1 = origin.z + size.z + inflate;
        final JsonObject uvFaces = cube.getAsJsonObject("uv");
        for (final String face : FACES) {
            if (!uvFaces.has(face)) continue;
            final JsonObject faceUv = uvFaces.getAsJsonObject(face);
            final Vector3f uvStart = vector2(faceUv.getAsJsonArray("uv"));
            final Vector3f uvSize = vector2(faceUv.getAsJsonArray("uv_size"));
            if (uvSize.x == 0 || uvSize.y == 0) continue;
            final Vector3f[] points = switch (face) {
                case "north" -> new Vector3f[]{point(x0, y1, z0), point(x1, y1, z0), point(x1, y0, z0), point(x0, y0, z0)};
                case "south" -> new Vector3f[]{point(x1, y1, z1), point(x0, y1, z1), point(x0, y0, z1), point(x1, y0, z1)};
                case "east" -> new Vector3f[]{point(x1, y1, z0), point(x1, y1, z1), point(x1, y0, z1), point(x1, y0, z0)};
                case "west" -> new Vector3f[]{point(x0, y1, z1), point(x0, y1, z0), point(x0, y0, z0), point(x0, y0, z1)};
                case "up" -> new Vector3f[]{point(x0, y1, z0), point(x0, y1, z1), point(x1, y1, z1), point(x1, y1, z0)};
                default -> new Vector3f[]{point(x0, y0, z1), point(x0, y0, z0), point(x1, y0, z0), point(x1, y0, z1)};
            };
            final float[] xyz = new float[12];
            for (int index = 0; index < 4; index++) {
                rotate(points[index], pivot, rotation);
                Bone current = bone;
                while (current != null) {
                    rotate(points[index], current.pivot, current.rotation);
                    current = current.parent == null ? null : bones.get(current.parent);
                }
                xyz[index * 3] = points[index].x / 16;
                xyz[index * 3 + 1] = points[index].y / 16;
                xyz[index * 3 + 2] = points[index].z / 16;
            }
            final Vector3f edge1 = new Vector3f(xyz[3] - xyz[0], xyz[4] - xyz[1], xyz[5] - xyz[2]);
            final Vector3f edge2 = new Vector3f(xyz[6] - xyz[0], xyz[7] - xyz[1], xyz[8] - xyz[2]);
            final Vector3f normal = edge1.cross(edge2);
            if (normal.lengthSquared() < 1.0E-8F) continue;
            normal.normalize();
            final float u0 = uvStart.x / 32, v0 = uvStart.y / 32;
            final float u1 = (uvStart.x + uvSize.x) / 32, v1 = (uvStart.y + uvSize.y) / 32;
            output.add(new Quad(xyz, new float[]{u0, v0, u1, v0, u1, v1, u0, v1}, normal));
        }
    }

    private static Vector3f vector(JsonObject object, String field) {
        if (!object.has(field)) return new Vector3f();
        final JsonArray array = object.getAsJsonArray(field);
        return new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat());
    }

    private static Vector3f vector2(JsonArray array) {
        return new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), 0);
    }

    private static Vector3f point(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    private static void rotate(Vector3f point, Vector3f pivot, Vector3f rotation) {
        if (rotation.lengthSquared() == 0) return;
        point.sub(pivot);
        point.rotateX((float) Math.toRadians(rotation.x));
        point.rotateY((float) Math.toRadians(rotation.y));
        point.rotateZ((float) Math.toRadians(rotation.z));
        point.add(pivot);
    }

    private record Bone(String name, String parent, Vector3f pivot, Vector3f rotation, JsonObject json) {
    }

    private record Quad(float[] xyz, float[] uv, Vector3f normal) {
    }
}
