"""Check Guangzhou glass waist textures and preview connected glass runs."""

from pathlib import Path

from PIL import Image


ROOT = Path(__file__).resolve().parent.parent
TEXTURES = ROOT / "src/main/resources/assets/hibarirail/textures/block/railway/guangzhou-railway-platform-door"
PREVIEW = ROOT / "build/guangzhou-glass-waist-preview"
S = 2
RED = (255, 10, 14, 255)
YELLOW = (255, 255, 0, 255)


def render(count: int, single: Image.Image, triple: Image.Image) -> Image.Image:
    if count == 1:
        return single.copy()
    image = Image.new("RGBA", (count * 640 * S, 129 * S))
    source = triple if count >= 3 else single
    column = source.crop((80 * S, 0, 80 * S + 1, 129 * S))
    for panel in range(count):
        start = (panel * 640 + (40 if panel == 0 else 0)) * S
        stop = ((panel + 1) * 640 - (40 if panel == count - 1 else 0)) * S
        image.paste(column.resize((stop - start, 129 * S)), (start, 0))
    if count >= 3:
        image.alpha_composite(triple, ((count * 640 - 1920) * S // 2, 0))
    return image


def joins(left: str, right: str) -> bool:
    # YMTR BlockPSDAPGGlassBase: LEFT has a right neighbor, RIGHT has a left.
    return left in ("LEFT", "MIDDLE") and right in ("RIGHT", "MIDDLE")


def main() -> None:
    single = Image.open(TEXTURES / "guangzhou_waist_glass_single.png").convert("RGBA")
    triple = Image.open(TEXTURES / "guangzhou_waist_glass_triple.png").convert("RGBA")
    assert single.size == (1280, 258)
    assert triple.size == (3840, 258)
    for texture in (single, triple):
        w, h = texture.size
        for x in (0, 40 * S - 1, w - 40 * S, w - 1):
            assert texture.getpixel((x, 30 * S))[3] == 0
        assert texture.getpixel((40 * S, 30 * S)) == RED
        assert texture.getpixel((w - 40 * S - 1, 120 * S)) == YELLOW
        assert texture.getpixel((w // 2, 0))[3] == 0

    assert joins("LEFT", "RIGHT")
    assert joins("LEFT", "MIDDLE")
    assert joins("MIDDLE", "RIGHT")
    assert not joins("RIGHT", "LEFT")
    assert not joins("SINGLE", "SINGLE")

    PREVIEW.mkdir(parents=True, exist_ok=True)
    for count in range(1, 6):
        image = render(count, single, triple)
        w, _ = image.size
        assert image.getpixel((40 * S - 1, 30 * S))[3] == 0
        assert image.getpixel((40 * S, 30 * S)) == RED
        assert image.getpixel((w - 40 * S - 1, 120 * S)) == YELLOW
        assert image.getpixel((w - 40 * S, 120 * S))[3] == 0
        for join in range(1, count):
            assert image.getpixel((join * 640 * S, 30 * S)) == RED
            assert image.getpixel((join * 640 * S, 120 * S)) == YELLOW
        image.save(PREVIEW / f"{count}-glass.png")
    print("Glass runs 1–5: continuous band, symmetric 40 px ends, centered artwork; state joins checked.")


if __name__ == "__main__":
    main()
