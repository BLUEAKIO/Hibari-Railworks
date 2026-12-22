"""Install the pinned original MTR 3 development dependencies, never inside a Hibari JAR."""
import hashlib
from pathlib import Path
import shutil
import tempfile
from urllib.request import urlopen

FILES = {
    'fabric': ('KD7TXFaw', 'cb9bcaeca40fa872ae6f05d146e00c1480f3601e9a4dbdf39caf6acbe78039a047dbcb7423a6ee94266d646d6924113476c003c76599a3c4e1168df4989d5917'),
    'forge': ('aF2FI7ui', '2bd47ba72888b6932c5c7d1ed6d1e8f779b4112befea7bddcd2175fb25852b3cbd24509eda13ef8eecf6421e24cbdb24b8cdb7b9998e3f530dba6d08dfd55bc9'),
}


def verify(path, digest):
    with path.open('rb') as file:
        hasher = hashlib.sha512()
        for chunk in iter(lambda: file.read(1024 * 1024), b''):
            hasher.update(chunk)
    if hasher.hexdigest() != digest:
        raise ValueError(f'SHA-512 mismatch: {path}')


def main():
    directory = Path(__file__).resolve().parents[1] / 'local-deps' / 'mtr'
    directory.mkdir(parents=True, exist_ok=True)
    for loader, (version, digest) in FILES.items():
        jar = directory / f'MTR-{loader}-1.18.2-3.2.2-hotfix-1.jar'
        if not jar.exists():
            url = f'https://cdn.modrinth.com/data/XKPAmI6u/versions/{version}/{jar.name}'
            with tempfile.TemporaryDirectory(dir=directory) as tmp:
                download = Path(tmp) / jar.name
                with urlopen(url, timeout=90) as response, download.open('wb') as out:
                    shutil.copyfileobj(response, out)
                verify(download, digest)
                download.rename(jar)
        verify(jar, digest)
        print(f'{jar.name}: SHA-512 OK')


if __name__ == '__main__':
    main()
