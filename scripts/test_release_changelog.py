import base64
import json
import unittest
from unittest.mock import patch

import release_changelog as changelog
import release_draft as draft


def published(record, tag):
    return {
        'tag_name': tag, 'draft': False, 'prerelease': record['prerelease'],
        'published_at': record['publishedAt'], 'body': record['body'],
        'assets': [{'name': name, 'state': 'uploaded', 'size': 1024} for name in record['files']],
    }


class ReleaseChangelogTest(unittest.TestCase):
    def test_reviewed_history_matches_snapshot_and_live_releases(self):
        history = json.loads(changelog.HISTORY.read_text(encoding='utf-8'))
        snapshot = json.loads((changelog.ROOT / 'changelog/changelog.json').read_text(encoding='utf-8'))
        self.assertEqual(changelog.export_feed(), snapshot)
        self.assertEqual(len(snapshot['releases']), 5)
        self.assertEqual(sum(len(row['changes']) for row in snapshot['releases']), 34)
        self.assertEqual(sum(len(record['files']) for record in history.values()), 20)
        self.assertEqual({row['tag'] for row in snapshot['releases']}, set(history))
        self.assertNotIn('github.com/', json.dumps(snapshot))
        releases = [published(record, tag) for tag, record in history.items()]
        self.assertEqual(changelog.export_feed(reversed(releases)), snapshot)
        for row in snapshot['releases']:
            self.assertTrue(all(any('一' <= character <= '龥' for character in entry['text'])
                                for entry in row['changes']))
        preview = next(row for row in snapshot['releases'] if row['tag'] == 'v1.3.0')
        self.assertEqual(next(target['modVersion'] for target in preview['targets']
                              if target['branch'] == 'MTR4'), '1.3.0-rc.1')
        self.assertIn({'type': 'improved', 'text': '同步上述屏蔽门设置、广州屏蔽门配置与线路车站编号编辑更新。',
                       'scope': {'minecraft': ['1.18.2'], 'branches': ['MTR3']}}, preview['changes'])

    def test_new_release_uses_only_uploaded_jars_and_tag_properties(self):
        versions = {'ymtr': '1.4.0', 'mtr4_1204': '1.4.0-rc.1'}
        body = ('## 更新内容' + chr(10) + '### 新增' + chr(10) +
                '- 【1.20.4 / MTR4】新增实验版本' + chr(10) +
                '### 修复' + chr(10) + '- 【Forge】修复客户端显示' + chr(10) +
                '**Full Changelog**: https://github.com/BLUEAKIO/Hibari-Railworks/compare/v1.3.1...v1.4.0')
        files = [draft.jar_name(key, loader, version) for key, version in versions.items()
                 for loader in draft.LOADERS]
        release = {'tag_name': 'v1.4.0', 'draft': False, 'prerelease': False,
                   'published_at': '2027-01-01T00:00:00Z', 'body': body,
                   'assets': [{'name': name, 'state': 'uploaded', 'size': 1024} for name in files]}
        release['assets'].append({'name': 'source.jar', 'state': 'new', 'size': 1})
        props = b'ymtr_version=1.20.1-3.6.7.1' + bytes([10]) + b'mtr4_version=4.0.5'
        with patch.object(draft, 'api', return_value={'content': base64.b64encode(props)}) as api:
            exported, = changelog.export_feed([{'draft': True}, release])['releases']
        api.assert_called_once_with('contents/gradle.properties?ref=refs%2Ftags%2Fv1.4.0')
        self.assertEqual(len(exported['targets']), 2)
        self.assertEqual(exported['changes'][0]['scope'], {'minecraft': ['1.20.4'], 'branches': ['MTR4']})
        self.assertEqual(exported['changes'][1]['scope'], {'loaders': ['forge']})

    def test_changed_historical_notes_and_assets_are_checked(self):
        history = json.loads(changelog.HISTORY.read_text(encoding='utf-8'))
        release = published(history['v1.3.1'], 'v1.3.1')
        release['body'] = '## 更新内容' + chr(10) + '### 修复' + chr(10) + '- 修复后的文案'
        row, = changelog.export_feed([release])['releases']
        self.assertEqual(row['changes'], [{'type': 'fixed', 'text': '修复后的文案', 'scope': {}}])
        release['assets'].pop()
        with self.assertRaisesRegex(ValueError, '历史安装包'):
            changelog.export_feed([release])
        with self.assertRaisesRegex(ValueError, '重复'):
            changelog.export_feed([release, release])

    def test_invalid_format_or_unmatched_scope_fails(self):
        targets = json.loads(changelog.HISTORY.read_text(encoding='utf-8'))['v1.3.1']['targets']
        body = '### 修复\r\n- 修复显示\r\n### 说明\r\n- 非强制更新\r\n**Full Changelog**: link'
        self.assertEqual([item['text'] for item in changelog.parse_notes(body, targets)],
                         ['修复显示', '非强制更新'])
        for body in ('没有分类' + chr(10) + '- 修复显示',
                     '## 更新内容' + chr(10) + '### 不明分类' + chr(10) + '- 修复显示',
                     '## 更新内容' + chr(10) + '### 修复' + chr(10) + '- 【1.17.1】修复显示',
                     '## 更新内容' + chr(10) + '### 修复' + chr(10) + '<!-- 占位 -->'):
            with self.subTest(body=body), self.assertRaises(ValueError):
                changelog.parse_notes(body, targets)


if __name__ == '__main__':
    unittest.main()
