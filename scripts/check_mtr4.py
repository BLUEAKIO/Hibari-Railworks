"""Validate MTR 4 members in remapped Hibari archives, including unmapped Mixin descriptors."""
import argparse
from zipfile import ZipFile
from check_ymtr_compat import ROOT, ClassInfo, resolve
from release_version import artifact_version
from prepare_mtr4 import jar_path, verify

SCREEN = 'org/mtr/mod/screen/'
EDITOR = {
    (True, 'EditNameColorScreenBase', 'data', 'Lorg/mtr/core/data/NameColorDataBase;'),
    (True, 'EditStationScreen', 'exitParentList', 'Lorg/mtr/mod/screen/DashboardList;'),
    (True, 'EditStationScreen', 'exitDestinationList', 'Lorg/mtr/mod/screen/DashboardList;'),
    (False, 'EditStationScreen', 'changeEditingExit', '(Lorg/mtr/core/data/StationExit;I)V'),
    (False, 'DashboardList', 'init', '(Ljava/util/function/Consumer;)V'),
    (False, 'EditRouteScreen', 'render', '(Lorg/mtr/mapping/mapper/GraphicsHolder;IIF)V'),
}
for screen in ('EditStationScreen', 'EditRouteScreen'):
    for method in ('init2', 'saveData'):
        EDITOR.add((False, screen, method, '()V'))


def check(loader, version):
    base = ROOT / loader
    output = base / 'build/1.20.1-mtr4/libs' / f'HibariRail-MTRAddons-{loader.title()}-1.20.1-{version}-MTR4.jar'
    verify(loader, jar_path(loader))
    with ZipFile(output) as mod, ZipFile(jar_path(loader)) as mtr:
        refs = {(field, SCREEN + owner, name, desc) for field, owner, name, desc in EDITOR}
        types = set()
        for path in mod.namelist():
            assert not path.startswith(('org/mtr/', 'mtr/')), path
            if path.startswith('dev/hibari/') and path.endswith('.class'):
                info = ClassInfo(mod.read(path))
                assert not any(t.startswith('mtr/') for t in info.classes), path
                types.update(t for t in info.classes if t.startswith('org/mtr/'))
                refs.update(ref for ref in info.references if ref[1].startswith('org/mtr/'))
        assert {SCREEN + 'EditRouteScreen', SCREEN + 'EditStationScreen'} <= types
        route_mixin = ClassInfo(mod.read('dev/hibari/client/mixin/EditRouteScreenMixin.class'))
        assert route_mixin.parent == SCREEN + 'MTRScreenBase'
        assert ('mouseScrolled2', '(DDD)Z') in route_mixin.methods
        refs.add((False, SCREEN + 'EditRouteScreen', 'mouseScrolled2', '(DDD)Z'))
        classes = {}
        queue = types | {ref[1] for ref in refs}
        while queue:
            name = queue.pop()
            if name in classes or not name.startswith('org/mtr/'):
                continue
            cls = classes[name] = ClassInfo(mtr.read(name + '.class'))
            assert cls.major_version <= 61, name
            queue.update([cls.parent, *cls.interfaces])
        missing = sorted(ref for ref in refs if not resolve(classes, ref[1], ref[0], ref[2], ref[3]))
        assert not missing, (loader, missing)
        for field, owner, name, desc in EDITOR:
            cls = classes[SCREEN + owner]
            assert (name, desc) in (cls.fields if field else cls.methods), (loader, owner, name)
        assert (False, SCREEN + 'DashboardList', 'init', '(Ljava/util/function/Consumer;)V') in classes[SCREEN + 'EditStationScreen'].references
        _, flags = resolve(classes, SCREEN + 'EditRouteScreen', False, 'mouseScrolled2', '(DDD)Z')
        assert not flags & 0x0010, 'The MTR scroll callback must remain overridable'
        print(f'{loader}: {len(types)} MTR 4 classes, {len(refs)} members including {len(EDITOR)} Mixin targets validated')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--mod-version')
    version = artifact_version(parser.parse_args().mod_version)
    for platform in ('fabric', 'forge'):
        check(platform, version)
