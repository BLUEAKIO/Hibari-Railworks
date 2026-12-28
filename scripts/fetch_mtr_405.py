from pathlib import Path
import argparse
import shutil
from tempfile import TemporaryDirectory
from urllib.request import urlopen

from fetch_mtr_1182 import verify


FILES = {
    '1.20.1': {
        'fabric': ('5cxaj3g8', 'ea35ca7e5ee2c7c7c77b51cbe1658a0d87fbaa6f3f2b5129d5341ab2badd759cdd43c36903bd6360be2f0c8854fb8124bfdd64e27864384abc47bab9ae47f0cc'),
        'forge': ('R05lh1Ys', 'dfbdd1a3cb6506b1979ac48b2622c5a79735592ccc3d382c1f673a1e68f0d1d2ddb37262840e21249838f423abdd73d075125a38d025b8048da880b1563d531b'),
    },
    '1.20.4': {
        'fabric': ('Xurz5xWy', 'a88a39094d5a95f426bd555818ae6d21f669da2f83a95d30b272c61449f90a0da730b39dd83547feac2fe280cdc3afbd85381d394e0ff394e5a1456dba2a16be'),
        'forge': ('UZffT2wi', '77b4c9dbf46d1a24b8dd431b08aa13216d580ce1424add5c15a428a3d9cc004536b9be1c4cf408662956a299a1b1c0c974225e27a4f991d628ca20c93e84878e'),
    },
}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('minecraft', nargs='?', choices=FILES, default='1.20.1')
    game = parser.parse_args().minecraft
    directory = Path(__file__).resolve().parents[1] / 'local-deps' / 'mtr'
    directory.mkdir(parents=True, exist_ok=True)
    for loader, (version, digest) in FILES[game].items():
        jar = directory / f'MTR-{loader}-4.0.5+{game}.jar'
        if not jar.exists():
            url = f'https://cdn.modrinth.com/data/XKPAmI6u/versions/{version}/{jar.name.replace("+", "%2B")}'
            with TemporaryDirectory(dir=directory) as tmp:
                download = Path(tmp) / jar.name
                with urlopen(url, timeout=90) as response, download.open('wb') as output:
                    shutil.copyfileobj(response, output)
                verify(download, digest)
                download.rename(jar)
        verify(jar, digest)
        print(f'{jar.name}: SHA-512 OK')


if __name__ == '__main__':
    main()
