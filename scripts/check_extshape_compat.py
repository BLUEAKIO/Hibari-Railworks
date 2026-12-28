#!/usr/bin/env python3
"""Verify both distributable jars, legacy states, model isolation and shared assets."""
import argparse
import json
import tomllib
from pathlib import Path
from zipfile import ZipFile
from release_version import artifact_version
from check_guangzhou_waist import check_guangzhou_waist
from check_public_names import check_archive, check_sources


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
parser.add_argument('--legacy', nargs='?', const='1.18.2', choices=('1.17.1', '1.18.2', '1.19.4'), help='Check MTR 3 for this Minecraft version')
args = parser.parse_args()
mod_version = artifact_version(args.mod_version)
game, branch, output = (args.legacy, 'MTR3', f'build/{args.legacy}/libs') if args.legacy else ('1.20.1', 'YMTR', 'build/libs')
jars = list((Path("fabric") / output).glob(f"HibariRail-MTRAddons-Fabric-{game}-{mod_version}-{branch}.jar"))
if len(jars) != 1:
    raise SystemExit(f"Expected one distributable jar, found: {jars}")

with ZipFile(jars[0]) as jar:
    check_sources()
    check_archive(jar)
    check_guangzhou_waist(jar)
    assert not any(n.endswith('/testing/FabricRuntimeChecks.class') for n in jar.namelist()), "Test mod leaked into Fabric release"
    assert "dev/hibari/door/number/DoorNumberService.class" in jar.namelist(), "Missing shared numbering service"
    for component in ('door/settings/DoorSettings', 'door/settings/DoorSettingsService', 'door/settings/DoorPair',
                      'client/screen/DoorSettingsScreen'):
        assert f'dev/hibari/{component}.class' in jar.namelist(), component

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
    common_config = "hibarirail.mtr.mixins.json"
    assert (common_config in metadata["mixins"]) == bool(args.legacy)
    assert (common_config in names) == bool(args.legacy)
    for config in metadata["mixins"]:
        config_name = config if isinstance(config, str) else config["config"]
        mixin_config = json.loads(jar.read(config_name))
        if config_name == common_config:
            # The original MTR accessors target unmapped fields (remap = false).
            continue
        refmap_name = mixin_config.get("refmap")
        assert refmap_name in names, f"Missing refmap {refmap_name} referenced by {config_name}"
        assert json.loads(jar.read(refmap_name)).get("mappings"), f"Empty refmap: {refmap_name}"
        package = mixin_config["package"]
        for mixin in mixin_config.get("client", []):
            assert (package + "." + mixin).replace(".", "/") + ".class" in names, mixin
        plugin = mixin_config.get("plugin")
        if plugin:
            assert plugin.replace(".", "/") + ".class" in names, plugin
    check_shape_models(jar)

forge_jars = list((Path("forge") / output).glob(f"HibariRail-MTRAddons-Forge-{game}-{mod_version}-{branch}.jar"))
if len(forge_jars) != 1:
    raise SystemExit(f"Expected one distributable Forge jar, found: {forge_jars}")

with ZipFile(jars[0]) as fabric, ZipFile(forge_jars[0]) as forge:
    check_guangzhou_waist(forge)
    check_archive(forge)
    check_shape_models(forge)
    forge_names = set(forge.namelist())
    assert not any(n.endswith('/testing/ForgeRuntimeChecks.class') for n in forge_names), "Test mod leaked into Forge release"
    for screen in ["DoorNumberPreviewScreen", "DoorOutsideAutoScreen"]:
        assert "dev/hibari/client/screen/" + screen + ".class" in forge_names, "Missing Forge numbering screen: " + screen

    metadata = tomllib.loads(forge.read("META-INF/mods.toml").decode("utf-8"))
    assert metadata["mods"][0]["modId"] == "hibarirail"
    assert metadata["mods"][0]["displayName"] == json.loads(fabric.read("fabric.mod.json"))["name"] == "Hibari Railworks 云雀铁道制作所"
    assert metadata["license"] == "LGPL-3.0-or-later"
    assert metadata["mods"][0]["version"] == json.loads(fabric.read("fabric.mod.json"))["version"]
    dependencies = {entry["modId"]: entry for entry in metadata["dependencies"]["hibarirail"]}
    assert set(dependencies) == {"mtr", "forge", "minecraft"}, dependencies
    assert all(entry["mandatory"] for entry in dependencies.values())
    assert "dev/hibari/forge/HibariRailworksForge.class" in forge.namelist()
    assert not any(n.startswith(("net/fabricmc/", "mtr/", "pers/solid/extshape/"))
                   or n.endswith(".jar") for n in forge.namelist()), "Bundled dependency or private classes"
    assert "fabric.mod.json" not in forge.namelist()
    forge_mixins_name = "hibarirail.forge.mixins.json"
    configs = {forge_mixins_name, "hibarirail.legacy.mixins.json"}
    if args.legacy:
        configs.add(common_config)
        for archive in (fabric, forge):
            common = json.loads(archive.read(common_config))
            assert common["required"] and common["package"] == "dev.hibari.mixin.mtr"
            assert set(common["mixins"]) == {"DoorAccessor", "SidingAccessor", "TrainAccessor"}
            for mixin in common["mixins"]:
                archive.getinfo(f"dev/hibari/mixin/mtr/{mixin}.class")
    assert {n for n in forge_names if n.endswith("mixins.json")} == configs, "Unexpected Forge mixin configs"
    manifest = forge.read("META-INF/MANIFEST.MF").decode("utf-8").replace("\r\n ", "")
    declared = next(line for line in manifest.splitlines() if line.startswith("MixinConfigs: "))
    assert set(declared.removeprefix("MixinConfigs: ").split(",")) == configs
    forge_mixins = json.loads(forge.read(forge_mixins_name))
    if game == '1.17.1':
        for config in (forge_mixins_name, 'hibarirail.legacy.mixins.json'):
            assert json.loads(forge.read(config))['minVersion'] == '0.8.4', config
    expected_mixins = {
        "JadeModNameMixin", "JeiModNameMixin", "EditNameColorScreenBaseAccessor",
        "EditRouteScreenMixin", "EditStationScreenMixin",
    }
    if args.legacy and game != '1.19.4':
        expected_mixins.update({"DoorModelAccessor", "DoorBatchMixin"})
        assert {"DoorGlassBakeMixin", "DoorModelAccessor", "DoorBatchMixin"} <= set(client_mixins["client"])
        assert "hibarirail.sodium.mixins.json" not in names
    if game == '1.17.1':
        expected_mixins.add('GuangzhouDoorPacketMixin')
    assert set(forge_mixins["client"]) == expected_mixins
    assert json.loads(forge.read(forge_mixins["refmap"]))["mappings"], "Empty Forge editor refmap"
    for mixin in forge_mixins["client"]:
        assert "dev/hibari/client/mixin/" + mixin + ".class" in forge_names
    assert not any(n.startswith("mezz/jei/") for n in forge_names), "JEI must remain optional and external"
    assert not any(n.startswith("snownee/jade/") for n in forge_names), "Jade must remain optional and external"
    for name in ("OFL.txt", "README.md", "SOURCE_HAN_SANS_LICENSE.txt"):
        assert "META-INF/licenses/hibari-railworks/fonts/" + name in forge.namelist(), name
        assert "assets/hibarirail/font/" + name not in forge.namelist(), name
    font_path = "hibari-ymtr-font-compat/assets/mtr/font/mtr.json"
    for archive, path in [(fabric, "resourcepacks/" + font_path), (forge, font_path)]:
        alias_config = json.loads(archive.read('hibarirail.legacy.mixins.json'))
        alias_class = 'dev/hibari/mixin/LegacyDoorIdMixin'
        archive.getinfo(alias_class + '.class')
        assert 'decompose' in json.loads(archive.read(alias_config['refmap']))['mappings'][alias_class]
        for name in archive.namelist():
            assert not name.startswith(("mtr/", "docs/")) and "/testing/" not in name, name
            if name.endswith(".class"):
                assert name.startswith("dev/hibari/"), name
            if name.startswith(("assets/", "data/")) and not name.endswith("/"):
                assert name.split("/")[1] in {"hibarirail", "minecraft"}, name
        # Some shared rendering assets use older model names. Only public items can be registered.
        for folder in ("blockstates", "models/item"):
            prefix = f"assets/hibarirail/{folder}/"
            aliases = [name for name in archive.namelist() if name.startswith(prefix + "legacy_main_")]
            assert len(aliases) == (9 if folder == "blockstates" else 7), aliases
            for alias in aliases:
                assert archive.read(alias) == archive.read(alias.replace("legacy_main_", "mtr_")), alias
            assert not any(n.startswith(prefix + key) for n in archive.namelist()
                           for key in ("line_",))
            assert not any(name.startswith(prefix) and name.endswith("_platform.json") for name in archive.namelist())
            for door in ("hoshino_psd_door", "hoshino_apg_door", "hoshino_apg_glass_end"):
                archive.getinfo(prefix + door + ".json")
        assert "dev/hibari/client/render/OutsideDoorNumberRenderer.class" not in archive.namelist()
        assert (path in archive.namelist()) == (not args.legacy), path
        if not args.legacy:
            providers = json.loads(archive.read(path))["providers"]
            assert all(p["type"] != "legacy_unicode" for p in providers)
            assert any(p.get("id") == "minecraft:default" for p in providers)
    assert json.loads(forge.read("pack.mcmeta"))["pack"]["pack_format"] == {"1.17.1": 7, "1.18.2": 8, "1.19.4": 13, "1.20.1": 15}[game]
    assert dependencies["minecraft"]["versionRange"] == (f"[{game}]" if args.legacy else "[1.20.1,1.20.2)")
    fabric_deps = json.loads(fabric.read("fabric.mod.json"))["depends"]
    assert fabric_deps["minecraft"].lstrip("~") == game
    assert ("fabric" if args.legacy else "fabric-api") in fabric_deps
    shared = {n for n in fabric.namelist() if n.startswith(("assets/", "data/")) and not n.endswith("/")}
    font_notices = {"assets/hibarirail/font/" + n for n in ("OFL.txt", "README.md", "SOURCE_HAN_SANS_LICENSE.txt")}
    icon = json.loads(fabric.read("fabric.mod.json"))["icon"]
    logo = metadata["mods"][0]["logoFile"]
    assert icon == "assets/hibarirail/icon.png" and icon in shared
    # Forge 40 only accepts a filename in the JAR root, not a path under assets/.
    if args.legacy:
        assert "/" not in logo and "\\" not in logo, f"Invalid Forge 40 logo path: {logo}"
    assert fabric.read(icon) == (Path(__file__).resolve().parents[1] / "resources" / icon).read_bytes()
    for name in shared - font_notices:
        forge_name = logo if name == icon else name
        assert forge_name in forge_names, f"Missing shared Forge resource: {forge_name}"
        assert fabric.read(name) == forge.read(forge_name), f"Unexpected loader resource difference: {name}"
    assert fabric.read("hibari-public-ids.txt") == forge.read("hibari-public-ids.txt")

print(f"Checked Forge metadata, licenses, font compatibility and {len(shared)} shared resources in {forge_jars[0]}")
