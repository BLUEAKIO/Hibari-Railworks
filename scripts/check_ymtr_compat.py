"""Check Hibari release linkage/Mixin targets against both YMTR APIs, without launching Minecraft."""
from pathlib import Path
from zipfile import ZipFile
import json
import re
import struct

ROOT = Path(__file__).resolve().parents[1]
BASELINE = '1.20.1-3.6.7.1'
CANDIDATE = '1.20.1-3.6.7.2'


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


def check(platform):
    paths = ([ROOT / f'run/mods/MTR-fabric-{BASELINE}.jar',
              ROOT / f'fabric/local-deps/MTR-fabric-{CANDIDATE}.jar'] if platform == 'fabric' else
             [ROOT / f'forge/local-deps/MTR-forge-{v}.jar' for v in (BASELINE, CANDIDATE)])
    apis = [read_ymtr(path, platform, version) for path, version in zip(paths, (BASELINE, CANDIDATE))]
    jars = [p for p in (ROOT / platform / 'build/libs').glob(f'Hibari-Railworks-{platform.title()}-*.jar')
            if not p.name.endswith(('-sources.jar', '-dev.jar'))]
    assert len(jars) == 1, jars
    references, referenced_classes, targets = set(), set(), set()
    with ZipFile(jars[0]) as jar:
        for name in jar.namelist():
            if name.startswith('dev/hibari/') and name.endswith('.class'):
                info = ClassInfo(jar.read(name))
                references.update(ref for ref in info.references if ref[1].startswith('mtr/'))
                referenced_classes.update(c for c in info.classes if c.startswith('mtr/'))
        if platform == 'fabric':
            assert json.loads(jar.read('fabric.mod.json'))['depends']['mtr'] == '>=' + BASELINE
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
            mappings = json.loads(jar.read('hibarirail.client.refmap.json'))['mappings']
            for group in mappings.values():
                for value in group.values():
                    if isinstance(value, str) and value.startswith('Lmtr/') and ';' in value and '(' in value:
                        owner, member = value[1:].split(';', 1)
                        name, descriptor = member.split('(', 1)
                        targets.add((False, owner, name, '(' + descriptor))
        else:
            assert f'versionRange="[{BASELINE},)"' in jar.read('META-INF/mods.toml').decode('utf8')
            # Forge's native route-editor event adapter reads this non-Minecraft field reflectively.
            targets.add((True, 'mtr/screen/EditNameColorScreenBase', 'data', 'Lmtr/data/NameColorDataBase;'))
        assert not any(n.startswith('mtr/') for n in jar.namelist()), 'YMTR embedded in Hibari release'
    for owner in referenced_classes:
        assert all(owner in api for api in apis), f'Missing YMTR class {owner}'
    checked, inherited = 0, 0
    for ref in sorted(references | targets):
        field, owner, name, descriptor = ref
        found = [resolve(api, owner, field, name, descriptor) for api in apis]
        if not any(found) and ref not in targets:
            # Minecraft-inherited calls are checked by each platform compilation.
            assert all(owner in api for api in apis), owner
            assert apis[0][owner].parent == apis[1][owner].parent, owner
            inherited += 1
            continue
        assert all(found), f'{platform}: incompatible {owner}.{name}{descriptor}: {found}'
        old_flags, new_flags = found[0][1], found[1][1]
        assert (old_flags & 0x8) == (new_flags & 0x8), f'Static changed: {owner}.{name}'
        assert (old_flags & 0x7) == (new_flags & 0x7), f'Visibility changed: {owner}.{name}'
        checked += 1
    print(f'{platform}: {len(referenced_classes)} YMTR classes, {checked} member references/Mixin targets match '
          f'3.6.7.1 and 3.6.7.2; {inherited} Minecraft-inherited references deferred to compilation; minimum unchanged')


if __name__ == '__main__':
    for platform in ('fabric', 'forge'):
        check(platform)
