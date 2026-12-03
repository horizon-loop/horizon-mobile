#!/usr/bin/env python3
"""Compare native gallery screenshots against the design references.

Usage: python3 tools/compare.py <native-dir> [--out <dir>]
Pairs `<native-dir>/<screen>-<theme>.png` with `docs/design/reference/<screen>-<theme>.png` (2x, 780x1688 for
phone screens; the agent components' `blueprint-phone`, `question-phone`, `finding-phone` and `decisioncard-*-phone`
are the web repo's 1x shots of its narrow layout), resizes the native image to the reference size, and prints the share
of pixels whose largest channel difference exceeds 24/255, with the target: the component board (`components`) is held
to the stories' 3%, the screens and the agent components to 5%. With --out, writes reference | native | diff sheets.
Needs Pillow. Phone shots: Android
`android/build/hz-shots`, Compose on iOS `android/build/hz-shots-ios`, SwiftUI `ios/build/hz-shots`.

Desktop: python3 tools/compare.py --desktop <native-dir> [--out <dir>]
Pairs `<native-dir>/<story-id>-<theme>.png` with the web references in `docs/desktop/reference` (stories and screens
listed in its manifest.json, 2x; see docs/desktop/README.md), scored the same way. Each line also shows the target
(stories <= 3%, screens <= 5%) and, when the native shot's size differs from the reference, both sizes: shoot each
story at the manifest's CSS size.

Any reference directory: python3 tools/compare.py <native-dir> --ref <dir> [--out <dir>]
Pairs `<native-dir>/<name>.png` with each same-named `<dir>/<name>.png` (for example a renderer against an earlier
revision's shots of the same harness), scored the same way against the phone screens' 5%; when the sizes differ the
native shot is resized to the reference and the line shows both sizes.

Scores are a guide, not a gate: fonts hint differently per platform (2-6% is anti-aliasing and text metrics);
a score above ~12% usually means a real layout or colour difference. Always open the sheet.
"""
import argparse
import json
import sys
from pathlib import Path

from PIL import Image, ImageChops

ROOT = Path(__file__).resolve().parent.parent
REF = ROOT / "docs/design/reference"
DESKTOP_REF = ROOT / "docs/desktop/reference"
TARGET = {"story": 0.03, "screen": 0.05}
PHONE_STORIES = {"components"}


def score(ref, native):
    native = native.convert("RGB").resize(ref.size, Image.LANCZOS)
    diff = ImageChops.difference(ref.convert("RGB"), native)
    mask = diff.convert("L").point(lambda v: 255 if v > 24 else 0)
    hits = mask.histogram()[255]
    return hits / (ref.width * ref.height), native, mask


def write_sheet(out, stem, ref, native, mask):
    sheet = Image.new("RGB", (ref.width * 3 + 40, ref.height), (128, 128, 128))
    sheet.paste(ref.convert("RGB"), (0, 0))
    sheet.paste(native, (ref.width + 20, 0))
    sheet.paste(Image.merge("RGB", (mask, mask.point(lambda v: 0), mask.point(lambda v: 0))), (ref.width * 2 + 40, 0))
    sheet.save(out / f"{stem}.sheet.png")


def compare(ref_paths, native_dir, out):
    """Scores each reference against the same-named native shot: [(stem, score or None, native size or None)]."""
    rows = []
    for ref_path in ref_paths:
        native_path = native_dir / ref_path.name
        if not native_path.exists():
            rows.append((ref_path.stem, None, None))
            continue
        ref = Image.open(ref_path)
        raw = Image.open(native_path)
        s, native, mask = score(ref, raw)
        rows.append((ref_path.stem, s, raw.size))
        if out:
            write_sheet(out, ref_path.stem, ref, native, mask)
    return rows


def desktop(native_dir, out):
    manifest = json.loads((DESKTOP_REF / "manifest.json").read_text())
    kinds, refs = {}, []
    for story_id, entry in manifest["stories"].items():
        for theme in manifest["themes"]:
            if theme not in entry["files"]:
                continue  # a story shot in one theme only (blueprint-opened)
            path = DESKTOP_REF / entry["files"][theme]
            kinds[path.stem] = "screen" if entry["wave"] == "screen" else "story"
            refs.append(path)
    over = 0
    for stem, s, size in compare(refs, native_dir, out):
        if s is None:
            print(f"missing         {stem}")
            continue
        target = TARGET[kinds[stem]]
        ref_size = Image.open(DESKTOP_REF / f"{stem}.png").size
        note = "" if size == ref_size else f"  (native {size[0]}x{size[1]}, reference {ref_size[0]}x{ref_size[1]})"
        over += s > target
        print(f"{s * 100:6.2f}% {'over' if s > target else 'ok  '}  {stem}{note}")
    print(f"{over} over target (stories {TARGET['story']:.0%}, screens {TARGET['screen']:.0%})")


def reference(ref_dir, native_dir, out):
    over, target = 0, TARGET["screen"]
    for stem, s, size in compare(sorted(ref_dir.glob("*.png")), native_dir, out):
        if s is None:
            print(f"missing         {stem}")
            continue
        ref_size = Image.open(ref_dir / f"{stem}.png").size
        note = "" if size == ref_size else f"  (native {size[0]}x{size[1]}, reference {ref_size[0]}x{ref_size[1]})"
        over += s > target
        print(f"{s * 100:6.2f}% {'over' if s > target else 'ok  '}  {stem}{note}")
    print(f"{over} over target ({target:.0%})")


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("native_dir", type=Path, help="directory of native shots (<screen>-<theme>.png, desktop: <story-id>-<theme>.png)")
    parser.add_argument("--out", type=Path, help="write reference | native | diff sheets here")
    parser.add_argument("--desktop", action="store_true", help="score against the desktop web references (docs/desktop/reference/manifest.json)")
    parser.add_argument("--ref", type=Path, help="score against the same-named shots in this directory instead")
    args = parser.parse_args()
    if args.out:
        args.out.mkdir(parents=True, exist_ok=True)
    if args.desktop:
        desktop(args.native_dir, args.out)
        return
    if args.ref:
        reference(args.ref, args.native_dir, args.out)
        return
    over = 0
    for name, s, _ in compare(sorted(REF.glob("*.png")), args.native_dir, args.out):
        if s is None:
            print(f"missing         {name}")
            continue
        target = TARGET["story" if name.rsplit("-", 1)[0] in PHONE_STORIES else "screen"]
        over += s > target
        print(f"{s * 100:6.2f}% {'over' if s > target else 'ok  '}  {name}")
    print(f"{over} over target (components {TARGET['story']:.0%}, screens {TARGET['screen']:.0%})")


if __name__ == "__main__":
    main()
