#!/usr/bin/env python3
"""Derive inventory variants without redrawing the original frames and artwork."""

from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / 'resources/assets/hibarirail/textures/item/railway'

STRIP_Y = 2
PUSH_BAR_Y = 50
BAND_HEIGHT = 4


def texture(style, name):
    return ROOT / f'{style}-railway-platform-door' / f'{name}.png'


def original(style, part, half=False):
    if half:
        name = f'mtr_apg_{part}'
    elif style == 'hoshino':
        name = 'hoshino_psd_glass_end' if part == 'glass_end' else f'mtr_hoshino_psd_{part}'
    else:
        name = f'{style}_psd_{part}_1'
    with Image.open(texture(style, name)) as source:
        if source.size != (64, 64):
            raise ValueError(f'Expected a 64x64 icon: {name}')
        return source.convert('RGBA')


def hoshino_apg(part):
    icon = original('mtr', part, half=True)
    # Extend the untouched row through the letter, retaining the door seam or solid end panel.
    left, top, right, bottom = (12, 19, 40, 55) if part == 'glass_end' else (27, 29, 37, 43)
    row = icon.crop((left, top - 1, right, top))
    icon.paste(row.resize((right - left, bottom - top), Image.Resampling.NEAREST), (left, top))
    logo = original('hoshino', 'glass').crop((3, 2, 61, 58))
    logo = logo.crop(logo.getbbox())
    # Keep the solid end panel visible; center the mark in the remaining opening.
    center, size = (26, 26) if part == 'glass_end' else (32, 36)
    logo.thumbnail((size, size), Image.Resampling.LANCZOS)
    icon.alpha_composite(logo, (center - logo.width // 2, 36 - logo.height // 2))
    return icon


def strip(style):
    icon = original(style, 'glass')
    icon.paste('#3366cc', (3, STRIP_Y, 61, STRIP_Y + BAND_HEIGHT))
    return icon


def emergency(style, variant, half):
    end = variant == '_end'
    icon = original(style, 'glass_end' if end else 'door', half)
    if end:
        spans = [(12, 40)] if half else [(3, 49)]
    elif variant == '_wide':
        spans = [(2, 29), (35, 62)]
    else:
        spans = [(10, 28), (36, 54)]
    if not half:
        # Reserve the same lower row for the bar without scaling the artwork.
        icon.paste(icon.crop((0, 7, 64, 58)), (0, 2))
        icon.paste(icon.crop((0, 57, 64, 58)).resize((64, 5), Image.Resampling.NEAREST), (0, 53))
    for left, right in spans:
        area = (left, PUSH_BAR_Y, right, PUSH_BAR_Y + BAND_HEIGHT)
        if icon.crop(area).getbbox():
            raise ValueError(f'Push bar overlaps original art: {style} {variant}')
        icon.paste('#14795f', area)
    return icon


def variants(style):
    if style == 'hoshino':
        for part in ('door', 'glass', 'glass_end'):
            yield f'hoshino_apg_{part}', hoshino_apg(part)
    year = '_2017' if style == 'guangzhou' else ''
    if style in ('mtr', 'tokyu', 'guangzhou'):
        yield f'{style}_psd_glass_color_strip{year}', strip(style)
    heights = ('_full', '_half') if style == 'mtr' else ('',)
    for height in heights:
        for variant in ('', '_wide', '_end'):
            name = f'{style}_emergency{height}{variant}{year}'
            yield name, emergency(style, variant, height == '_half')


def generate(styles=('mtr', 'hoshino', 'lanzhou', 'tokyu', 'guangzhou')):
    for style in styles:
        for name, icon in variants(style):
            icon.save(texture(style, name))


if __name__ == '__main__':
    generate()
