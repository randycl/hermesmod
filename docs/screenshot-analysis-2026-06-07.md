# Screenshot Analysis — `Screenshot 2026-06-07 195912.png`

## What the image actually shows

Programmatic pixel analysis (957×976 image, ~2.7 GUI scale):

- **Panel boundaries:** x=158..636, y=54..506 (478×452 screen-px, ~176×167 panel-px)
- **Upper slot row at y=115..160:** 5 slots at x=276..518 (centered on the panel)
- **Lower slot rows at y=210..330, y=415..425:** 9 slots each, spanning x=177..617 (full width)
- **No button widgets** anywhere — the toggle button pixels (vanilla ButtonWidget gray=32) are absent from the entire image

## Diagnosis

The rendered GUI is the **vanilla HOPPER GUI**, not the Item Sorter GUI.

Evidence:
1. The 5-slot row at the top matches the vanilla hopper's 5 internal slots (the Item Sorter has only 2 internal slots at panel-y 20/49, side-by-side at panel-x 80)
2. No toggle buttons (the Item Sorter has 2 of them, both should be in the image if 1.0.30 is rendering)
3. The 1.0.30 design moves the player inventory to y=120, but the player inventory in the image is at y=210 (matching 1.0.29's y=84 *not* 1.0.30's y=120)

If the user is on 1.0.30 of the mod, but the GUI they showed is the vanilla hopper GUI, then either:
- They opened a vanilla hopper by mistake, OR
- The Item Sorter GUI is the vanilla hopper GUI (a bug — the BlockEntity createMenu is returning a vanilla HopperScreenHandler), OR
- The screenshot is from a vanilla hopper placed next to the sorter

## Next step

Need the user to confirm what block they right-clicked to open the GUI in the screenshot. Possible: it's a vanilla hopper they placed in their test world, and the Item Sorter is somewhere else (or hasn't been placed yet).
