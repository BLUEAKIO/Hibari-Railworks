#!/usr/bin/env python3
"""Export the linked Blockbench door and utility key models, keeping waist art off the block atlas."""
from __future__ import annotations

import argparse
import base64
import copy
import io
import json
import math
import os
from pathlib import Path
import struct
import sys
import tempfile

try:
    from PIL import Image
except ImportError:
    Image = None

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_MANIFEST = "modeling/guangzhou_2017/exports.json"
GLASS_MANIFEST = "modeling/guangzhou_2017/glass_exports.json"
END_MANIFEST = "modeling/guangzhou_2017/glass_end_exports.json"
UTILITY_KEY_MANIFEST = "modeling/utility_key/exports.json"
HOSHINO_EMERGENCY_MANIFEST = "modeling/hoshino_emergency/exports.json"
TOKYU_EMERGENCY_MANIFEST = "modeling/tokyu_emergency/exports.json"
DEFAULT_MANIFESTS = (DEFAULT_MANIFEST, GLASS_MANIFEST, END_MANIFEST, UTILITY_KEY_MANIFEST,
                     "modeling/hoshino_apg/exports.json", "modeling/tokyu/exports.json",
                     HOSHINO_EMERGENCY_MANIFEST, TOKYU_EMERGENCY_MANIFEST,
                     "modeling/mtr_psd_emergency/exports.json", "modeling/mtr_apg_emergency/exports.json",
                     "modeling/lanzhou_emergency/exports.json", "modeling/guangzhou_2017_emergency/exports.json")
DIRECTIONS = ("north", "east", "south", "west", "up", "down")


class ExportError(ValueError):
    pass


def require(condition, message):
    if not condition:
        raise ExportError(message)


def number(value, label):
    require(type(value) in (int, float) and math.isfinite(value), f"{label}: expected a finite number")
    require(abs(value) <= 65536, f"{label}: number is too large")
    value = round(value, 8)
    return int(value) if value == int(value) else value


def vector(value, size, label):
    require(isinstance(value, list) and len(value) == size, f"{label}: expected {size} numbers")
    return [number(n, label) for n in value]


def inside(base, path, label):
    base, path = base.resolve(), path.resolve()
    require(path.is_relative_to(base) and path != base, f"{label}: path must stay inside {base}")
    return path


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def png_size(path):
    with path.open("rb") as stream:
        header = stream.read(24)
    require(len(header) == 24 and header[:8] == b"\x89PNG\r\n\x1a\n"
            and header[12:16] == b"IHDR", f"Not a PNG: {path}")
    return struct.unpack(">II", header[16:24])


def png_pixels(data, label):
    require(Image is not None,
            "PNG pixel checks need Pillow. Run: python -m pip install -r scripts/requirements-modeling.txt")
    try:
        with Image.open(io.BytesIO(data)) as image:
            require(image.format == "PNG", f"Not a PNG: {label}")
            require(getattr(image, "n_frames", 1) == 1, f"Use a static PNG: {label}")
            return image.size, image.convert("RGBA").tobytes()
    except (OSError, ValueError, Image.DecompressionBombError) as error:
        raise ExportError(f"Cannot decode PNG pixels for {label}: {error}") from error


def matches_linked_png(preview, path, texture, source):
    size, pixels = png_pixels(preview, texture.get("name", "embedded preview"))
    linked_size, linked = png_pixels(path.read_bytes(), path)
    if size != linked_size:
        return False
    if pixels == linked:
        return True
    # Blockbench 4.10 saves canvas previews with fully transparent pixels set to transparent black.
    # Accept only that conversion on re-saved emergency projects. Keep the linked PNG untouched.
    if source.name != "emergency_doors.bbmodel" or not texture.get("internal") or not texture.get("saved"):
        return False
    return all(pixels[i:i + 4] == (linked[i:i + 4] if linked[i + 3] else b'\0\0\0\0')
               for i in range(0, len(linked), 4))


def textures_for(project, source, root):
    textures = []
    assets = root / "resources/assets"
    for texture in project.get("textures", []):
        relative = texture.get("relative_path")
        require(isinstance(relative, str) and relative, "Save textures as linked PNGs, with relative_path in the bbmodel")
        require(not Path(relative).is_absolute() and ":" not in relative, "Texture paths must be portable relative paths")
        path = inside(assets, source.parent / relative, "Texture")
        namespace, folder, *parts = path.relative_to(assets).parts
        require(folder == "textures" and path.suffix == ".png" and parts, f"Not a game texture: {path}")
        width, height = png_size(path)
        # Pixel resolution and UV resolution are separate in Blockbench's free format.
        uv_width = number(texture.get("uv_width", width), "uv_width")
        uv_height = number(texture.get("uv_height", height), "uv_height")
        require(uv_width > 0 and uv_height > 0, "Texture UV resolution must be positive")
        embedded = texture.get("source", "")
        if embedded.startswith("data:"):
            require(embedded.startswith("data:image/png;base64,"), "Only linked PNG textures are supported")
            preview = base64.b64decode(embedded.split(",", 1)[1], validate=True)
            require(matches_linked_png(preview, path, texture, source),
                    f"Save the edited texture to {path} before exporting; the embedded pixels differ")
        textures.append({"uuid": texture.get("uuid"), "width": uv_width, "height": uv_height,
                         "pixel_width": width, "pixel_height": height,
                         "id": namespace + ":" + "/".join(parts)[:-4]})
    require(textures, "The project has no linked textures")
    return textures


def face_texture(reference, textures):
    if type(reference) is int and 0 <= reference < len(textures):
        return textures[reference]
    if isinstance(reference, str):
        matches = [t for t in textures if t["uuid"] == reference]
        if len(matches) == 1:
            return matches[0]
    raise ExportError(f"Face refers to a missing texture: {reference!r}")


def collect_groups(project):
    elements = project.get("elements", [])
    require(isinstance(elements, list), "elements must be a list")
    by_id = {e.get("uuid"): e for e in elements}
    require(None not in by_id and len(by_id) == len(elements), "Each element needs a unique UUID")
    # Blockbench 4.10 reads all six face objects before it builds the outliner, even for references.
    for cube in elements:
        if cube.get("type", "cube") == "cube":
            faces = cube.get("faces", {})
            for direction in DIRECTIONS:
                require(isinstance(faces, dict) and isinstance(faces.get(direction), dict),
                        f"{cube.get('name', 'cube')}/{direction}: missing face; use texture: null to disable it")
    used, groups = set(), {}

    def walk(node, cubes):
        if isinstance(node, str):
            require(node in by_id and node not in used, f"Unknown or repeated element in outliner: {node}")
            used.add(node)
            cubes.append(by_id[node])
            return
        require(isinstance(node, dict) and isinstance(node.get("children"), list), "Unsupported outliner node")
        require(vector(node.get("rotation", [0, 0, 0]), 3, "Group rotation") == [0, 0, 0],
                f"Group {node.get('name')}: rotate cubes, not groups")
        require(node.get("export", True), f"Group {node.get('name')} has export disabled")
        for child in node["children"]:
            walk(child, cubes)

    for group in project.get("outliner", []):
        require(isinstance(group, dict), "Put every cube inside one of the named export groups")
        name = group.get("name")
        require(isinstance(name, str) and name not in groups, "Export groups need unique names")
        groups[name] = []
        walk(group, groups[name])
    require(used == set(by_id), "Some elements are outside the export groups")
    return groups


def export_cube(cube, spec, textures):
    name = cube.get("name", "cube")
    require(cube.get("type", "cube") == "cube", f"{name}: meshes/locators are not supported")
    if cube.get("export", True) is False:
        return None
    require(not cube.get("box_uv", False), f"{name}: use per-face UV, not box UV")
    require(vector(cube.get("stretch", [1, 1, 1]), 3, name) == [1, 1, 1],
            f"{name}: apply stretch to cube dimensions before exporting")
    offset = vector(spec.get("preview_offset", [0, 0, 0]), 3, "preview_offset")
    inflate = number(cube.get("inflate", 0), name)
    start = vector(cube.get("from"), 3, name + " from")
    end = vector(cube.get("to"), 3, name + " to")
    start = [number(n - offset[i] - inflate, name) for i, n in enumerate(start)]
    end = [number(n - offset[i] + inflate, name) for i, n in enumerate(end)]
    require(all(a <= b for a, b in zip(start, end)), f"{name}: negative cube size")
    if spec["kind"] == "block":
        require(all(-16 <= n <= 32 for n in start + end), f"{name}: Java block coordinates must be within -16..32")
    origin = vector(cube.get("origin", [0, 0, 0]), 3, name + " origin")
    origin = [number(n - offset[i], name) for i, n in enumerate(origin)]
    angles = vector(cube.get("rotation", [0, 0, 0]), 3, name + " rotation")
    axes = [i for i, n in enumerate(angles) if n]
    require(len(axes) <= 1, f"{name}: use a single-axis cube rotation")
    axis = axes[0] if axes else "xyz".find(cube.get("rotation_axis", "y"))
    require(axis in (0, 1, 2), f"{name}: invalid rotation axis")
    angle = angles[axis]
    require(angle in (-45, -22.5, 0, 22.5, 45), f"{name}: supported angles are 0, +/-22.5 and +/-45 degrees")
    result = {"from": start, "to": end, "rotation": {"angle": angle, "axis": "xyz"[axis], "origin": origin}}
    if cube.get("rescale", False):
        result["rotation"]["rescale"] = True
    if cube.get("shade", True) is False:
        require(spec["kind"] == "block", f"{name}: standalone waist uses normal lighting")
        result["shade"] = False
    faces = cube.get("faces", {})
    require(set(faces).issubset(DIRECTIONS), f"{name}: unsupported face direction")
    result["faces"] = {}
    for direction in DIRECTIONS:
        face = faces.get(direction)
        if face is None or face.get("texture") is None:
            continue
        normal_axis = {"north": 2, "south": 2, "east": 0, "west": 0, "up": 1, "down": 1}[direction]
        require(all(end[i] > start[i] for i in range(3) if i != normal_axis),
                f"{name}/{direction}: face has zero area")
        require(face.get("enabled", True), f"{name}/{direction}: explicit UV coordinates are required")
        texture = face_texture(face.get("texture"), textures)
        uv = vector(face.get("uv"), 4, name + " UV")
        uv = [number(n * 16 / texture["width" if i % 2 == 0 else "height"], name + " UV")
              for i, n in enumerate(uv)]
        tag = {"uv": uv}
        rotation = number(face.get("rotation", 0), name + " face rotation")
        require(rotation in (0, 90, 180, 270), f"{name}: face UV rotation must be 0/90/180/270")
        if rotation:
            tag["rotation"] = rotation
        if spec["kind"] != "block":
            fixed = spec.get("fixed_textures", {})
            bindings = [key for key, value in fixed.items() if value == texture["id"]]
            require(texture["id"] in spec["preview_textures"] or len(bindings) == 1,
                    f"{name}: select a declared waist or fixed decal texture")
            require(all(0 <= n <= 16 for n in uv), f"{name}: waist UV must stay inside its texture")
            require(not face.get("cullface") and face.get("tint", -1) == -1,
                    f"{name}: standalone faces cannot use cullface/tint")
            tag["texture"] = "#" + bindings[0] if bindings else "#waist"
        else:
            matches = [key for key, value in spec["settings"]["textures"].items()
                       if key != "particle" and value == texture["id"]]
            require(len(matches) == 1, f"{name}: texture is not declared for this body export")
            tag["texture"] = "#" + matches[0]
            if face.get("cullface"):
                require(face["cullface"] in DIRECTIONS, f"{name}: invalid cullface")
                tag["cullface"] = face["cullface"]
            if face.get("tint", -1) >= 0:
                tag["tintindex"] = int(number(face["tint"], name + " tint"))
        result["faces"][direction] = tag
    require(result["faces"], f"{name}: no textured faces; disable export explicitly if intentional")
    return result


def glass_layout(elements, spec, textures):
    require(len(elements) == 1, "Adaptive glass waist needs one upright artwork cube")
    cube = elements[0]
    require(cube["rotation"]["angle"] == 0, "Adaptive glass waist cannot rotate")
    require(set(cube["faces"]) <= {"north", "south"}, "Glass waist supports north/south faces only")
    for face in cube["faces"].values():
        uv = face["uv"]
        require(sorted(uv[::2]) == [0, 16] and sorted(uv[1::2]) == [0, 16]
                and face.get("rotation", 0) in (0, 180),
                "Glass waist must show the complete PNG; horizontal/vertical flips are supported")
    require(len(spec["preview_textures"]) == 1, "Glass waist uses one shared PNG")
    texture = next(t for t in textures if t["id"] == spec["preview_textures"][0])
    settings = copy.deepcopy(spec["settings"])
    require(set(settings) == {"format_version", "reference_panels", "end_insets"}
            and settings["format_version"] == 1 and settings["reference_panels"] == 3,
            "Expected a three-panel glass reference, format_version 1")
    insets = vector(settings["end_insets"], 2, "end_insets")
    require(all(0 <= n <= 16 for n in insets), "End insets must be 0..16 model units")
    a, b = cube["from"], cube["to"]
    require(a[0] >= insets[0] and b[0] <= 48 - insets[1] and a[0] < b[0]
            and 0 <= a[1] < b[1] <= 32 and -1.6 <= a[2] <= b[2] <= 17.6,
            "Glass artwork must fit inside the three-panel reference and its end margins")
    require(abs((b[0] - a[0]) / (b[1] - a[1]) - texture["pixel_width"] / texture["pixel_height"]) < 0.0001,
            "Keep the glass PNG aspect ratio when resizing the artwork cube")
    sample = spec["background_pixel"]
    require(type(sample) is int and 0 <= sample < texture["pixel_width"], "Invalid blank-background pixel column")
    namespace, path = texture["id"].split(":", 1)
    return {**settings, "texture": namespace + ":textures/" + path + ".png",
            "texture_size": [texture["pixel_width"], texture["pixel_height"]],
            "background_u": number((sample + 0.5) / texture["pixel_width"], "background_u"),
            "geometry": {"format_version": 1, "elements": elements}}


def model_json(value, depth=0):
    # Keep scalar vectors and face/rotation records readable, as in Blockbench's Java export.
    if not isinstance(value, (dict, list)) or not value:
        return json.dumps(value, ensure_ascii=False)
    if isinstance(value, list) and all(not isinstance(v, (list, dict)) for v in value):
        return json.dumps(value, ensure_ascii=False)
    if isinstance(value, dict) and ("uv" in value or "angle" in value):
        return json.dumps(value, ensure_ascii=False)
    indent = '\t' * (depth + 1)
    if isinstance(value, dict):
        entries = [json.dumps(k) + ': ' + model_json(v, depth + 1) for k, v in value.items()]
        opening, closing = '{', '}'
    else:
        entries = [model_json(v, depth + 1) for v in value]
        opening, closing = '[', ']'
    return opening + '\n' + ',\n'.join(indent + entry for entry in entries) + '\n' + '\t' * depth + closing


def generate(root=ROOT, manifest=DEFAULT_MANIFEST):
    root = Path(root).resolve()
    manifest = inside(root / "modeling", root / manifest, "Manifest")
    config = read_json(manifest)
    require(config.get("schema_version") == 1, "Unsupported export manifest version")
    source = inside(root / "modeling", manifest.parent / config["source"], "Project")
    project = read_json(source)
    require(project.get("meta", {}).get("model_format") == "free", "Keep the project in Blockbench free format")
    require(not project.get("meta", {}).get("box_uv", False), "Use per-face UV, not box UV")
    require(not project.get("animations") and not project.get("animation_controllers"),
            "Animation is provided by YMTR, not by the modeling project")
    textures = textures_for(project, source, root)
    groups = collect_groups(project)
    specs = config["exports"]
    require(isinstance(specs, list) and specs, "No model exports declared")
    expected = [s["group"] for s in specs]
    references = config.get("reference_groups", [])
    require(isinstance(references, list) and all(isinstance(n, str) for n in references), "Invalid reference groups")
    require(len(set(expected + references)) == len(expected + references) and set(groups) == set(expected + references),
            f"Keep these top-level groups: {', '.join(expected + references)}")
    outputs = {}
    for spec in specs:
        require(spec["kind"] in ("block", "waist", "glass_waist"), "Unsupported export kind")
        fixed = spec.get("fixed_textures", {})
        require(isinstance(fixed, dict) and len(fixed) <= 16, "Expected at most 16 fixed decal textures")
        require(not fixed or spec["kind"] == "waist", "Fixed decals need a standalone waist export")
        require(all(isinstance(key, str) and 1 <= len(key) <= 64
                    and key[0].islower() and key.isascii()
                    and all(c.islower() or c.isdigit() or c == "_" for c in key) and key != "waist"
                    for key in fixed), "Invalid fixed decal material name")
        require(all(isinstance(value, str) for value in fixed.values())
                and len(set(fixed.values())) == len(fixed)
                and set(fixed.values()) <= {t["id"] for t in textures}
                and not set(fixed.values()) & set(spec.get("preview_textures", [])),
                "Fixed decal textures must be unique linked PNGs, separate from switchable waist artwork")
        require(all(":psd/" in value for value in fixed.values()), "Fixed decals must use standalone psd/ textures")
        target = inside(root / "resources/assets", root / spec["output"], "Output")
        require(target.suffix == ".json" and target not in outputs, "Exports must have unique JSON output paths")
        parts = target.relative_to(root / "resources/assets").parts
        require(len(parts) >= 3 and parts[1] == ("models" if spec["kind"] == "block" else "psd"),
                "Body models belong in models/; standalone waist geometry belongs in psd/")
        result = copy.deepcopy(spec["settings"])
        require("elements" not in result and "parent" not in result, "Export settings cannot replace the authored geometry")
        require(spec["kind"] == "block" or "textures" not in result,
                "Declare standalone fixed materials in fixed_textures, not export settings")
        cubes = [export_cube(c, spec, textures) for c in groups[spec["group"]]]
        display = result.pop("display", None)
        result["elements"] = [c for c in cubes if c is not None]
        if fixed:
            used = {face["texture"][1:] for cube in result["elements"] for face in cube["faces"].values()}
            materials = {}
            for key, value in fixed.items():
                if key not in used:
                    continue
                namespace, path = value.split(":", 1)
                materials[key] = namespace + ":textures/" + path + ".png"
            if materials:
                result["textures"] = materials
        if display is not None:
            result["display"] = display
        require(result["elements"], f"{spec['group']}: empty model")
        # At most 256 quads per standalone model, also enforced by the runtime reader.
        if spec["kind"] != "block":
            require(len(result["elements"]) <= 128, "Too many waist cubes (maximum 128)")
            require(sum(len(c["faces"]) for c in result["elements"]) <= 256, "Too many waist faces (maximum 256)")
        if spec["kind"] == "glass_waist":
            result = glass_layout(result["elements"], spec, textures)
        outputs[target] = (model_json(result) + "\n").encode("utf-8")
    return outputs


def generate_all(root=ROOT, manifests=DEFAULT_MANIFESTS):
    outputs = {}
    for manifest in manifests:
        additions = generate(root, manifest)
        require(not outputs.keys() & additions.keys(), "Export manifests share an output path")
        outputs.update(additions)
    return outputs


def matches_output(path, content):
    # Git may check text out as CRLF on Windows; line endings do not make an export stale.
    return path.exists() and path.read_bytes().replace(b'\r\n', b'\n') == content


def write_outputs(outputs):
    # Validate every export before opening any output; replace each file atomically.
    staged = []
    try:
        for target, content in outputs.items():
            if matches_output(target, content):
                continue
            target.parent.mkdir(parents=True, exist_ok=True)
            with tempfile.NamedTemporaryFile(dir=target.parent, suffix=".export", delete=False) as stream:
                staged.append((Path(stream.name), target))
                stream.write(content)
        for temporary, target in staged:
            os.replace(temporary, target)
    finally:
        for temporary, _ in staged:
            temporary.unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Check committed exports without changing them")
    parser.add_argument("--manifest", action="append", help="Export only these manifests; repeat for multiple projects")
    args = parser.parse_args()
    try:
        manifests = args.manifest or DEFAULT_MANIFESTS
        outputs = generate_all(manifests=manifests)
        if args.check:
            stale = [str(p.relative_to(ROOT)) for p, content in outputs.items()
                     if not matches_output(p, content)]
            require(not stale, "Stale model exports: " + ", ".join(stale)
                    + ". Save the project and run gradlew exportPsdModels.")
            print(f"Checked {len(outputs)} Blockbench model exports")
        else:
            write_outputs(outputs)
            print(f"Exported {len(outputs)} models from {', '.join(manifests)}")
    except (ExportError, OSError, KeyError, TypeError, ValueError) as error:
        print(f"PSD model export failed: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
