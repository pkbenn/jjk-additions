"""Pixel art for the crafting parts and the Cursed Crucible (16x16, original designs). python3 tools/part_textures.py"""
from PIL import Image
import math, os
ITEM = 'src/main/resources/assets/jjk/textures/item'
BLOCK = 'src/main/resources/assets/jjk/textures/block'
O = (20, 14, 22, 255)   # outline

def canvas():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))

def px(im, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16: im.putpixel((x, y), c if len(c) == 4 else c + (255,))

def outline(im):
    src = im.copy()
    for y in range(16):
        for x in range(16):
            if src.getpixel((x, y))[3]: continue
            if any(0 <= x + dx < 16 and 0 <= y + dy < 16 and src.getpixel((x + dx, y + dy))[3] and src.getpixel((x + dx, y + dy))[:3] != O[:3]
                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                im.putpixel((x, y), O)
    return im

def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3])

def rows(im, art, pal, ox=0, oy=0):
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            if ch in pal: px(im, ox + x, oy + y, pal[ch])

def save(im, name, folder=ITEM):
    im.save(os.path.join(folder, name + '.png'))

# ---- chitin plate: a pressed, slightly domed plate, olive with a purple vein
CH = (92, 104, 70)
im = canvas()
rows(im, [
    "   aaaaaaaaa    ",
    "  abbbbbbbbba   ",
    "  abcbbbbbbba   ",
    "  abbbbbpbbbad  ",
    "  abbbbpbbbbad  ",
    "  abbbpbbbbbad  ",
    "  abbbbpbbbbad  ",
    "  abbbbbppbbad  ",
    "  abbbbbbbpbad  ",
    "  abbbbbbbbbad  ",
    "  adddddddddad  ",
    "   ddddddddd    ",
], {'a': shade(CH, 1.25), 'b': CH, 'c': (200, 210, 170), 'd': shade(CH, 0.6), 'p': (140, 60, 170)}, 0, 2)
save(outline(im), 'chitin_plate')

# ---- cursed twine: a small coil of pale string bound with green chitin flecks
im = canvas()
for i in range(3):
    cx, cy, r = 8, 8 + (i - 1) * 2, 5 - abs(i - 1)
    for a in range(0, 360, 8):
        x = cx + r * math.cos(math.radians(a)) * 1.2; y = cy + r * 0.45 * math.sin(math.radians(a))
        px(im, round(x), round(y), (228, 222, 205) if a < 180 else (180, 172, 150))
for x, y in ((5, 8), (9, 6), (11, 9), (7, 10)): px(im, x, y, (110, 130, 70))
px(im, 13, 11, (228, 222, 205)); px(im, 14, 12, (228, 222, 205)); px(im, 14, 13, (180, 172, 150))
save(outline(im), 'cursed_twine')

# ---- ward paper: a slip of paper with a red seal stroke
im = canvas()
rows(im, [
    "  aaaaaaaaaaa   ",
    "  abbbbbbbbbb   ",
    "  abbrbbbbbbb   ",
    "  abbrrbbbbbb   ",
    "  abbbrbbbbbb   ",
    "  abbrrrbbkbb   ",
    "  abbbrbbbkbb   ",
    "  abbbbbbbkbb   ",
    "  abbbbbbbbbb   ",
    "  abbbbbbbbbc   ",
    "  ccccccccccc   ",
], {'a': (245, 238, 215), 'b': (226, 214, 180), 'c': (180, 165, 130), 'r': (190, 30, 40), 'k': (40, 30, 35)}, 0, 3)
save(outline(im), 'ward_paper')

# ---- sinew cord: a twisted red cord, looped
im = canvas()
for t in range(0, 100):
    u = t / 99
    x = 3 + u * 10; y = 12 - u * 9 + 1.5 * math.sin(u * 12)
    px(im, round(x), round(y), (150, 30, 35) if t % 6 < 3 else (95, 18, 25))
    px(im, round(x) + 1, round(y), (190, 60, 60) if t % 6 < 3 else (120, 25, 30))
save(outline(im), 'sinew_cord')

# ---- bound grip: a short dark handle wound with red cord, diagonal
im = canvas()
for i in range(10):
    x, y = 4 + i, 12 - i
    c = (60, 42, 34) if i < 2 or i > 8 else ((170, 40, 45) if i % 2 else (110, 22, 28))
    px(im, x, y, c); px(im, x + 1, y, shade(c, 1.2)); px(im, x, y - 1, shade(c, 0.8))
px(im, 3, 13, (150, 150, 160)); px(im, 4, 13, (110, 110, 120)); px(im, 14, 2, (150, 150, 160))
save(outline(im), 'bound_grip')

# ---- ingots
def ingot(name, top, mid, low, speck, cracks=False, sheen=None):
    im = canvas()
    rows(im, [
        "     aaaaaaa    ",
        "    abbbbbbbad  ",
        "   abbbbbbbbadd ",
        "  abbbbbbbbbaddd",
        " acccccccccaddd ",
        " ccccccccccddd  ",
        " dddddddddddd   ",
    ], {'a': top, 'b': mid, 'c': low, 'd': shade(low, 0.65)}, 0, 5)
    for x, y in speck: px(im, x, y, (150, 70, 190))
    if cracks:
        for x, y in ((5, 9), (6, 10), (9, 8), (10, 9), (11, 10)): px(im, x, y, (40, 34, 44))
    if sheen:
        for x, y in sheen: px(im, x, y, (210, 170, 255))
    save(outline(im), name)

ingot('raw_cursed_steel', (150, 148, 150), (120, 118, 122), (90, 88, 92), [(6, 7), (11, 8), (4, 10)], cracks=True)
ingot('cursed_steel_ingot', (120, 110, 150), (78, 70, 108), (56, 50, 80), [(9, 7)], sheen=[(6, 6), (7, 6), (8, 6), (5, 7)])

# ---- ossified plate: ivory bone over a steel rim
im = canvas()
rows(im, [
    "   sssssssss    ",
    "  sbbbbbbbbbs   ",
    "  sbwbbbbbbbsd  ",
    "  sbbbbbbcbbsd  ",
    "  sbbcbbbbbbsd  ",
    "  sbbbbbbbbbsd  ",
    "  sbbbbbcbbbsd  ",
    "  sbbbbbbbbbsd  ",
    "  sbbcbbbbbbsd  ",
    "  sssssssssssd  ",
    "   ddddddddddd  ",
], {'s': (80, 72, 110), 'b': (222, 212, 186), 'w': (250, 246, 232), 'c': (170, 158, 130), 'd': (50, 44, 70)}, 0, 2)
save(outline(im), 'ossified_plate')

# ---- bone frames: bones lashed in a square with a cross brace (tempered: violet glow at the joints)
def frame(name, glow):
    im = canvas()
    B, Bd = (230, 220, 196), (176, 164, 136)
    for i in range(3, 13):
        for x, y in ((i, 3), (i, 12), (3, i), (12, i)): px(im, x, y, B)
        px(im, i, 4, Bd); px(im, 4, i, Bd)
    for i in range(4, 12):
        px(im, i, i, B); px(im, 15 - i, i, Bd)
    j = glow if glow else (120, 40, 40)
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12), (7, 7), (8, 8)): px(im, x, y, j)
    if glow:
        for x, y in ((2, 3), (3, 2), (13, 12), (12, 13), (8, 7), (7, 8)): px(im, x, y, shade(glow, 0.7))
    save(outline(im), name)

frame('bone_frame', None)
frame('tempered_bone_frame', (200, 110, 255))

# ---- cores: the calamity core's black orb, cracked open (unsealed) or bound in a sealing band (sealed)
def core(name, sealed):
    im = canvas()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 5.6:
                k = 1 - d / 7
                px(im, x, y, (int(40 * k + 10), int(10 * k + 6), int(40 * k + 12)))
    for x, y in ((6, 5), (7, 6), (8, 7), (9, 8), (7, 9), (6, 10), (10, 6), (5, 8)):
        px(im, x, y, (255, 110, 200))
    if not sealed:
        for x, y in ((2, 3), (13, 4), (3, 12), (12, 13)): px(im, x, y, (60, 200, 190)); px(im, x, y + 1, (30, 130, 130))
        for x, y in ((9, 4), (4, 6), (11, 10)): px(im, x, y, (255, 180, 230))
    else:
        for x in range(2, 14): px(im, x, 7, (200, 160, 60)); px(im, x, 8, (150, 110, 40))
        for y in range(4, 12): px(im, 7, y, (232, 220, 190))
        px(im, 7, 7, (190, 30, 40)); px(im, 7, 8, (190, 30, 40))
    save(outline(im), name)

core('unsealed_core', False)
core('sealed_calamity_core', True)

# ---- the Cursed Crucible's block textures: black stone with violet seams; the inside, dark and lit
def stone(name, seam, lit=False, top=False):
    im = Image.new('RGBA', (16, 16))
    import random
    r = random.Random(name)
    for y in range(16):
        for x in range(16):
            v = 34 + r.randint(-6, 6)
            im.putpixel((x, y), (v, v - 4, v + 6, 255))
    for x in range(16):
        im.putpixel((x, 0), (60, 54, 70, 255)); im.putpixel((x, 15), (18, 16, 22, 255))
    if seam:
        pts = [(2, 15), (3, 12), (5, 11), (6, 8), (8, 7), (9, 4), (11, 3), (12, 1)]
        for x, y in pts:
            c = (190, 110, 255, 255) if lit else (110, 50, 150, 255)
            im.putpixel((x, y), c)
            if x + 1 < 16: im.putpixel((x + 1, y), (70, 30, 100, 255) if not lit else (140, 70, 210, 255))
    if top:
        for y in range(3, 13):
            for x in range(3, 13):
                d = math.hypot(x - 7.5, y - 7.5)
                if d < 5.2:
                    k = d / 5.2
                    im.putpixel((x, y), (int(150 - 110 * k), int(60 - 45 * k), int(220 - 150 * k), 255) if lit else (int(30 + 10 * k), 20, int(40 + 10 * k), 255))
    im.save(os.path.join(BLOCK, name + '.png'))

stone('cursed_crucible_side', True)
stone('cursed_crucible_side_lit', True, lit=True)
stone('cursed_crucible_top', False, top=True)
stone('cursed_crucible_top_lit', False, lit=True, top=True)
stone('cursed_crucible_bottom', False)
print('ok')
