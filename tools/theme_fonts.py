#!/usr/bin/env python3
"""Trims the design themes' fonts to the characters the app shows.

Takes the variable fonts as Google Fonts publishes them (https://github.com/google/fonts, folder ofl) and writes them to
core/designsystem/src/main/res/font: Latin with its accents, punctuation, arrows and the mathematical signs of running
text, the weights the themes use, and every OpenType feature (equal-width digits, tnum, above all). Formulas keep the
phone's serif, so Greek stays out.

Needs fonttools in a throwaway venv (pip install fonttools).

    python tools/theme_fonts.py <folder with the downloaded fonts>

Fonts whose source is not in the folder are left as they are.

The fonts are under the SIL Open Font License 1.1; their licences are in the app's assets (licences/). "Istok" and
"Limelight" are reserved font names, so their trimmed copies go by other names inside the file.
"""

from __future__ import annotations

import io
import sys
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

OUT = Path(__file__).resolve().parent.parent / "core/designsystem/src/main/res/font"

CHARACTERS = (
    list(range(0x20, 0x7F))
    + list(range(0xA0, 0x180))
    + [ord(c) for c in "‐‑–—‘’‚“”„†‡•…′″‹›⁄€™−×÷±≤≥≈≠∞√∂∑∏∫←↑→↓ΔΩμπ"]
    + [0x2002, 0x2003, 0x2009, 0x200A, 0x202F, 0x2070, 0x00B2, 0x00B3, 0x2074, 0x0302, 0x0304, 0x0303]
)

# source file: (name in res/font, axis limits, name to give the trimmed font when its own is reserved)
FONTS = {
    "InterTight.ttf": ("inter_tight.ttf", {"wght": (400, 800)}, None),
    "Archivo.ttf": ("archivo.ttf", {"wght": (400, 900), "wdth": 100}, None),
    "Figtree.ttf": ("figtree.ttf", {"wght": (300, 700)}, None),
    "MPLUS1Code.ttf": ("m_plus_1_code.ttf", {"wght": (400, 700)}, None),
    "IstokWeb-Regular.ttf": ("aero_sans_regular.ttf", None, "Aero Sans"),
    "IstokWeb-Bold.ttf": ("aero_sans_bold.ttf", None, "Aero Sans"),
    "Bitter.ttf": ("bitter.ttf", {"wght": (600, 900)}, None),
    "Barlow-Regular.ttf": ("barlow_regular.ttf", None, None),
    "Barlow-Medium.ttf": ("barlow_medium.ttf", None, None),
    "Barlow-SemiBold.ttf": ("barlow_semibold.ttf", None, None),
    "Barlow-Bold.ttf": ("barlow_bold.ttf", None, None),
    "Jost.ttf": ("jost.ttf", {"wght": (300, 700)}, None),
    "Limelight.ttf": ("deco_display.ttf", None, "Deco Display"),
}


def rename(font: TTFont, family: str) -> None:
    """Replaces the font's own name by [family] in the names software shows; copyright and licence stay."""
    names = font["name"]
    style = names.getDebugName(2) or "Regular"
    for record in list(names.names):
        new = {1: family, 3: f"{family} {style}", 4: f"{family} {style}", 6: f"{family}-{style}".replace(" ", ""), 16: family}.get(record.nameID)
        if new is not None:
            names.setName(new, record.nameID, record.platformID, record.platEncID, record.langID)


def trim(source: Path, target: Path, limits: dict | None, family: str | None) -> None:
    font = TTFont(source)
    if limits:
        # Written out and read again: limiting the axes forgets the glyphs that do not vary, which trimming then misses.
        limited = io.BytesIO()
        instancer.instantiateVariableFont(font, limits).save(limited)
        limited.seek(0)
        font = TTFont(limited)
    options = subset.Options()
    options.layout_features = ["*"]
    options.name_IDs = ["*"]
    options.notdef_outline = True
    options.hinting = False
    subsetter = subset.Subsetter(options)
    subsetter.populate(unicodes=CHARACTERS)
    subsetter.subset(font)
    if family:
        rename(font, family)
    font.save(target)


def main() -> None:
    folder = Path(sys.argv[1])
    OUT.mkdir(parents=True, exist_ok=True)
    for source, (target, limits, family) in FONTS.items():
        if not (folder / source).exists():
            continue
        trim(folder / source, OUT / target, limits, family)
        size = (OUT / target).stat().st_size
        print(f"{target:24}{size / 1024:7.0f} KB")


if __name__ == "__main__":
    main()
