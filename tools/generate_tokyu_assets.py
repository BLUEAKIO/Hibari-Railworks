#!/usr/bin/env python3
"""Refresh Tokyu's fixed glass only. Moving leaves have independent Blockbench projects."""
import json
import shutil
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / 'resources/assets/hibarirail'
MODELS = ASSETS / 'models/block/railway'
TEXTURES = ASSETS / 'textures/block/railway'
SOURCE = 'guangzhou-railway-platform-door'
DEST = 'tokyu-railway-platform-door'


def generate():
    # The single panel uses the middle pane material. Corners have different UVs on each side.
    for part in ('left', 'middle', 'right', 'single', 'end_left', 'end_right'):
        name = f'guangzhou_psd_glass_{part}'
        dest = f'tokyu_psd_glass_{part}'
        source = MODELS / SOURCE / f'{name}_full.json'
        target = MODELS / DEST / f'{dest}_full.json'
        text = source.read_text(encoding='utf-8').replace('guangzhou', 'tokyu')
        if not target.exists() or json.loads(text) != json.loads(target.read_text(encoding='utf-8')):
            target.write_text(text, encoding='utf-8')
        if part != 'single':
            texture = TEXTURES / SOURCE / f'{name}.png'
            target_png = TEXTURES / DEST / f'{dest}.png'
            if not target_png.exists() or texture.read_bytes() != target_png.read_bytes():
                shutil.copyfile(texture, target_png)


if __name__ == '__main__':
    generate()
