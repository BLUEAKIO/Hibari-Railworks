import hashlib
import io
import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from zipfile import ZipFile

import release_draft as draft


SHA = 'a' * 40
PIN = 'b' * 40


def settings(**values):
    return '\n'.join(f'mod_version_{k}={values.get(k, "")}' for k in draft.TARGETS)


def asset(name, payload=None):
    if payload is None:
        buffer = io.BytesIO()
        version = name.split('1.18.2-' if '1.18.2-' in name else '1.20.1-')[1].split('-MTR')[0].split('-YMTR')[0]
        with ZipFile(buffer, 'w') as jar:
            if 'Fabric' in name:
                jar.writestr('fabric.mod.json', json.dumps({'id': draft.MOD_ID, 'version': version}))
            else:
                jar.writestr('META-INF/mods.toml', f'[[mods]]\nmodId="{draft.MOD_ID}"\nversion="{version}"')
        payload = buffer.getvalue()
    return {'name': name, 'state': 'uploaded', 'size': len(payload), 'payload': payload,
            'digest': 'sha256:' + hashlib.sha256(payload).hexdigest()}


class ReleaseDraftTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.enterContext(patch.object(draft, 'ROOT', self.root))
        self.enterContext(patch.dict(os.environ, GITHUB_EVENT_NAME='push', GITHUB_SHA=SHA,
                                     REPAIR_TAG='', BEFORE='c' * 40, GITHUB_REPOSITORY=draft.REPO,
                                     GITHUB_REF='refs/heads/main'))
        self.previous = self.enterContext(patch.object(draft, 'properties_at', return_value=settings(ymtr='1.1.1')))
        self.api = self.enterContext(patch.object(draft, 'api'))
        self.assets = self.root / 'jars'
        self.assets.mkdir()
        self.enterContext(patch.object(draft, 'download', side_effect=lambda item, path: path.write_bytes(item['payload'])))

    def test_existing_asset_integrity(self):
        item = asset(draft.jar_name('ymtr', 'Fabric', '1.2.0'))
        self.assertEqual(draft.available({'assets': [dict(item, size=1)]}), set())
        local = self.assets / item['name']
        local.write_bytes(item['payload'])
        for change in [dict(size=1), dict(size=item['size'] + 1), dict(state='starter'), dict(digest='sha256:bad')]:
            with self.subTest(change=change), self.assertRaises(ValueError):
                draft.verify_asset({**item, **change}, 'Fabric', '1.2.0', local)
        item.pop('digest')
        draft.verify_asset(item, 'Fabric', '1.2.0', local)
        with self.assertRaisesRegex(ValueError, 'Wrong mod/version'):
            draft.verify_asset(item, 'Fabric', '1.2.1')
        local.write_bytes(bytes(item['size']))
        with self.assertRaisesRegex(ValueError, 'content mismatch'):
            draft.verify_asset(item, 'Fabric', '1.2.0', local)

    def select(self, **versions):
        (self.root / 'gradle.properties').write_text(settings(**versions), encoding='utf-8')
        return draft.plan()

    def test_initial_install_and_unrelated_change(self):
        self.previous.return_value = 'mod_version=1.0.0'
        self.assertEqual(self.select(ymtr='1.1.1'), [])
        self.previous.return_value = settings(ymtr='1.1.1') + '\nforge_version=47.0.0'
        self.assertEqual(self.select(ymtr='1.1.1'), [])

    def test_older_release_properties_without_mtr4_field(self):
        old = 'mod_version_ymtr=1.2.0\nmod_version_mtr3=1.2.0'
        self.assertEqual(draft.config(old), {'ymtr': '1.2.0', 'mtr3': '1.2.0'})
        self.previous.return_value = old
        self.assertEqual(self.select(ymtr='1.2.0', mtr3='1.2.0'), [])
        specs = self.select(ymtr='1.2.0', mtr3='1.2.0', mtr4='1.2.1')
        self.assertEqual(len(specs), 1)
        spec = specs[0]
        self.assertEqual(spec['builds'], [{'target': 'mtr4', 'version': '1.2.1', 'sha': SHA}])
        self.assertEqual(spec['tag'], 'v1.2.1')

    def test_mtr4_release_names(self):
        self.assertEqual([draft.jar_name('mtr4', loader, '1.2.1') for loader in draft.LOADERS],
                         ['HibariRail-MTRAddons-Fabric-1.20.1-1.2.1-MTR4.jar',
                          'HibariRail-MTRAddons-Forge-1.20.1-1.2.1-MTR4.jar'])

    def test_mtr4_1204_opt_in_and_attachments(self):
        self.previous.return_value = 'mod_version_ymtr=1.3.1\nmod_version_mtr3=1.3.1\nmod_version_mtr4=1.3.1'
        old = draft.config(self.previous.return_value)
        self.assertNotIn('mtr4_1204', old)
        self.assertEqual(self.select(**old), [])
        spec, = self.select(**old, mtr4_1204='1.3.2')
        self.assertEqual(spec['builds'], [{'target': 'mtr4_1204', 'version': '1.3.2', 'sha': SHA}])
        spec, = self.select(mtr4='1.3.2', mtr4_1204='1.3.2-rc.1')
        self.assertEqual(spec['tag'], 'v1.3.2')
        names = [draft.jar_name(row['target'], loader, row['version'])
                 for row in spec['builds'] for loader in draft.LOADERS]
        self.assertEqual(len(names), 4)
        for loader in draft.LOADERS:
            self.assertIn(f'HibariRail-MTRAddons-{loader}-1.20.1-1.3.2-MTR4.jar', names)
            self.assertIn(f'HibariRail-MTRAddons-{loader}-1.20.4-1.3.2-rc.1-MTR4.jar', names)

    def test_mtr3_targets_have_independent_versions_and_attachments(self):
        self.previous.return_value = ('mod_version_ymtr=1.3.1\nmod_version_mtr3=1.3.1\n'
                                      'mod_version_mtr4=1.3.1\nmod_version_mtr4_1204=')
        previous = draft.config(self.previous.return_value)
        self.assertEqual(self.select(**previous), [])
        for key, game in (('mtr3_1171', '1.17.1'), ('mtr3_1194', '1.19.4')):
            with self.subTest(game=game):
                spec, = self.select(**previous, **{key: '1.4.0'})
                self.assertEqual(spec['builds'], [{'target': key, 'version': '1.4.0', 'sha': SHA}])
                self.assertEqual(spec['versions']['mtr3'], '1.3.1')
                for loader in draft.LOADERS:
                    self.assertEqual(draft.jar_name(key, loader, '1.4.0'),
                                     f'HibariRail-MTRAddons-{loader}-{game}-1.4.0-MTR3.jar')
        spec, = self.select(mtr3_1171='1.4.0-rc.1', mtr3='1.4.0', mtr3_1194='1.4.0')
        names = [name for name, *_ in draft.expected_files(spec)]
        self.assertEqual(len(names), 6)
        self.assertIn(f'{draft.PREFIX}-Forge-1.17.1-1.4.0-rc.1-MTR3.jar', names)
        self.assertIn(f'{draft.PREFIX}-Fabric-1.19.4-1.4.0-MTR3.jar', names)

    def test_six_targets_share_one_draft_with_twelve_attachments(self):
        versions = dict.fromkeys(('ymtr', 'mtr3_1171', 'mtr3', 'mtr3_1194', 'mtr4', 'mtr4_1204'), '1.4.0')
        spec, = self.select(**versions)
        self.assertEqual(spec['tag'], 'v1.4.0')
        self.assertCountEqual([row['target'] for row in spec['builds']], versions)
        names = [name for name, *_ in draft.expected_files(spec)]
        self.assertEqual(len(names), 12)
        for key in versions:
            for loader in draft.LOADERS:
                self.assertEqual(names.count(draft.jar_name(key, loader, '1.4.0')), 1)

    def test_matrix_separates_builds_but_preserves_release_groups(self):
        self.assertEqual(draft.build_matrix([]), [])
        specs = self.select(ymtr='1.3.0', mtr3='1.2.0', mtr4='1.3.0-rc.1')
        self.assertEqual(draft.build_matrix(specs), [
            {'spec': specs[0], 'target': 'ymtr', 'version': '1.3.0', 'sha': SHA},
            {'spec': specs[0], 'target': 'mtr4', 'version': '1.3.0-rc.1', 'sha': SHA},
            {'spec': specs[1], 'target': 'mtr3', 'version': '1.2.0', 'sha': SHA},
        ])

    def test_six_independent_pairs_share_one_pinned_draft_and_require_all_assets(self):
        spec, = self.select(**dict.fromkeys(draft.TARGETS, '1.3.2'))
        rows = draft.build_matrix([spec])
        self.assertEqual(len(rows), 6)
        for row in rows:
            for loader in draft.LOADERS:
                path = self.assets / draft.jar_name(row['target'], loader, row['version'])
                with ZipFile(path, 'w') as jar:
                    if loader == 'Fabric':
                        jar.writestr('fabric.mod.json', json.dumps({'id': draft.MOD_ID, 'version': '1.3.2'}))
                    else:
                        jar.writestr('META-INF/mods.toml', f'[[mods]]\nmodId="{draft.MOD_ID}"\nversion="1.3.2"')
        missing = path.rename(self.root / path.name)
        with self.assertRaisesRegex(ValueError, 'Missing jar'):
            draft.attach(spec, self.assets)
        missing.rename(path)
        extra = self.assets / 'other.jar'
        extra.touch()
        with self.assertRaisesRegex(ValueError, 'Unexpected files'):
            draft.attach(spec, self.assets)
        extra.unlink()
        self.api.assert_not_called()
        release = {'id': 42, 'assets': [], 'html_url': 'mock'}

        def github(endpoint, *, data=None, upload=None, pages=False):
            if pages or endpoint.startswith('git/matching-refs/'):
                return []
            if data:
                self.assertTrue(data['draft'])
                self.assertNotIn('tag_name', release)
                release.update(data)
            if upload:
                self.assertEqual(endpoint, 'releases/42/assets')
                payload = upload.read_bytes()
                result = asset(upload.name, payload)
                result['digest'] = 'sha256:' + hashlib.sha256(payload).hexdigest()
                release['assets'].append(result)
                return result
            return release

        self.api.side_effect = github
        pinned = draft.pin_release(spec, draft.destination(spec)['id'])
        with self.assertRaises(ValueError):
            draft.for_target(pinned, 'unknown')
        with self.assertRaises(ValueError):
            draft.pin_release(pinned, 43)
        for row in draft.build_matrix([pinned]):
            pair = draft.for_target(row['spec'], row['target'])
            directory = self.root / row['target']
            directory.mkdir()
            for name, _, _, _ in draft.expected_files(pair):
                (self.assets / name).rename(directory / name)
            draft.attach(pair, directory)
            draft.attach(pair, directory)
        draft.verify_uploaded(pinned)
        self.assertEqual(release['tag_name'], 'v1.3.2')
        self.assertEqual(len(release['assets']), 12)
        self.assertEqual(draft.available(release), {jar.name for jar in self.root.glob('*/*.jar')})
        release['assets'].pop()
        with self.assertRaisesRegex(ValueError, 'Missing release assets'):
            draft.verify_uploaded(pinned)
        release['draft'] = False
        with self.assertRaisesRegex(ValueError, 'Release changed'):
            draft.verify_uploaded(pinned)

    def test_single_target_or_shared_tag(self):
        for target in draft.TARGETS:
            values = {'ymtr': '1.1.1', target: '1.2.0'}
            specs = self.select(**values)
            self.assertEqual(len(specs), 1)
            spec = specs[0]
            self.assertEqual(spec['tag'], 'v1.2.0')
            self.assertEqual(spec['builds'], [{'target': target, 'version': '1.2.0', 'sha': SHA}])
        specs = self.select(**dict.fromkeys(draft.TARGETS, '1.2.0'))
        self.assertEqual(len(specs), 1)
        spec = specs[0]
        self.assertEqual(spec['builds'],
                         [{'target': key, 'version': '1.2.0', 'sha': SHA} for key in draft.TARGETS])

    def test_prerelease_target_joins_the_base_release_tag(self):
        specs = self.select(ymtr='1.3.0', mtr3='1.3.0', mtr4='1.3.0-rc.1')
        self.assertEqual([spec['tag'] for spec in specs], ['v1.3.0'])
        spec = specs[0]
        self.assertEqual(spec['builds'], [
            {'target': 'ymtr', 'version': '1.3.0', 'sha': SHA},
            {'target': 'mtr3', 'version': '1.3.0', 'sha': SHA},
            {'target': 'mtr4', 'version': '1.3.0-rc.1', 'sha': SHA},
        ])
        self.assertEqual(spec['batch_tags'], dict.fromkeys(('ymtr', 'mtr3', 'mtr4'), 'v1.3.0'))
        self.api.side_effect = [[], [], {'id': 1}]
        draft.destination(spec)
        data = self.api.call_args.kwargs['data']
        self.assertEqual((data['name'], data['tag_name']), ('v1.3.0', 'v1.3.0'))
        self.assertFalse(data['prerelease'])
        self.assertNotIn('1.3.0-rc.1', data['body'])

    def test_one_push_can_create_multiple_version_groups(self):
        specs = self.select(ymtr='1.3.0', mtr3='1.2.0', mtr4='1.3.0-rc.1')
        self.assertEqual([spec['tag'] for spec in specs], ['v1.3.0', 'v1.2.0'])
        self.assertEqual([spec['builds'] for spec in specs], [
            [{'target': 'ymtr', 'version': '1.3.0', 'sha': SHA},
             {'target': 'mtr4', 'version': '1.3.0-rc.1', 'sha': SHA}],
            [{'target': 'mtr3', 'version': '1.2.0', 'sha': SHA}],
        ])
        self.assertEqual(specs[0]['batch_tags'], {'ymtr': 'v1.3.0', 'mtr3': 'v1.2.0', 'mtr4': 'v1.3.0'})

    def test_manifest_dispatch_without_tag_creates_all_groups(self):
        (self.root / 'gradle.properties').write_text(
            settings(ymtr='1.3.0', mtr3='1.3.0', mtr4='1.3.0-rc.1'), encoding='utf-8')
        with patch.dict(os.environ, GITHUB_EVENT_NAME='workflow_dispatch', REPAIR_TAG=''):
            specs = draft.plan()
        self.assertEqual([spec['tag'] for spec in specs], ['v1.3.0'])
        self.assertEqual([row['target'] for row in specs[0]['builds']], ['ymtr', 'mtr3', 'mtr4'])
        self.api.assert_not_called()

    def test_retiring_old_branch_does_not_trigger_release(self):
        self.previous.return_value = settings(ymtr='1.1.1') + f'\nmtr_release_source={PIN}'
        self.assertEqual(self.select(ymtr='1.1.1'), [])

    def test_clearing_target_does_not_trigger_release(self):
        self.previous.return_value = settings(ymtr='1.3.0', mtr3='1.3.0', mtr4='1.3.0-rc.1')
        self.assertEqual(self.select(ymtr='1.3.0', mtr3='1.3.0'), [])

    def test_clearing_target_keeps_other_changes(self):
        self.previous.return_value = settings(ymtr='1.3.0', mtr3='1.3.0', mtr4='1.3.0-rc.1')
        specs = self.select(ymtr='1.4.0', mtr3='1.3.0')
        self.assertEqual([spec['tag'] for spec in specs], ['v1.4.0'])
        self.assertEqual(specs[0]['builds'], [{'target': 'ymtr', 'version': '1.4.0', 'sha': SHA}])

    def test_repair_uses_tag_commit_for_original_targets(self):
        tag = 'v1.2.0'
        self.previous.return_value = 'mod_version_ymtr=1.2.0\nmod_version_mtr3=1.2.0'
        self.api.side_effect = [[{'id': 1, 'draft': False, 'tag_name': tag}],
                                {'object': {'type': 'commit', 'sha': PIN}}]
        with patch.dict(os.environ, GITHUB_EVENT_NAME='workflow_dispatch', REPAIR_TAG=tag):
            specs = draft.plan()
            self.assertEqual([row['sha'] for row in draft.build_matrix(specs)], [PIN, PIN])
            self.assertEqual(specs[0]['builds'],
                             [{'target': key, 'version': '1.2.0', 'sha': PIN} for key in ('ymtr', 'mtr3')])

    def test_repair_mtr3_targets_uses_versions_from_tag(self):
        self.previous.return_value = settings(mtr3='1.3.1', mtr3_1171='1.4.0', mtr3_1194='1.4.0-rc.1')
        self.api.side_effect = [[{'id': 1, 'draft': False, 'tag_name': 'v1.4.0'}],
                                {'object': {'type': 'commit', 'sha': PIN}}]
        with patch.dict(os.environ, GITHUB_EVENT_NAME='workflow_dispatch', REPAIR_TAG='v1.4.0'):
            spec, = draft.plan()
        self.assertEqual(spec['builds'], [
            {'target': 'mtr3_1171', 'version': '1.4.0', 'sha': PIN},
            {'target': 'mtr3_1194', 'version': '1.4.0-rc.1', 'sha': PIN},
        ])

    def test_manual_draft_upload_keeps_id_notes_and_existing_files(self):
        self.previous.return_value = settings(ymtr='1.2.0', mtr3='1.2.0')
        files = [draft.jar_name(key, loader, '1.2.0') for key in ('ymtr', 'mtr3') for loader in draft.LOADERS]
        for name in files:
            with ZipFile(self.assets / name, 'w') as jar:
                if 'Fabric' in name:
                    jar.writestr('fabric.mod.json', json.dumps({'id': draft.MOD_ID, 'version': '1.2.0'}))
                else:
                    jar.writestr('META-INF/mods.toml', f'[[mods]]\nmodId="{draft.MOD_ID}"\nversion="1.2.0"')
        release = {'id': 42, 'tag_name': 'v1.2.0', 'draft': True, 'target_commitish': 'main',
                   'name': 'Custom', 'body': 'Notes', 'html_url': 'mock', 'assets': [asset(files[0], (self.assets / files[0]).read_bytes())]}
        uploaded = []

        def github(path, *, pages=False, upload=None):
            if path == 'releases?per_page=100':
                return [release]
            if path == 'git/ref/heads/main':
                return {'object': {'sha': SHA}}
            if path == 'git/matching-refs/tags/v1.2.0':
                return []
            if path == 'releases/42':
                return release
            self.assertEqual(path, 'releases/42/assets')
            uploaded.append(upload.name)
            release['assets'].append(asset(upload.name, upload.read_bytes()))
            return release['assets'][-1]

        self.api.side_effect = github
        with patch.dict(os.environ, GITHUB_EVENT_NAME='workflow_dispatch', REPAIR_TAG='v1.2.0'):
            spec = draft.plan()[0]
            self.assertEqual(spec['release_id'], 42)
            with patch.dict(release['assets'][0], size=1), self.assertRaises(ValueError):
                draft.attach(spec, self.assets)
            self.assertEqual(uploaded, [])
            draft.attach(spec, self.assets)
            draft.attach(spec, self.assets)
            self.assertCountEqual(uploaded, files[1:])
            self.assertEqual((release['name'], release['body']), ('Custom', 'Notes'))
            release['draft'] = False
            with self.assertRaises(ValueError):
                draft.attach(spec, self.assets)

    def test_draft_tag_must_match_commit(self):
        ref = {'ref': 'refs/tags/v1.2.0', 'object': {'type': 'commit', 'sha': SHA}}
        self.api.side_effect = [[ref], [ref], [ref], {'object': {'type': 'commit', 'sha': SHA}}]
        draft.check_draft_tag('v1.2.0', SHA)
        with self.assertRaisesRegex(ValueError, 'targets differ'):
            draft.check_draft_tag('v1.2.0', PIN)
        ref['object'] = {'type': 'tag', 'sha': PIN}
        draft.check_draft_tag('v1.2.0', SHA)

    def test_manual_draft_must_be_unique_and_match_source(self):
        release = {'id': 42, 'tag_name': 'v1.2.0', 'draft': True, 'target_commitish': 'main'}
        with patch.dict(os.environ, GITHUB_EVENT_NAME='workflow_dispatch', REPAIR_TAG='v1.2.0'):
            for replies in ([[]], [[release, release]], [[release], {'object': {'sha': PIN}}]):
                self.api.side_effect = replies
                with self.assertRaises(ValueError):
                    draft.plan()

    def test_conflict_removal_or_invalid_setting(self):
        for values in [{'ymtr': '1.2.0/invalid'}, {},
                       {'ymtr': '1.1.1', 'mtr3': '1.1.1'}]:
            with self.subTest(values=values), self.assertRaises(ValueError):
                self.select(**values)
        with self.assertRaises(ValueError):
            draft.config(settings(ymtr='1.2.0') + '\nmod_version_ymtr=1.2.1')
        with self.assertRaises(ValueError):
            draft.config(settings(ymtr='1.2.0') + '\nmod_version_unknown=1.2.0')

    def test_mtr3_release_filenames_and_older_downloads(self):
        version = '1.2.0'
        names = [f'HibariRail-MTRAddons-{loader}-1.18.2-1.2.0-MTR3.jar' for loader in ('Fabric', 'Forge')]
        self.assertEqual([draft.jar_name('mtr3', loader, version) for loader in draft.LOADERS], names)
        old = [name.replace('-MTR3.jar', '-MTR.jar') for name in names]
        release = {'draft': False, 'tag_name': 'v1.2.0', 'assets': [asset(name) for name in old]}
        self.assertEqual(draft.published_files([release], 'mtr3', version), ('v1.2.0', old))
        release['assets'].extend(asset(name) for name in names)
        self.assertEqual(draft.published_files([release], 'mtr3', version), ('v1.2.0', names))

    def test_unchanged_preview_downloads_link_to_base_release(self):
        names = [draft.jar_name('mtr4', loader, '1.3.0-rc.1') for loader in draft.LOADERS]
        release = {'draft': False, 'tag_name': 'v1.3.0', 'assets': [asset(name) for name in names]}
        self.assertEqual(draft.published_files([release], 'mtr4', '1.3.0-rc.1'), ('v1.3.0', names))

    def test_repair_published_release_attaches_preview_target(self):
        self.previous.return_value = settings(ymtr='1.3.0', mtr3='1.3.0', mtr4='1.3.0-rc.1')
        release = {'id': 42, 'tag_name': 'v1.3.0', 'draft': False, 'target_commitish': 'main',
                   'name': 'v1.3.0', 'body': 'Notes', 'html_url': 'mock', 'assets': []}
        uploaded = []

        def github(path, *, data=None, upload=None, pages=False):
            if path == 'releases?per_page=100':
                return [release]
            if path == 'git/ref/tags/v1.3.0':
                return {'object': {'type': 'commit', 'sha': PIN}}
            if path == 'releases/42':
                return release
            self.assertEqual(path, 'releases/42/assets')
            uploaded.append(upload.name)
            release['assets'].append(asset(upload.name, upload.read_bytes()))
            return release['assets'][-1]

        self.api.side_effect = github
        files = []
        for key, version in (('ymtr', '1.3.0'), ('mtr3', '1.3.0'), ('mtr4', '1.3.0-rc.1')):
            for loader in draft.LOADERS:
                name = draft.jar_name(key, loader, version)
                files.append(name)
                with ZipFile(self.assets / name, 'w') as jar:
                    if loader == 'Fabric':
                        jar.writestr('fabric.mod.json', json.dumps({'id': draft.MOD_ID, 'version': version}))
                    else:
                        jar.writestr('META-INF/mods.toml',
                                     f'[[mods]]\nmodId="{draft.MOD_ID}"\nversion="{version}"')
        with patch.dict(os.environ, GITHUB_EVENT_NAME='workflow_dispatch', REPAIR_TAG='v1.3.0'):
            spec = draft.plan()[0]
            self.assertEqual(spec['release_id'], 42)
            self.assertEqual([row['version'] for row in spec['builds']], ['1.3.0', '1.3.0', '1.3.0-rc.1'])
            draft.attach(spec, self.assets)
        self.assertCountEqual(uploaded, files)

    def test_draft_template_and_previous_published_tag(self):
        releases = [
            {'tag_name': 'v1.2.0', 'draft': False, 'prerelease': False, 'published_at': '2026-01-01T00:00:00Z'},
            {'tag_name': 'v1.4.0', 'draft': True, 'published_at': None},
            {'tag_name': 'v1.3.2-rc.1', 'draft': False, 'prerelease': True, 'published_at': '2026-01-03T00:00:00Z'},
            {'tag_name': 'v1.3.1', 'draft': False, 'prerelease': False, 'published_at': '2026-01-02T00:00:00Z'},
        ]
        body = draft.notes(releases, 'v1.3.2', False)
        self.assertTrue(body.startswith('## 更新内容\n\n'))
        self.assertEqual([line for line in body.splitlines() if line.startswith('### ')],
                         ['### 新增', '### 改进', '### 修复', '### 说明'])
        self.assertIn('【1.17.1 / Forge】', body)
        self.assertTrue(body.endswith(f'**Full Changelog**: https://github.com/{draft.REPO}/compare/v1.3.1...v1.3.2\n'))
        self.assertNotIn('## 下载', body)
        self.assertNotIn('/download/', body)
        self.assertNotIn('.jar', body)
        self.assertNotIn('Full Changelog', draft.notes([], 'v1.0.0', False))
        self.assertNotIn('Full Changelog', draft.notes(releases[1:3], 'v1.3.2', False))
        preview = draft.notes(releases, 'v1.3.2-rc.2+build', True)
        self.assertIn('/compare/v1.3.2-rc.1...v1.3.2-rc.2%2Bbuild', preview)

    def test_legacy_compare_link_and_missing_asset(self):
        old = {'tag_name': '1.20.1-v1.1.1', 'draft': False, 'prerelease': False, 'published_at': '2026-01-01T00:00:00Z',
               'assets': [asset(draft.jar_name('ymtr', loader, '1.1.1')) for loader in draft.LOADERS]}
        spec = self.select(ymtr='1.1.1', mtr3='1.3.0')[0]
        self.api.side_effect = [[old], [], {'id': 1}]
        draft.destination(spec)
        body = self.api.call_args.kwargs['data']['body']
        self.assertIn('/compare/1.20.1-v1.1.1...v1.3.0', body)
        self.assertNotIn('/download/', body)
        old['assets'].pop()
        self.api.side_effect = [[old], []]
        with self.assertRaises(ValueError):
            draft.destination(spec)

    def test_draft_only_and_retry_preserves_notes(self):
        version = '1.2.0-rc.1'
        spec = self.select(ymtr=version)[0]
        files = [draft.jar_name('ymtr', loader, version) for loader in draft.LOADERS]
        with ZipFile(self.assets / files[0], 'w') as jar:
            jar.writestr('fabric.mod.json', json.dumps({'id': draft.MOD_ID, 'version': version}))
        with self.assertRaises(ValueError):
            draft.attach(spec, self.assets)
        self.api.assert_not_called()
        with ZipFile(self.assets / files[1], 'w') as jar:
            jar.writestr('META-INF/mods.toml', f'[[mods]]\nmodId="{draft.MOD_ID}"\nversion="{version}"')
        releases = []

        def github(path, *, data=None, upload=None, pages=False):
            if path.startswith('releases?'):
                return releases
            if path.startswith('git/matching-refs/'):
                return []
            if data:
                self.assertEqual(path, 'releases')
                self.assertTrue(data['draft'] and data['prerelease'])
                self.assertEqual(data['tag_name'], 'v' + version)
                self.assertEqual(data['name'], data['tag_name'])
                self.assertEqual(data['target_commitish'], SHA)
                releases.append(dict(data, assets=[], id=15, html_url='mock'))
            if upload:
                self.assertEqual(path, 'releases/15/assets')
                releases[0]['assets'].append(asset(upload.name, upload.read_bytes()))
                return releases[0]['assets'][-1]
            return releases[0]

        self.api.side_effect = github
        draft.attach(spec, self.assets)
        releases[0]['body'] = 'typed by maintainer'
        releases[0]['assets'].pop()
        draft.attach(spec, self.assets)
        self.assertEqual(len(releases), 1)
        self.assertEqual([a['name'] for a in releases[0]['assets']], files)
        self.assertEqual(releases[0]['body'], 'typed by maintainer')
        releases[0]['draft'] = False
        with self.assertRaises(ValueError):
            draft.attach(spec, self.assets)

    def test_refuse_taken_tag_and_fork(self):
        spec = self.select(ymtr='1.2.0')[0]
        self.api.side_effect = [[], [{'ref': 'refs/tags/v1.2.0'}]]
        with self.assertRaises(ValueError):
            draft.destination(spec)
        with patch.dict(os.environ, GITHUB_REPOSITORY='other/fork'), self.assertRaises(ValueError):
            draft.main()

    def test_repair_uses_original_tag_commit(self):
        tag = '1.20.1-v1.1.1'
        self.api.side_effect = [[{'id': 1, 'draft': False, 'tag_name': tag}],
                                {'object': {'type': 'commit', 'sha': PIN}}]
        with patch.dict(os.environ, GITHUB_EVENT_NAME='workflow_dispatch', REPAIR_TAG=tag):
            self.assertEqual(draft.plan()[0]['builds'],
                             [{'target': 'ymtr', 'version': '1.1.1', 'sha': PIN}])
