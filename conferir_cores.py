#!/usr/bin/env python3
"""Checks each screenshot's background color against the ColorCombo palette.

A screenshot with the wrong color is worse than no screenshot: in the README it
would assert a color the app never showed. The color is read from the file
itself, at a corner pixel, and compared with the palette -- the script does not
trust the file name.
"""
import sys
from PIL import Image

# The COMBOS table from ColorCombo.java, in file order (index 0 = combo 1).
HOME = {1: "F4EFE3", 2: "E8DDC8", 3: "E6E5E0", 4: "CCD3D6", 6: "E7D8C3",
        9: "C9DEEB", 10: "F2F0E9", 11: "F2F0E9"}
SEARCH = {1: "E8E1D3", 2: "DCD0BA", 3: "D8D7D2", 4: "C0C9CD", 6: "D9C8B0",
          9: "BBD6E6", 10: "E5E2D9", 11: "E5E2D9"}
# 11 is shot at night, because during the day the app swaps OLED for off-white and
# it would become a copy of 10.
HOME[11] = "000000"
SEARCH[11] = "000000"

SAMPLE_POINTS = [(4, 4), (8, 700), (540, 400), (1075, 1200)]


def background_color(path):
    img = Image.open(path).convert("RGB")
    w, h = img.size
    for x, y in SAMPLE_POINTS:
        px = img.getpixel((min(x, w - 1), min(y, h - 1)))
        return "%02X%02X%02X" % px
    return "??????"


def main(directory="images"):
    errors = 0
    for n in sorted(HOME):
        expected_home = HOME[n]
        expected_search = SEARCH[n]
        # Search has a palette of its own: its background is not the home screen's.
        cases = [("homescreen", {HOME[n]}),
                 ("activitScreen", {HOME[n]}),
                 ("searchScreen", {SEARCH[n]})]
        for prefix, accepted in cases:
            path = f"{directory}/{prefix}{n}.png"
            try:
                found = background_color(path)
            except FileNotFoundError:
                print(f"  MISSING {path}")
                errors += 1
                continue
            if found in accepted:
                print(f"  ok      {prefix}{n}.png  #{found}")
            else:
                expected = "/".join(sorted("#" + c for c in accepted))
                print(f"  WRONG   {prefix}{n}.png  got #{found}, expected {expected}")
                errors += 1
    print(f"\n{errors} file(s) with the wrong color or missing.")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(*sys.argv[1:]))
