#!/usr/bin/env python3
"""Verify both distributable jars, legacy states, model isolation and shared assets."""
import json
import tomllib
from pathlib import Path
from zipfile import ZipFile
from check_guangzhou_waist import check_guangzhou_waist

jars = [p for p in Path("fabric/build/libs").glob("Hibari-Railworks-Fabric-1.20.1-*.jar")
        if not p.name.endswith(("-sources.jar", "-dev.jar"))]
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
    assert "extshape" in metadata["depends"], "Extshape must remain a runtime dependency"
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
    root = "assets/hibarirail/"
    states = [n for n in names if n.startswith(root + "blockstates/")
              and n.endswith(("_vertical_quarter_piece.json", "_vertical_stairs.json"))]
    assert states, "No KR corner blocks in the jar"
    for name in states:
        variants = json.loads(jar.read(name))["variants"]
        assert variants and all("corner=" in key and "facing=" not in key
                                for key in variants), name

    models = [n for n in names if n.startswith(root + "models/block/")
              and n.endswith(("_vertical_slab.json", "_quarter_piece.json",
                              "_quarter_piece_top.json", "_vertical_quarter_piece.json",
                              "_vertical_stairs.json"))]
    assert models, "No KR shape models in the jar"
    for name in models:
        model = json.loads(jar.read(name))
        assert model["parent"].startswith("extshape:block/"), name
        assert model["textures"]["side"].startswith("hibarirail:"), name

print(f"Checked {len(states)} legacy corner states and {len(models)} external model parents in {jars[0]}")

forge_jars = [p for p in Path("forge/build/libs").glob("Hibari-Railworks-Forge-1.20.1-*.jar")
              if not p.name.endswith(("-sources.jar", "-dev.jar"))]
if len(forge_jars) != 1:
    raise SystemExit(f"Expected one distributable Forge jar, found: {forge_jars}")

with ZipFile(jars[0]) as fabric, ZipFile(forge_jars[0]) as forge:
    check_guangzhou_waist(forge)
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
    assert "dev/hibari/forge/shape/ExtshapeForgeShapeBlocks.class" in forge.namelist()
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
    for name in ("Extshape-NOTICE.md", "Extshape-LGPL-3.0.txt"):
        assert "META-INF/licenses/hibari-railworks/" + name in forge.namelist(), name
    for name in ("OFL.txt", "README.md", "SOURCE_HAN_SANS_LICENSE.txt"):
        assert "META-INF/licenses/hibari-railworks/fonts/" + name in forge.namelist(), name
        assert "assets/hibarirail/font/" + name not in forge.namelist(), name
    font = json.loads(forge.read("hibari-ymtr-font-compat/assets/mtr/font/mtr.json"))
    assert all(p["type"] != "legacy_unicode" for p in font["providers"])
    assert any(p.get("id") == "minecraft:default" for p in font["providers"])
    shared = {n for n in fabric.namelist() if n.startswith(("assets/", "data/")) and not n.endswith("/")}
    font_notices = {"assets/hibarirail/font/" + n for n in ("OFL.txt", "README.md", "SOURCE_HAN_SANS_LICENSE.txt")}
    def has_geometry(name, visited=None):
        visited = set() if visited is None else visited
        assert name not in visited, f"Cyclic model inheritance: {name}"
        visited.add(name)
        model = json.loads(forge.read(name))
        if model.get("elements"):
            return True
        parent = model.get("parent", "")
        assert not parent.startswith("extshape:"), name
        if parent.startswith("hibarirail:"):
            return has_geometry("assets/hibarirail/models/" + parent.split(":", 1)[1] + ".json", visited)
        return False

    for name in shared - font_notices:
        assert name in forge.namelist(), f"Missing shared Forge resource: {name}"
        if name in models:
            model = json.loads(forge.read(name))
            assert has_geometry(name), f"Missing Forge shape geometry: {name}"
            assert not model.get("parent", "").startswith("extshape:"), name
        else:
            assert fabric.read(name) == forge.read(name), f"Unexpected loader resource difference: {name}"
    assert fabric.read("hibari-public-ids.txt") == forge.read("hibari-public-ids.txt")

print(f"Checked Forge metadata, licenses, font compatibility and {len(shared)} shared resources in {forge_jars[0]}")
