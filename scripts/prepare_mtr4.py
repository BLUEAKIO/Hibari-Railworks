"""Prepare external MTR 4 development jars for the experimental 1.20.1 target."""
import argparse
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
from zipfile import ZipFile

from release_version import ROOT, build_properties

SOURCE = 'https://github.com/Minecraft-Transit-Railway/Minecraft-Transit-Railway.git'
REVISION = '240524a18d59edeb75cf8040cb209b91b428b5d7'
CHECKOUT = ROOT / '.gradle/upstream-mtr4'
VERSION = build_properties()['mtr4_version']
MINECRAFT = '1.20.1'


def jar_path(loader):
    return ROOT / loader / 'local-deps' / f'MTR-{loader}-{VERSION}+{MINECRAFT}.jar'


def verify(loader, path):
    with ZipFile(path) as archive:
        if loader == 'fabric':
            meta = json.loads(archive.read('fabric.mod.json'))
            identity = meta['id'], meta['version'], meta['depends']['minecraft']
        else:
            text = archive.read('META-INF/mods.toml').decode('utf-8')
            def field(section, name):
                return re.search(rf'(?m)^\s*{name}\s*=\s*"([^"]+)"', section)[1]
            mod, *dependencies = text.split('[[dependencies.mtr]]')
            game = next(d for d in dependencies if field(d, 'modId') == 'minecraft')
            identity = field(mod, 'modId'), field(mod, 'version'), field(game, 'versionRange').strip('[]')
        if identity != ('mtr', VERSION, MINECRAFT):
            raise ValueError(f'{path}: wrong platform or dependency metadata: {identity}')
        archive.getinfo('org/mtr/mod/Init.class')
        archive.getinfo('org/mtr/core/data/ClientData.class')
        bad = archive.testzip()
        if bad:
            raise ValueError(f'{path}: corrupt entry {bad}')


def prepare_sources():
    if VERSION != '4.0.6':
        raise ValueError('Choose a matching upstream revision before changing the development version')
    if not CHECKOUT.exists():
        CHECKOUT.parent.mkdir(parents=True, exist_ok=True)
        subprocess.run(['git', 'init', str(CHECKOUT)], check=True)
        git = ['git', '-C', str(CHECKOUT)]
        subprocess.run([*git, 'sparse-checkout', 'set', '--cone', 'buildSrc', 'fabric/src/main',
                        'forge/src/main', 'gradle', 'libs', 'website'], check=True)
        subprocess.run([*git, 'remote', 'add', 'origin', SOURCE], check=True)
        subprocess.run([*git, 'fetch', '--depth=1', '--filter=blob:none', 'origin', REVISION], check=True)
        subprocess.run([*git, 'checkout', '--detach', 'FETCH_HEAD'], check=True)
    def git_output(*args):
        return subprocess.check_output(['git', *args], cwd=CHECKOUT, encoding='utf-8').strip()
    if not (CHECKOUT / '.git').is_dir() or git_output('rev-parse', 'HEAD') != REVISION:
        raise ValueError(f'Expected the pinned MTR checkout at {CHECKOUT}')
    # Only patch the build tool's drifting dependency. Never modify a developer's source changes.
    build = 'buildSrc/build.gradle'
    original = git_output('show', 'HEAD:' + build)
    fixed = original.replace('commons-io:commons-io:+', 'commons-io:commons-io:2.18.0')
    path = CHECKOUT / build
    current = path.read_text('utf-8').strip()
    if git_output('diff', '--name-only', 'HEAD') not in ('', build) or current not in (original, fixed):
        raise ValueError(f'Unexpected local edits in {CHECKOUT}')
    if current != fixed:
        path.write_text(fixed + '\n', encoding='utf-8')


def build(java_home):
    if not java_home or not (Path(java_home) / 'release').is_file() or not re.search(
            r'^JAVA_VERSION="21[."]', (Path(java_home) / 'release').read_text(), re.M):
        raise ValueError('Pass --jdk21 PATH or set JAVA_HOME to a JDK 21 installation. Also install JDK 17.')
    prepare_sources()
    wrapper = ROOT / ('gradlew.bat' if os.name == 'nt' else 'gradlew')
    command = [str(wrapper), '-p', str(CHECKOUT), f'-Dorg.gradle.java.home={Path(java_home).resolve().as_posix()}',
               f'-PminecraftVersion={MINECRAFT}', f'-Pversion={VERSION}', '-Dfile.encoding=UTF-8',
               '-Dorg.gradle.jvmargs=-Xmx4G -Dfile.encoding=UTF-8', '--max-workers=4', '--console=plain']
    # The upstream Forge setup copies the generated Fabric sources and resources.
    for tasks in [(':fabric:setupFiles',), (':forge:setupFiles',), (':fabric:remapJar', ':forge:shadowJar')]:
        subprocess.run(command + list(tasks), cwd=ROOT, check=True)
    return {'fabric': CHECKOUT / f'fabric/build/libs/fabric-{VERSION}.jar',
            'forge': CHECKOUT / f'forge/build/libs/forge-{VERSION}-all.jar'}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--jdk21', default=os.environ.get('JAVA_HOME'))
    parser.add_argument('--fabric', type=Path, help='Use an existing Fabric runtime jar')
    parser.add_argument('--forge', type=Path, help='Use an existing Forge runtime jar')
    args = parser.parse_args()
    files = {'fabric': args.fabric, 'forge': args.forge}
    missing = []
    for loader, supplied in files.items():
        target = jar_path(loader)
        if target.exists():
            verify(loader, target)
            if supplied and not supplied.samefile(target):
                parser.error(f'{target} already exists; move it aside before switching dependencies')
        else:
            missing.append(loader)
    if any(files[loader] is None for loader in missing):
        artifacts = build(args.jdk21)
        for loader in missing:
            files[loader] = files[loader] or artifacts[loader]
    for loader in missing:
        verify(loader, files[loader])
    for loader in missing:
        target = jar_path(loader)
        target.parent.mkdir(parents=True, exist_ok=True)
        with files[loader].open('rb') as src, target.open('xb') as dest:
            shutil.copyfileobj(src, dest)
    print(f'MTR {VERSION} + {MINECRAFT}: Fabric and Forge development dependencies ready')


if __name__ == '__main__':
    main()
