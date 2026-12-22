"""
JJK Additions: Kenjaku's textures, painted pixel by pixel (original art).
- entity/kenjaku/geto.png    64x64 player skin: the fallback when the copied player's skin can't be found. Long black
                             hair in a half-up bun, one long fringe lock, narrow dark eyes, stretched-lobe earrings,
                             black monk's robe under an ochre patchwork kesa, dark hakama, sandals. Forehead scar.
- entity/kenjaku/stitch.png  64x64 overlay on any skin: the scar on the skin layer, raised cross-stitched thread on the
                             outer layer, right round the head.
- entity/kenjaku/brain.png   64x32 for the 9x2x9 brain box under the opened skull.
- item/kenjakus_choice.png   16x16: three domains in specimen jars over a scrap of stitched skin.
Run: python3 tools/kenjaku_textures.py
"""
import os
import random
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'jjk', 'textures')
R = random.Random(1999)


def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def jitter(c, n=6):
    d = R.randint(-n, n)
    return tuple(max(0, min(255, v + d)) for v in c[:3]) + (c[3],)


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3)) + (255,)


class Tex:
    def __init__(self, w, h):
        self.im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
        self.px = self.im.load()

    def put(self, x, y, c):
        self.px[x, y] = c

    def rect(self, x0, y0, w, h, c, n=5):
        for x in range(x0, x0 + w):
            for y in range(y0, y0 + h):
                self.px[x, y] = jitter(c, n)

    def shade(self, x0, y0, w, h, top, bottom, n=4):
        """Vertical gradient with a little grain."""
        for y in range(y0, y0 + h):
            t = (y - y0) / max(1, h - 1)
            for x in range(x0, x0 + w):
                self.px[x, y] = jitter(mix(top, bottom, t), n)

    def save(self, *path):
        p = os.path.join(ROOT, *path)
        os.makedirs(os.path.dirname(p), exist_ok=True)
        self.im.save(p)
        print('wrote', os.path.relpath(p))


# ----------------------------------------------------------------- palette
SKIN, SKIN_SH, SKIN_HI, SKIN_DEEP = hexc('e4c2a4'), hexc('c79e80'), hexc('f1d6bf'), hexc('a87c62')
HAIR, HAIR_SH, HAIR_HI, HAIR_SHEEN = hexc('16131a'), hexc('0c0a0e'), hexc('2c2834'), hexc('323a55')
ROBE, ROBE_SH, ROBE_HI = hexc('1b1820'), hexc('0f0d12'), hexc('2e2a36')
KESA, KESA_SH, KESA_HI, KESA_SEAM = hexc('8c6c2c'), hexc('6a4f1e'), hexc('b08c44'), hexc('4e3814')
HAKAMA, HAKAMA_SH = hexc('24222a'), hexc('141218')
WHITE, WHITE_SH = hexc('e8e4dc'), hexc('b9b4aa')
SANDAL, STRAP = hexc('6b4528'), hexc('2a1c14')
EYE, LASH = hexc('1c1418'), hexc('0a0708')
RING, RING_HI = hexc('2a2a30'), hexc('6a6a78')
SCAR, SCAR_DARK, SCAR_EDGE = hexc('7a2230'), hexc('4a0f18'), hexc('c98a8a')
THREAD, THREAD_HI = hexc('0e0c10'), hexc('3c3844')


def hair_px(x, y, t=0.0):
    """A strand-y black: darker in the roots, a cool sheen running along the strands."""
    c = mix(HAIR, HAIR_SH, t)
    if (x + y * 2) % 7 == 0:
        c = HAIR_HI
    elif (x * 3 + y) % 11 == 0:
        c = HAIR_SHEEN
    return jitter(c, 3)


def skin_area(T, x0, y0, w, h):
    T.shade(x0, y0, w, h, SKIN_HI, SKIN_SH, 3)


# ----------------------------------------------------------------- the Geto skin
def geto():
    T = Tex(64, 64)
    # ---- head (base): top 8,0  bottom 16,0  right 0,8  front 8,8  left 16,8  back 24,8
    for x in range(8, 16):
        for y in range(0, 8):
            T.put(x, y, hair_px(x, y, 0.3))
    for x in range(10, 14):   # the parting of the bun runs back from the crown
        T.put(x, 3, jitter(HAIR_SH, 2))
    skin_area(T, 16, 0, 8, 8)   # under the chin
    for y in range(0, 8):
        for x in range(16, 24):
            if y < 2 or x in (16, 23):
                T.put(x, y, hair_px(x, y))
    # front face
    skin_area(T, 8, 8, 8, 8)
    for x in range(8, 16):
        T.put(x, 8, hair_px(x, 8))
    for y in range(8, 16):   # hair framing the face, long at the sides
        T.put(8, y, hair_px(8, y, 0.4))
        T.put(15, y, hair_px(15, y, 0.4))
    for (x, y) in [(9, 9), (9, 10), (10, 9), (9, 11), (9, 12)]:   # the long fringe lock falling past his right eye
        T.put(x, y, hair_px(x, y, 0.1))
    T.put(9, 13, HAIR_HI)
    T.put(11, 9, mix(SKIN_SH, SCAR, 0.5))   # the scar across the forehead (the overlay adds thread)
    for x in range(10, 15):
        T.put(x, 9, mix(SKIN, SCAR_EDGE, 0.55))
    for x in (10, 11, 13, 14):   # thin, level brows
        T.put(x, 10, hexc('3a2a2c'))
    # narrow eyes: a dark slit with a sliver of white toward the nose
    T.put(10, 11, LASH); T.put(11, 11, EYE)
    T.put(13, 11, EYE); T.put(14, 11, LASH)
    T.put(11, 12, hexc('d9b49a')); T.put(13, 12, hexc('d9b49a'))   # lower lids
    T.put(10, 12, jitter(SKIN_SH, 2)); T.put(14, 12, jitter(SKIN_SH, 2))
    T.put(11, 12, jitter(SKIN_SH, 2)); T.put(13, 12, jitter(SKIN_SH, 2))
    T.put(12, 12, SKIN_HI)   # bridge of the nose
    T.put(12, 13, SKIN_SH); T.put(11, 13, jitter(SKIN, 2))
    T.put(11, 14, SKIN_DEEP); T.put(12, 14, hexc('8a5c50')); T.put(13, 14, SKIN_DEEP)   # a thin, knowing smile
    T.put(14, 13, SKIN_DEEP)
    T.put(10, 15, SKIN_SH); T.put(13, 15, SKIN_SH)
    # sides: hair behind, the ear with a stretched lobe and a heavy gauge ring
    for (sx, flip) in ((0, False), (16, True)):
        for x in range(sx, sx + 8):
            for y in range(8, 16):
                front = (x - sx) >= 6 if flip else (x - sx) <= 1
                T.put(x, y, jitter(SKIN, 3) if front and y > 9 else hair_px(x, y, 0.25))
        ex = sx + 5 if flip else sx + 2   # the ear
        for y in range(11, 13):
            T.put(ex, y, jitter(SKIN_SH, 2))
        for (dx, dy) in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
            T.put(ex + dx, 14 + dy, RING)
        T.put(ex, 14, SKIN_DEEP)   # the stretched hole
        T.put(ex + 1, 13, RING_HI)
    for x in range(24, 32):   # back: all hair, the bun's knot high up
        for y in range(8, 16):
            T.put(x, y, hair_px(x, y, 0.2))
    T.put(27, 9, HAIR_SH); T.put(28, 9, HAIR_SH); T.put(27, 10, HAIR_HI)

    # ---- head (outer layer): the bun on top, the fall of hair round the back and sides
    for x in range(40, 48):
        for y in range(0, 8):
            if 2 <= x - 40 <= 5 and 1 <= y <= 5:
                T.put(x, y, hair_px(x, y, 0.0) if (x + y) % 3 else HAIR_SHEEN)   # the bun
            elif (x + y) % 2 == 0:
                T.put(x, y, hair_px(x, y, 0.3))
    for y in range(8, 16):
        for x in range(56, 64):   # back
            T.put(x, y, hair_px(x, y, 0.1))
        for x in (32, 33, 50, 51, 40, 47):   # sides and the edges of the face
            if not (x in (40, 47) and y > 10):
                T.put(x, y, hair_px(x, y, 0.15))
    for (x, y) in [(41, 8), (41, 9), (41, 10), (41, 11)]:   # the fringe lock, raised
        T.put(x, y, hair_px(x, y, 0.0))
    T.put(41, 12, HAIR_SHEEN)

    # ---- body: top 20,16  bottom 28,16  right 16,20  front 20,20  left 28,20  back 32,20
    T.rect(20, 16, 8, 4, ROBE, 3)
    T.rect(28, 16, 8, 4, ROBE_SH, 3)
    for (x0, w) in ((16, 4), (20, 8), (28, 4), (32, 8)):
        T.shade(x0, 20, w, 12, ROBE_HI, ROBE_SH, 3)
    for y in range(20, 32, 3):   # robe folds
        T.put(22 + (y % 2), y, ROBE_HI); T.put(26 - (y % 2), y + 1, ROBE_SH)
    # white under-collar showing in a V
    for (x, y) in [(22, 20), (23, 21), (25, 20), (24, 21), (23, 20), (24, 20)]:
        T.put(x, y, jitter(WHITE, 3))
    T.put(23, 22, WHITE_SH); T.put(24, 22, WHITE_SH)
    # the kesa: an ochre patchwork sash from his left shoulder across to his right hip, round the back too
    def kesa(x, y, edge=False):
        c = KESA_SH if edge else (KESA_HI if (x * 2 + y) % 9 == 0 else KESA)
        if (y % 4 == 0) or (x % 4 == 0 and y % 2 == 0):
            c = KESA_SEAM   # the patchwork seams
        T.put(x, y, jitter(c, 4))
    for y in range(20, 32):
        cx = 27 - (y - 20) * 7 // 11   # front diagonal
        for x in range(cx - 1, cx + 2):
            if 20 <= x < 28:
                kesa(x, y, x == cx + 1)
        bx = 32 + (y - 20) * 7 // 11   # back diagonal (mirrored)
        for x in range(bx - 1, bx + 2):
            if 32 <= x < 40:
                kesa(x, y, x == bx - 1)
    for y in range(20, 24):
        kesa(28, y); kesa(29, y)   # over the shoulder on his left side
    # the rope ring that fastens the kesa at the shoulder
    T.put(26, 21, hexc('d8c08a')); T.put(27, 22, hexc('d8c08a')); T.put(26, 22, KESA_SH)

    # body outer layer: the kesa stands proud of the robe, and the hair hangs down his back
    for y in range(36, 48):
        cx = 27 - (y - 36) * 7 // 11
        for x in (cx, cx + 1):
            if 20 <= x < 28 and (y + x) % 3:
                kesa(x, y, x == cx + 1)
    for y in range(36, 41):
        for x in range(33, 39):
            if y < 40 or x in (35, 36):
                T.put(x, y, hair_px(x, y, 0.2))   # the tail of his hair down his back

    # ---- arms: wide black sleeves, hands just showing. Right arm 40,16; left arm 32,48. Sleeves 40,32 and 48,48
    def arm(ax, ay):
        T.rect(ax + 4, ay, 4, 4, ROBE, 3)   # top
        T.rect(ax + 8, ay, 4, 4, SKIN_SH, 3)   # bottom: the palm
        for (x0, w) in ((ax, 4), (ax + 4, 4), (ax + 8, 4), (ax + 12, 4)):
            T.shade(x0, ay + 4, w, 9, ROBE_HI, ROBE_SH, 3)
            for x in range(x0, x0 + w):
                T.put(x, ay + 13, jitter(ROBE_SH, 2))
                T.put(x, ay + 14, jitter(SKIN, 3))
                T.put(x, ay + 15, jitter(SKIN_SH, 3))
        T.put(ax + 5, ay + 15, SKIN_DEEP)   # knuckle
    arm(40, 16)
    arm(32, 48)
    for (sx, sy) in ((40, 32), (48, 48)):   # sleeve outer layer: the wide cuff flares out
        for x in range(sx, sx + 16):
            for y in (sy + 11, sy + 12):
                T.put(x, y, jitter(ROBE_HI if y == sy + 11 else ROBE, 3))
    for y in range(36, 40):   # kesa over his left upper arm (outer)
        for x in range(48, 52):
            kesa(x, y)

    # ---- legs: hakama to the ankle, white tabi socks, sandals. Right leg 0,16; left leg 16,48
    def leg(lx, ly):
        T.rect(lx + 4, ly, 4, 4, HAKAMA, 3)
        T.rect(lx + 8, ly, 4, 4, SANDAL, 3)   # the sole
        for (x0, w) in ((lx, 4), (lx + 4, 4), (lx + 8, 4), (lx + 12, 4)):
            T.shade(x0, ly + 4, w, 9, HAKAMA, HAKAMA_SH, 3)
            for x in range(x0, x0 + w):
                T.put(x, ly + 13, jitter(WHITE_SH, 2))
                T.put(x, ly + 14, jitter(WHITE, 3))
                T.put(x, ly + 15, jitter(SANDAL, 3))
        for y in range(ly + 5, ly + 13, 3):   # the hakama's pleats
            T.put(lx + 5, y, HAKAMA_SH); T.put(lx + 6, y + 1, hexc('34303c'))
        T.put(lx + 5, ly + 14, STRAP); T.put(lx + 6, ly + 14, STRAP)   # sandal strap between the toes
    leg(0, 16)
    leg(16, 48)
    T.save('entity', 'kenjaku', 'geto.png')


# ----------------------------------------------------------------- the stitches overlay
def stitch():
    T = Tex(64, 64)
    # the scar, on the skin layer: one row high on the forehead, right round the head (front, both sides, back)
    row = 9
    for x0 in (0, 8, 16, 24):
        for x in range(x0, x0 + 8):
            T.put(x, row, jitter(SCAR if x % 3 else SCAR_DARK, 6))
    for x in range(9, 15):   # puckered skin along the cut on the face
        if x % 2:
            T.put(x, row - 1, (SCAR_EDGE[0], SCAR_EDGE[1], SCAR_EDGE[2], 170))
    # raised thread on the outer layer: cross-stitches, one X every other pixel, glinting on the bar
    for x0 in (32, 40, 48, 56):
        for x in range(x0, x0 + 8):
            # a bar across the cut on every other pixel, the slanted pull of the thread above it between
            if (x - x0) % 2 == 0:
                T.put(x, row, THREAD_HI if (x // 2) % 2 else THREAD)
            else:
                T.put(x, row - 1, THREAD)
    T.save('entity', 'kenjaku', 'stitch.png')


# ----------------------------------------------------------------- the brain
def brain():
    T = Tex(64, 32)
    PINK, PINK_SH, PINK_HI, FOLD, BLOOD = hexc('d98a96'), hexc('b0606e'), hexc('f2b4bc'), hexc('8c3c4c'), hexc('6a0f1c')
    T.rect(9, 0, 9, 9, PINK, 4)   # top
    for x in range(9, 18):   # the gyri: winding folds, and the long fissure down the middle
        for y in range(0, 9):
            u, v = x - 9, y
            if u == 4:
                T.put(x, y, FOLD)
            elif (u * 2 + v * 3 + (u * v) % 3) % 5 == 0:
                T.put(x, y, PINK_SH)
            elif (u + v * 2) % 7 == 0:
                T.put(x, y, PINK_HI)
    T.rect(18, 0, 9, 9, BLOOD, 6)   # underneath
    for x0 in (0, 9, 18, 27):   # sides: folds over a ragged bloody rim
        for x in range(x0, x0 + 9):
            T.put(x, 9, jitter(PINK_SH if x % 3 else FOLD, 5))
            T.put(x, 10, jitter(BLOOD if x % 2 else hexc('8a1a2a'), 6))
    T.save('entity', 'kenjaku', 'brain.png')


# ----------------------------------------------------------------- the trophy
def trophy():
    """Kenjaku's Choice: three domains held up like specimens, in jars over a scrap of his stitched skin."""
    T = Tex(16, 16)
    GLASS, GLASS_HI, LID = hexc('9fb4c8'), hexc('e8f2ff'), hexc('3a3036')
    jars = [(1, hexc('bfd8ff'), hexc('0e1630')), (6, hexc('ff6a1a'), hexc('2c0e06')), (11, hexc('7a4bc8'), hexc('0e0818'))]
    for (x0, glow, deep) in jars:
        for x in range(x0, x0 + 4):
            T.put(x, 2, LID)
            for y in range(3, 9):
                edge = x in (x0, x0 + 3) or y == 8
                T.put(x, y, GLASS if edge else jitter(mix(glow, deep, (y - 3) / 6), 6))
        T.put(x0 + 1, 4, GLASS_HI)
        T.put(x0 + 2, 5, glow)   # the domain inside, glowing
    for x in range(1, 15):   # the skin scrap with the stitched scar
        for y in range(10, 15):
            if (x, y) in [(1, 10), (14, 10), (1, 14), (14, 14)]:
                continue
            T.put(x, y, jitter(SKIN if y > 10 else SKIN_HI, 4))
    for x in range(2, 14):
        T.put(x, 12, SCAR if x % 2 else SCAR_DARK)
        if x % 2 == 0:
            T.put(x, 11, THREAD)
            T.put(x, 13, THREAD)
    T.save('item', 'kenjakus_choice.png')


if __name__ == '__main__':
    geto()
    stitch()
    brain()
    trophy()
