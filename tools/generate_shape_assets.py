"""Generate the six added extshape-style variants for textured KR block sets.

Run from any directory with Python 3. The original six assets are intentionally untouched.
The existing line_hs placeholder is skipped because it has no source texture or models.
"""

import json
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = ROOT / "assets/kivotosrailway"
LANG = ASSETS / "lang"
SHAPES = (
    "vertical_stairs",
    "fence",
    "fence_gate",
    "wall",
    "button",
    "pressure_plate",
)
DIRECTIONS = {"north": 0, "east": 90, "south": 180, "west": 270}


def write_json(path: Path, data: object, indent: int = 2) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    contents = json.dumps(data, ensure_ascii=False, indent=indent) + "\n"
    if not path.exists() or path.read_text(encoding="utf-8") != contents:
        path.write_text(contents, encoding="utf-8", newline="\n")


def variant(model: str, *, y: int = 0, x: int = 0, uvlock: bool = False) -> dict:
    value = {"model": model}
    if x:
        value["x"] = x
    if y:
        value["y"] = y
    if uvlock:
        value["uvlock"] = True
    return value


def model(path: str, parent: str, texture: str, texture_key: str = "texture") -> None:
    write_json(ASSETS / "models/block" / f"{path}.json", {
        "parent": parent,
        "textures": {texture_key: texture},
    })


def generate_set(prefix: str) -> None:
    group = "building" if prefix == "rail_concrete" else "line"
    path = f"{group}/{prefix}"
    texture = f"kivotosrailway:block/{path}"
    block = lambda suffix: f"kivotosrailway:block/{path}_{suffix}"
    blockstate = lambda suffix, data: write_json(ASSETS / "blockstates" / f"{prefix}_{suffix}.json", data)

    # The model leaves the north-east quarter empty. "corner" denotes the
    # opposite, occupied corner, matching extshape's vertical stair placement.
    blockstate("vertical_stairs", {"variants": {
        f"corner={corner}": variant(block("vertical_stairs"), y=y, uvlock=True)
        for corner, y in (("south_west", 0), ("north_west", 90),
                          ("north_east", 180), ("south_east", 270))
    }})
    write_json(ASSETS / "models/block" / f"{path}_vertical_stairs.json", {
        "parent": "kivotosrailway:block/vertical_stairs",
        "textures": {"texture": texture},
    })

    blockstate("fence", {"multipart": [
        {"apply": variant(block("fence_post"))},
        *({"when": {direction: "true"},
           "apply": variant(block("fence_side"), y=y, uvlock=True)}
          for direction, y in DIRECTIONS.items()),
    ]})
    for suffix, parent in (("post", "fence_post"), ("side", "fence_side"),
                           ("inventory", "fence_inventory")):
        model(f"{path}_fence_{suffix}", f"minecraft:block/{parent}", texture)

    gate_variants = {}
    for direction, y in (("east", 270), ("north", 180), ("south", 0), ("west", 90)):
        for in_wall in (False, True):
            for opened in (False, True):
                suffix = "fence_gate" + ("_wall" if in_wall else "") + ("_open" if opened else "")
                key = f"facing={direction},in_wall={str(in_wall).lower()},open={str(opened).lower()}"
                gate_variants[key] = variant(block(suffix), y=y, uvlock=True)
    blockstate("fence_gate", {"variants": gate_variants})
    for suffix, parent in (("", "template_fence_gate"), ("_open", "template_fence_gate_open"),
                           ("_wall", "template_fence_gate_wall"),
                           ("_wall_open", "template_fence_gate_wall_open")):
        model(f"{path}_fence_gate{suffix}", f"minecraft:block/{parent}", texture)

    wall_parts = [{"when": {"up": "true"}, "apply": variant(block("wall_post"))}]
    for height, suffix in (("low", "wall_side"), ("tall", "wall_side_tall")):
        wall_parts.extend(
            {"when": {direction: height},
             "apply": variant(block(suffix), y=y, uvlock=True)}
            for direction, y in DIRECTIONS.items()
        )
    blockstate("wall", {"multipart": wall_parts})
    for suffix, parent in (("post", "template_wall_post"),
                           ("side", "template_wall_side"),
                           ("side_tall", "template_wall_side_tall"),
                           ("inventory", "wall_inventory")):
        model(f"{path}_wall_{suffix}", f"minecraft:block/{parent}", texture, "wall")

    button_variants = {}
    for face, x, turns in (
        ("ceiling", 180, {"east": 270, "north": 180, "south": 0, "west": 90}),
        ("floor", 0, {"east": 90, "north": 0, "south": 180, "west": 270}),
        ("wall", 90, DIRECTIONS),
    ):
        for direction, y in turns.items():
            for powered in (False, True):
                suffix = "button_pressed" if powered else "button"
                key = f"face={face},facing={direction},powered={str(powered).lower()}"
                button_variants[key] = variant(block(suffix), x=x, y=y, uvlock=face == "wall")
    blockstate("button", {"variants": button_variants})
    for suffix, parent in (("", "button"), ("_pressed", "button_pressed"),
                           ("_inventory", "button_inventory")):
        model(f"{path}_button{suffix}", f"minecraft:block/{parent}", texture)

    blockstate("pressure_plate", {"variants": {
        "powered=false": variant(block("pressure_plate")),
        "powered=true": variant(block("pressure_plate_down")),
    }})
    model(f"{path}_pressure_plate", "minecraft:block/pressure_plate_up", texture)
    model(f"{path}_pressure_plate_down", "minecraft:block/pressure_plate_down", texture)

    for suffix, item_parent in (
        ("vertical_stairs", "vertical_stairs"),
        ("fence", "fence_inventory"),
        ("fence_gate", "fence_gate"),
        ("wall", "wall_inventory"),
        ("button", "button_inventory"),
        ("pressure_plate", "pressure_plate"),
    ):
        write_json(ASSETS / "models/item" / f"{prefix}_{suffix}.json", {
            "parent": block(item_parent),
        })


def generate_vertical_stairs_parent() -> None:
    # Two non-overlapping rectangular columns form a three-quarter footprint.
    def cuboid(start: list[int], end: list[int]) -> dict:
        return {"from": start, "to": end, "faces": {
            direction: {"texture": "#texture"}
            for direction in ("down", "up", "north", "south", "west", "east")
        }}

    write_json(ASSETS / "models/block/vertical_stairs.json", {
        "parent": "minecraft:block/block",
        "textures": {"particle": "#texture"},
        "elements": [cuboid([0, 0, 0], [8, 16, 16]),
                     cuboid([8, 0, 8], [16, 16, 16])],
    })


def generate_language(prefixes: list[str]) -> None:
    suffixes = {
        "en_us": (" Block", ("Vertical Stairs", "Fence", "Fence Gate", "Wall", "Button", "Pressure Plate")),
        "zh_cn": ("颜色方块", ("竖直楼梯方块", "栅栏", "栅栏门", "矮墙", "按钮", "压力板")),
        "zh_hk": ("顏色方塊", ("垂直樓梯方塊", "柵欄", "柵欄門", "矮牆", "按鈕", "壓力板")),
        "zh_tw": ("顏色方塊", ("垂直樓梯方塊", "柵欄", "柵欄門", "矮牆", "按鈕", "壓力板")),
    }
    for locale, (old_suffix, descriptions) in suffixes.items():
        file = LANG / f"{locale}.json"
        current = json.loads(file.read_text(encoding="utf-8"))
        updated = {}
        for key, value in current.items():
            if key in {f"block.kivotosrailway.line_hs_{shape}" for shape in SHAPES}:
                continue  # Remove artifacts from older generator runs; HS has no source texture.
            updated[key] = value
            if not key.endswith("_vertical_quarter_piece"):
                continue
            prefix = key.removeprefix("block.kivotosrailway.").removesuffix("_vertical_quarter_piece")
            if prefix not in prefixes:
                continue
            base = current[f"block.kivotosrailway.{prefix}_block"]
            if prefix != "rail_concrete":
                if not base.endswith(old_suffix):
                    raise ValueError(f"Unexpected {locale} base name: {base}")
                base = base.removesuffix(old_suffix)
            for shape, description in zip(SHAPES, descriptions):
                new_key = f"block.kivotosrailway.{prefix}_{shape}"
                updated[new_key] = f"{base} {description}" if locale == "en_us" else f"{base}{description}"
        expected_keys = {f"block.kivotosrailway.{prefix}_{shape}"
                         for prefix in prefixes for shape in SHAPES}
        if not expected_keys.issubset(updated):
            raise ValueError(f"Missing source translations in {locale}")
        write_json(file, updated, indent=4)


def generate_tags(prefixes: list[str]) -> None:
    for shape, tag in (("fence", "fences"), ("fence_gate", "fence_gates"),
                       ("wall", "walls"), ("button", "buttons"),
                       ("pressure_plate", "pressure_plates")):
        data = {"replace": False, "values": [f"kivotosrailway:{prefix}_{shape}" for prefix in prefixes]}
        for kind in ("blocks", "items"):
            write_json(ROOT / "data/minecraft/tags" / kind / f"{tag}.json", data)


def validate(prefixes: list[str]) -> None:
    for locale in ("en_us", "zh_cn", "zh_hk", "zh_tw"):
        names = json.loads((LANG / f"{locale}.json").read_text(encoding="utf-8"))
        for prefix in prefixes:
            for shape in SHAPES:
                key = f"block.kivotosrailway.{prefix}_{shape}"
                if key not in names:
                    raise ValueError(f"Missing {locale} translation: {key}")

    for prefix in prefixes:
        group = "building" if prefix == "rail_concrete" else "line"
        texture = ASSETS / "textures/block" / group / f"{prefix}.png"
        if not texture.is_file():
            raise FileNotFoundError(texture)
        for shape in SHAPES:
            state = ASSETS / "blockstates" / f"{prefix}_{shape}.json"
            item = ASSETS / "models/item" / f"{prefix}_{shape}.json"
            for file in (state, item):
                if not file.is_file():
                    raise FileNotFoundError(file)
                data = json.loads(file.read_text(encoding="utf-8"))

                def check_models(value: object) -> None:
                    if isinstance(value, dict):
                        for key, entry in value.items():
                            if key in ("model", "parent") and isinstance(entry, str) and entry.startswith("kivotosrailway:block/"):
                                model_file = ASSETS / "models/block" / f"{entry.removeprefix('kivotosrailway:block/')}.json"
                                if not model_file.is_file():
                                    raise FileNotFoundError(model_file)
                            else:
                                check_models(entry)
                    elif isinstance(value, list):
                        for entry in value:
                            check_models(entry)

                check_models(data)


def main() -> None:
    english = json.loads((LANG / "en_us.json").read_text(encoding="utf-8"))
    prefixes = [key.removeprefix("block.kivotosrailway.").removesuffix("_block")
                for key in english
                if key.startswith("block.kivotosrailway.line_") and key.endswith("_block")
                and key != "block.kivotosrailway.line_hs_block"]
    prefixes.append("rail_concrete")
    if len(prefixes) != len(set(prefixes)):
        raise ValueError(f"Duplicate block-set prefix: {prefixes}")
    generate_vertical_stairs_parent()
    for prefix in prefixes:
        generate_set(prefix)
    generate_language(prefixes)
    generate_tags(prefixes)
    validate(prefixes)


if __name__ == "__main__":
    main()
