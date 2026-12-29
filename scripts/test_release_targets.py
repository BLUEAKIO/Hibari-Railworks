import unittest
from pathlib import Path

from build_targets import CATALOG, matrix
from fetch_mtr_3 import FILES as LEGACY
from fetch_mtr_405 import FILES as MODERN
from release_draft import TARGETS


ROOT = Path(__file__).resolve().parents[1]


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


class ReleaseTargets(unittest.TestCase):
    def test_versions(self):
        properties = read('gradle.properties')
        keys = [line.split('=', 1)[0].removeprefix('mod_version_') for line in properties.splitlines()
                if line.startswith('mod_version_')]
        self.assertCountEqual(keys, TARGETS)
        docs = read('DEVELOPMENT.md')
        for key, (game, branch, label) in TARGETS.items():
            self.assertIn(f'`mod_version_{key}`：{game} + ', docs)
        for branch, files in [('MTR3', LEGACY), ('MTR4', MODERN)]:
            self.assertCountEqual([game for game, kind, _ in TARGETS.values() if kind == branch], files.keys())

    def test_nodes(self):
        nodes = {(game, branch) for game, branch, _ in TARGETS.values()}
        self.assertEqual(len(nodes), len(TARGETS))
        self.assertEqual(len(nodes), 6)
        for target in CATALOG.values():
            if target['branch'] == 'MTR3':
                self.assertTrue({'forge', 'api', 'architectury', 'pack'} <= target.keys())
            if target['game'] == '1.20.4':
                self.assertTrue({'forge', 'api'} <= target.keys())

    def test_workflow(self):
        rows = matrix()['include']
        self.assertEqual(len(rows), len(TARGETS))
        for row, (game, branch, _) in zip(rows, TARGETS.values()):
            self.assertEqual(row['game'], game)
            self.assertEqual(row['args'], '-Pmtr4=true' if branch == 'MTR4' else '')
            self.assertEqual(row['checks'].split(), {'MTR3': ['--legacy', game],
                                                    'MTR4': ['--mtr4'], 'YMTR': []}[branch])
