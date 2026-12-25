#!/usr/bin/env python3
"""One-shot FLUX source/package rebrand. Keeps upstream attribution URLs intact."""
from pathlib import Path
import subprocess

root = Path(".")
tracked = subprocess.check_output(["git", "ls-files", "-z"]).decode().split("\0")
skip_parts = {".git", "third_party"}
preserve = {
    "https://github.com/Comett1225/AbsentMotion": "__UPSTREAM_REPO__",
    "https://absentmotion.com": "__UPSTREAM_SITE__",
}
replacements = [
    ("app.absentmotion", "app.flux"),
    ("app/absentmotion", "app/flux"),
    ("app\\\\absentmotion", "app\\\\flux"),
    ("Java_app_absentmotion", "Java_app_flux"),
    ("ABSENTMOTION", "FLUX"),
    ("AbsentMotion", "FLUX"),
    ("absentmotion", "flux"),
]
changed = 0
for name in tracked:
    if not name:
        continue
    path = Path(name)
    if any(part in skip_parts for part in path.parts) or (".github" in path.parts and "workflows" in path.parts) or path.name in {"LICENSE", "NOTICE", "README.md"}:
        continue
    try:
        data = path.read_bytes()
        if b"\0" in data:
            continue
        text = data.decode("utf-8")
    except (OSError, UnicodeDecodeError):
        continue
    original = text
    for url, token in preserve.items():
        text = text.replace(url, token)
    for old, new in replacements:
        text = text.replace(old, new)
    for url, token in preserve.items():
        text = text.replace(token, url)
    if text != original:
        path.write_text(text, encoding="utf-8", newline="")
        changed += 1

# Rename tracked paths bottom-up so parent directories move only after their children.
for name in sorted((n for n in tracked if n), key=lambda s: s.count("/"), reverse=True):
    path = Path(name)
    if any(part in skip_parts for part in path.parts) or (".github" in path.parts and "workflows" in path.parts):
        continue
    if not path.exists():
        continue
    new_name = name.replace("AbsentMotion", "FLUX").replace("ABSENTMOTION", "FLUX").replace("absentmotion", "flux")
    if new_name != name:
        target = Path(new_name)
        target.parent.mkdir(parents=True, exist_ok=True)
        if path != target and path.exists():
            path.rename(target)

print(f"Rebranded {changed} text files and renamed matching paths.")
