"""Install the pinned original MTR 3 development dependencies, never inside a Hibari JAR."""
import argparse
import hashlib
from pathlib import Path
import shutil
import tempfile
from urllib.request import urlopen

FILES = {
    '1.17.1': {
        'fabric': ('wT190mxx', '5e93b65530956b1255115cef8e93f819ac4ccb01ccb4173c4747d42771c25e956b46a3534c4a9aa53fee24eb1b705e81526e10e9b8fd2fe66059bfe5841e4eea'),
        'forge': ('bUgsbKUr', '7878fa6b157f26eb528e6b670a8458dd3374a592c14b648d17f57cab9e30f99666dd29cb3a1f26ccfc911d43b44f336478749430e995c705322c10d2d1e1bbde'),
    },
    '1.18.2': {
        'fabric': ('KD7TXFaw', 'cb9bcaeca40fa872ae6f05d146e00c1480f3601e9a4dbdf39caf6acbe78039a047dbcb7423a6ee94266d646d6924113476c003c76599a3c4e1168df4989d5917'),
        'forge': ('aF2FI7ui', '2bd47ba72888b6932c5c7d1ed6d1e8f779b4112befea7bddcd2175fb25852b3cbd24509eda13ef8eecf6421e24cbdb24b8cdb7b9998e3f530dba6d08dfd55bc9'),
    },
    '1.19.4': {
        'fabric': ('UT2U5yfn', '31e2ccf305952aad2eef1acb80e0df8e8aa1be5a6f0a03ad5728911359eadbfa7ed078486cfb1dbe973a0184b77880cda1781733af34d2f7567b100b8ce0d0b4'),
        'forge': ('PP5puu9Z', 'ebd61018b4e9adc6fd097965b5dadc688415d688b0ddeddd2ba21457da3f0104d5fff161373df1a2bb76fc1c458f39f20dce9ab8bf44bc7ac35a30f5f9d49442'),
    },
}


def verify(path, digest):
    with path.open('rb') as file:
        hasher = hashlib.sha512()
        for chunk in iter(lambda: file.read(1024 * 1024), b''):
            hasher.update(chunk)
    if hasher.hexdigest() != digest:
        raise ValueError(f'SHA-512 mismatch: {path}')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('minecraft', nargs='?', choices=FILES, default='1.18.2')
    game = parser.parse_args().minecraft
    directory = Path(__file__).resolve().parents[1] / 'local-deps' / 'mtr'
    directory.mkdir(parents=True, exist_ok=True)
    for loader, (version, digest) in FILES[game].items():
        jar = directory / f'MTR-{loader}-{game}-3.2.2-hotfix-1.jar'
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
