#!/usr/bin/env python3
"""Verify both distributable jars, legacy states, model isolation and shared assets."""
import argparse
import json
import tomllib
from pathlib import Path
from zipfile import ZipFile
from release_version import artifact_version
from check_guangzhou_waist import check_guangzhou_waist


def check_shape_models(jar):
    root = "assets/hibarirail/"
    names = set(jar.namelist())
    for shape in ("VerticalSlab", "QuarterPiece", "VerticalQuarterPiece", "VerticalStairs"):
        assert f"dev/hibari/blocks/ExtendedShapeBlocks${shape}.class" in names, shape
    for notice in ("Extshape-NOTICE.md", "Extshape-LGPL-3.0.txt"):
        assert "META-INF/licenses/hibari-railworks/" + notice in names, notice
    for name in names:
        if name.startswith("dev/hibari/") and name.endswith(".class"):
            assert b"pers/solid/extshape/" not in jar.read(name), f"External shape dependency: {name}"
        assert not name.startswith(("assets/extshape/", "pers/solid/extshape/")), name

    def read_model(path):
        name = root + "models/" + path + ".json"
        data = jar.read(name)
        assert data == (Path("resources") / name).read_bytes(), f"Rewritten shape model: {name}"
        return json.loads(data)

    # Clockwise from the unrotated model. The two corner blocks have different origins.
    facings = ["facing=" + d for d in ("north", "east", "south", "west")]
    corners = ["corner=" + d for d in ("south_east", "south_west", "north_west", "north_east")]
    states = {
        "vertical_slab": facings,
        "quarter_piece": [f"{key},half={half}" for half in ("bottom", "top") for key in facings],
        "vertical_quarter_piece": corners,
        "vertical_stairs": corners[1:] + corners[:1],
    }
    models = set()
    for shape, keys in states.items():
        block = "rail_concrete_" + shape
        model = "hibarirail:block/building/" + block
        assert read_model("item/" + block)["parent"] == model, block
        variants = json.loads(jar.read(root + "blockstates/" + block + ".json"))["variants"]
        assert set(variants) == set(keys), block
        for i, key in enumerate(keys):
            target = model + ("_top" if key.endswith("half=top") else "")
            assert variants[key]["model"] == target, (block, key)
            assert variants[key].get("y", 0) == (i % 4) * 90, (block, key)
            models.add(target.removeprefix("hibarirail:"))

    texture = "block/building/rail_concrete"
    assert root + "textures/" + texture + ".png" in jar.namelist(), texture
    for path in sorted(models):
        model = read_model(path)
        textures = model["textures"]
        if model.get("parent") == "hibarirail:block/vertical_stairs":
            model = read_model("block/vertical_stairs")
            textures = model["textures"] | textures
        assert model.get("parent") in ("block/block", "minecraft:block/block"), path
        assert model.get("elements") and all(e.get("faces") for e in model["elements"]), path
        refs = {f["texture"] for e in model["elements"] for f in e["faces"].values()}
        for ref in refs | {textures["particle"]}:
            value = textures[ref[1:]] if ref.startswith("#") else ref
            assert value == "hibarirail:" + texture, (path, ref, value)
    print(f"Checked {len(models)} local shape models, {len(states)} items and "
          f"{sum(map(len, states.values()))} legacy variants in {jar.filename}")


parser = argparse.ArgumentParser()
parser.add_argument('--mod-version', help='Check an explicit version instead of the current build')
mod_version = artifact_version(parser.parse_args().mod_version)
jars = list(Path("fabric/build/libs").glob(f"HibariRail-MTRAddons-Fabric-1.20.1-{mod_version}-YMTR.jar"))
if len(jars) != 1:
    raise SystemExit(f"Expected one distributable jar, found: {jars}")

with ZipFile(jars[0]) as jar:
    check_guangzhou_waist(jar)
    assert not any(n.endswith('/testing/FabricRuntimeChecks.class') for n in jar.namelist()), "Test mod leaked into Fabric release"
    assert "dev/hibari/door/number/DoorNumberService.class" in jar.namelist(), "Missing shared numbering service"

    metadata = json.loads(jar.read("fabric.mod.json"))
    assert metadata["id"] == "hibarirail", "Incorrect public mod ID"
    assert metadata["license"] == "LGPL-3.0-or-later", "Incorrect public license"
    assert "architectury" not in metadata["depends"], "Hibari must not declare its own Architectury prerequisite"
    assert "mtr" in metadata["depends"], "YMTR must remain a runtime dependency"
    assert "extshape" not in metadata["depends"], "Shape behavior is shared by both loaders"
    names = set(jar.namelist())
    for entrypoints in metadata["entrypoints"].values():
        for entrypoint in entrypoints:
            assert entrypoint.replace(".", "/") + ".class" in names, entrypoint
    client_mixins = json.loads(jar.read("hibarirail.client.mixins.json"))
    assert client_mixins["refmap"] in names, "Client Mixin refmap is missing from the jar"
    for config in metadata["mixins"]:
        mixin_config = json.loads(jar.read(config["config"]))
        refmap_name = mixin_config.get("refmap")
        assert refmap_name in names, f"Missing refmap {refmap_name} referenced by {config['config']}"
        assert json.loads(jar.read(refmap_name)).get("mappings"), f"Empty refmap: {refmap_name}"
        package = mixin_config["package"]
        for mixin in mixin_config.get("client", []):
            assert (package + "." + mixin).replace(".", "/") + ".class" in names, mixin
        plugin = mixin_config.get("plugin")
        if plugin:
            assert plugin.replace(".", "/") + ".class" in names, plugin
    check_shape_models(jar)

forge_jars = list(Path("forge/build/libs").glob(f"HibariRail-MTRAddons-Forge-1.20.1-{mod_version}-YMTR.jar"))
if len(forge_jars) != 1:
    raise SystemExit(f"Expected one distributable Forge jar, found: {forge_jars}")

with ZipFile(jars[0]) as fabric, ZipFile(forge_jars[0]) as forge:
    check_guangzhou_waist(forge)
    check_shape_models(forge)
    forge_names = set(forge.namelist())
    assert not any(n.endswith('/testing/ForgeRuntimeChecks.class') for n in forge_names), "Test mod leaked into Forge release"
    for screen in ["DoorNumberPreviewScreen", "DoorOutsideAutoScreen"]:
        assert "dev/hibari/client/screen/" + screen + ".class" in forge_names, "Missing Forge numbering screen: " + screen

    metadata = tomllib.loads(forge.read("META-INF/mods.toml").decode("utf-8"))
    assert metadata["mods"][0]["modId"] == "hibarirail"
    assert metadata["license"] == "LGPL-3.0-or-later"
    assert metadata["mods"][0]["version"] == json.loads(fabric.read("fabric.mod.json"))["version"]
    dependencies = {entry["modId"]: entry for entry in metadata["dependencies"]["hibarirail"]}
    assert set(dependencies) == {"mtr", "forge", "minecraft"}, dependencies
    assert all(entry["mandatory"] for entry in dependencies.values())
    assert "dev/hibari/forge/HibariRailworksForge.class" in forge.namelist()
    assert not any(n.startswith(("net/fabricmc/", "mtr/", "com/kivotosrailway/", "pers/solid/extshape/"))
                   or n.endswith(".jar") for n in forge.namelist()), "Bundled dependency or private classes"
    assert "fabric.mod.json" not in forge.namelist()
    forge_mixins_name = "hibarirail.forge.mixins.json"
    assert {n for n in forge_names if n.endswith("mixins.json")} == {forge_mixins_name}, "Fabric mixins leaked into Forge"
    assert f"MixinConfigs: {forge_mixins_name}" in forge.read("META-INF/MANIFEST.MF").decode("utf-8")
    forge_mixins = json.loads(forge.read(forge_mixins_name))
    assert set(forge_mixins["client"]) == {
        "JadeModNameMixin", "JeiModNameMixin", "EditNameColorScreenBaseAccessor",
        "EditRouteScreenMixin", "EditStationScreenMixin",
    }
    assert json.loads(forge.read(forge_mixins["refmap"]))["mappings"], "Empty Forge editor refmap"
    for mixin in forge_mixins["client"]:
        assert "dev/hibari/client/mixin/" + mixin + ".class" in forge_names
    assert not any(n.startswith("mezz/jei/") for n in forge_names), "JEI must remain optional and external"
    assert not any(n.startswith("snownee/jade/") for n in forge_names), "Jade must remain optional and external"
    for name in ("OFL.txt", "README.md", "SOURCE_HAN_SANS_LICENSE.txt"):
        assert "META-INF/licenses/hibari-railworks/fonts/" + name in forge.namelist(), name
        assert "assets/hibarirail/font/" + name not in forge.namelist(), name
    font = json.loads(forge.read("hibari-ymtr-font-compat/assets/mtr/font/mtr.json"))
    assert all(p["type"] != "legacy_unicode" for p in font["providers"])
    assert any(p.get("id") == "minecraft:default" for p in font["providers"])
    shared = {n for n in fabric.namelist() if n.startswith(("assets/", "data/")) and not n.endswith("/")}
    font_notices = {"assets/hibarirail/font/" + n for n in ("OFL.txt", "README.md", "SOURCE_HAN_SANS_LICENSE.txt")}
    for name in shared - font_notices:
        assert name in forge_names, f"Missing shared Forge resource: {name}"
        assert fabric.read(name) == forge.read(name), f"Unexpected loader resource difference: {name}"
    assert fabric.read("hibari-public-ids.txt") == forge.read("hibari-public-ids.txt")

print(f"Checked Forge metadata, licenses, font compatibility and {len(shared)} shared resources in {forge_jars[0]}")
