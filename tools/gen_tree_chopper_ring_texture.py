#!/usr/bin/env python3
"""
gen_tree_chopper_ring_texture.py — generate the 16x16 RGBA texture for the
Tree Chopper Ring.

The design:
  - A square 16x16 item icon at full pixel size (no border).
  - The ring is a gold band wrapping the bottom 2/3 of the icon,
    drawn as a U-shape (open at the top, where the tree "sits").
  - A small green tree (a triangle on a brown trunk) is in the
    upper portion of the icon, framed by the gold band.
  - The background is fully transparent.

The ring shape is the inverse of the magnet_ring.png (which has
no background and the band is centered); here we use a U-shape
because a closed ring at 16x16 doesn't leave room for a tree
icon in the middle. The U-shape reads as "ring with a tree on it"
at the icon size used in the inventory and hand.

Output: src/main/resources/assets/hermesmod/textures/item/tree_chopper_ring.png

Uses only the Python standard library (struct, zlib, os, pathlib).
No PIL, no Pillow, no numpy.

Run:
    python3 tools/gen_tree_chopper_ring_texture.py
"""

import os
import struct
import sys
import zlib
from pathlib import Path


def make_rgba_png(width: int, height: int, pixels: list) -> bytes:
    """Encode a width*height list of (r, g, b, a) tuples as an 8-bit
    RGBA PNG.

    Args:
        width: image width in pixels
        height: image height in pixels
        pixels: flat list of (r, g, b, a) integer tuples in row-major order.
                Each channel must be in [0, 255].

    Returns:
        PNG file contents as bytes, including the 8-byte signature.
    """
    if width <= 0 or height <= 0:
        raise ValueError(f"width and height must be > 0, got {width}x{height}")
    expected = width * height
    if len(pixels) != expected:
        raise ValueError(
            f"pixel count mismatch: {len(pixels)} pixels for {width}x{height} "
            f"(expected {expected})"
        )

    def chunk(tag: bytes, data: bytes) -> bytes:
        return (
            struct.pack(">I", len(data))
            + tag
            + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        )

    sig = b"\x89PNG\r\n\x1a\n"
    # IHDR: width, height, bit depth=8, color type=6 (RGBA),
    # compression=0, filter=0, interlace=0
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    # Build scanlines: 1 filter byte (0 = none) + RGBA quads
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        for x in range(width):
            r, g, b, a = pixels[y * width + x]
            raw += struct.pack(">BBBB", r, g, b, a)
    idat = zlib.compress(bytes(raw), level=9)
    return sig + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


# Color palette — picked to read clearly at 16x16 in the
# inventory and on the hotbar.
TRANSPARENT = (0, 0, 0, 0)

# Gold band (darker outline + lighter fill + bright highlight)
GOLD_DARK   = (140, 100, 30, 255)   # ring outline / shadow
GOLD_MID    = (220, 170, 50, 255)   # ring fill
GOLD_BRIGHT = (255, 230, 130, 255)  # ring highlight (top edge)

# Tree
TRUNK_DARK  = (50, 30, 10, 255)
TRUNK_MID   = (90, 60, 20, 255)
LEAF_DARK   = (30, 90, 30, 255)
LEAF_MID    = (60, 140, 50, 255)
LEAF_BRIGHT = (110, 200, 90, 255)


def build_pixels() -> list:
    """Build the 16x16 RGBA pixel grid for the ring + tree icon.

    Layout (16x16):
      Rows 0..1:    transparent (top margin, lets the tree breathe)
      Rows 2..6:    tree (triangle canopy on a tiny trunk) at columns 6..9
      Rows 7..8:    transparent gap (separates tree from ring)
      Rows 9..14:   ring band — the bottom and side rails of a U
                    (open at the top). Two-pixel-thick band for
                    visibility at icon size.
      Row 15:       transparent (bottom margin)

    The ring is a U (open top) so the tree sits "in" the ring.
    """
    W, H = 16, 16
    px = [TRANSPARENT] * (W * H)

    def put(x, y, c):
        if 0 <= x < W and 0 <= y < H:
            px[y * W + x] = c

    # --- Tree (rows 2..6, columns 6..9) -------------------------
    # Trunk: rows 5..6, columns 7..8 (2 wide, 2 tall)
    for y in (5, 6):
        for x in (7, 8):
            put(x, y, TRUNK_DARK)
    # Trunk highlight (left edge)
    for y in (5, 6):
        put(7, y, TRUNK_MID)
    # Canopy: 3-tier triangle
    #   Tier 1 (top):     row 2, columns 7..8  (1 row, 2 wide)
    #   Tier 2:           row 3, columns 6..9  (1 row, 4 wide)
    #   Tier 3 (bottom):  row 4, columns 5..10 (1 row, 6 wide)
    for x in (7, 8):
        put(x, 2, LEAF_BRIGHT)
    for x in (6, 7, 8, 9):
        put(x, 3, LEAF_MID)
    for x in (5, 6, 7, 8, 9, 10):
        put(x, 4, LEAF_DARK)
    # Canopy highlights (top-left of each tier)
    put(7, 2, LEAF_BRIGHT)
    put(6, 3, LEAF_BRIGHT)
    put(5, 4, LEAF_MID)

    # --- Ring (rows 9..14, U-shape) ----------------------------
    # Outer outline at row 9 (top) and row 14 (bottom) and columns
    # 2 (left) and 13 (right) — a 2-pixel-thick band.
    # Row 9..10: top rail, columns 2..13
    # Row 13..14: bottom rail, columns 2..13
    # Column 2..3: left rail, rows 9..14
    # Column 12..13: right rail, rows 9..14

    # Top rail (rows 9, 10)
    for y in (9, 10):
        for x in range(2, 14):
            put(x, y, GOLD_MID)
        # Bright highlight on the very top row
        if y == 9:
            for x in range(3, 13):
                put(x, y, GOLD_BRIGHT)
        # Dark outline at the very top edge (y=9 only, on the
        # leftmost/rightmost columns to suggest a bevel)
        if y == 9:
            put(2, y, GOLD_DARK)
            put(13, y, GOLD_DARK)

    # Bottom rail (rows 13, 14)
    for y in (13, 14):
        for x in range(2, 14):
            put(x, y, GOLD_MID)
        # Dark outline on the bottom row
        if y == 14:
            for x in range(2, 14):
                put(x, y, GOLD_DARK)

    # Left rail (columns 2, 3) — fill rows 10..13 to make the U
    for y in range(10, 14):
        for x in (2, 3):
            put(x, y, GOLD_MID)
        # Dark outer edge (column 2)
        for y in range(10, 14):
            put(2, y, GOLD_DARK)
        # Bright inner highlight (column 3, top of left rail)
        for y in (10, 11):
            put(3, y, GOLD_BRIGHT)

    # Right rail (columns 12, 13) — fill rows 10..13
    for y in range(10, 14):
        for x in (12, 13):
            put(x, y, GOLD_MID)
        # Dark outer edge (column 13)
        for y in range(10, 14):
            put(13, y, GOLD_DARK)
        # Bright inner highlight (column 12, top of right rail)
        for y in (10, 11):
            put(12, y, GOLD_BRIGHT)

    return px


def main() -> int:
    pixels = build_pixels()
    png_bytes = make_rgba_png(16, 16, pixels)

    # Resolve output path relative to the project root.
    project_root = Path(__file__).resolve().parent.parent
    out_path = project_root / "src" / "main" / "resources" / \
        "assets" / "hermesmod" / "textures" / "item" / \
        "tree_chopper_ring.png"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with open(out_path, "wb") as f:
        f.write(png_bytes)

    # Sanity-check the output: signature, IHDR dimensions, color type.
    assert png_bytes[:8] == b"\x89PNG\r\n\x1a\n", "bad PNG signature"
    w, h, bd, ct = struct.unpack(">IIBB", png_bytes[16:26])
    assert (w, h, bd, ct) == (16, 16, 8, 6), \
        f"unexpected IHDR: {w}x{h} bd={bd} ct={ct} (want 16x16 8-bit RGBA)"
    print(f"wrote {out_path} ({len(png_bytes)} bytes, 16x16 8-bit RGBA)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
