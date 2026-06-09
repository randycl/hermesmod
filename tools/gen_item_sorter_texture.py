#!/usr/bin/env python3
"""
gen_item_sorter_texture.py — generate the 16x16 RGBA texture for the
Item Sorter block.

The design follows the "tech panel" aesthetic established by
the wireless link / daylight detector in this mod:
  - Dark metallic border (4 corners + 4 edge strips)
  - Lighter panel fill in the middle
  - A visible filter slot in the center (a dark rectangle)
  - A small "arrow up" indicator at the top (input)
  - A small "arrow down" indicator at the bottom (pass output)
  - A "filter" dot in the upper-left of the filter slot when
    the filter is set (drawn statically; the block's
    FILTERED state property drives this in 1.0.28 but
    doesn't yet change the model — the dot is decorative)

16x16 layout (each row is y=0..15, each col is x=0..15):
  y=0..1:   dark border (top edge)
  y=2:      small up-arrow indicator centered
  y=3..5:   panel fill with top edge of filter slot
  y=6..9:   filter slot (dark inset)
  y=10..12: panel fill with bottom edge of filter slot
  y=13:     small down-arrow indicator centered
  y=14..15: dark border (bottom edge)

Color palette:
  BORDER_DARK  (0,0,0,255)       - the metallic frame
  BORDER_MID   (90,90,90,255)    - the inner edge bevel
  PANEL_FILL   (160,160,160,255) - the panel face
  PANEL_HI     (210,210,210,255) - the panel highlight
  SLOT_DARK    (30,30,30,255)    - the filter slot recess
  SLOT_MID     (50,50,50,255)    - the slot inner edge
  ARROW_BRIGHT (255,255,255,255) - the up/down indicators
  TRANSPARENT  (0,0,0,0)         - unused (full-block texture)

Run:
    python3 tools/gen_item_sorter_texture.py
"""

import os
import struct
import sys
import zlib
from pathlib import Path


def make_rgba_png(width: int, height: int, pixels: list) -> bytes:
    """Encode width*height RGBA pixels as a valid 8-bit PNG.
    See stdlib_png.py for the encoding details; this is a
    copy because the existing helper is RGB-only and we need
    RGBA to match the rest of the mod's texture convention.
    """
    if width <= 0 or height <= 0:
        raise ValueError(f"width and height must be > 0, got {width}x{height}")
    expected = width * height
    if len(pixels) != expected:
        raise ValueError(
            f"pixel count mismatch: {len(pixels)} pixels for {width}x{height} "
            f"(expected {expected})")

    def chunk(tag: bytes, data: bytes) -> bytes:
        return (
            struct.pack(">I", len(data))
            + tag
            + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        )

    sig = b"\x89PNG\r\n\x1a\n"
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        for x in range(width):
            r, g, b, a = pixels[y * width + x]
            raw += struct.pack(">BBBB", r, g, b, a)
    idat = zlib.compress(bytes(raw), level=9)
    return sig + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


# Color palette.
BORDER_DARK  = (0,   0,   0,   255)
BORDER_MID   = (90,  90,  90,  255)
PANEL_FILL   = (160, 160, 160, 255)
PANEL_HI     = (210, 210, 210, 255)
SLOT_DARK    = (30,  30,  30,  255)
SLOT_MID     = (50,  50,  50,  255)
ARROW_BRIGHT = (255, 255, 255, 255)


def build_pixels() -> list:
    """Build the 16x16 RGBA pixel grid."""
    W, H = 16, 16
    # Default to border (whole block is a frame).
    px = [BORDER_DARK] * (W * H)

    def put(x, y, c):
        if 0 <= x < W and 0 <= y < H:
            px[y * W + x] = c

    # ----- Outer frame -----
    # Top border: y=0..1
    for y in (0, 1):
        for x in range(W):
            put(x, y, BORDER_DARK)
    # Bottom border: y=14..15
    for y in (14, 15):
        for x in range(W):
            put(x, y, BORDER_DARK)
    # Left border: x=0..1
    for x in (0, 1):
        for y in range(H):
            put(x, y, BORDER_DARK)
    # Right border: x=14..15
    for x in (14, 15):
        for y in range(H):
            put(x, y, BORDER_DARK)

    # ----- Panel fill (the "metal face") -----
    # 12x12 inner area from (2,2) to (13,13).
    for y in range(2, 14):
        for x in range(2, 14):
            put(x, y, PANEL_FILL)

    # ----- Bevel highlight (top + left edge of panel) -----
    # Subtle: top row of panel + leftmost column.
    for x in range(2, 14):
        put(x, 2, PANEL_HI)
    for y in range(2, 14):
        put(2, y, PANEL_HI)
    # Bevel shadow (bottom + right edge of panel).
    for x in range(2, 14):
        put(x, 13, BORDER_MID)
    for y in range(2, 14):
        put(13, y, BORDER_MID)

    # ----- Filter slot (centered, dark inset) -----
    # Slot is 6x4, from (5, 6) to (10, 9).
    # Outer dark border.
    for y in range(5, 11):
        for x in range(4, 12):
            put(x, y, SLOT_DARK)
    # Inner edge (1px inward) — the bevel around the slot.
    for y in range(6, 10):
        for x in range(5, 11):
            put(x, y, SLOT_MID)
    # Inner fill (2x2 dark) — the "bottom" of the slot.
    for y in range(7, 9):
        for x in range(6, 10):
            put(x, y, SLOT_DARK)

    # ----- Up arrow at the top (input) -----
    # A small triangle at y=3, pointing up.
    # y=3: x=7,8,9 (3 pixels wide)
    # y=4: x=8 (1 pixel — the shaft)
    put(7, 3, ARROW_BRIGHT)
    put(8, 3, ARROW_BRIGHT)
    put(9, 3, ARROW_BRIGHT)
    put(8, 4, ARROW_BRIGHT)

    # ----- Down arrow at the bottom (pass output) -----
    # y=12: x=6,7,8,9,10 (5 pixels wide — the head)
    # y=13: x=8 (1 pixel — but the bottom border is here, so
    # we put it on row 12 and skip the border row).
    # Actually, to make the arrow visible against the border,
    # put the head on row 12 and the shaft on row 11.
    put(6, 12, ARROW_BRIGHT)
    put(7, 12, ARROW_BRIGHT)
    put(8, 12, ARROW_BRIGHT)
    put(9, 12, ARROW_BRIGHT)
    put(10, 12, ARROW_BRIGHT)
    put(8, 11, ARROW_BRIGHT)

    return px


def main() -> int:
    pixels = build_pixels()
    png_bytes = make_rgba_png(16, 16, pixels)

    project_root = Path(__file__).resolve().parent.parent
    out_path = project_root / "src" / "main" / "resources" / \
        "assets" / "hermesmod" / "textures" / "block" / \
        "item_sorter.png"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with open(out_path, "wb") as f:
        f.write(png_bytes)

    # Sanity-check the output.
    assert png_bytes[:8] == b"\x89PNG\r\n\x1a\n", "bad PNG signature"
    w, h, bd, ct = struct.unpack(">IIBB", png_bytes[16:26])
    assert (w, h, bd, ct) == (16, 16, 8, 6), \
        f"unexpected IHDR: {w}x{h} bd={bd} ct={ct} (want 16x16 8-bit RGBA)"
    print(f"wrote {out_path} ({len(png_bytes)} bytes, 16x16 8-bit RGBA)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
