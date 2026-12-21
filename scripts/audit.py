"""Local repository checks. Works with Git checkouts and extracted source archives."""
import re
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
errors = []
if (ROOT / ".git").exists():
    files = subprocess.check_output(["git", "ls-files", "-z"], cwd=ROOT, text=True)
    for name in filter(None, files.split("\0")):
        if name == "releases/0.1/Mawja.apk":
            continue
        if re.search(r"(^|/)(build/|\.env($|\.)|local\.properties$|keystore\.properties$)"
                     r"|\.(jks|p12|pfx|keystore|mwa|key|pem|aar|jar|apk|idsig|db)$", name, re.I):
            errors.append(f"Unexpected tracked file: {name}")
for base in [ROOT, ROOT / "docs", ROOT / "releases", ROOT / "third_party", ROOT / ".github"]:
    for doc in (base.glob("*.md") if base == ROOT else base.rglob("*.md")):
        for link in re.findall(r"\]\(([^)]+)\)", doc.read_text(encoding="utf-8")):
            if link.startswith(("https://", "http://", "#")):
                continue
            target = (doc.parent / link.split("#")[0]).resolve()
            if not target.is_relative_to(ROOT) or not target.exists():
                errors.append(f"Broken path in {doc.relative_to(ROOT)}: {link}")
if errors:
    raise SystemExit("\n".join(errors))
print("Local Markdown paths checked" + (" and Git file policy passed" if (ROOT / ".git").exists() else ""))
