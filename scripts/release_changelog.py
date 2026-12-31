"""Export the reviewed Release history as a website changelog."""
import argparse
import base64
import json
import re
from pathlib import Path
from urllib.parse import quote

import release_draft as draft
from release_version import ROOT, parse_version


HISTORY = Path(__file__).with_name('release_history.json')
TYPES = {'新增': 'added', '改进': 'improved', '修复': 'fixed', '说明': 'note'}
RAILWAYS = {'YMTR': 'YMTR', 'MTR3': 'MTR', 'MTR4': 'MTR'}


def change(kind, text, selector, targets):
    scope = {}
    tokens = [value.strip() for value in selector.replace('／', '/').replace('、', '/').split('/') if value.strip()]
    for token in tokens:
        if re.fullmatch('[0-9]+[.][0-9]+[.][0-9]+', token):
            field = 'minecraft'
        elif token.upper() in RAILWAYS:
            field, token = 'branches', token.upper()
        elif token.lower() in ('fabric', 'forge'):
            field, token = 'loaders', token.lower()
        else:
            raise ValueError(f'未知适用范围：{token!r}')
        values = scope.setdefault(field, [])
        draft.require(token not in values, f'重复标记：{token}')
        values.append(token)
    matched = [target for target in targets
               if target['minecraft'] in scope.get('minecraft', [target['minecraft']])
               and target['branch'] in scope.get('branches', [target['branch']])
               and set(target['loaders']).intersection(scope.get('loaders', target['loaders']))]
    available = {'minecraft': {target['minecraft'] for target in matched},
                 'branches': {target['branch'] for target in matched},
                 'loaders': {loader for target in matched for loader in target['loaders']}}
    for field, values in scope.items():
        draft.require(set(values) <= available[field], f'本次没有对应的安装包：{selector}')
    draft.require(kind in TYPES.values() and text.strip(), '分类或内容为空')
    return {'type': kind, 'text': text.strip(), 'scope': scope}


def parse_notes(body, targets):
    lines = body.splitlines()
    start = next((index for index, line in enumerate(lines) if line.strip()), 0)
    if lines and lines[start].strip() == '## 更新内容':
        start += 1
    kind = None
    changes = []
    for number, line in enumerate(lines[start:], start + 1):
        stripped = line.strip()
        if not stripped or stripped.startswith('<!--') and stripped.endswith('-->'):
            continue
        if stripped.startswith('**Full Changelog**:'):
            continue
        if stripped.startswith('### '):
            kind = TYPES.get(stripped[4:].strip())
            draft.require(kind, f'第 {number} 行：未知分类 {stripped}')
        elif kind and line.startswith('- '):
            item = line[2:].strip()
            selector = ''
            if item.startswith('【'):
                selector, end, item = item[1:].partition('】')
                draft.require(end and selector.strip(), f'第 {number} 行：范围标记有误')
            changes.append(change(kind, item, selector, targets))
        elif kind and changes and line.startswith('  ') and changes[-1]['type'] == kind:
            changes[-1]['text'] += chr(10) + stripped
        else:
            raise ValueError(f'第 {number} 行：请使用三级分类标题和列表')
    draft.require(changes, '更新日志为空')
    return changes


def tag_properties(tag):
    response = draft.api('contents/gradle.properties?ref=' + quote('refs/tags/' + tag, safe=''))
    source = base64.b64decode(response['content']).decode('utf-8')
    return {key.strip(): value.strip() for key, value in
            (line.split('=', 1) for line in source.splitlines() if '=' in line)}


def release_targets(files, version, properties):
    targets = {}
    supported = {(game, branch) for game, branch, _ in draft.TARGETS.values()}
    pattern = re.escape(draft.PREFIX) + '-(Fabric|Forge)-([0-9]+[.][0-9]+[.][0-9]+)-(.+)-(YMTR|MTR3|MTR4)[.]jar'
    for name in files:
        match = re.fullmatch(pattern, name)
        draft.require(match, f'未识别的安装包：{name}')
        loader, game, package, branch = match.groups()
        draft.require((game, branch) in supported, f'未知发布组合：{name}')
        parse_version('v' + package, game)
        draft.require(package == version or draft.release_base(package) == version, f'附件版本不匹配：{name}')
        railway_version = (properties['ymtr_version'].removeprefix(game + '-') + '+' if branch == 'YMTR'
                           else properties['mtr4_version'] if branch == 'MTR4' else '3.2.2-hotfix-1')
        target = targets.setdefault((game, branch), {
            'minecraft': game, 'branch': branch, 'railwayVersion': railway_version,
            'modVersion': package, 'loaders': [],
        })
        draft.require(target['modVersion'] == package and loader.lower() not in target['loaders'],
                      f'同一组合的附件重复或版本不一致：{name}')
        target['loaders'].append(loader.lower())
    draft.require(targets, '没有已上传的安装包')
    return list(targets.values())


def export_release(tag, record, release=None):
    game = tag.partition('-')[0] if not tag.startswith('v') else '1.20.1'
    version = parse_version(tag, game)
    if release is None:
        draft.require(record is not None, f'没有历史底稿：{tag}')
        published, prerelease = record['publishedAt'], record['prerelease']
        body, targets = record['body'], record['targets']
    else:
        published, prerelease = release['published_at'], release['prerelease']
        body = release['body'] or ''
        files = sorted(name for name in draft.available(release)
                       if name.endswith('.jar') and not name.endswith(('-sources.jar', '-javadoc.jar')))
        if record:
            draft.require(files == record['files'], '历史安装包已变更，请复核历史底稿')
            targets = record['targets']
        else:
            targets = release_targets(files, version, tag_properties(tag))
    return {
        'tag': tag, 'version': version, 'type': 'prerelease' if prerelease else 'release',
        'publishedAt': published,
        'targets': [{'railway': RAILWAYS[target['branch']], **target} for target in targets],
        'changes': parse_notes(body, targets),
    }


def export_feed(releases=None):
    history = json.loads(HISTORY.read_text(encoding='utf-8'))
    if releases is None:
        selected = dict.fromkeys(history)
    else:
        selected = {}
        for release in releases:
            if release['draft'] or not release['published_at']:
                continue
            tag = release['tag_name']
            draft.require(tag not in selected, f'重复的 Release：{tag}')
            selected[tag] = release
    rows = []
    for tag, release in selected.items():
        try:
            rows.append(export_release(tag, history.get(tag), release))
        except (KeyError, ValueError) as error:
            raise ValueError(f'{tag}: {error}') from error
    draft.require(rows, '没有可导出的已发布版本')
    rows.sort(key=lambda row: (row['publishedAt'], row['tag']), reverse=True)
    return {'schemaVersion': 1, 'releases': rows}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--github', action='store_true', help='读取 GitHub 已发布版本')
    parser.add_argument('--output', type=Path, default=ROOT / 'build/changelog/changelog.json')
    args = parser.parse_args()
    releases = draft.api('releases?per_page=100', pages=True) if args.github else None
    feed = export_feed(releases)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(feed, ensure_ascii=False, indent=2) + chr(10), encoding='utf-8', newline=chr(10))
    entries = sum(len(row['changes']) for row in feed['releases'])
    print(f'Exported {len(feed["releases"])} releases and {entries} entries to {args.output}')


if __name__ == '__main__':
    main()
