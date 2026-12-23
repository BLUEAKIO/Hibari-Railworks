"""Check release inputs and archive entries without publishing the retired names."""

from argparse import ArgumentParser
from functools import lru_cache
from hashlib import sha256
from pathlib import Path
import re
import subprocess
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[1]
RETIRED = {
    'd5647005d31dcbb66ff531c5e097544a03558bc538b9c65ee2539594886ffbc0',
    '57e977a95cf59ae8f089919dcfbc532ba2e4e10f51985f89366a0f539b9e341d',
    'fa7f5914b2630e3e10d23bdfdb16541dcdcf6e73be642ee52b575685371c7080',
    'ac5f7d89cbb585b72ced4b75de7447040bcb58f2d8ae6e7b979c68ac3203ae06',
}
EMBEDDED_IMAGE = re.compile(r'data:image/[\w.+-]+;base64,[A-Za-z0-9+/=]+')
WORD = re.compile(r'[a-zA-Z]{2,}|(?=([\u3400-\u9fff]{4}))')
CAMEL = re.compile(r'(?<=[a-z])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])')


@lru_cache(maxsize=32768)
def retired(word):
    return sha256(word.casefold().encode()).hexdigest() in RETIRED


def check_text(name, text):
    if 'base64,' in text:
        text = EMBEDDED_IMAGE.sub('', text)
    for match in WORD.finditer(text.replace('-P', ' ').replace('-D', ' ')):
        word = match.group(1) or match.group()
        if retired(word[:7]) or any(retired(part) for part in CAMEL.split(word)):
            raise ValueError(f'Retired identifier in {name}, line {text.count(chr(10), 0, match.start()) + 1}')


def check_file(name, read):
    check_text(name, name)
    if name.startswith('docs/'):
        raise ValueError(f'Internal documentation: {name}')
    if name.endswith(('.png', '.ttf', '.otf', '.jar', '.jpg', '.gif', '/')):
        return
    data = read()
    if name.endswith('.class'):
        data = re.sub(rb'[^\x20-\x7e\x80-\xff]+', b' ', data)
    check_text(name, data.decode('utf-8', errors='replace'))


def check_sources(root=ROOT):
    files = subprocess.check_output(['git', 'ls-files', '-z', '--cached', '--others', '--exclude-standard'], cwd=root)
    for name in files.decode().split('\0'):
        path = root / name
        if path.is_file():
            check_file(name, path.read_bytes)


def check_archive(archive):
    check_text('archive filename', Path(archive.filename).name)
    for entry in archive.infolist():
        check_file(entry.filename, lambda: archive.read(entry))


if __name__ == '__main__':
    parser = ArgumentParser(description=__doc__)
    parser.add_argument('--source-root', type=Path, default=ROOT)
    parser.add_argument('archives', nargs='*', type=Path)
    args = parser.parse_args()
    check_sources(args.source_root)
    for filename in args.archives:
        with ZipFile(filename) as jar:
            check_archive(jar)
    print(f'Public names verified: {args.source_root.resolve().name} and {len(args.archives)} archives')
