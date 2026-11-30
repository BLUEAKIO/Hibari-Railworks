"""Render the Guangzhou 2017 glass waist decals from Figma nodes.

Design: DZ7eOtnBOLce5kSP9VS7Es, single 2571:217, triple 2554:18.
All coordinates below are in Figma pixels; output is twice that resolution.
The warning symbol image is exported from Figma node 2554:32.
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parent
ASSETS = ROOT.parent / "src/main/resources/assets/hibarirail"
OUTPUT = ASSETS / "textures/block/railway/guangzhou-railway-platform-door"
SVG = ROOT / "guangzhou-waist-svg"
SCALE = 2
RED = "#FF0A0E"
YELLOW = "#FFFF00"


def font(name: str, size: float) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(ASSETS / "font" / name), round(size * SCALE))


def text(draw: ImageDraw.ImageDraw, xy: tuple[float, float], value: str,
         face: ImageFont.FreeTypeFont, spacing: float = 0, center_width: float = 0) -> None:
    widths = [draw.textlength(c, font=face) for c in value]
    total = sum(widths) + max(0, len(value) - 1) * spacing * SCALE
    x = xy[0] * SCALE + (center_width * SCALE - total) / 2 if center_width else xy[0] * SCALE
    y = xy[1] * SCALE
    for char, width in zip(value, widths):
        draw.text((round(x), round(y)), char, font=face, fill="white", anchor="ls")
        x += width + spacing * SCALE


def warning() -> Image.Image:
    # The MCP screenshot of Figma group 2554:32 includes the red strip behind
    # the symbol. Remove only that strip color, retaining its antialiased icon.
    source = Image.open(SVG / "glass_warning_figma.png").convert("RGB").crop((0, 0, 109, 76))
    icon = Image.new("RGBA", source.size)
    for y in range(source.height):
        for x in range(source.width):
            pixel = source.getpixel((x, y))
            if pixel != (255, 10, 14):
                icon.putpixel((x, y), (*pixel, 255))
    return icon.resize((icon.width * SCALE, icon.height * SCALE), Image.Resampling.LANCZOS)


def main() -> None:
    OUTPUT.mkdir(parents=True, exist_ok=True)
    single = Image.new("RGBA", (640 * SCALE, 129 * SCALE))
    draw = ImageDraw.Draw(single)
    draw.rectangle((40 * SCALE, 25 * SCALE, 600 * SCALE - 1, 108 * SCALE - 1), fill=RED)
    draw.rectangle((40 * SCALE, 108 * SCALE, 600 * SCALE - 1, 129 * SCALE - 1), fill=YELLOW)
    single.save(OUTPUT / "guangzhou_waist_glass_single.png")

    triple = Image.new("RGBA", (1920 * SCALE, 129 * SCALE))
    draw = ImageDraw.Draw(triple)
    draw.rectangle((40 * SCALE, 25 * SCALE, 1880 * SCALE - 1, 108 * SCALE - 1), fill=RED)
    draw.rectangle((40 * SCALE, 108 * SCALE, 1880 * SCALE - 1, 129 * SCALE - 1), fill=YELLOW)

    chinese = font("noto_sans_sc_regular.ttf", 36.133)
    english = font("inder_regular.ttf", 20.465)
    # Figma frame 2554:36 starts at (103, 33); these are its text baselines.
    text(draw, (103, 76), "·注意站台与列车之间的高度差及空隙，小心慢行。", chinese, 2.168)
    text(draw, (103, 107), "     Mind the Gap and Height Difference Between Platform and Train. Mind Your Feet.", english, 0.614)
    text(draw, (1281.32, 76), "·请在黄色安全线外排队候车。", chinese, 2.168)
    text(draw, (1281.32, 107), "Wait Behind The Yellow Line", english, 0.614, 534.961)

    triple.alpha_composite(warning(), (round(1077.313 * SCALE), round(33 * SCALE)))
    triple.save(OUTPUT / "guangzhou_waist_glass_triple.png")


if __name__ == "__main__":
    main()
