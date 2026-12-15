#!/usr/bin/env python3
"""Build app/src/main/res/font/roboto_flex_title.ttf, the font of OpenStore titles.

Source: Roboto Flex 3.000 (SIL Open Font License 1.1), the variable font that Android Studio ships as
plugins/design-tools/resources/layoutlib/data/fonts/RobotoFlex-Regular.ttf
(SHA-256 94a7ea95ccee28c54885a507e3cc0a534ce41ec61d413935df0e07261a7ffe63).

The variable font is pinned to one static instance (width 118, weight 600, optical size 36, the
other axes at their defaults), so titles look the same on every Android version, and reduced to
Latin, Greek, Cyrillic and common punctuation. Hinting is dropped. Requires only Python and the
HarfBuzz subset library (MIT, libharfbuzz-subset.so.0), tested with 14.4.0:

    python3 tools/make_title_font.py <RobotoFlex-Regular.ttf> app/src/main/res/font/roboto_flex_title.ttf
"""
import ctypes
import hashlib
import sys
from ctypes import POINTER, byref, c_char_p, c_float, c_int, c_uint, c_void_p

SOURCE_SHA256 = "94a7ea95ccee28c54885a507e3cc0a534ce41ec61d413935df0e07261a7ffe63"

INSTANCE = {"wdth": 118, "wght": 600, "opsz": 36}
DEFAULT_AXES = ("GRAD", "slnt", "XOPQ", "YOPQ", "XTRA", "YTUC", "YTLC", "YTAS", "YTDE", "YTFI")

UNICODES = (
    (0x0020, 0x007E),  # Basic Latin
    (0x00A0, 0x024F),  # Latin-1 Supplement, Latin Extended-A and -B
    (0x0370, 0x052F),  # Greek, Cyrillic, Cyrillic Supplement
    (0x1E00, 0x1EFF),  # Latin Extended Additional (Vietnamese)
    (0x2000, 0x206F),  # General Punctuation
    (0x20AC, 0x20AC),  # Euro sign
    (0x2122, 0x2122),  # Trade mark sign
)
FEATURES = ("kern", "liga", "calt", "ccmp", "locl", "mark", "mkmk")

# Values of hb-subset.h.
FLAGS_NO_HINTING = 0x01
FLAGS_NOTDEF_OUTLINE = 0x40
SETS_NAME_ID = 4
SETS_LAYOUT_FEATURE_TAG = 6


def bind(library, name, result, *arguments):
    function = getattr(library, name)
    function.restype = result
    function.argtypes = arguments
    return function


hb = ctypes.CDLL("libharfbuzz.so.0")
hb_subset = ctypes.CDLL("libharfbuzz-subset.so.0")

blob_from_file = bind(hb, "hb_blob_create_from_file_or_fail", c_void_p, c_char_p)
blob_data = bind(hb, "hb_blob_get_data", c_void_p, c_void_p, POINTER(c_uint))
face_create = bind(hb, "hb_face_create", c_void_p, c_void_p, c_uint)
face_blob = bind(hb, "hb_face_reference_blob", c_void_p, c_void_p)
set_clear = bind(hb, "hb_set_clear", None, c_void_p)
set_add_range = bind(hb, "hb_set_add_range", None, c_void_p, c_uint, c_uint)
input_create = bind(hb_subset, "hb_subset_input_create_or_fail", c_void_p)
input_set = bind(hb_subset, "hb_subset_input_set", c_void_p, c_void_p, c_int)
input_unicodes = bind(hb_subset, "hb_subset_input_unicode_set", c_void_p, c_void_p)
input_flags = bind(hb_subset, "hb_subset_input_set_flags", None, c_void_p, c_uint)
pin_default = bind(
    hb_subset, "hb_subset_input_pin_axis_to_default", c_int, c_void_p, c_void_p, c_uint
)
pin_location = bind(
    hb_subset, "hb_subset_input_pin_axis_location", c_int, c_void_p, c_void_p, c_uint, c_float
)
subset = bind(hb_subset, "hb_subset_or_fail", c_void_p, c_void_p, c_void_p)


def tag(name: str) -> int:
    return int.from_bytes(name.encode("ascii"), "big")


def main(source: str, target: str) -> None:
    with open(source, "rb") as file:
        if hashlib.sha256(file.read()).hexdigest() != SOURCE_SHA256:
            sys.exit(f"{source} is not the expected Roboto Flex 3.000")
    face = face_create(blob_from_file(source.encode()), 0)
    plan = input_create()
    for first, last in UNICODES:
        set_add_range(input_unicodes(plan), first, last)
    features = input_set(plan, SETS_LAYOUT_FEATURE_TAG)
    set_clear(features)
    for feature in FEATURES:
        set_add_range(features, tag(feature), tag(feature))
    # Keep the copyright and license names (OFL).
    set_add_range(input_set(plan, SETS_NAME_ID), 0, 25)
    input_flags(plan, FLAGS_NO_HINTING | FLAGS_NOTDEF_OUTLINE)
    for axis in DEFAULT_AXES:
        if not pin_default(plan, face, tag(axis)):
            sys.exit(f"Cannot pin the axis {axis}")
    for axis, value in INSTANCE.items():
        if not pin_location(plan, face, tag(axis), value):
            sys.exit(f"Cannot pin the axis {axis}")
    result = subset(face, plan)
    if not result:
        sys.exit("HarfBuzz could not build the font")
    length = c_uint()
    data = blob_data(face_blob(result), byref(length))
    with open(target, "wb") as file:
        file.write(ctypes.string_at(data, length.value))
    print(target, length.value, "bytes")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
