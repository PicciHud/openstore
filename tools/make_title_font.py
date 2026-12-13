#!/usr/bin/env python3
"""Build app/src/main/res/font/roboto_flex_title.ttf, the font of OpenStore titles.

Source: Roboto Flex 3.200 (SIL Open Font License 1.1), file
fonts/variable/RobotoFlex[GRAD,XOPQ,XTRA,YOPQ,YTAS,YTDE,YTFI,YTLC,YTUC,opsz,slnt,wdth,wght].ttf
from https://github.com/googlefonts/roboto-flex/releases/download/3.200/roboto-flex-fonts.zip
(zip SHA-256 6b2b14e11308c7d3e8388b623cf740c46b872e7519198e0cff8062e52b75239b).

The variable font is pinned to one static instance (width 118, weight 800, optical size 36, the
other axes at their defaults), so titles look the same on every Android version, and reduced to
Latin, Greek, Cyrillic and common punctuation. Hinting is dropped. Requires fontTools (MIT),
tested with 4.67.0:

    pip install fonttools==4.67.0
    python3 tools/make_title_font.py <RobotoFlex variable .ttf> app/src/main/res/font/roboto_flex_title.ttf
"""
import os
import sys
import tempfile

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

INSTANCE = {"wdth": 118, "wght": 800, "opsz": 36}

UNICODES = (
    list(range(0x0020, 0x007F))  # Basic Latin
    + list(range(0x00A0, 0x0250))  # Latin-1 Supplement, Latin Extended-A and -B
    + list(range(0x0370, 0x0530))  # Greek, Cyrillic, Cyrillic Supplement
    + list(range(0x1E00, 0x1F00))  # Latin Extended Additional (Vietnamese)
    + list(range(0x2000, 0x2070))  # General Punctuation
    + [0x20AC, 0x2122]  # Euro sign, trade mark sign
)


def main(source: str, target: str) -> None:
    font = TTFont(source, recalcTimestamp=False)
    pins = {axis.axisTag: axis.defaultValue for axis in font["fvar"].axes}
    pins.update(INSTANCE)
    font = instancer.instantiateVariableFont(font, pins, updateFontNames=False)
    with tempfile.TemporaryDirectory() as tmp:
        # Reload the instance before subsetting: subsetting the in-memory instance fails.
        path = os.path.join(tmp, "instance.ttf")
        font.save(path)
        font = TTFont(path, recalcTimestamp=False)
        options = subset.Options()
        options.layout_features = ["kern", "liga", "calt", "ccmp", "locl", "mark", "mkmk"]
        options.name_IDs = ["*"]
        options.name_languages = ["*"]
        options.notdef_outline = True
        options.hinting = False
        subsetter = subset.Subsetter(options)
        subsetter.populate(unicodes=UNICODES)
        subsetter.subset(font)
        font.save(target)
    print(target, os.path.getsize(target), "bytes")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
