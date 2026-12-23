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


def gloves(S, c, y=10):
    for s in 'rl':
        S.paint('arm_' + s, c, y, 11, faces=SIDE + ('bottom',))


def boots(S, c, y=9):
    for s in 'rl':
        S.paint('leg_' + s, c, y, 11, faces=SIDE + ('bottom',))


def front(S, part, colour, keep, n=4):
    """Paint the front of a layer wherever keep(x, y) says so."""
    for y in range(12):
        for x in range(8):
            if keep(x, y):
                S.px(part, 'front', x, y, colour, n)


def belt(S, c, y=10, part='body'):
    for f in SIDE:
        for x in range(8):
            S.px(part, f, x, y, c, 3)


def rival_4():
    """The Night Butcher: a stained apron, a tied headcloth, forearms like hams."""
    S = Skin(20)
    face(S, 'd8a888', 'b07c60', '3a3a40', '3a2a22', mouth='7a4038')
    S.rows('head', 'front', ['b......b', 'bbbbbbbb', 'bb....bb', '.bbbbbb.'], {'b': '3a2a22'}, y=4)
    S.rows('head', 'front', ['.we..ew.', '...ss...'], {'w': 'f2ede6', 'e': '3a3a40', 's': 'b07c60'}, y=4)
    S.paint('hat', '9a2f2c', 0, 2, faces=SIDE + ('top',), n=6)
    for x in range(0, 8, 2):
        for f in SIDE:
            S.px('hat', f, x, 1, 'e8dcc8')
    S.rows('hat', 'back', ['.rr.', 'r..r', 'r..r'], {'r': '9a2f2c'}, x=2, y=3)
    S.paint('body', '3e4652')
    front(S, 'jacket', 'e6e0d4', lambda x, y: 1 <= x <= 6 and (y > 1 or x in (1, 6)))
    S.rows('jacket', 'front', ['..r...', '.rr..r', '....rr', 'r.....', 'rr..r.'], {'r': '8a2420'}, x=1, y=5)
    S.rows('jacket', 'back', ['w......w', '.w....w.', '..w..w..', '...ww...', '..w..w..', '.w....w.', 'wwwwwwww'], {'w': 'd8d0c0'}, y=1)
    S.both('arm', 'd8a888')
    S.both('sleeve', '3e4652', 0, 3, faces=SIDE + ('top',))
    gloves(S, 'a83c34', 9)
    S.both('leg', '2c323c', fold=3)
    for s in 'rl':
        for y in range(6):
            for x in range(4):
                S.px('pants_' + s, 'front', x, y, 'e6e0d4' if (x + y) % 5 else 'a04038', 4)
    boots(S, 'e4dfd4', 7)
    S.save('rival_4')


def rival_5():
    """The Lampwright: an indigo work coat with a lit lantern on the back, an orange scarf, soot on the cheek."""
    S = Skin(21)
    face(S, 'e2ba94', 'ba8c68', 'c87820', '1c1a20')
    hair(S, '1e1c24', '3c3a4a', ['########', '#.##.#.#', '#......#'], side=4, back=6)
    S.rows('head', 'front', ['k.', 'kk'], {'k': '6a5a50'}, x=6, y=5)
    S.paint('body', 'd8d2c4')
    S.paint('jacket', '26346a', faces=('right', 'left', 'back', 'top'), fold=3)
    front(S, 'jacket', '26346a', lambda x, y: x < 3 or x > 4)
    front(S, 'jacket', 'e8e4d8', lambda x, y: x in (2, 5) and y > 1)
    S.rows('jacket', 'back', ['..kk..', '.oooo.', 'oyyyyo', 'oywwyo', 'oyyyyo', '.oooo.', '..kk..', '..r...'], {'k': '14141c', 'o': 'd8641c', 'y': 'f4a83a', 'w': 'fff0b8', 'r': 'c83a2c'}, x=1, y=2)
    for f in SIDE:
        for x in range(8):
            S.px('jacket', f, x, 0, 'e07a28', 6); S.px('jacket', f, x, 1, 'c8621c' if x % 2 else 'e07a28', 6)
    S.rows('jacket', 'front', ['oo', 'Oo', 'oO', 'oo'], {'o': 'e07a28', 'O': 'b85414'}, x=1, y=2)
    belt(S, '14182c', 9, 'jacket')
    S.both('arm', 'e2ba94')
    S.both('sleeve', '26346a', 0, 8, faces=SIDE + ('top',), fold=3)
    for s in 'rl':
        S.paint('sleeve_' + s, 'e8e4d8', 8, 8, faces=SIDE)
    S.both('leg', '1c2446', fold=2)
    boots(S, 'c8b48c', 10)
    S.save('rival_5')


def rival_6():
    """The Archivist: an olive cardigan ruined with ink, round glasses, one long brown plait."""
    S = Skin(22)
    face(S, 'f0d0b4', 'cca082', '4a6a3a', '5a3a24', mouth='b06860')
    hair(S, '6a4228', '9a6840', ['+##+##+#', '#######.', '##...#..', '#.......'], side=8, back=8)
    S.rows('hat', 'front', ['gggggggg', 'gb.gg.bg', 'ggg..ggg'], {'g': 'd0b050', 'b': 'bfe0e8'}, y=3)
    S.paint('body', 'ece8dc')
    S.rows('body', 'front', ['n.nn.n', '.nnnn.', '..nn..', '..nn..', '..nn..', '..n...'], {'n': '2a2e48'}, x=1)
    for f in ('right', 'left'):
        S.paint('jacket', '76803e', faces=(f,), fold=2)
    front(S, 'jacket', '76803e', lambda x, y: x < 2 or x > 5 or y > 8 and x not in (3, 4))
    for y in range(12):
        for x in range(8):
            S.px('jacket', 'back', x, y, '76803e' if x % 2 else '667036', 4)
    S.rows('jacket', 'back', ['hhhh', '.HH.', '.hh.', '.HH.', '.hh.', '.HH.', '.hh.', '.rr.', '.hh.'], {'h': '6a4228', 'H': '8a5a38', 'r': 'c84848'}, x=2)
    S.both('arm', 'f0d0b4')
    S.both('sleeve', '76803e', 0, 9, faces=SIDE + ('top',), fold=2)
    for s in 'rl':
        for f in SIDE:
            for k in range(5):
                S.px('arm_' + s, f, S.r.randint(0, 3), S.r.randint(9, 11), '181a2a')
            S.px('sleeve_' + s, f, S.r.randint(0, 3), 8, '20243a'); S.px('sleeve_' + s, f, S.r.randint(0, 3), 9, '20243a')
    S.both('leg', '3a3230', fold=2)
    S.both('pants', '4a4038', 0, 6, faces=SIDE, fold=2)
    boots(S, '6a3a24', 9)
    S.save('rival_6')


def rival_7():
    """The Wreck Diver: a black wetsuit with glowing seams, goggles pushed up, hair still dripping."""
    S = Skin(23)
    face(S, 'b88a6c', '8e6248', '38c8c0', '1c4a4c')
    hair(S, '1e5a5e', '44a0a0', ['##+##+##', '########', '#.#..##.', '......#.'], side=5, back=7)
    S.rows('hat', 'front', ['kkkkkkkk', 'kcckkcck'], {'k': '20222a', 'c': '8af0ff'}, y=0)
    for f in ('right', 'left', 'back'):
        for x in range(8):
            S.px('hat', f, x, 1, '20222a')
    S.paint('body', '16181e')
    for y in range(12):
        S.px('body', 'front', 1 if y < 6 else 2, y, '3ad0d8'); S.px('body', 'front', 6 if y < 6 else 5, y, '3ad0d8')
        S.px('body', 'back', 3 + (y % 2), y, '2a9aa4')
    S.paint('jacket', '5a5c48', 3, 4, faces=SIDE)
    S.rows('jacket', 'front', ['.gg.', 'g..g', 'g..g', '.gg.'], {'g': 'c8a040'}, x=2, y=2)
    S.rows('jacket', 'back', ['yyyy', 'yYYy', 'yYYy', 'yYYy', 'yYYy', 'yyyy'], {'y': 'b88a1c', 'Y': 'e8b830'}, x=2, y=2)
    belt(S, '6a6c70', 10)
    S.px('body', 'front', 2, 10, 'b8bac0'); S.px('body', 'front', 5, 10, 'b8bac0')
    S.both('arm', '16181e')
    S.both('leg', '16181e')
    for s, f in (('r', 'right'), ('l', 'left')):
        for y in range(12):
            S.px('arm_' + s, f, 1, y, '3ad0d8'); S.px('leg_' + s, f, 2, y, '3ad0d8')
        S.paint('arm_' + s, 'b88a6c', 11, 11, faces=SIDE + ('bottom',))
        S.paint('leg_' + s, '2a7a80', 10, 11, faces=SIDE + ('bottom',))
    S.rows('leg_r', 'front', ['sss', 's.s'], {'s': '8a8c90'}, y=3)
    S.save('rival_7')


def rival_8():
    """The Falconer: grey feathers over one shoulder, a leather gauntlet, a hood bell at the belt."""
    S = Skin(24)
    face(S, 'c89a72', '9c6e4c', 'e8b020', '6a6460', mouth='844a3c')
    hair(S, '8a8480', 'c8c4bc', ['##.##+##', '#......#'], side=6, back=8)
    for x, y in ((2, 5), (2, 6), (1, 7)):
        S.px('head', 'front', x, y, 'a86850')
    S.paint('body', '6a4a30', fold=4)
    S.rows('body', 'front', ['.w....w.', '..w..w..', '...ww...', '..l..l..', '...ll...', '..l..l..', '...ll...'], {'w': 'd8c8a8', 'l': '2c1c12'})
    for f in SIDE:
        for y in range(5):
            for x in range(8):
                if (f == 'front' and x < 4 or f == 'back' and x > 3 or f == 'right') and y < 5 - (x % 2):
                    S.px('jacket', f, x, y, ('b8b4ae', '8c8884', 'dcd8d0')[(x + y * 2) % 3], 6)
    S.both('arm', 'c89a72')
    S.both('sleeve', '4c5a40', 0, 6, faces=SIDE + ('top',), fold=2)
    for f in SIDE + ('top',):
        for y in range(5):
            for x in range(4):
                S.px('sleeve_r', f, x, y, ('b8b4ae', '8c8884', 'dcd8d0', '6a6662')[(x + y * 2) % 4], 6)
    S.paint('sleeve_l', '5a3218', 5, 11, faces=SIDE + ('bottom',))
    for f in SIDE:
        for x in range(4):
            S.px('sleeve_l', f, x, 5, 'c8a040'); S.px('sleeve_l', f, x, 8, '3a1e0e')
    belt(S, '2c1c12', 9)
    S.px('body', 'front', 6, 10, 'e8c040'); S.px('body', 'front', 6, 11, 'b88a20')
    S.both('leg', '4c5a40', fold=3)
    boots(S, '3a2416', 6)
    S.save('rival_8')


def rival_9():
    """The Penitent: wrapped in white from the crown down, a rope round the waist, one eye left uncovered."""
    S = Skin(25)
    face(S, 'c8a08c', '9a7462', 'b02828', 'c8a08c')
    S.paint('head', 'dcd4c4', faces=('top', 'back', 'left', 'right'), n=5)
    for f in SIDE:
        for y in range(8):
            for x in range(8):
                if f != 'front' or not (y in (3, 4) and x >= 4):
                    S.px('hat', f, x, y, 'e8e2d4' if (y * 2 + x // 3) % 5 else 'a89c88', 4)
    S.paint('hat', 'e8e2d4', faces=('top',), n=6)
    S.rows('hat', 'front', ['.r.', 'rrr', '.r.', '.r.'], {'r': 'a02828'}, x=1, y=0)
    S.paint('body', 'e4decf', fold=3)
    S.paint('jacket', 'd0c8b6', faces=('back', 'right', 'left'), fold=2)
    front(S, 'jacket', 'd0c8b6', lambda x, y: x + y < 7 or x - y > 3)
    S.rows('jacket', 'back', ['rrrr', 'r..r', '.rr.', '.rr.', 'r..r', 'rrrr'], {'r': 'a02828'}, x=2, y=2)
    for f in SIDE:
        for x in range(8):
            S.px('jacket', f, x, 9, 'b08848' if x % 2 else '7a5a28')
    S.px('jacket', 'front', 2, 10, 'b08848'); S.px('jacket', 'front', 2, 11, '7a5a28')
    S.both('arm', 'c8a08c')
    S.both('sleeve', 'e4decf', 0, 7, faces=SIDE + ('top',), fold=2)
    for s in 'rl':
        for f in SIDE:
            for y in range(8, 11):
                for x in range(4):
                    if (x + y) % 3:
                        S.px('sleeve_' + s, f, x, y, 'f0ebe0' if (x + y) % 2 else 'b8ae9a')
    S.both('leg', 'd8d0c0', fold=2)
    for s in 'rl':
        S.paint('leg_' + s, 'c8a08c', 9, 11, faces=SIDE)
        S.paint('leg_' + s, '8a6a3a', 11, 11, faces=SIDE + ('bottom',))
        S.px('leg_' + s, 'front', 1, 10, '8a6a3a'); S.px('leg_' + s, 'front', 2, 10, '8a6a3a')
    S.save('rival_9')


def rival_10():
    """The Broker: a pinstriped suit, a red tie, black gloves, and a smile he practises."""
    S = Skin(26)
    face(S, 'eccaac', 'c49a7c', '6a4a9a', '241c1c', mouth='fff4ec')
    S.rows('head', 'front', ['m....m', '.mmmm.'], {'m': 'a05048'}, x=1, y=6)
    hair(S, '2a1e1c', '6a4a40', ['#+##+##+', '......##'], side=3, back=6)
    S.paint('body', 'f0eee8')
    for y in range(9):
        S.px('body', 'front', 3, y, 'b01c28'); S.px('body', 'front', 4, y, '8a141e' if y else 'b01c28')
    for f in ('right', 'left', 'back'):
        W = S.at('jacket', f)[2]
        S.paint('jacket', '34343e', faces=(f,), n=3)
        for x in range(1, W, 2):
            for y in range(12):
                S.px('jacket', f, x, y, '5c5c6a', 3)
    front(S, 'jacket', '34343e', lambda x, y: abs(x - 3.5) > 2.6 - y * 0.25)
    front(S, 'jacket', '5c5c6a', lambda x, y: x in (0, 7))
    S.rows('jacket', 'front', ['g', 'g'], {'g': 'd0b048'}, x=4, y=9)
    S.px('jacket', 'front', 6, 3, 'b01c28'); S.px('jacket', 'front', 5, 3, 'd84050')
    S.both('arm', '34343e', n=3)
    for s in 'rl':
        for f in SIDE:
            for y in range(10):
                S.px('arm_' + s, f, 1, y, '5c5c6a', 3); S.px('arm_' + s, f, 3, y, '5c5c6a', 3)
            for x in range(4):
                S.px('arm_' + s, f, x, 9, 'f0eee8')
        for f in SIDE:
            for y in range(12):
                S.px('leg_' + s, f, 1, y, '34343e', 3)
    gloves(S, '101014')
    S.both('leg', '34343e', n=3)
    for s in 'rl':
        for f in SIDE:
            for y in range(10):
                S.px('leg_' + s, f, 1, y, '5c5c6a', 3); S.px('leg_' + s, f, 3, y, '5c5c6a', 3)
    boots(S, '14100e', 10)
    S.save('rival_10')


def rival_11():
    """The Drifter: a striped blanket worn as a poncho, a black hat, a week of beard."""
    S = Skin(27)
    face(S, 'b98560', '8a5e40', '4a4a3a', '2a1c14', mouth='7a4434')
    for x in range(8):
        for y in (6, 7):
            if (x + y) % 2:
                S.px('head', 'front', x, y, '4a3426')
    hair(S, '2e2018', '4a382c', [], side=6, back=8, outer=False)
    S.paint('hat', '1a1818', 0, 1, faces=SIDE + ('top',), n=4)
    for f in SIDE:
        for x in range(8):
            S.px('hat', f, x, 2, 'a87030' if x % 3 else 'd8b060')
            S.px('hat', f, x, 3, '0e0c0c')
    S.paint('body', '7a6a54')
    stripes = ['8a2e24', '8a2e24', 'd8a040', '2a5a58', '2a5a58', 'e4d8bc', '8a2e24', '8a2e24', 'd8a040', '2a5a58']
    for f in SIDE:
        for x in range(8):
            for y, c in enumerate(stripes):
                if f != 'front' or y > 1 or x not in (3, 4):
                    S.px('jacket', f, x, y, c, 7)
            if x % 2:
                S.px('jacket', f, x, 10, 'e4d8bc')
    for s in 'rl':
        for f in SIDE + ('top',):
            for x in range(4):
                for y, c in enumerate(stripes[:7]):
                    S.px('sleeve_' + s, f, x, y, c, 7)
                if x % 2:
                    S.px('sleeve_' + s, f, x, 7, 'e4d8bc')
    S.both('arm', 'b98560')
    S.both('leg', '54483a', fold=3)
    boots(S, '3a2010', 6)
    for s in 'rl':
        S.px('leg_' + s, 'back', 1, 10, 'c8c8c8'); S.px('leg_' + s, 'back', 2, 10, 'c8c8c8')
    S.save('rival_11')


def rival_12():
    """The Festival Thief: a paper fox mask over half the face, a plum yukata full of someone else's fireworks."""
    S = Skin(28)
    face(S, 'f0cdb0', 'cc9e80', '7a3ac0', '3a2440', mouth='c05058')
    hair(S, '3c2850', '6c4c8c', ['#+##+###', '###.....', '##......'], side=7, back=8)
    S.rows('hat', 'front', ['w...', 'ww.w', 'wwww', 'wrrw', 'wwkw', 'rwww', '.wwk', '..w.'], {'w': 'f6f2ea', 'r': 'd03838', 'k': '20202a'}, x=4)
    S.paint('body', '5a2a62', fold=3)
    for y in range(5):
        S.px('body', 'front', 2 + y // 2, y, 'f0e6f0'); S.px('body', 'front', 5 - y // 2, y, 'f0e6f0')
        for x in range(3 + y // 2, 5 - y // 2):
            S.px('body', 'front', x, y, 'f0cdb0')
    def burst(part, f, x, y, c):
        for a, b in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            S.px(part, f, x + a, y + b, 'fff4c0' if (a, b) == (0, 0) else c)
    burst('body', 'front', 1, 6, 'f0803c'); burst('body', 'back', 2, 3, '50d0c0'); burst('body', 'back', 5, 6, 'f0803c')
    S.paint('jacket', 'e8b83c', 8, 10, faces=SIDE)
    S.rows('jacket', 'back', ['yy..yy', 'yYyyYy', '.yYYy.', 'yYyyYy', 'yy..yy'], {'y': 'e8b83c', 'Y': 'b88420'}, x=1, y=7)
    S.both('arm', 'f0cdb0')
    S.both('sleeve', '5a2a62', 0, 8, faces=SIDE + ('top',), fold=3)
    for s, c in (('r', '50d0c0'), ('l', 'f06090')):
        for f in SIDE:
            burst('sleeve_' + s, f, 2, 5, c)
            for x in range(4):
                S.px('sleeve_' + s, f, x, 8, 'e8b83c')
    S.both('leg', '4a2252', fold=2)
    burst('leg_r', 'front', 1, 5, 'f06090'); burst('leg_l', 'front', 2, 3, '50d0c0')
    for s in 'rl':
        S.paint('leg_' + s, 'f0cdb0', 10, 11, faces=SIDE)
        S.paint('leg_' + s, '20202a', 11, 11, faces=SIDE + ('bottom',))
    S.save('rival_12')


def rival_13():
    """The Pit Fighter: a sleeveless hoodie, taped fists, a green buzz cut and a nose broken more than once."""
    S = Skin(29)
    face(S, 'a8744e', '7c5034', '20202a', '3a5a28', mouth='6a3428')
    hair(S, '6aa03a', '9ad060', ['########'], side=2, back=4, outer=False)
    S.rows('head', 'front', ['.ww.', '....'], {'w': 'f0e8d8'}, x=2, y=5)
    S.px('head', 'front', 6, 6, '8a3848'); S.px('head', 'front', 6, 5, '8a3848')
    S.paint('body', 'd8d4cc')
    S.paint('jacket', '2c2c34', faces=('back', 'left', 'right', 'top'), fold=4)
    front(S, 'jacket', '2c2c34', lambda x, y: x < 3 or x > 4)
    front(S, 'jacket', '404048', lambda x, y: y > 7 and x in (1, 2, 5, 6))
    S.px('jacket', 'front', 2, 1, 'f0f0f0'); S.px('jacket', 'front', 2, 2, 'f0f0f0'); S.px('jacket', 'front', 5, 1, 'f0f0f0'); S.px('jacket', 'front', 5, 2, 'f0f0f0'); S.px('jacket', 'front', 5, 3, 'f0f0f0')
    S.rows('jacket', 'back', ['kkkkkk', 'kkkkkk', '.kkkk.', '......', 'g.gg.g', 'gg..gg', 'g.gg.g'], {'k': '404048', 'g': '6aa03a'}, x=1)
    S.both('arm', 'a8744e')
    for s in 'rl':
        S.paint('sleeve_' + s, '2c2c34', 0, 1, faces=SIDE + ('top',))
        S.rows('arm_' + s, 'right' if s == 'r' else 'left', ['.kk.', 'k..k', '.kk.', 'k..k'], {'k': '4a2c1c'}, y=3)
        for f in SIDE:
            for y in range(8, 12):
                for x in range(4):
                    S.px('arm_' + s, f, x, y, 'e8e2d6' if (x + y) % 3 else 'b03838' if y == 10 else 'c0b8a8')
        S.paint('arm_' + s, 'e8e2d6', faces=('bottom',))
    S.both('leg', 'a02c30')
    for s, f in (('r', 'right'), ('l', 'left')):
        for y in range(7):
            S.px('leg_' + s, f, 1, y, 'f0e8d8'); S.px('leg_' + s, f, 2, y, 'f0e8d8')
        S.paint('leg_' + s, 'a8744e', 7, 8, faces=SIDE)
    boots(S, '1c1c22', 9)
    S.save('rival_13')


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
    RIVALS = 14   # RivalSorcererEntity.LOOKS
    for i in range(RIVALS):
        globals()['rival_%d' % i]()
    cannoneer()
    preview('/tmp/skins.png', ['rival_%d' % i for i in range(RIVALS)] + ['cannoneer'])
