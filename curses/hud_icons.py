"""Ability icons for the HUD: 32x32, drawn at 4x with soft glows and downsampled, one per move.
Each icon is a glyph on transparent (the HUD draws the slot frame around it), lit in its technique's colour.
    python3 curses/hud_icons.py        -> assets/jjk/textures/gui/icons/<id>.png  and /tmp/hud_icons.png (contact sheet)
"""
import math, os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageChops

OUT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk/textures/gui/icons")
S = 128          # drawing size
F = 32           # final size

# technique colours (core, glow)
BLUE = ((150, 200, 255), (40, 90, 255))
RED = ((255, 170, 150), (230, 30, 40))
PURPLE = ((235, 190, 255), (150, 40, 230))
CE = ((170, 210, 255), (60, 110, 230))
SHADOW = ((190, 180, 255), (70, 50, 160))
SPEECH = ((240, 200, 255), (150, 60, 200))
BOOGIE = ((255, 230, 160), (220, 150, 40))
BLOOD = ((255, 120, 120), (150, 0, 20))
SPIRIT = ((220, 160, 255), (100, 30, 160))
SOUL = ((180, 255, 230), (30, 160, 140))
PROJ = ((210, 255, 255), (40, 180, 200))
FLAME = ((255, 220, 140), (240, 90, 10))
ICE = ((225, 245, 255), (90, 180, 255))
GAMBLE = ((255, 240, 170), (240, 180, 30))
PUPPET = ((210, 225, 255), (80, 120, 200))
BODY = ((255, 225, 170), (220, 140, 40))
HEAL = ((200, 255, 200), (60, 200, 90))
DOMAIN = ((240, 220, 255), (120, 60, 220))
GREY = ((200, 200, 210), (110, 110, 130))


def canvas():
    return Image.new("RGBA", (S, S), (0, 0, 0, 0))


def finish(img, col, glow=True):
    """Tint the white glyph with the core colour, add a coloured glow behind it, downsample."""
    core, gl = col
    a = img.split()[3]
    lum = img.convert("L")
    tinted = Image.new("RGBA", (S, S))
    arr = np.array(img).astype(np.float32)
    shade = arr[..., 0:1] / 255.0          # glyphs are drawn in greys: white = lit, grey = shaded
    rgb = np.array(core, np.float32) * (0.35 + 0.65 * shade) + np.array(gl, np.float32) * (1 - shade) * 0.55
    out = np.dstack([np.clip(rgb, 0, 255), arr[..., 3:4]]).astype(np.uint8)
    tinted = Image.fromarray(out, "RGBA")
    if glow:
        halo = Image.new("RGBA", (S, S), gl + (0,))
        halo.putalpha(a.filter(ImageFilter.GaussianBlur(9)).point(lambda v: min(255, int(v * 1.1))))
        base = Image.alpha_composite(Image.new("RGBA", (S, S), (0, 0, 0, 0)), halo)
        tinted = Image.alpha_composite(base, tinted)
    # a dark outline so the glyph reads on any slot
    edge = a.filter(ImageFilter.MaxFilter(7))
    outline = Image.new("RGBA", (S, S), (8, 6, 14, 0))
    outline.putalpha(ImageChops.subtract(edge, a).point(lambda v: int(v * 0.8)))
    tinted = Image.alpha_composite(outline, tinted)
    return tinted.resize((F, F), Image.LANCZOS)


def d(img):
    return ImageDraw.Draw(img)


W, G1, G2 = (255, 255, 255, 255), (190, 190, 190, 255), (120, 120, 120, 255)


def orb(img, cx, cy, r, ring=True):
    g = d(img)
    for k in range(int(r), 0, -1):
        v = int(120 + 135 * (1 - k / r) ** 0.6)
        g.ellipse((cx - k, cy - k, cx + k, cy + k), fill=(v, v, v, 255))
    if ring:
        g.ellipse((cx - r - 10, cy - r - 10, cx + r + 10, cy + r + 10), outline=G1, width=5)


def poly(img, pts, fill=W):
    d(img).polygon(pts, fill=fill)


def star(img, cx, cy, r0, r1, n, rot=0, fill=W):
    pts = []
    for i in range(n * 2):
        r = r1 if i % 2 == 0 else r0
        a = rot + i * math.pi / n
        pts.append((cx + math.cos(a) * r, cy + math.sin(a) * r))
    poly(img, pts, fill)


def line(img, pts, w, fill=W):
    d(img).line(pts, fill=fill, width=w, joint="curve")
    for x, y in (pts[0], pts[-1]):
        d(img).ellipse((x - w / 2, y - w / 2, x + w / 2, y + w / 2), fill=fill)


def arc(img, box, a0, a1, w, fill=W):
    d(img).arc(box, a0, a1, fill=fill, width=w)


def spiral(img, cx, cy, turns, r1, w):
    pts = [(cx + math.cos(t) * r1 * t / (turns * 2 * math.pi), cy + math.sin(t) * r1 * t / (turns * 2 * math.pi)) for t in np.linspace(0.3, turns * 2 * math.pi, 200)]
    line(img, pts, w)


def fist(img):
    g = d(img)
    g.rounded_rectangle((30, 46, 98, 104), 14, fill=W)
    for i in range(4):
        g.rounded_rectangle((30 + i * 17, 30, 46 + i * 17, 58), 7, fill=G1 if i % 2 else W)
    g.rounded_rectangle((18, 60, 44, 84), 10, fill=G1)   # thumb


def eye(img, cx, cy, w, h, iris=W):
    g = d(img)
    g.ellipse((cx - w, cy - h, cx + w, cy + h), fill=G2)
    g.ellipse((cx - h * 0.8, cy - h * 0.8, cx + h * 0.8, cy + h * 0.8), fill=iris)
    g.ellipse((cx - h * 0.3, cy - h * 0.3, cx + h * 0.3, cy + h * 0.3), fill=(20, 20, 20, 255))


def flame(img, cx, cy, s, fill=W):
    pts = [(cx, cy - 46 * s), (cx + 22 * s, cy - 6 * s), (cx + 26 * s, cy + 18 * s), (cx + 10 * s, cy + 36 * s), (cx - 14 * s, cy + 36 * s),
           (cx - 28 * s, cy + 16 * s), (cx - 20 * s, cy - 14 * s), (cx - 6 * s, cy - 2 * s)]
    poly(img, pts, fill)
    poly(img, [(cx + 2 * s, cy - 6 * s), (cx + 12 * s, cy + 16 * s), (cx + 4 * s, cy + 32 * s), (cx - 10 * s, cy + 30 * s), (cx - 12 * s, cy + 14 * s)], G1)


def crystal(img, cx, cy, h, w, fill=W):
    poly(img, [(cx, cy - h), (cx + w, cy - h * 0.4), (cx + w * 0.7, cy + h * 0.6), (cx, cy + h), (cx - w * 0.7, cy + h * 0.6), (cx - w, cy - h * 0.4)], fill)
    poly(img, [(cx, cy - h), (cx + w, cy - h * 0.4), (cx, cy)], G1)


def drop(img, cx, cy, r):
    poly(img, [(cx, cy - r * 2.2), (cx + r * 0.9, cy - r * 0.4), (cx - r * 0.9, cy - r * 0.4)])
    d(img).ellipse((cx - r, cy - r, cx + r, cy + r), fill=W)


def bolt(img, ox=0, oy=0, s=1):
    poly(img, [(70 * s + ox, 10 * s + oy), (36 * s + ox, 70 * s + oy), (60 * s + ox, 70 * s + oy), (48 * s + ox, 118 * s + oy), (92 * s + ox, 50 * s + oy), (66 * s + ox, 50 * s + oy)])


def mouth(img, open_=0.5):
    g = d(img)
    g.chord((22, 40, 106, 40 + 60 * open_ + 30), 0, 180, fill=G2)
    g.arc((22, 20, 106, 70), 20, 160, fill=W, width=8)
    g.arc((22, 40, 106, 40 + 60 * open_ + 30), 0, 180, fill=W, width=8)


def hand(img, cx, cy, s=1.0, fill=W):
    g = d(img)
    g.rounded_rectangle((cx - 26 * s, cy - 4 * s, cx + 26 * s, cy + 40 * s), 12 * s, fill=fill)
    for i in range(4):
        g.rounded_rectangle((cx - 26 * s + i * 13.5 * s, cy - 40 * s + (4 if i in (0, 3) else 0) * s, cx - 14 * s + i * 13.5 * s, cy + 6 * s), 6 * s, fill=fill)
    g.rounded_rectangle((cx + 20 * s, cy + 2 * s, cx + 40 * s, cy + 22 * s), 8 * s, fill=G1)


def speedlines(img, x0, x1, ys, w=6):
    for i, y in enumerate(ys):
        line(img, [(x0 + i * 6, y), (x1, y)], w, G1 if i % 2 else W)


def skull(img):
    g = d(img)
    g.ellipse((30, 20, 98, 86), fill=W)
    g.rounded_rectangle((42, 70, 86, 104), 8, fill=W)
    g.ellipse((40, 44, 60, 66), fill=(20, 20, 20, 255))
    g.ellipse((68, 44, 88, 66), fill=(20, 20, 20, 255))
    for i in range(4):
        g.rectangle((48 + i * 9, 92, 52 + i * 9, 104), fill=(20, 20, 20, 255))


def dog(img):
    poly(img, [(28, 30), (44, 58), (58, 50), (70, 50), (84, 58), (100, 30), (96, 76), (80, 100), (64, 108), (48, 100), (32, 76)])
    eye(img, 50, 70, 8, 5)
    eye(img, 78, 70, 8, 5)
    poly(img, [(56, 92), (72, 92), (64, 100)], (30, 30, 30, 255))


def bird(img):
    poly(img, [(64, 50), (6, 30), (28, 60), (10, 76), (50, 72), (64, 96), (78, 72), (118, 76), (100, 60), (122, 30)])
    poly(img, [(56, 44), (72, 44), (64, 26)], G1)


def toad(img):
    g = d(img)
    g.ellipse((24, 40, 104, 104), fill=W)
    g.ellipse((28, 26, 56, 54), fill=W)
    g.ellipse((72, 26, 100, 54), fill=W)
    eye(img, 42, 40, 9, 7)
    eye(img, 86, 40, 9, 7)
    arc(img, (36, 56, 92, 92), 10, 170, 6, G2)


def rabbit(img):
    g = d(img)
    g.ellipse((36, 54, 92, 110), fill=W)
    g.ellipse((40, 8, 58, 64), fill=G1)
    g.ellipse((70, 8, 88, 64), fill=G1)
    eye(img, 54, 78, 5, 5)
    eye(img, 74, 78, 5, 5)


def wheel(img):
    g = d(img)
    g.ellipse((22, 22, 106, 106), outline=W, width=8)
    g.ellipse((52, 52, 76, 76), fill=W)
    for i in range(8):
        a = i * math.pi / 4
        line(img, [(64 + math.cos(a) * 14, 64 + math.sin(a) * 14), (64 + math.cos(a) * 52, 64 + math.sin(a) * 52)], 6, W)
        g.ellipse((64 + math.cos(a) * 52 - 7, 64 + math.sin(a) * 52 - 7, 64 + math.cos(a) * 52 + 7, 64 + math.sin(a) * 52 + 7), fill=G1)


def sign(img):
    hand(img, 50, 70, 0.8)
    hand(img, 78, 70, 0.8, G1)


def ring_burst(img, r=40):
    g = d(img)
    g.ellipse((64 - r, 64 - r, 64 + r, 64 + r), outline=W, width=8)
    star(img, 64, 64, 10, 22, 8)
    for i in range(12):
        a = i * math.pi / 6
        line(img, [(64 + math.cos(a) * (r + 10), 64 + math.sin(a) * (r + 10)), (64 + math.cos(a) * (r + 22), 64 + math.sin(a) * (r + 22))], 5, G1)


def mech(img):
    g = d(img)
    g.rounded_rectangle((40, 16, 88, 48), 8, fill=W)
    g.rectangle((48, 28, 80, 36), fill=(20, 20, 30, 255))
    g.rounded_rectangle((30, 50, 98, 86), 10, fill=G1)
    g.rectangle((40, 86, 56, 116), fill=W)
    g.rectangle((72, 86, 88, 116), fill=W)
    g.rectangle((14, 54, 28, 92), fill=W)
    g.rectangle((100, 54, 114, 92), fill=W)


def puppet(img):
    g = d(img)
    g.ellipse((50, 12, 78, 40), fill=W)
    g.rounded_rectangle((44, 42, 84, 82), 8, fill=G1)
    line(img, [(44, 50), (20, 76)], 8)
    line(img, [(84, 50), (108, 76)], 8)
    line(img, [(54, 82), (48, 116)], 8)
    line(img, [(74, 82), (80, 116)], 8)
    for x in (36, 64, 92):
        line(img, [(x, 0), (x, 20 if x == 64 else 48)], 2, G1)


def balls(img):
    g = d(img)
    for cx, cy, r in ((40, 44, 16), (84, 40, 14), (60, 80, 20), (96, 86, 12), (28, 92, 10)):
        orb(img, cx, cy, r, ring=False)


def shutter(img):
    g = d(img)
    for i in range(5):
        g.rectangle((18 + i * 2, 20 + i * 18, 110 - i * 2, 32 + i * 18), fill=W if i % 2 == 0 else G1)
    g.rectangle((14, 14, 20, 112), fill=G2)
    g.rectangle((108, 14, 114, 112), fill=G2)


def film(img):
    g = d(img)
    g.rectangle((26, 14, 102, 114), fill=G2)
    for y in (22, 52, 82):
        g.rectangle((40, y, 88, y + 24), fill=W)
    for y in range(18, 112, 14):
        g.rectangle((30, y, 36, y + 6), fill=W)
        g.rectangle((92, y, 98, y + 6), fill=W)


def heart(img, fill=W):
    g = d(img)
    g.ellipse((24, 28, 66, 70), fill=fill)
    g.ellipse((62, 28, 104, 70), fill=fill)
    poly(img, [(26, 56), (102, 56), (64, 108)], fill)


def domain(img):
    g = d(img)
    g.ellipse((14, 30, 114, 120), outline=W, width=7)
    g.chord((14, 30, 114, 120), 180, 360, fill=G2)
    sign(img)


def lock(img):
    g = d(img)
    g.rounded_rectangle((32, 58, 96, 110), 10, fill=W)
    arc(img, (42, 22, 86, 82), 180, 360, 10)
    g.ellipse((58, 74, 70, 86), fill=(20, 20, 20, 255))


def chain_link(img):
    g = d(img)
    for i, (x, y) in enumerate(((20, 70), (52, 50), (84, 30))):
        g.rounded_rectangle((x, y, x + 32, y + 22), 10, outline=W if i % 2 == 0 else G1, width=7)


def soundwave(img):
    mouth(img, 0.3)
    for r in (26, 40):
        arc(img, (96 - r, 64 - r, 96 + r, 64 + r), -45, 45, 6, G1)


def swap(img):
    line(img, [(24, 46), (96, 46)], 9)
    poly(img, [(96, 30), (116, 46), (96, 62)])
    line(img, [(104, 84), (32, 84)], 9, G1)
    poly(img, [(32, 68), (12, 84), (32, 100)], G1)


def target(img):
    g = d(img)
    for r, c in ((44, W), (30, G1), (16, W)):
        g.ellipse((64 - r, 64 - r, 64 + r, 64 + r), outline=c, width=7)
    g.ellipse((58, 58, 70, 70), fill=W)


def wave(img):
    for i, r in enumerate((24, 40, 56)):
        arc(img, (20 - r, 64 - r, 20 + r, 64 + r), -50, 50, 9, W if i % 2 == 0 else G1)


def spikes(img):
    for x, h in ((24, 50), (48, 80), (74, 96), (100, 60)):
        poly(img, [(x - 12, 116), (x, 116 - h), (x + 12, 116)], W if x % 2 == 0 else G1)


def snowflake(img):
    for i in range(6):
        a = i * math.pi / 3
        x, y = 64 + math.cos(a) * 50, 64 + math.sin(a) * 50
        line(img, [(64, 64), (x, y)], 7)
        for s in (-1, 1):
            b = a + s * 0.6
            mx, my = 64 + math.cos(a) * 32, 64 + math.sin(a) * 32
            line(img, [(mx, my), (mx + math.cos(b) * 14, my + math.sin(b) * 14)], 5, G1)


def cube(img):
    poly(img, [(64, 14), (110, 38), (64, 62), (18, 38)])
    poly(img, [(18, 38), (64, 62), (64, 114), (18, 90)], G1)
    poly(img, [(110, 38), (64, 62), (64, 114), (110, 90)], G2)


def meteor(img):
    orb(img, 82, 82, 22, ring=False)
    for i, (dx, dy) in enumerate(((-8, -8), (-16, 4), (4, -16))):
        line(img, [(20 + dx * 0, 20 + i * 4), (66 + dx, 66 + dy)], 7, G1)


def insects(img):
    for cx, cy in ((40, 40), (84, 50), (56, 86)):
        d(img).ellipse((cx - 12, cy - 8, cx + 12, cy + 8), fill=W)
        d(img).ellipse((cx - 16, cy - 18, cx - 2, cy - 4), fill=G1)
        d(img).ellipse((cx + 2, cy - 18, cx + 16, cy - 4), fill=G1)


def vortex(img):
    spiral(img, 64, 64, 2.4, 52, 8)
    orb(img, 64, 64, 12, ring=False)


def beam(img):
    poly(img, [(10, 54), (90, 44), (118, 64), (90, 84), (10, 74)])
    poly(img, [(10, 60), (96, 56), (110, 64), (96, 72), (10, 68)], G1)
    orb(img, 34, 64, 18, ring=False)


def capsule_red(img):
    orb(img, 64, 64, 30)
    star(img, 64, 64, 6, 14, 4, math.pi / 4, G1)


def purple(img):
    orb(img, 64, 64, 40, ring=False)
    spiral(img, 64, 64, 1.6, 36, 6)


def stomp(img):
    d(img).rounded_rectangle((40, 18, 88, 70), 10, fill=W)
    d(img).rectangle((30, 70, 98, 84), fill=G1)
    for x in (18, 46, 82, 110):
        poly(img, [(x - 8, 120), (x, 92), (x + 8, 120)], G2)


def eject(img):
    poly(img, [(64, 14), (108, 64), (20, 64)])
    d(img).rectangle((22, 80, 106, 98), fill=G1)


def dash(img):
    poly(img, [(40, 30), (100, 64), (40, 98), (56, 64)])
    speedlines(img, 6, 44, (40, 56, 72, 88), 5)


def leap(img):
    poly(img, [(64, 10), (100, 50), (76, 50), (76, 90), (52, 90), (52, 50), (28, 50)])
    arc(img, (14, 86, 114, 126), 180, 360, 7, G1)


def chains_off(img):
    chain_link(img)
    line(img, [(14, 14), (114, 114)], 9)


def recall(img):
    arc(img, (22, 22, 106, 106), 200, 520, 9)
    poly(img, [(14, 52), (40, 40), (30, 70)])


def absorb(img):
    spiral(img, 64, 64, 2, 50, 7)
    d(img).ellipse((48, 48, 80, 80), fill=(20, 20, 30, 255), outline=W, width=5)


def release(img):
    d(img).ellipse((44, 44, 84, 84), fill=W)
    for i in range(8):
        a = i * math.pi / 4
        line(img, [(64 + math.cos(a) * 26, 64 + math.sin(a) * 26), (64 + math.cos(a) * 54, 64 + math.sin(a) * 54)], 7, G1)
        poly(img, [(64 + math.cos(a) * 58, 64 + math.sin(a) * 58), (64 + math.cos(a + 0.25) * 46, 64 + math.sin(a + 0.25) * 46),
                   (64 + math.cos(a - 0.25) * 46, 64 + math.sin(a - 0.25) * 46)])


def soul(img):
    hand(img, 64, 74, 0.9)
    flame(img, 64, 30, 0.45, G1)


def reshape(img):
    d(img).ellipse((34, 20, 94, 80), outline=W, width=8)
    d(img).rounded_rectangle((44, 70, 84, 116), 12, outline=G1, width=8)
    arc(img, (6, 30, 54, 90), 100, 260, 6)
    arc(img, (74, 30, 122, 90), -80, 80, 6)


def spike_body(img):
    d(img).ellipse((44, 44, 84, 84), fill=W)
    star(img, 64, 64, 22, 58, 9, 0.3, G1)
    d(img).ellipse((48, 48, 80, 80), fill=W)


def frame_touch(img):
    film(img)
    hand(img, 64, 70, 0.55, G1)


def fever(img):
    d(img).rounded_rectangle((20, 34, 108, 94), 12, outline=W, width=7)
    for i, x in enumerate((30, 58, 86)):
        d(img).rounded_rectangle((x, 44, x + 14, 84), 4, fill=W if i != 1 else G1)


def x_mark(img):
    line(img, [(28, 28), (100, 100)], 12)
    line(img, [(100, 28), (28, 100)], 12)


ICONS = {
    # Limitless & everyone
    "fist": (fist, CE), "blue": (vortex, BLUE), "red": (capsule_red, RED), "purple": (purple, PURPLE),
    # Ten Shadows
    "dogs": (dog, SHADOW), "nue": (bird, SHADOW), "toad": (toad, SHADOW), "rabbits": (rabbit, SHADOW), "mahoraga": (wheel, SHADOW),
    "summon": (sign, SHADOW), "dismiss": (recall, SHADOW),
    # Cursed Speech
    "command": (mouth, SPEECH), "speak": (soundwave, SPEECH), "stop": (hand_stop := (lambda img: hand(img, 64, 70, 1.1)), SPEECH),
    # Boogie Woogie
    "mark": (target, BOOGIE), "clap": (swap, BOOGIE),
    # Blood
    "pierce": (lambda img: (line(img, [(14, 64), (114, 64)], 10), drop(img, 30, 70, 14)), BLOOD), "supernova": (lambda img: ring_burst(img, 34), BLOOD),
    "red_scale": (lambda img: (drop(img, 64, 78, 26), heart(img, G1) if False else None), BLOOD),
    # Spirit Manipulation
    "absorb": (absorb, SPIRIT), "release": (release, SPIRIT), "recall": (recall, SPIRIT), "uzumaki": (lambda img: (spiral(img, 64, 64, 3, 54, 7), orb(img, 64, 64, 14, False)), SPIRIT),
    # Idle Transfiguration
    "soul_touch": (soul, SOUL), "self_transfig": (reshape, SOUL), "body_repel": (spike_body, SOUL),
    # Projection
    "frame_touch": (frame_touch, PROJ), "proj_dash": (dash, PROJ), "rampage": (film, PROJ),
    # Disaster Flames
    "ember": (insects, FLAME), "eruption": (lambda img: (flame(img, 64, 60, 1.0), d(img).rectangle((14, 104, 114, 114), fill=G1)), FLAME),
    "flame_wave": (wave, FLAME), "meteor": (meteor, FLAME),
    # Ice
    "frost": (snowflake, ICE), "ice_spikes": (spikes, ICE), "encase": (lambda img: crystal(img, 64, 64, 54, 40), ICE),
    # Idle Death Gamble
    "rough": (lambda img: ring_burst(img, 26), GAMBLE), "shutter": (shutter, GAMBLE), "ball_rush": (balls, GAMBLE), "fever": (fever, GAMBLE),
    # Puppet Manipulation and the mech
    "puppets": (puppet, PUPPET), "cannon": (beam, PUPPET), "mech": (mech, PUPPET), "stomp": (stomp, PUPPET), "hammer": (fist, PUPPET),
    "main_cannon": (beam, RED), "eject": (eject, GREY),
    # Heavenly Restriction (body)
    "flash_step": (dash, BODY), "crushing_blow": (fist, BODY), "leap": (leap, BODY), "unshackled": (chains_off, BODY),
    # misc
    "rct": (heart, HEAL), "domain": (domain, DOMAIN), "simple_domain": (lambda img: d(img).ellipse((14, 14, 114, 114), outline=W, width=9), DOMAIN),
    "locked": (lock, GREY), "none": (x_mark, GREY),
}


def emblem(grade):
    """Grade emblems: a faceted diamond, more ornate and hotter in colour as the grade rises."""
    cols = [((200, 200, 210), (110, 110, 130)), ((170, 230, 180), (40, 150, 80)), ((160, 200, 255), (40, 90, 220)),
            ((240, 190, 255), (140, 50, 210)), ((255, 220, 140), (230, 120, 20))]
    img = canvas()
    crystal(img, 64, 64, 58, 42)
    for i in range(grade):
        a = -math.pi / 2 + (i - (grade - 1) / 2) * 0.5
        star(img, 64 + math.cos(a) * 58, 64 + math.sin(a) * 58 + 30, 4, 10, 4, 0, G1)
    if grade == 4:
        star(img, 64, 64, 10, 24, 6, 0, (40, 40, 40, 255))
    return finish(img, cols[grade])


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    sheet = Image.new("RGBA", (12 * 40, ((len(ICONS) + 5) // 12 + 1) * 40), (22, 22, 30, 255))
    for i, (name, (fn, col)) in enumerate(ICONS.items()):
        img = canvas()
        fn(img)
        icon = finish(img, col)
        icon.save(os.path.join(OUT, name + ".png"))
        sheet.paste(icon, ((i % 12) * 40 + 4, (i // 12) * 40 + 4), icon)
    n = len(ICONS)
    for gr in range(5):
        e = emblem(gr)
        e.save(os.path.join(OUT, f"grade_{gr}.png"))
        k = n + gr
        sheet.paste(e, ((k % 12) * 40 + 4, (k // 12) * 40 + 4), e)
    sheet.resize((sheet.width * 2, sheet.height * 2), Image.NEAREST).save("/tmp/hud_icons.png")
    print(n, "icons + 5 emblems")
