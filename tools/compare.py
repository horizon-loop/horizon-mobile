#!/usr/bin/env python3
"""Compare native gallery screenshots against the design references.

Usage: python3 tools/compare.py <native-dir> [--out <dir>]
Pairs `<native-dir>/<screen>-<theme>.png` with `docs/design/reference/<screen>-<theme>.png` (both 2x, 780x1688 for
phone screens), resizes the native image to the reference size, and prints the share of pixels whose largest channel
difference exceeds 24/255. With --out, writes reference | native | diff sheets. Needs Pillow.

Scores are a guide, not a gate: fonts hint differently per platform (2-6% is anti-aliasing and text metrics);
a score above ~12% usually means a real layout or colour difference. Always open the sheet.
"""
import sys
from pathlib import Path

from PIL import Image, ImageChops

ROOT = Path(__file__).resolve().parent.parent
REF = ROOT / "docs/design/reference"


def score(ref, native):
    native = native.convert("RGB").resize(ref.size, Image.LANCZOS)
    diff = ImageChops.difference(ref.convert("RGB"), native)
    mask = diff.convert("L").point(lambda v: 255 if v > 24 else 0)
    hits = mask.histogram()[255]
    return hits / (ref.width * ref.height), native, mask


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    native_dir = Path(sys.argv[1])
    out = Path(sys.argv[sys.argv.index("--out") + 1]) if "--out" in sys.argv else None
    if out:
        out.mkdir(parents=True, exist_ok=True)
    rows = []
    for ref_path in sorted(REF.glob("*.png")):
        native_path = native_dir / ref_path.name
        if not native_path.exists():
            rows.append((ref_path.stem, None))
            continue
        ref = Image.open(ref_path)
        s, native, mask = score(ref, Image.open(native_path))
        rows.append((ref_path.stem, s))
        if out:
            sheet = Image.new("RGB", (ref.width * 3 + 40, ref.height), (128, 128, 128))
            sheet.paste(ref.convert("RGB"), (0, 0))
            sheet.paste(native, (ref.width + 20, 0))
            sheet.paste(Image.merge("RGB", (mask, mask.point(lambda v: 0), mask.point(lambda v: 0))), (ref.width * 2 + 40, 0))
            sheet.save(out / f"{ref_path.stem}.sheet.png")
    for name, s in rows:
        print(f"{'missing' if s is None else f'{s * 100:6.2f}%'}  {name}")


if __name__ == "__main__":
    main()
