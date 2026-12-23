"""JJK Additions 0.61: skins for the rival sorcerers and the Cannoneer. Original people, nobody from the series.
64x64 player skins, painted face by face.   python3 tools/sorcerer_skins.py"""
import os
import random
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/jjk/textures/entity/sorcerer')
# part: (x of the net, y, width, height, depth); the outer layer of each sits elsewhere on the sheet
PARTS = {'head': (0, 0, 8, 8, 8), 'hat': (32, 0, 8, 8, 8), 'body': (16, 16, 8, 12, 4), 'jacket': (16, 32, 8, 12, 4), 'arm_r': (40, 16, 4, 12, 4), 'sleeve_r': (40, 32, 4, 12, 4),
         'arm_l': (32, 48, 4, 12, 4), 'sleeve_l': (48, 48, 4, 12, 4), 'leg_r': (0, 16, 4, 12, 4), 'pants_r': (0, 32, 4, 12, 4), 'leg_l': (16, 48, 4, 12, 4), 'pants_l': (0, 48, 4, 12, 4)}
SIDE = ('right', 'front', 'left', 'back')


def h(c):
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))


class Skin:
    def __init__(self, seed):
        self.im = Image.new('RGBA', (64, 64))
        self.r = random.Random(seed)

    def at(self, part, face):
        x, y, w, hh, d = PARTS[part]
        return {'top': (x + d, y, w, d), 'bottom': (x + d + w, y, w, d), 'right': (x, y + d, d, hh), 'front': (x + d, y + d, w, hh), 'left': (x + d + w, y + d, d, hh), 'back': (x + 2 * d + w, y + d, w, hh)}[face]

    def px(self, part, face, x, y, c, n=0):
        X, Y, W, H = self.at(part, face)
        if 0 <= x < W and 0 <= y < H:
            j = self.r.randint(-n, n)
            self.im.putpixel((X + x, Y + y), tuple(max(0, min(255, v + j)) for v in h(c)) + (255,))

    def paint(self, part, c, y0=0, y1=99, faces=SIDE + ('top', 'bottom'), n=5, dark=0.72, fold=0):
        """Fill rows y0..y1, a little darker towards the bottom and the edges, with vertical folds if asked."""
        for f in faces:
            X, Y, W, H = self.at(part, f)
            for y in range(H):
                if f in SIDE and not y0 <= y <= y1:
                    continue
                for x in range(W):
                    k = 1.0 - (1 - dark) * 0.55 * (y / H if f in SIDE else 0) - (0.10 if f in SIDE and x in (0, W - 1) else 0) - (0.1 if fold and (x + (f == 'back')) % fold == 0 else 0)
                    j = self.r.randint(-n, n)
                    self.im.putpixel((X + x, Y + y), tuple(max(0, min(255, int(v * k) + j)) for v in h(c)) + (255,))

    def rows(self, part, face, art, pal, x=0, y=0):
        for j, row in enumerate(art):
            for i, ch in enumerate(row):
                if ch in pal:
                    self.px(part, face, x + i, y + j, pal[ch], 3)

    def both(self, a, *args, **kw):
        for s in 'rl':
            self.paint(a + '_' + s, *args, **kw)

    def save(self, name):
        os.makedirs(OUT, exist_ok=True)
        self.im.save(os.path.join(OUT, name + '.png'))


def face(S, skin, shade, eye, brow, mouth='9c5a50', white='f2ede6'):
    S.paint('head', skin, n=3, dark=0.8)
    S.rows('head', 'front', ['........', '........', '........', '.bb..bb.', '.we..ew.', '...ss...', '........', '..smms..'], {'b': brow, 'w': white, 'e': eye, 's': shade, 'm': mouth})


def hair(S, c, hi, front, side=5, back=8, outer=True):
    """front: 8-wide rows for the brow, '#' hair, '+' highlight."""
    for part in ('head', 'hat') if outer else ('head',):
        S.paint(part, c, faces=('top',), n=6)
        for f in ('right', 'left'):
            S.paint(part, c, 0, side - (part == 'hat'), faces=(f,), n=6, fold=3)
        S.paint(part, c, 0, back - (part == 'hat'), faces=('back',), n=6, fold=3)
    S.rows('hat' if outer else 'head', 'front', front, {'#': c, '+': hi})
    for x in range(1, 7, 2):
        S.px('hat' if outer else 'head', 'top', x, 3, hi, 4)


def rival_0():
    """The Collector: long ash coat, high collar, paper seals pinned in rows, one lens."""
    S = Skin(10)
    face(S, 'd9b698', 'b88f72', '3a5a4a', '4a4038')
    hair(S, '6e6660', '9a9088', ['+##+###+', '##.##.##', '#.....#.'], side=4)
    S.rows('hat', 'front', ['ooo.', 'ogo.', 'ooo.'], {'o': 'b08a3c', 'g': '9fe8d0'}, x=5, y=3)
    S.paint('body', '26242a')
    S.both('arm', '4a4a54', fold=3)
    for s in 'rl':
        S.paint('arm_' + s, 'c9a588', 10, 11, faces=SIDE + ('bottom',))
        S.paint('sleeve_' + s, '54545f', 0, 8, faces=SIDE + ('top',), fold=3)
        S.paint('sleeve_' + s, 'b08a3c', 8, 8, faces=SIDE)
    S.paint('jacket', '54545f', faces=('right', 'left', 'back'), fold=3)
    for x in (0, 1, 6, 7):
        for y in range(12):
            S.px('jacket', 'front', x, y, '54545f' if x in (0, 7) else '6a6a76', 4)
    for f in ('front', 'back'):
        for x in range(8):
            S.px('jacket', f, x, 0, '6a6a76', 4)
    for y in (2, 5, 8):
        for x in (1, 6):
            S.px('jacket', 'front', x, y, 'efe6c8')
            S.px('jacket', 'front', x, y + 1, 'a02a2a')
    S.both('leg', '2c2a30')
    S.both('pants', '54545f', 0, 7, faces=('right', 'left', 'back'), fold=3)
    for s in 'rl':
        S.paint('leg_' + s, '1a1618', 9, 11, faces=SIDE + ('bottom',))
    S.save('rival_0')


def rival_1():
    """The Mendicant: a straw hat worn low, saffron over grey, beads, a red cord."""
    S = Skin(11)
    face(S, 'c08f68', '966a48', '2a1c14', '2a1c14')
    hair(S, '2a2422', '463c38', [], side=2, back=3, outer=False)
    for f in SIDE:
        for x in range(8):
            for y in range(0, 4):
                S.px('hat', f, x, y, ('c8a868' if (x + y) % 3 else '9a7a42') if y < 3 else '6a5028', 4)
    S.paint('hat', 'd0b070', faces=('top',), n=9)
    S.rows('head', 'front', ['..kkkk..', '...kk...'], {'k': '4a342a'}, y=6)
    S.paint('body', '6c6a6e', fold=3)
    S.paint('jacket', 'c07a28', 0, 9, faces=('back', 'left', 'right'), fold=3)
    for y in range(12):
        for x in range(8):
            if x + y < 9 and x < 7:
                S.px('jacket', 'front', x, y, 'c07a28' if (x + y) % 4 else '9a5c1c', 4)
    for x in range(8):
        S.px('jacket', 'front', x, 1 + min(x, 7 - x), '3a1e16' if x % 2 else '6a3424')
    S.both('arm', '6c6a6e', fold=3)
    for s in 'rl':
        S.paint('sleeve_' + s, '7a787c', 0, 9, faces=SIDE + ('top',), fold=2)
        S.paint('arm_' + s, 'c08f68', 10, 11, faces=SIDE + ('bottom',))
        S.paint('sleeve_' + s, 'a8242c', 10, 10, faces=SIDE)
    S.both('leg', '58565a', fold=2)
    for s in 'rl':
        S.paint('leg_' + s, 'e0dcd0', 8, 10, faces=SIDE)
        S.paint('leg_' + s, '8a6a3a', 11, 11, faces=SIDE + ('bottom',))
    S.save('rival_1')


def rival_2():
    """The Bookmaker: bleached crop, dark glasses, a loud tracksuit with odds written down the sleeve."""
    S = Skin(12)
    face(S, 'e6c09c', 'c0906c', '20202a', '8a7038')
    hair(S, 'e4cf7c', 'fff0b0', ['#+##+##+', '#.#.##.#'], side=3, back=5)
    S.rows('hat', 'front', ['kkkkkkkk', '.kk..kk.'], {'k': '14141c'}, y=4)
    S.px('hat', 'front', 2, 4, '6aa0d0'); S.px('hat', 'front', 6, 4, '6aa0d0')
    for f in ('right', 'left'):
        for x in range(8):
            S.px('hat', f, x, 4, '14141c')
    S.paint('body', 'e8e6e0')
    S.paint('jacket', '1e6a62', faces=('back', 'left', 'right', 'top'), fold=4)
    for y in range(12):
        for x in range(8):
            if x not in (3, 4) or y > 5:
                S.px('jacket', 'front', x, y, 'f0d048' if x in (3, 4) else '1e6a62', 4)
    S.rows('jacket', 'back', ['.yyyy.', 'y....y', 'y.yy.y', 'y....y', '.yyyy.'], {'y': 'f0d048'}, x=1, y=3)
    S.rows('body', 'front', ['g..g', '.gg.'], {'g': 'd8a830'}, x=2, y=1)
    S.both('arm', '1e6a62')
    S.both('sleeve', '247a70', 0, 9, faces=SIDE + ('top',))
    for s, f in (('r', 'right'), ('l', 'left')):
        for y in range(10):
            S.px('sleeve_' + s, f, 1, y, 'f0f0ea')
            if y % 3 != 2:
                S.px('sleeve_' + s, f, 2, y, 'c83a3a')
        S.paint('arm_' + s, 'e6c09c', 10, 11, faces=SIDE + ('bottom',))
        S.px('arm_' + s, 'front', 1, 11, 'd8a830')
    S.both('leg', '1c5e58')
    for s, f in (('r', 'right'), ('l', 'left')):
        for y in range(10):
            S.px('leg_' + s, f, 1, y, 'f0f0ea')
        S.paint('leg_' + s, 'e8e4dc', 10, 11, faces=SIDE + ('bottom',))
    S.save('rival_2')


def rival_3():
    """The Widow's Hand: a mourning kimono, white hair tied back, a cloth across one eye."""
    S = Skin(13)
    face(S, 'ead2c4', 'c8a698', '8a2a3a', 'b8b0b4', mouth='a03848')
    hair(S, 'dcd8de', 'ffffff', ['##+##+##', '##....##', '#......#', '#......#'], side=8, back=8)
    S.rows('hat', 'front', ['.....kkk', 'kkkkkkkk', '.kkk....'], {'k': '2a2230'}, y=3)
    for x in range(8):
        S.px('hat', 'right', x, 4, '2a2230'); S.px('hat', 'left', x, 3, '2a2230'); S.px('hat', 'back', x, 4, '2a2230')
    S.paint('body', '1c1a24', fold=3)
    for y in range(6):
        S.px('body', 'front', 3 - (y > 3), y, 'e8e4ea'); S.px('body', 'front', 4 + (y > 3) - (y > 4), y, 'e8e4ea')
        S.px('body', 'front', 4, y, 'ead2c4' if y < 2 else '1c1a24')
    S.paint('jacket', '6a1e30', 7, 9, faces=SIDE)
    S.rows('jacket', 'back', ['.rrrr.', 'rrkkrr', 'rrkkrr', '.rrrr.'], {'r': '8a2a40', 'k': '4a1220'}, x=1, y=5)
    for part in ('sleeve_r', 'sleeve_l'):
        S.paint(part, '1c1a24', 0, 10, faces=SIDE + ('top',), fold=3)
        for f in SIDE:
            for x in range(4):
                S.px(part, f, x, 10, '8a2a40')
            S.px(part, f, 1, 7, 'c8c0d0'); S.px(part, f, 2, 6, 'c8c0d0'); S.px(part, f, 2, 8, '8a8296')
    S.both('arm', 'ead2c4')
    S.both('leg', '1c1a24', fold=3)
    S.both('pants', '1c1a24', 0, 9, faces=('right', 'left', 'back', 'front'), fold=2)
    for s in 'rl':
        for f in SIDE:
            for x in range(4):
                S.px('pants_' + s, f, x, 9, '4a4656')
            S.px('pants_' + s, f, (1 if s == 'r' else 2), 5, 'c8c0d0')
        S.paint('leg_' + s, 'e8e4ea', 10, 11, faces=SIDE + ('bottom',))
    S.save('rival_3')


def cannoneer():
    """The Cannoneer: an old gunner's coat gone at the sleeves, both arms burnt pale blue to the elbow by what he fires, a brass collar he never fills."""
    S = Skin(14)
    face(S, 'b07c58', '865a3e', '7ae8ff', '3c2a22', mouth='6a3a30')
    hair(S, '8c2f22', 'c8553a', ['#..##..#', '........'], side=3, back=6)
    for f in SIDE:
        for x in range(8):
            S.px('hat', f, x, 7, 'b88a34' if x % 3 else '7a5818')
    S.rows('head', 'front', ['h......h', 'hh....hh'], {'h': '5a2a20'}, y=5)
    for y, x in ((1, 5), (2, 5), (3, 6), (4, 6), (5, 6)):   # a scar the colour of the beam
        S.px('head', 'front', x, y, '9fe8f4')
    S.paint('body', '9a6a4c')
    S.rows('body', 'front', ['..s..s..', '...ss...', '..s..s..', '........', '..ssss..'], {'s': '7c5038'}, y=2)
    S.paint('jacket', '3c3028', faces=('back', 'left', 'right', 'top'), fold=4)
    for y in range(12):
        for x in (0, 1, 6, 7):
            S.px('jacket', 'front', x, y, '3c3028' if x in (0, 7) else '594436', 4)
        if y % 3 == 1:
            S.px('jacket', 'front', 1, y, 'd0a040'); S.px('jacket', 'front', 6, y, 'd0a040')
    S.rows('jacket', 'back', ['..cc..', '.c..c.', 'c.cc.c', '.c..c.', '..cc..'], {'c': '6ad8ee'}, x=1, y=3)
    for s in 'rl':
        S.paint('arm_' + s, 'b07c58', 0, 5)
        S.paint('arm_' + s, '8ecfdc', 6, 11, faces=SIDE + ('bottom',), n=9)
        S.paint('sleeve_' + s, '3c3028', 0, 3, faces=SIDE + ('top',), fold=2)
        for f in SIDE:
            for k in range(3):
                S.px('arm_' + s, f, S.r.randint(0, 3), 4 + k, '8ecfdc')
            S.px('arm_' + s, f, S.r.randint(0, 3), S.r.randint(7, 10), 'f0ffff')
            for x in range(4):
                S.px('sleeve_' + s, f, x, 3, 'd0a040' if x % 2 else '8a6420')
    S.both('leg', '4a4038', fold=3)
    for s in 'rl':
        S.paint('leg_' + s, '201814', 8, 11, faces=SIDE + ('bottom',))
        S.paint('pants_' + s, '3c3028', 0, 5, faces=('right', 'left', 'back'), fold=2)
    for f in SIDE:
        for x in range(8):
            S.px('body', f, x, 10, '201814')
    S.px('body', 'front', 3, 10, 'd0a040'); S.px('body', 'front', 4, 10, 'd0a040')
    S.save('cannoneer')


def preview(path, names, s=9):
    sheet = Image.new('RGB', (len(names) * 34 * s, 34 * s), (30, 28, 36))
    for i, n in enumerate(names):
        im = Image.open(os.path.join(OUT, n + '.png')); S = Skin(0)
        for k, side in enumerate(('front', 'back')):
            fig = Image.new('RGBA', (16, 32))
            lr = ('r', 'l') if side == 'front' else ('l', 'r')
            for p, ov, pos in (('head', 'hat', (4, 0)), ('body', 'jacket', (4, 8)), ('arm_' + lr[0], 'sleeve_' + lr[0], (0, 8)), ('arm_' + lr[1], 'sleeve_' + lr[1], (12, 8)), ('leg_' + lr[0], 'pants_' + lr[0], (4, 20)), ('leg_' + lr[1], 'pants_' + lr[1], (8, 20))):
                for q in (p, ov):
                    X, Y, W, H = S.at(q, side)
                    t = im.crop((X, Y, X + W, Y + H)); fig.alpha_composite(t, pos)
            fig = fig.resize((16 * s, 32 * s), Image.NEAREST)
            sheet.paste(fig, ((i * 34 + k * 17) * s, s), fig)
    sheet.save(path)


if __name__ == '__main__':
    for f in (rival_0, rival_1, rival_2, rival_3, cannoneer):
        f()
    preview('/tmp/skins.png', ['rival_0', 'rival_1', 'rival_2', 'rival_3', 'cannoneer'])
