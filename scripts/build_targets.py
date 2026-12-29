import json
import re
import sys
from pathlib import Path


CATALOG = json.loads(Path(__file__).with_name('targets.json').read_text(encoding='utf-8'))
LABELS = {'YMTR': 'YMTR', 'MTR3': 'MTR 3', 'MTR4': 'MTR 4.0.5'}
TARGETS = {key: (row['game'], row['branch'], LABELS[row['branch']]) for key, row in CATALOG.items()}


def matrix():
    rows = []
    for game, branch, _ in TARGETS.values():
        if not re.fullmatch(r'1[.][0-9]+[.][0-9]+', game):
            raise ValueError(f'Invalid game version: {game}')
        checks = {'YMTR': '', 'MTR3': '--legacy ' + game, 'MTR4': '--mtr4'}[branch]
        args = '-Pmtr4=true' if branch == 'MTR4' else ''
        rows.append(dict(game=game, checks=checks, args=args))
    return {'include': rows}


if __name__ == '__main__':
    if len(sys.argv) == 1:
        print(json.dumps(matrix(), separators=(',', ':')))
    else:
        print(*TARGETS[sys.argv[1]][:2])
