#!/usr/bin/env python3
"""Validates the project's Agent Skills setup. Exits 1 on any error.

Checks:
  1. Every .agents/skills/<dir>/SKILL.md has frontmatter with name == <dir> (lowercase, hyphens,
     max 64 chars) and a description of 1-1024 characters; names are unique.
  2. Third-party skills match .agents/skills/third-party.lock.json byte for byte (SHA-256), so
     upstream instructions are never modified silently, and each is listed in docs/THIRD_PARTY_SKILLS.md.
  3. Project-owned skills carry `metadata.owner: lull`.
  4. .kiro/skills/<name> is a symlink to ../../.agents/skills/<name> for every skill (Kiro IDE and Web).
  5. Repository paths and skill names cited in AGENTS.md, CLAUDE.md and project-owned skills exist.
"""
import hashlib
import json
import os
import re
import sys


ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SKILLS = os.path.join(ROOT, ".agents", "skills")
NAME_RE = re.compile(r"^[a-z0-9]+(-[a-z0-9]+)*$")
PATH_ROOTS = ("app/", "docs/", "scripts/", ".github/", "gradle/", ".agents/", ".kiro/")
errors, notes = [], []


def parse_simple_yaml(block):
    """Enough YAML for skill frontmatter: top-level `key: value` and one level of nested mappings."""
    out, parent = {}, None
    for line in block.splitlines():
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        m = re.match(r"^(\s*)([A-Za-z0-9_-]+):\s*(.*)$", line)
        if not m:
            return None
        indent, key, value = m.groups()
        value = value.strip()
        if len(value) >= 2 and value[0] == value[-1] and value[0] in "\"'":
            value = value[1:-1]
        if indent and parent is not None:
            out[parent][key] = value
        elif value == "":
            out[key], parent = {}, key
        else:
            out[key], parent = value, None
    return out


def frontmatter(path):
    text = open(path, encoding="utf-8").read()
    if not text.startswith("---\n"):
        return None, text
    end = text.find("\n---", 4)
    return (parse_simple_yaml(text[4:end]) if end > 0 else None), text


def cited_paths(text):
    for token in re.findall(r"`([^`\s]+)`", text):
        token = token.rstrip(".,:;)")
        # Generated build outputs (app/build/...) don't exist in a fresh checkout, so they aren't checked.
        if token.startswith(PATH_ROOTS) and "/build/" not in token and not re.search(r"[<>*{}$]|\.\.\.", token):
            yield token.split("#")[0]


lock = json.load(open(os.path.join(SKILLS, "third-party.lock.json")))["skills"]
registry = open(os.path.join(ROOT, "docs", "THIRD_PARTY_SKILLS.md"), encoding="utf-8").read()
names = []

for d in sorted(os.listdir(SKILLS)):
    p = os.path.join(SKILLS, d)
    if not os.path.isdir(p):
        continue
    sk = os.path.join(p, "SKILL.md")
    if not os.path.isfile(sk):
        errors.append(f"{d}: missing SKILL.md")
        continue
    fm, text = frontmatter(sk)
    if not isinstance(fm, dict):
        errors.append(f"{d}: SKILL.md has no YAML frontmatter")
        continue
    name, desc = fm.get("name"), fm.get("description")
    if name != d:
        errors.append(f"{d}: name '{name}' does not match the folder")
    if not isinstance(name, str) or not NAME_RE.match(name) or len(name) > 64:
        errors.append(f"{d}: invalid name '{name}'")
    if not isinstance(desc, str) or not 1 <= len(desc) <= 1024:
        errors.append(f"{d}: description must be 1-1024 characters (got {len(desc or '')})")
    names.append(name)

    if d in lock:
        for rel, meta in lock[d]["files"].items():
            f = os.path.join(p, rel)
            if not os.path.isfile(f):
                errors.append(f"{d}: vendored file missing: {rel}")
            elif hashlib.sha256(open(f, "rb").read()).hexdigest() != meta["sha256"]:
                errors.append(f"{d}: vendored file modified: {rel} (update THIRD_PARTY_SKILLS.md and the lock file if intended)")
        extra = {os.path.relpath(os.path.join(r, x), p) for r, _, fs in os.walk(p) for x in fs} - set(lock[d]["files"])
        if extra:
            errors.append(f"{d}: files not in the lock file: {sorted(extra)}")
        if f"`{d}`" not in registry:
            errors.append(f"{d}: third-party skill not listed in docs/THIRD_PARTY_SKILLS.md")
    else:
        if (fm.get("metadata") or {}).get("owner") != "lull":
            errors.append(f"{d}: project-owned skill needs metadata.owner: lull (or an entry in the lock file)")
        for path in cited_paths(text):
            if not os.path.exists(os.path.join(ROOT, path)):
                errors.append(f"{d}: cites missing path {path}")

    link = os.path.join(ROOT, ".kiro", "skills", d)
    if not os.path.islink(link) or os.readlink(link) != f"../../.agents/skills/{d}" or not os.path.isfile(os.path.join(link, "SKILL.md")):
        errors.append(f".kiro/skills/{d}: missing or wrong symlink (expected ../../.agents/skills/{d})")

dupes = {n for n in names if names.count(n) > 1}
if dupes:
    errors.append(f"duplicate skill names: {sorted(dupes)}")
for stale in set(lock) - set(names):
    errors.append(f"lock file lists {stale}, which is not installed")

kiro = os.path.join(ROOT, ".kiro", "skills")
for d in os.listdir(kiro) if os.path.isdir(kiro) else []:
    if d not in names:
        errors.append(f".kiro/skills/{d}: no matching skill in .agents/skills")

for doc in ("AGENTS.md", "CLAUDE.md"):
    text = open(os.path.join(ROOT, doc), encoding="utf-8").read()
    for path in cited_paths(text):
        if not os.path.exists(os.path.join(ROOT, path)):
            errors.append(f"{doc}: cites missing path {path}")
    for ref in set(re.findall(r"`([a-z0-9]+(?:-[a-z0-9]+)+)`", text)):
        if ref not in names and not os.path.exists(os.path.join(ROOT, ref)):
            notes.append(f"{doc}: `{ref}` is not a skill name (fine if it isn't meant to be)")

print(f"{len(names)} skills checked ({len([n for n in names if n in lock])} third-party, {len([n for n in names if n not in lock])} project-owned)")
for n in notes:
    print("NOTE ", n)
for e in errors:
    print("ERROR", e)
print("OK" if not errors else f"{len(errors)} error(s)")
sys.exit(1 if errors else 0)
