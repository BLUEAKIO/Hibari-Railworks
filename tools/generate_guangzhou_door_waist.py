"""Historical rasterizer for the Guangzhou 2017 door waist decals.

Current Blockbench projects use exportPsdModels; see MODELING.md.
The six SVG files in guangzhou-waist-svg contain the left/right design layers.
Their bounds vary slightly (636/640/644 px), while the door UV canvas is
640 x 129 px. Keep coordinates unchanged and only pad/crop transparent edges.
Install tools/requirements-guangzhou-waist.txt to regenerate. Output is twice
the original design resolution.
"""

from io import BytesIO
from pathlib import Path

import resvg_py
from PIL import Image, ImageDraw


ROOT = Path(__file__).resolve().parent
SOURCES = ROOT / "guangzhou-waist-svg"
OUTPUT = ROOT.parent / "src/main/resources/assets/hibarirail/textures/block/railway/guangzhou-railway-platform-door"
SIZE = (1280, 258)


def save(name: str, image: Image.Image) -> None:
    image.save(OUTPUT / f"guangzhou_waist_door_{name}.png")


def main() -> None:
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for variant in ("overhead", "third_rail_1", "third_rail_2"):
        for side in ("left", "right"):
            source = SOURCES / f"{variant}_{side}.svg"
            rendered = Image.open(BytesIO(resvg_py.svg_to_bytes(svg_path=str(source), zoom=2)))
            canvas = Image.new("RGBA", SIZE)
            canvas.paste(rendered.convert("RGBA"), (0, 0))
            save(f"{variant}_{side}", canvas)

    # Special end doors retain the band without the Figma warning text/icons.
    # Match the overhead band's placement on each side exactly.
    for side, x in (("left", 40), ("right", 70)):
        image = Image.new("RGBA", SIZE)
        draw = ImageDraw.Draw(image)
        draw.rectangle((x * 2, 0, (x + 529) * 2 - 1, 215 - 1), fill="#FFFF00")
        draw.rectangle((x * 2, 215, (x + 529) * 2 - 1, 258 - 1), fill="#FF0A0E")
        save(f"plain_{side}", image)


if __name__ == "__main__":
    main()
