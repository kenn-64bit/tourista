#!/usr/bin/env python3
"""Convert the 1600 px medal PNGs to 1024 px WebP named by landmark id (spec section 4).

Reads the landmark ids and field colours from LAKBAY_FINAL.md, matches artwork by number (01 to 10),
and refuses to write anything if a front image's field colour differs from the spec.
Needs Pillow (a developer tool; the app and the verifier do not depend on it).

Usage: python3 tools/medals/convert_medals.py
"""
import re
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SPEC = ROOT / "LAKBAY_FINAL.md"
SRC = ROOT / "Cavite medals final artwork" / "png"
OUT = ROOT / "app" / "src" / "main" / "assets" / "medals"
SIZE = 1024


def spec_rows():
    text = SPEC.read_text(encoding="utf-8")
    ids = {int(n): i for n, i in re.findall(r"^\| (\d+) \| `([\w-]+)` \| .+ \| [\d.]+, [\d.]+ \| \d+ \|$", text, re.M)}
    colours = {int(n): c for n, i, c in re.findall(r"^\| (\d+) \| `([\w-]+)` \| (?:Hexagon|Round) \| .*?`(#[0-9A-Fa-f]{6})` \|", text, re.M)}
    if sorted(ids) != list(range(1, 11)) or sorted(colours) != list(range(1, 11)):
        sys.exit(f"could not read 10 landmarks and colours from the spec: {sorted(ids)} {sorted(colours)}")
    return ids, colours


def find(number, side):
    hits = [p for p in sorted(SRC.glob(f"{number:02d}-*-{side}.png")) if "no-flag" not in p.name]
    if len(hits) != 1:
        sys.exit(f"expected exactly one {side} image for medal {number:02d}, found {[h.name for h in hits]}")
    return hits[0]


def main():
    ids, colours = spec_rows()
    plan = []
    for n in range(1, 11):
        want = tuple(int(colours[n][i:i + 2], 16) for i in (1, 3, 5))
        front, back = find(n, "front"), find(n, "back")
        img = Image.open(front).convert("RGBA")
        for xy in ((800, 79), (800, 1521)):  # field band at the top and bottom of the medal
            got = img.getpixel(xy)[:3]
            if max(abs(a - b) for a, b in zip(got, want)) > 2:
                sys.exit(f"medal {n:02d} ({ids[n]}): {front.name} field colour {got} is not the spec colour {want}; wrong image for this landmark?")
        plan.append((ids[n], front, back))
    OUT.mkdir(parents=True, exist_ok=True)
    for old in OUT.glob("*.webp"):
        old.unlink()
    for lid, front, back in plan:
        for src, name in ((front, f"{lid}.webp"), (back, f"{lid}-back.webp")):
            im = Image.open(src).convert("RGBA").resize((SIZE, SIZE), Image.LANCZOS)
            if im.getpixel((2, 2))[3] != 0:
                sys.exit(f"{src.name}: transparent corner was lost")
            im.save(OUT / name, "WEBP", lossless=True, quality=100, method=6)
            print(f"{src.name:50} -> {name:32} {(OUT / name).stat().st_size // 1024} KB")
    print(f"wrote {len(plan) * 2} files to {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
