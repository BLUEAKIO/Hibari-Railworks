import re
import unittest
from pathlib import Path

from fetch_mtr_3 import FILES as LEGACY
from fetch_mtr_405 import FILES as MODERN
from release_draft import TARGETS


ROOT = Path(__file__).resolve().parents[1]


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


class ReleaseTargets(unittest.TestCase):
    def test_versions(self):
        properties = read('gradle.properties')
        self.assertCountEqual(re.findall(r'^mod_version_(\w+)=', properties, re.M), TARGETS.keys())
        docs = read('DEVELOPMENT.md')
        for key, (game, branch, label) in TARGETS.items():
            self.assertIn(f'`mod_version_{key}`：{game} + ', docs)
        for branch, files in [('MTR3', LEGACY), ('MTR4', MODERN)]:
            self.assertCountEqual([game for game, kind, _ in TARGETS.values() if kind == branch], files.keys())

    def test_gradle_nodes(self):
        settings = read('settings.gradle').split("create('sources') {")[1].split('}')[0]
        actual = re.findall(r"'([0-9.]+(?:-mtr4)?)'", re.sub(r"-mtr4', '[0-9.]+'", "-mtr4'", settings))
        expected = [game + ('-mtr4' if kind == 'MTR4' else '') for game, kind, _ in TARGETS.values()]
        self.assertCountEqual(actual, expected)
        targets = read('gradle/hibari-targets.gradle')
        self.assertCountEqual(re.findall(r"'([0-9.]+)': \[forge:", targets), LEGACY.keys())
        self.assertCountEqual(re.findall(r"'([0-9.]+)'", targets.split('def mtr4 = ')[1].split(']')[0]), MODERN.keys())

    def test_workflow(self):
        actual = re.findall(r"- game: '([^']+)'\s+checks: '([^']*)'\s+args: '([^']*)'", read('.github/workflows/build.yml'))
        expected = []
        for key, (game, kind, _) in TARGETS.items():
            flags = {'YMTR': '', 'MTR3': '--legacy' if key == 'mtr3' else '--legacy ' + game, 'MTR4': '--mtr4'}
            expected.append((game, flags[kind], '-Pmtr4=true' if key == 'mtr4' else ''))
        self.assertCountEqual(actual, expected)
