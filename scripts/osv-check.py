#!/usr/bin/env python3
"""Checks every resolved release dependency against the OSV.dev vulnerability database.

Usage:
    ./gradlew -q :app:dependencies --configuration releaseRuntimeClasspath > deps.txt
    python3 scripts/osv-check.py deps.txt

Exits 1 when any dependency has a known advisory. Only package names and versions are sent to
api.osv.dev; nothing about users or the app's data.
"""
import json
import re
import sys
import urllib.request

LINE = re.compile(r"[+\\]--- ([\w.\-]+):([\w.\-]+):([^\s]+?)(?: -> ([^\s]+))?(?: \([*c]\))?$", re.M)

# Build-time plugins are not in the runtime classpath, so they are listed here and kept in sync
# with gradle/libs.versions.toml by the check below.
def plugin_versions(toml_path="gradle/libs.versions.toml"):
    txt = open(toml_path).read()
    v = dict(re.findall(r'^(\w+) = "([^"]+)"', txt, re.M))
    return [
        ("com.android.tools.build", "gradle", v["agp"]),
        ("org.jetbrains.kotlin", "kotlin-gradle-plugin", v["kotlin"]),
        ("com.google.devtools.ksp", "symbol-processing-gradle-plugin", v["ksp"]),
        ("com.google.dagger", "hilt-android-gradle-plugin", v["hilt"]),
    ]


def main(path):
    deps = set()
    for g, a, ver, forced in LINE.findall(open(path).read()):
        ver = forced or ver
        if ver and not ver.startswith("{"):
            deps.add((g, a, ver))
    deps = sorted(deps) + plugin_versions()
    query = {"queries": [{"package": {"ecosystem": "Maven", "name": f"{g}:{a}"}, "version": v} for g, a, v in deps]}
    req = urllib.request.Request(
        "https://api.osv.dev/v1/querybatch", data=json.dumps(query).encode(), headers={"Content-Type": "application/json"}
    )
    results = json.load(urllib.request.urlopen(req, timeout=60))["results"]
    hits = [(d, [x["id"] for x in r.get("vulns", [])]) for d, r in zip(deps, results) if r.get("vulns")]
    print(f"Checked {len(deps)} packages against OSV.dev")
    for (g, a, v), ids in hits:
        print(f"VULNERABLE  {g}:{a}:{v}  {', '.join(ids)}")
    return 1 if hits else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "deps.txt"))
