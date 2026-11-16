#!/usr/bin/env python3
"""Check the distributable KR jar keeps legacy blockstate keys and external Extshape models."""
import json
from pathlib import Path
from zipfile import ZipFile

jars = [p for p in Path("build/libs").glob("KivotosRailway-Mod-1.20.1-*.jar")
        if not p.name.endswith(("-sources.jar", "-dev.jar"))]
if len(jars) != 1:
    raise SystemExit(f"Expected one distributable jar, found: {jars}")

with ZipFile(jars[0]) as jar:
    metadata = json.loads(jar.read("fabric.mod.json"))
    assert "extshape" in metadata["depends"], "Extshape must remain a runtime dependency"
    names = set(jar.namelist())
    root = "assets/kivotosrailway/"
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
        assert model["textures"]["side"].startswith("kivotosrailway:"), name

print(f"Checked {len(states)} legacy corner states and {len(models)} external model parents in {jars[0]}")
