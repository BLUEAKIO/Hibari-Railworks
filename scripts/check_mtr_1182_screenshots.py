"""Catch missing or displaced door overlays in the 1.18.2 waist-power client fixture."""
from pathlib import Path
import sys

from PIL import Image


# Fixed cameras in GuangzhouWaistPowerRuntimeChecks, FOV 60. Sample both leaves
# separately, relative to screen centre and height so display scaling is harmless.
VIEWS = {
    'closed-back': (417, 514),
    'after-resource-reload': (417, 514),
    'after-chunk-reload': (396, 482),
    'after-world-reopen': (396, 482),
}


def check(directory: Path):
    errors = []
    for view, (waist, floor) in VIEWS.items():
        with Image.open(directory / f'{view}.png') as source:
            image = source.convert('RGB')
        scale = image.height / 800
        for side, dx in [('left', -105), ('right', 23)]:
            x = image.width / 2 + dx * scale
            for part, y, height, minimum in [('sticker', 319, 37, .15), ('waist', waist, 26, .40), ('floor', floor, 35, .12)]:
                area = image.crop((x, y * scale, x + 82 * scale, (y + height) * scale))
                # Detect the yellow artwork, tolerating shading, glass tint and text.
                yellow = sum(n for n, (r, g, b) in area.getcolors(area.width * area.height)
                             if min(r, g) > 110 and min(r, g) > b * 1.6)
                if yellow < area.width * area.height * minimum:
                    errors.append(f'{view}: {side} {part}')
    if errors:
        raise SystemExit(f'Missing or displaced overlays in {directory}: ' + ', '.join(errors))
    print(f'Door overlays OK: {directory}')


if __name__ == '__main__':
    check(Path(sys.argv[1]))
