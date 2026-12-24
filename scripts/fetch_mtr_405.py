from pathlib import Path
import shutil
from tempfile import TemporaryDirectory
from urllib.request import urlopen

from fetch_mtr_1182 import verify


FILES = {
    'fabric': ('5cxaj3g8', 'ea35ca7e5ee2c7c7c77b51cbe1658a0d87fbaa6f3f2b5129d5341ab2badd759cdd43c36903bd6360be2f0c8854fb8124bfdd64e27864384abc47bab9ae47f0cc'),
    'forge': ('R05lh1Ys', 'dfbdd1a3cb6506b1979ac48b2622c5a79735592ccc3d382c1f673a1e68f0d1d2ddb37262840e21249838f423abdd73d075125a38d025b8048da880b1563d531b'),
}


def main():
    directory = Path(__file__).resolve().parents[1] / 'local-deps' / 'mtr'
    directory.mkdir(parents=True, exist_ok=True)
    for loader, (version, digest) in FILES.items():
        jar = directory / f'MTR-{loader}-4.0.5+1.20.1.jar'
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
