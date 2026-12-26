#!/usr/bin/env python3
"""Reuse pinned build inputs from a checksum-verified AndroidAgent release APK."""

import argparse
import json
import shutil
from pathlib import Path
from zipfile import ZipFile


def copy_asset(archive, name, target):
    target.parent.mkdir(parents=True, exist_ok=True)
    with archive.open(name) as source, target.open('wb') as output:
        shutil.copyfileobj(source, output)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('apk', type=Path)
    parser.add_argument('--refresh-terminal', action='store_true',
                        help='Reuse Docker and USB only; the caller will build a fresh terminal runtime')
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    main = root / 'app/src/main'

    with ZipFile(args.apk) as archive:
        for name in archive.namelist():
            path = Path(name)
            if name.endswith('/') or path.is_absolute() or '..' in path.parts:
                continue
            target = main / path
            if name.startswith('assets/docker/') and not name.endswith('/manifest.json'):
                if not name.startswith('assets/docker/demo/'):
                    copy_asset(archive, name, target)
            if not args.refresh_terminal and name.startswith('assets/terminal/'):
                if target.is_file():
                    if target.read_bytes() != archive.read(name):
                        raise SystemExit(f'Base release terminal metadata differs: {name}')
                else:
                    copy_asset(archive, name, target)

        for abi in ('arm64-v8a', 'x86_64'):
            qemu = json.loads((root / 'docker' / f'qemu-libraries-{abi}.json').read_text())
            libraries = set(qemu) | {'libaausb.so'}
            if not args.refresh_terminal:
                manifest = json.loads((main / 'assets/terminal' / abi / 'manifest.json').read_text())
                libraries.update(manifest['native'])
            for library in sorted(libraries):
                copy_asset(archive, f'lib/{abi}/{library}', main / 'jniLibs' / abi / library)

    print(f'Reused pinned assets from {args.apk.name}')


if __name__ == '__main__':
    main()
