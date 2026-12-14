#!/usr/bin/env python3
"""Measures the on-screen contrast of every visible text element on a connected Android device.

For the screen currently shown, it reads the UI tree (uiautomator), takes a screenshot, and for each
node with text crops its bounds, finds the background colour (the most common colour in the box)
and the text colour (the frequent colour that differs most from it), and computes the WCAG contrast
ratio. Works with Compose: text nodes carry their bounds in the UI tree.

Usage:
    python3 scripts/contrast-audit.py <label> [--out DIR]     # audit the current screen
Prints one line per text element below 4.5:1 (WARN, normal text) or below 3:1 (FAIL), and a summary.
Needs adb and Pillow. Turn animations off first so nothing is captured mid-motion:
    adb shell settings put global animator_duration_scale 0
"""
import collections
import io
import json
import os
import re
import subprocess
import sys

from PIL import Image


def adb(*args, binary=False):
    out = subprocess.run(["adb", *args], capture_output=True, check=True).stdout
    return out if binary else out.decode("utf-8", "replace")


def lum(c):
    def ch(v):
        v /= 255
        return v / 12.92 if v <= 0.03928 else ((v + 0.055) / 1.055) ** 2.4
    r, g, b = c[:3]
    return 0.2126 * ch(r) + 0.7152 * ch(g) + 0.0722 * ch(b)


def ratio(a, b):
    hi, lo = sorted((lum(a), lum(b)), reverse=True)
    return (hi + 0.05) / (lo + 0.05)


def measure(img, box):
    x1, y1, x2, y2 = box
    crop = img.crop((x1, y1, x2, y2)).convert("RGB")
    if crop.width * crop.height > 250_000:
        crop = crop.resize((crop.width // 2, crop.height // 2))
    q = collections.Counter((r >> 3 << 3, g >> 3 << 3, b >> 3 << 3) for r, g, b in (crop.get_flattened_data() if hasattr(crop, "get_flattened_data") else crop.getdata()))
    total = sum(q.values())
    bg, _ = q.most_common(1)[0]
    # Text strokes are a minority of pixels; ignore colours under 1.5 % (anti-aliasing fringes).
    cands = [c for c, n in q.most_common(12) if n / total >= 0.015 and c != bg]
    if not cands:  # small text in a wide box: accept thinner strokes
        cands = [c for c, n in q.most_common(16) if n / total >= 0.004 and c != bg]
    if not cands:
        return None
    fg = max(cands, key=lambda c: ratio(c, bg))
    return bg, fg, ratio(bg, fg)


def main():
    label = sys.argv[1] if len(sys.argv) > 1 else "screen"
    out_dir = sys.argv[sys.argv.index("--out") + 1] if "--out" in sys.argv else None
    adb("shell", "uiautomator", "dump", "/sdcard/ca.xml")
    xml = adb("shell", "cat", "/sdcard/ca.xml")
    img = Image.open(io.BytesIO(adb("exec-out", "screencap", "-p", binary=True)))
    if out_dir:
        os.makedirs(out_dir, exist_ok=True)
        img.save(os.path.join(out_dir, f"{label}.png"))
    W, H = img.size
    rows, worst = [], 99.0
    for m in re.finditer(r'<node [^>]*?text="([^"]+)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
        text = m.group(1)
        x1, y1, x2, y2 = (int(v) for v in m.groups()[1:])
        x1, y1, x2, y2 = max(0, x1), max(0, y1), min(W, x2), min(H, y2)
        if x2 - x1 < 6 or y2 - y1 < 6:
            continue
        r = measure(img, (x1, y1, x2, y2))
        if r is None:
            rows.append(("NOTEXT", text, None, None, 0.0))
            continue
        bg, fg, cr = r
        worst = min(worst, cr)
        level = "FAIL" if cr < 3.0 else "WARN" if cr < 4.5 else "ok"
        rows.append((level, text, bg, fg, cr))
    bad = [r for r in rows if r[0] in ("FAIL", "WARN", "NOTEXT")]
    for level, text, bg, fg, cr in bad:
        hexc = lambda c: "#%02X%02X%02X" % c if c else "-"
        print(f"{level:6} {cr:5.2f}  bg {hexc(bg)}  fg {hexc(fg)}  [{label}] {text[:70]}")
    print(json.dumps({"screen": label, "texts": len(rows), "fail": sum(r[0] == "FAIL" for r in rows),
                      "warn": sum(r[0] == "WARN" for r in rows), "notext": sum(r[0] == "NOTEXT" for r in rows),
                      "worst": round(worst, 2)}))


if __name__ == "__main__":
    main()
