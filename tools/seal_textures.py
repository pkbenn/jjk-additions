"""Pixel art for the Rebirth Seal (16x16, original design). python3 tools/seal_textures.py

A tall paper talisman tied with a cord at the top, a spiral sigil drawn on it (the technique unwinding and winding
again). Unbound: pale paper, dull ink. Bound: the paper darkened by cursed energy, violet ink that glows at the edges.
"""
from PIL import Image
import os
ITEM = 'src/main/resources/assets/jjk/textures/item'

ART = [
    "      cc        ",
    "     cKKc       ",
    "    ppppppp     ",
    "    pPPPPPpo    ",
    "    pPiiiiPo    ",
    "    pPiPPiPo    ",
    "    pPiPiiPo    ",
    "    pPiPPPPo    ",
    "    pPiiiiPo    ",
    "    pPPPPiPo    ",
    "    pPiiiiPo    ",
    "    pPPPPPPo    ",
    "    pPPrPPPo    ",
    "    pPrrrPPo    ",
    "    ooooooo     ",
    "                ",
]

def make(name, paper, edge, ink, cord, knot, seal, glow=None):
    pal = {'p': edge, 'P': paper, 'o': tuple(max(0, int(v * 0.6)) for v in edge), 'i': ink, 'c': cord, 'K': knot, 'r': seal}
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(ART):
        for x, ch in enumerate(row):
            if ch in pal: im.putpixel((x, y), pal[ch] + (255,))
    if glow:   # a faint halo around the paper
        src = im.copy()
        for y in range(16):
            for x in range(16):
                if src.getpixel((x, y))[3]: continue
                if any(0 <= x + dx < 16 and 0 <= y + dy < 16 and src.getpixel((x + dx, y + dy))[3]
                       for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    im.putpixel((x, y), glow + (110,))
    im.save(os.path.join(ITEM, name + '.png'))

make('unbound_rebirth_seal', paper=(222, 210, 178), edge=(176, 160, 124), ink=(70, 60, 74), cord=(120, 32, 36), knot=(160, 52, 48), seal=(150, 40, 40))
make('rebirth_seal', paper=(58, 38, 78), edge=(110, 70, 150), ink=(226, 150, 255), cord=(30, 18, 40), knot=(200, 120, 255), seal=(240, 80, 120), glow=(170, 90, 255))
