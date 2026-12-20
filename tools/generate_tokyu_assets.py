#!/usr/bin/env python3
"""Snapshot Hoshino full-height shapes into independent Tokyu assets."""
import json
import shutil
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / 'resources/assets/hibarirail'
BLOCKSTATES = ASSETS / 'blockstates'
MODELS = ASSETS / 'models'
TEXTURES = ASSETS / 'textures'
SOURCE = 'hoshino-railway-platform-door'
DEST = 'tokyu-railway-platform-door'


def copy_json(source, target):
    text = source.read_text(encoding='utf-8').replace('mtr_hoshino_', 'tokyu_')
    text = text.replace('hoshino', 'tokyu').replace('Hoshino', 'Tokyu')
    # Keep existing Tokyu cover variants and item texture paths for resource packs.
    if target.parent == MODELS / 'item/railway' / DEST:
        text = text.replace(f'/{target.stem}"', f'/{target.stem}_1"')
    if not target.exists() or json.loads(text) != json.loads(target.read_text(encoding='utf-8')):
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(text, encoding='utf-8')


def copy_png(source, target):
    if not target.exists() or source.read_bytes() != target.read_bytes():
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, target)


def generate():
    # The cover blockstate, background PNG and dynamic sign artwork stay Tokyu-specific.
    blocks = MODELS / 'block/railway'
    for source in (blocks / SOURCE).glob('hoshino_psd_*.json'):
        copy_json(source, blocks / DEST / source.name.replace('hoshino_', 'tokyu_'))
    for side in ('left', 'right'):
        copy_json(blocks / SOURCE / 'hoshino_psd_top_single_full.json',
                  blocks / DEST / f'tokyu_psd_top_door_{side}_full.json')

    for kind in ('door', 'glass', 'glass_end'):
        name = 'hoshino_psd_glass_end' if kind == 'glass_end' else f'mtr_hoshino_psd_{kind}'
        dest = f'tokyu_psd_{kind}'
        for folder in (BLOCKSTATES, MODELS / 'item'):
            copy_json(folder / f'{name}.json', folder / f'{dest}.json')
        copy_json(MODELS / 'item/railway' / SOURCE / f'{name}.json',
                  MODELS / 'item/railway' / DEST / f'{dest}.json')
    # Inventory PNGs and the strip-only item model are independent of the door geometry.
    copy_json(BLOCKSTATES / 'mtr_hoshino_psd_glass.json', BLOCKSTATES / 'tokyu_psd_glass_color_strip.json')

    textures = TEXTURES / 'block/railway'
    for pattern in ('hoshino_psd_door_leaf_*.png', 'hoshino_psd_glass_*.png'):
        for source in (textures / SOURCE).glob(pattern):
            copy_png(source, textures / DEST / source.name.replace('hoshino_', 'tokyu_'))
    copy_png(textures / 'mtr-railway-platform-door/mtr_hoshino_platform_arrow.png',
             textures / DEST / 'tokyu_platform_arrow.png')


if __name__ == '__main__':
    generate()
