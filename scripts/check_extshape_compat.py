#!/usr/bin/env python3
"""Check the distributable Hibari jar keeps legacy blockstate keys and external Extshape models."""
import json
from pathlib import Path
from zipfile import ZipFile

jars = [p for p in Path("fabric/build/libs").glob("Hibari-Railworks-Fabric-1.20.1-*.jar")
        if not p.name.endswith(("-sources.jar", "-dev.jar"))]
if len(jars) != 1:
    raise SystemExit(f"Expected one distributable jar, found: {jars}")

with ZipFile(jars[0]) as jar:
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
