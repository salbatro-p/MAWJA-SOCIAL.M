#!/usr/bin/env python3
"""Recover both original test APKs and both source ZIPs without a signing key or Android SDK."""
import hashlib
import json
import subprocess
import zipfile
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ARCHIVE = ROOT / "releases"
OUTPUT = ROOT / "build" / "originals"


def recover_20():
    """Reinsert the four DEFLATE streams into the original signed ZIP layout."""
    folder = ARCHIVE / "2.0"
    layout = json.loads((folder / "layout.json").read_text(encoding="utf-8"))
    data = (folder / "mawja.bin").read_bytes()
    cursor = 0
    result = bytearray()
    subprocess.run(["bash", ROOT / "third_party/fetch.sh", "webrtc"], check=True)
    aar = ROOT / "third_party/webrtc-150.7871.10.aar"
    with zipfile.ZipFile(aar) as lib:
        for item in layout["apk_members"]:
            offset = item["offset"]
            result.extend(data[cursor:offset])
            cursor = offset
            pack = zlib.compressobj(6, zlib.DEFLATED, -15)
            body = pack.compress(lib.read(item["member"])) + pack.flush()
            if len(body) != item["length"]:
                raise SystemExit("DEFLATE output differs. Use standard zlib on Linux or WSL.")
            result.extend(body)
    result.extend(data[cursor:])
    source = (folder / "source.bin").read_bytes()
    pos = layout["source_aar_offset"]
    return result, source[:pos] + aar.read_bytes() + source[pos:]


def main():
    checks = ARCHIVE.joinpath("SHA256SUMS").read_text(encoding="ascii").splitlines()
    expected = {name: digest for digest, name in (line.split() for line in checks)}
    apk, source = recover_20()
    originals = {
        "Mawja.apk": (ARCHIVE / "0.1/Mawja.apk").read_bytes(),
        "Mawja-Source.zip": (ARCHIVE / "0.1/Mawja-Source.zip").read_bytes(),
        "Mawja-2.0.apk": apk,
        "Mawja-2.0-Source.zip": source,
    }
    if originals.keys() != expected.keys():
        raise SystemExit("Unexpected file list in SHA256SUMS")
    for name, data in originals.items():
        if hashlib.sha256(data).hexdigest() != expected[name]:
            raise SystemExit(f"SHA-256 mismatch for {name}. No new file written.")
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, data in originals.items():
        path = OUTPUT / name
        if path.exists() and path.read_bytes() != data:
            raise SystemExit(f"Refusing to replace unrelated file {path}")
        if not path.exists():
            with path.open("xb") as f:
                f.write(data)
        print(f"{path.relative_to(ROOT)}  SHA-256 OK")


if __name__ == "__main__":
    main()
