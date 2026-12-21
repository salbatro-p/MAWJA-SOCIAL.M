"""Check the archived APKs and the payload of a fresh build of the 2.0 baseline."""
import hashlib
import os
import subprocess
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BUILD = ROOT / "build"
BT = Path(os.environ.get("BUILD_TOOLS") or Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0")
CERT = "5fd49fa6f313dd65c30651244855b684f6f3814ac3cfc36b14d89dd47ecc0526"


def payload(path):
    with zipfile.ZipFile(path) as apk:
        names = apk.namelist()
        if len(names) != len(set(names)) or apk.testzip() is not None:
            raise SystemExit(f"Duplicate or unreadable entry in {path}")
        return {n: hashlib.sha256(apk.read(n)).digest()
                for n in names if not n.startswith("META-INF/")}


for name in ("Mawja.apk", "Mawja-2.0.apk"):
    path = BUILD / "originals" / name
    result = subprocess.check_output([BT / "apksigner", "verify", "--verbose",
                                      "--print-certs", path], text=True)
    required = ["Verified using v2 scheme (APK Signature Scheme v2): true",
                "Verified using v3 scheme (APK Signature Scheme v3): true",
                "Number of signers: 1", "Signer #1 certificate SHA-256 digest: " + CERT]
    if not set(required).issubset(result.splitlines()):
        raise SystemExit(f"Unexpected signing information for {name}")
    print(f"{name}  original certificate and v2/v3 signatures OK")

original = payload(BUILD / "originals/Mawja-2.0.apk")
rebuilt = payload(BUILD / "Mawja.apk")
changed = sorted(k for k in original.keys() | rebuilt.keys() if original.get(k) != rebuilt.get(k))
if changed:
    raise SystemExit("Differences from 2.0 (expected after source changes): " + ", ".join(changed))
print(f"All {len(original)} Android payload entries match the archived 2.0 APK")
