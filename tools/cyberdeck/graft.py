#!/usr/bin/env python3
"""Builds CyberDeck's APK body from two APKs of the same source tag.

The official DroidDeck release APK carries the prepared Linux runtime (assets/, lib/) that only builds on Linux CI.
This takes everything from it except the parts this checkout compiles (dex, resources, manifest), which come
from the locally built APK, plus any asset the local build adds that the official APK lacks (CyberDeck's font
licenses). Signatures are dropped; sign the result afterwards.

Usage: graft.py <official.apk> <local-unsigned.apk> <out.apk>
"""
import sys
import zipfile


def ours(name: str) -> bool:
    return (name == "AndroidManifest.xml" or name == "resources.arsc" or name.startswith("res/")
            or (name.startswith("classes") and name.endswith(".dex")))


# Features CyberDeck leaves out to stay lighter: Syncthing (save sync), whose tab is removed from NavTabs.ALL.
DROPPED = {"lib/arm64-v8a/libsyncthingnative.so"}


def signature(name: str) -> bool:
    return name.startswith("META-INF/") and name.rsplit(".", 1)[-1] in ("SF", "RSA", "DSA", "EC", "MF")


def main(official_path: str, local_path: str, out_path: str) -> None:
    with zipfile.ZipFile(official_path) as official, zipfile.ZipFile(local_path) as local, \
            zipfile.ZipFile(out_path, "w") as out:
        official_names = {i.filename for i in official.infolist()}
        written = set()
        for info in local.infolist():
            name = info.filename
            if signature(name):
                continue
            if ours(name) or (name.startswith("assets/") and name not in official_names):
                out.writestr(info, local.read(info), compress_type=info.compress_type)
                written.add(name)
        for info in official.infolist():
            name = info.filename
            if signature(name) or ours(name) or name in written or name in DROPPED:
                continue
            out.writestr(info, official.read(info), compress_type=info.compress_type)
            written.add(name)
    missing = [n for n in official_names if not signature(n) and not ours(n) and n not in written and n not in DROPPED]
    assert not missing, missing
    print(f"grafted: {len(written)} entries")


if __name__ == "__main__":
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    main(*sys.argv[1:])
