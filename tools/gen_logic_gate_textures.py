#!/usr/bin/env python3
"""
gen_logic_gate_textures.py — generate the 5 logic gate textures.

Each texture is 16x16 RGB PNG: a base color + a 5x5 monochrome glyph
in the center (white on base color). The glyphs are simple, pixel-art
representations of the gate's function:

  AND   (red)    - filled 5x5 rectangle (∩-shape is too small to draw
                    cleanly in 5x5; a filled square reads as "and/block")
  OR    (green)  - diamond shape
  XOR   (blue)   - diamond with diagonal slash (or just a diamond with
                    a center dot; 5x5 doesn't have room for a real XOR
                    glyph so we use a chevron)
  NAND  (yellow) - filled square with a small dot below (the "not"
                    indicator)
  NOR   (purple) - diamond with a small dot below

The visual reading is "this is the colored block that does <function>."
The exact glyph is secondary — the chat-sayable gate name is the
authoritative identifier.

Depends on the stdlib_png.py helper from the
minecraft-1214-block-and-blockentity-setup skill (vendored, not
re-implemented). Uses only the Python standard library.

Run:
    python3 tools/gen_logic_gate_textures.py
"""

import sys
from pathlib import Path

# Vendor the stdlib_png helper.
SCRIPT_DIR = Path(__file__).resolve().parent
SKILL_HELPER = Path("/opt/data/skills/minecraft-1214-block-and-blockentity-setup/scripts/stdlib_png.py")
if not SKILL_HELPER.is_file():
    sys.exit(f"missing helper at {SKILL_HELPER}")
sys.path.insert(0, str(SKILL_HELPER.parent))
from stdlib_png import write_png  # type: ignore

# 5x5 glyphs. "." = base color, "X" = white, "o" = darker (for "not"
# indicator dot on NAND/NOR).
GLYPHS = {
    # AND: a filled 5x5 block (reads as "block / and")
    "and": [
        "XXXXX",
        "XXXXX",
        "XXXXX",
        "XXXXX",
        "XXXXX",
    ],
    # OR: diamond
    "or": [
        "..X..",
        ".XXX.",
        "XXXXX",
        ".XXX.",
        "..X..",
    ],
    # XOR: diamond with an X in the center (different from OR)
    "xor": [
        "..X..",
        ".XXX.",
        "XX.X.",
        ".XXX.",
        "..X..",
    ],
    # NAND: filled square + small dot below (the "not" indicator)
    "nand": [
        "XXXXX",
        "XXXXX",
        "XXXXX",
        "XXXXX",
        "X.X.X",
    ],
    # NOR: diamond + small dot below
    "nor": [
        "..X..",
        ".XXX.",
        "XXXXX",
        ".XXX.",
        "X.X.X",
    ],
}

# Base colors per gate.
BASES = {
    "and":  (0xCC, 0x33, 0x33),  # red
    "or":   (0x33, 0xCC, 0x33),  # green
    "xor":  (0x33, 0x66, 0xCC),  # blue
    "nand": (0xCC, 0xCC, 0x33),  # yellow
    "nor":  (0x99, 0x33, 0xCC),  # purple
}

WHITE = (255, 255, 255)
DARK = (0, 0, 0)  # the "not" dot, to differentiate from base color


def render(name: str):
    """Return a 16x16 flat pixel list (256 (r,g,b) tuples) for `name`."""
    base = BASES[name]
    glyph = GLYPHS[name]
    pixels = []
    for y in range(16):
        for x in range(16):
            # 5x5 glyph centered at offsets (5..9, 5..9)
            gx = x - 5
            gy = y - 5
            if 0 <= gx < 5 and 0 <= gy < 5:
                ch = glyph[gy][gx]
                if ch == "X":
                    pixels.append(WHITE)
                elif ch == "o":
                    pixels.append(DARK)
                else:
                    pixels.append(base)
            else:
                pixels.append(base)
    return pixels


def main() -> None:
    out_dir = SCRIPT_DIR.parent / "src" / "main" / "resources" / "assets" / "hermesmod" / "textures" / "block"
    out_dir.mkdir(parents=True, exist_ok=True)
    for name in BASES:
        out = out_dir / f"logic_gate_{name}.png"
        write_png(str(out), 16, 16, render(name))
        print(f"wrote {out} (16x16, base={BASES[name]}, glyph={name})")


if __name__ == "__main__":
    main()
