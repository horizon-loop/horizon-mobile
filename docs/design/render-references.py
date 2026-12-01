#!/usr/bin/env python3
"""Render the phone design references: docs/design/reference/<screen>-<theme>.png (2x).

Usage: python3 docs/design/render-references.py [<screen>...]   (no args: every artboard, dark and light)

Each artboard of horizon-mobile.bluedoc.json's board is its screen fragment (horizon-mobile.design/<id>.html, which
inlines kit.css) on a page whose :root carries the board theme's tokens: phones at 390 x 844 with the 47/34 safe
areas, other artboards at their own size. Shot with headless Chromium (CHROMIUM_PATH, default
/Applications/Chromium.app) at device scale 2, cropped to the artboard. Needs python3 with Pillow.
"""
import json
import os
import shutil
import subprocess
import sys
import tempfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
DESIGN = os.path.join(HERE, "horizon-mobile.design")
OUT = os.path.join(HERE, "reference")
CHROME = os.environ.get("CHROMIUM_PATH", "/Applications/Chromium.app/Contents/MacOS/Chromium")

doc = json.load(open(os.path.join(HERE, "horizon-mobile.bluedoc.json")))
board = next(b for s in doc["sections"] for b in s.get("blocks", []) if b.get("type") == "board")
wanted = set(sys.argv[1:])
tmp = tempfile.mkdtemp(prefix="hz-phone-ref-")
shutil.copytree(os.path.join(DESIGN, "fonts"), os.path.join(tmp, "fonts"))
try:
    for theme in board["themes"]:
        tokens = ";".join(f"--{k}:{v}" for k, v in theme["tokens"].items())
        for ab in board["artboards"]:
            if wanted and ab["id"] not in wanted:
                continue
            phone = ab.get("device") == "phone"
            w, h = (390, 844) if phone else (ab["w"], ab["h"])
            safe = "--safe-top:47px;--safe-bottom:34px" if phone else "--safe-top:0px;--safe-bottom:0px"
            frag = open(os.path.join(DESIGN, f"{ab['id']}.html")).read()
            html = (
                f"<!doctype html><html><head><meta charset=utf-8><style>:root{{{tokens};{safe}}}html,body{{margin:0}}"
                f"body{{width:{w}px;height:{h}px;overflow:hidden;position:relative}}.screen{{height:{h}px!important}}"
                f"</style></head><body>{frag}</body></html>"
            )
            page = os.path.join(tmp, f"{ab['id']}-{theme['id']}.html")
            open(page, "w").write(html)
            png = os.path.join(OUT, f"{ab['id']}-{theme['id']}.png")
            subprocess.run(
                [CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", f"--window-size=800,{h}",
                 "--force-device-scale-factor=2", "--virtual-time-budget=2000", f"--screenshot={png}", "file://" + page],
                capture_output=True, timeout=90, check=True,
            )
            Image.open(png).crop((0, 0, w * 2, h * 2)).save(png, optimize=True)
            print(os.path.relpath(png, HERE), Image.open(png).size)
finally:
    shutil.rmtree(tmp)
