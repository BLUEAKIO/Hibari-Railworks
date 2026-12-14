import json
from pathlib import Path


def check_guangzhou_waist(jar):
    names = set(jar.namelist())
    standalone = "assets/hibarirail/textures/psd/guangzhou_2017/waist/"
    for image in ("door_gap", "door_equipment_live", "door_rail_live", "glass_warning",
                  "door_notice_light_bell", "door_notice_queue_by_arrows"):
        name = standalone + image + ".png"
        assert jar.read(name) == Path("resources", name).read_bytes(), name
        assert name + ".mcmeta" in names, name
    old = "assets/hibarirail/textures/block/railway/guangzhou-railway-platform-door/"
    assert not any(n.startswith(old) and "warning_label" in n for n in names), "Waist PNG still enters block atlas"
    for side in ("left", "right"):
        name = "assets/hibarirail/models/block/railway/guangzhou-railway-platform-door/guangzhou_psd_door_leaf_" + side + "_full.json"
        text = jar.read(name).decode("utf-8")
        assert "warning_label" not in text and ":psd/" not in text, "Baked model still owns waist texture"
        geometry = "assets/hibarirail/psd/guangzhou_2017/waist/door_leaf_" + side + ".json"
        assert jar.read(geometry) == Path("resources", geometry).read_bytes(), geometry
        model = json.loads(jar.read(geometry))
        assert model["format_version"] == 1 and model["elements"], geometry
        materials = model.get("textures", {})
        used = {face["texture"] for cube in model["elements"] for face in cube["faces"].values()}
        assert "#waist" in used, "Switchable waist binding is missing"
        assert used == {"#waist"} | {"#" + key for key in materials}, "Undeclared/unused fixed material"
        expected_notice = "door_notice_queue_by_arrows" if side == "right" else "door_notice_light_bell"
        assert set(materials.values()) == {"hibarirail:textures/psd/guangzhou_2017/waist/" + expected_notice + ".png"}
        for path in materials.values():
            assert "assets/" + path.replace(":", "/", 1) in names, path
    assert not any(n.endswith(".bbmodel") or n.startswith("modeling/") for n in names), "Authoring project leaked into release"
    glass_layout = "assets/hibarirail/psd/guangzhou_2017/waist/glass.json"
    assert jar.read(glass_layout) == Path("resources", glass_layout).read_bytes(), glass_layout
    glass = json.loads(jar.read(glass_layout))
    assert glass["reference_panels"] == 3 and glass["texture_size"] == [1840, 104], "Incorrect adaptive glass reference"
    assert glass["texture"] == "hibarirail:textures/psd/guangzhou_2017/waist/glass_warning.png"
    assert len(glass["geometry"]["elements"]) == 1
    for side in ("left", "right", "straight"):
        geometry = "assets/hibarirail/psd/guangzhou_2017/waist/glass_end_" + side + ".json"
        assert jar.read(geometry) == Path("resources", geometry).read_bytes(), geometry
        model = json.loads(jar.read(geometry))
        assert model["format_version"] == 1 and model["elements"], geometry
        assert all(face["texture"] == "#waist" for cube in model["elements"] for face in cube["faces"].values()), geometry
    for side in ("single", "left", "middle", "right", "end_left", "end_right"):
        model = "assets/hibarirail/models/block/railway/guangzhou-railway-platform-door/guangzhou_psd_glass_" + side + "_full.json"
        assert jar.read(model).replace(b'\r\n', b'\n') == Path("resources", model).read_bytes().replace(b'\r\n', b'\n'), model
        text = jar.read(model).decode("utf-8")
        assert "warning_label" not in text and ":psd/" not in text, "Glass waist entered the baked model"
    for variant in ("glass", "glass_color_strip"):
        state = "assets/hibarirail/blockstates/guangzhou_psd_" + variant + "_2017.json"
        assert jar.read(state).replace(b'\r\n', b'\n') == Path("resources", state).read_bytes().replace(b'\r\n', b'\n'), state
    assert "dev/hibari/door/waist/DoorWaistGeometry.class" in names
    for implementation in ("GlassWaistLayout", "GlassWaistRun", "GlassEndWaistShape"):
        assert "dev/hibari/door/waist/" + implementation + ".class" in names, implementation
    for regression in ("DoorWaistGeometryRegression", "GuangzhouWaistRegression", "GlassWaistRegression"):
        assert "dev/hibari/door/waist/" + regression + ".class" not in names, "Regression code leaked into release"
    assert "dev/hibari/client/render/GuangzhouDoorWaistRenderer.class" in names
    assert "dev/hibari/client/render/GuangzhouGlassWaistRenderer.class" in names
    assert "dev/hibari/door/waist/GuangzhouDoorWaist$Mode.class" in names
    assert "dev/hibari/door/waist/GuangzhouDoorWaist$ModeContents.class" in names
    assert "dev/hibari/client/render/GuangzhouDoorWaistRenderer$ModeResolver.class" in names
    assert "dev/hibari/client/render/GuangzhouDoorWaistRenderer$StyleResolver.class" in names
    assert "dev/hibari/door/waist/GuangzhouDoorWaist$Selection.class" in names
    assert "dev/hibari/door/waist/GuangzhouWaistLayouts.class" in names
    for implementation in ("LinePowerSupply", "LinePowerSupplyService"):
        assert "dev/hibari/station/" + implementation + ".class" in names, implementation
    assert not any(name.startswith("dev/hibari/testing/") for name in names), "Runtime checks leaked into release"
