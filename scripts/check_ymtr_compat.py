"""Check Hibari release linkage/Mixin targets against all supported YMTR snapshots, without launching Minecraft."""
from pathlib import Path
from zipfile import ZipFile
from release_version import artifact_version
import argparse
import json
import re
import struct

ROOT = Path(__file__).resolve().parents[1]
BASELINE = '1.20.1-3.6.7.1'
VERSIONS = (BASELINE, '1.20.1-3.6.7.2', '1.20.1-3.6.7.4')


class Reader:
    def __init__(self, data):
        self.data, self.pos = data, 0

    def read(self, n):
        result = self.data[self.pos:self.pos + n]
        if len(result) != n:
            raise ValueError('Truncated class file')
        self.pos += n
        return result

    def number(self, fmt):
        return struct.unpack('>' + fmt, self.read(struct.calcsize('>' + fmt)))[0]


class ClassInfo:
    def __init__(self, data):
        r = Reader(data)
        assert r.read(4) == bytes.fromhex('CAFEBABE'), 'Invalid Java class'
        r.read(2)
        self.major_version = r.number('H')
        cp = [None] * r.number('H')
        index = 1
        while index < len(cp):
            tag = r.number('B')
            if tag == 1:
                value = r.read(r.number('H')).decode('utf8', errors='replace')
            elif tag in (3, 4):
                value = r.read(4)
            elif tag in (5, 6):
                cp[index] = (tag, r.read(8))
                index += 2
                continue
            elif tag in (7, 8, 16, 19, 20):
                value = r.number('H')
            elif tag in (9, 10, 11, 12, 17, 18):
                value = r.number('H'), r.number('H')
            elif tag == 15:
                value = r.number('B'), r.number('H')
            else:
                raise ValueError(f'Unsupported constant-pool tag {tag}')
            cp[index] = tag, value
            index += 1
        utf = lambda i: cp[i][1]
        cls = lambda i: utf(cp[i][1]) if i else None
        self.access = r.number('H')
        self.name, self.parent = cls(r.number('H')), cls(r.number('H'))
        self.interfaces = [cls(r.number('H')) for _ in range(r.number('H'))]
        self.fields, self.methods = {}, {}
        for members in (self.fields, self.methods):
            for _ in range(r.number('H')):
                flags, name, descriptor = r.number('H'), utf(r.number('H')), utf(r.number('H'))
                members[name, descriptor] = flags
                for _ in range(r.number('H')):
                    r.read(2)
                    r.read(r.number('I'))
        self.references = set()
        self.classes = {cls(i) for i, item in enumerate(cp) if item and item[0] == 7}
        # Types appearing only in field/method descriptors may have no CONSTANT_Class entry.
        for item in cp:
            if item and item[0] == 1:
                self.classes.update(re.findall(r'L(mtr/[\w$/]+);', item[1]))
        for item in cp:
            if item and item[0] in (9, 10, 11):
                owner, pair = item[1]
                name, descriptor = cp[pair][1]
                self.references.add((item[0] == 9, cls(owner), utf(name), utf(descriptor)))


def read_ymtr(path, platform, version):
    with ZipFile(path) as jar:
        if platform == 'fabric':
            metadata = json.loads(jar.read('fabric.mod.json'))
            assert metadata['id'] == 'mtr' and metadata['version'] == version, path
        else:
            metadata = jar.read('META-INF/mods.toml').decode('utf8')
            assert re.search(r'^modId\s*=\s*"mtr"\s*$', metadata, re.M), path
            actual_version = re.search(r'^version\s*=\s*"([^"]+)"\s*$', metadata, re.M)
            assert actual_version and actual_version[1] == version, path
        classes = {n[:-6]: ClassInfo(jar.read(n)) for n in jar.namelist()
                   if n.startswith('mtr/') and n.endswith('.class')}
        assert classes, f'No YMTR classes in {path}'
        assert all(c.major_version <= 61 for c in classes.values()), f'YMTR requires newer than Java 17: {path}'
        return classes


def resolve(classes, owner, field, name, descriptor, seen=None):
    seen = set() if seen is None else seen
    if owner in seen or owner not in classes:
        return None
    seen.add(owner)
    info = classes[owner]
    members = info.fields if field else info.methods
    if (name, descriptor) in members:
        return owner, members[name, descriptor]
    if name != '<init>':
        for parent in [info.parent, *info.interfaces]:
            found = resolve(classes, parent, field, name, descriptor, seen)
            if found is not None:
                return found
    return None


def check_door_number_rendering(name, info):
    if not name.startswith('dev/hibari/client/render/'):
        return
    assert not name.endswith('/OutsideDoorNumberRenderer.class'), name
    for _, owner, method, _ in info.references:
        assert not (owner == 'dev/hibari/client/network/DoorNumberCache' and method == 'outsideAt'), name


def check(platform, legacy, mod_version):
    baseline = f'{legacy}-3.2.2-hotfix-1' if legacy else BASELINE
    versions = (baseline,) if legacy else VERSIONS
    output = f'build/{legacy}/libs' if legacy else 'build/libs'
    game = baseline.split('-', 1)[0]
    branch = 'MTR3' if legacy else 'YMTR'
    apis = {}
    directory = ROOT / 'local-deps' / ('mtr' if legacy else 'ymtr')
    for version in versions:
        path = directory / f'MTR-{platform}-{version}.jar'
        apis[version] = read_ymtr(path, platform, version)
    jars = list((ROOT / platform / output).glob(f'HibariRail-MTRAddons-{platform.title()}-{game}-{mod_version}-{branch}.jar'))
    assert len(jars) == 1, jars
    references, referenced_classes, targets = set(), set(), set()
    with ZipFile(jars[0]) as jar:
        for name in jar.namelist():
            if name.startswith('dev/hibari/') and name.endswith('.class'):
                info = ClassInfo(jar.read(name))
                check_door_number_rendering(name, info)
                references.update(ref for ref in info.references if ref[1].startswith('mtr/'))
                referenced_classes.update(c for c in info.classes if c.startswith('mtr/'))
        if platform == 'fabric':
            required = baseline if legacy else f'>={baseline} <4.0.0'
            declared = json.loads(jar.read('fabric.mod.json'))['depends']['mtr']
            assert declared == required, (platform, declared, required)
            configs = json.loads(jar.read('fabric.mod.json'))['mixins']
            config_name = 'hibarirail.client.mixins.json'
            assert any(isinstance(entry, dict) and entry.get('config') == config_name for entry in configs), config_name
        else:
            dependencies = jar.read('META-INF/mods.toml').decode('utf8').split('[[dependencies.hibarirail]]')[1:]
            mtr = [entry for entry in dependencies if 'modId="mtr"' in entry]
            required = f'[{baseline}]' if legacy else f'[{baseline},4.0.0)'
            assert len(mtr) == 1 and 'mandatory=true' in mtr[0] and f'versionRange="{required}"' in mtr[0], mtr
            config_name = 'hibarirail.forge.mixins.json'
            assert f'MixinConfigs: {config_name}' in jar.read('META-INF/MANIFEST.MF').decode('utf8'), config_name
        config = json.loads(jar.read(config_name))
        editor_mixins = {'EditNameColorScreenBaseAccessor', 'EditStationScreenMixin', 'EditRouteScreenMixin'}
        assert editor_mixins.issubset(config['client']), f'{platform}: missing YMTR editor hooks'
        package = config['package'].replace('.', '/')
        if legacy:
            targets.update({(True, 'mtr/data/Siding', 'trains', 'Ljava/util/Set;'),
                            (True, 'mtr/data/Train', 'distances', 'Ljava/util/List;'),
                            (True, 'mtr/block/BlockPSDAPGDoorBase$TileEntityPSDAPGDoorBase', 'open', 'I')})
            assert 'hibarirail.mtr.mixins.json' in jar.namelist()
            assert ('DoorModelAccessor' in config['client']) == (game != '1.19.4')
        # Tokyu uses baked leaves. No native renderer calls or texture redirects are needed.
        assert 'RenderPSDAPGDoorMixin' not in config['client'], platform
        renderer = 'dev/hibari/client/render/HoshinoPsdDoorRenderer'
        initializer = 'YmtrClientInitializer' if platform == 'fabric' else 'ForgeDoorClient'
        client = ClassInfo(jar.read(f'dev/hibari/client/render/{initializer}.class'))
        assert (False, renderer, 'tokyu', f'()L{renderer};') in client.references, platform
        for mixin in editor_mixins:
            assert f'{package}/{mixin}.class' in jar.namelist(), f'{platform}: missing {mixin}'
        assert 'dev/hibari/client/screen/StationNumberScreen.class' in jar.namelist(), platform
        for locale in ('en_us', 'zh_cn', 'zh_hk', 'zh_tw'):
            translations = json.loads(jar.read(f'assets/hibarirail/lang/{locale}.json'))
            for key in ('station_numbers', 'station_number', 'line_code', 'route_station_numbers',
                        'no_lines', 'no_route_stations'):
                full_key = f'gui.hibarirail.{key}'
                value = translations.get(full_key, '').strip()
                assert value and value != full_key, f'{platform} {locale}: missing {full_key}'
        # Private/annotation-only Mixin targets are not ordinary JVM references.
        targets.update({
            (True, 'mtr/screen/EditNameColorScreenBase', 'data', 'Lmtr/data/NameColorDataBase;'),
            (True, 'mtr/screen/EditStationScreen', 'exitParentList', 'Lmtr/screen/DashboardList;'),
            (True, 'mtr/screen/EditStationScreen', 'exitDestinationList', 'Lmtr/screen/DashboardList;'),
            (False, 'mtr/screen/EditStationScreen', 'saveData', '()V'),
            (False, 'mtr/screen/EditStationScreen', 'changeEditingExit', '(Ljava/lang/String;I)V'),
            (False, 'mtr/screen/EditRouteScreen', 'saveData', '()V'),
            (False, 'mtr/screen/DashboardList', 'init', '(Ljava/util/function/Consumer;)V'),
        })
        mappings = json.loads(jar.read(config['refmap']))['mappings']
        for editor, methods in [('EditStationScreen', ('init',)), ('EditRouteScreen', ('init', 'render'))]:
            group = mappings[f'{package}/{editor}Mixin']
            for method in methods:
                assert group[method].startswith(f'Lmtr/screen/{editor};'), (editor, method, group)
        for group in mappings.values():
            for value in group.values():
                if isinstance(value, str) and value.startswith('Lmtr/') and ';' in value and '(' in value:
                    owner, member = value[1:].split(';', 1)
                    name, descriptor = member.split('(', 1)
                    targets.add((False, owner, name, '(' + descriptor))
        assert not any(n.startswith('mtr/') for n in jar.namelist()), 'YMTR embedded in Hibari release'
    for version, api in apis.items():
        missing = referenced_classes - api.keys()
        assert not missing, f'{platform} {version}: missing YMTR classes: {sorted(missing)}'
    checked, inherited = 0, 0
    for ref in sorted(references | targets):
        field, owner, name, descriptor = ref
        found = {v: resolve(api, owner, field, name, descriptor) for v, api in apis.items()}
        if not any(found.values()) and ref not in targets:
            # Minecraft-inherited calls are checked by each platform compilation.
            assert len({api[owner].parent for api in apis.values()}) == 1, f'Parent changed: {owner}'
            inherited += 1
            continue
        assert all(found.values()), f'{platform}: incompatible {owner}.{name}{descriptor}: {found}'
        old_flags = found[baseline][1]
        for version, (_, flags) in found.items():
            assert (old_flags & 0x8) == (flags & 0x8), f'{version}: static changed: {owner}.{name}'
            assert (old_flags & 0x7) == (flags & 0x7), f'{version}: visibility changed: {owner}.{name}'
        checked += 1
    print(f'{platform}: {len(referenced_classes)} railway classes, {checked} member references/Mixin targets match '
          f'{", ".join(versions)}; {inherited} Minecraft-inherited references deferred to compilation; '
          f'baseline {baseline}')


if __name__ == '__main__':
    properties = (ROOT / 'gradle.properties').read_text(encoding='utf8')
    defaults = re.findall(r'^ymtr_version[ \t]*=[ \t]*(\S+)', properties, re.M)
    assert defaults == [BASELINE], f'Expected default YMTR {BASELINE}, got {defaults}'
    parser = argparse.ArgumentParser()
    parser.add_argument('--mod-version', help='Check an explicit version instead of the current build')
    parser.add_argument('--legacy', nargs='?', const='1.18.2', choices=('1.17.1', '1.18.2', '1.19.4'), help='Check MTR 3 for this Minecraft version')
    args = parser.parse_args()
    mod_version = artifact_version(args.mod_version)
    for platform in ('fabric', 'forge'):
        check(platform, args.legacy, mod_version)
