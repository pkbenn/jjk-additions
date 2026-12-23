"""
Skins for the cursed versions of ordinary mobs. Each is painted from nothing onto the ordinary mob's own UV layout, at
the game's own pixel size, in solid pixels: bare ones leave the ordinary skin showing. It lies over the game's model (client/curse/CursedMobRenderer.java). No game texture is copied.

    python3 curses/cursed_mobs.py              # write every skin
    python3 curses/cursed_mobs.py preview DIR  # and a picture of each

A box is (name, uv, size, corner, pivot, pitch): the same numbers as in the Java models.
"""
import io
import os
import sys
import zipfile
import zlib

import numpy as np
from PIL import Image

S = 1
OUT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk/textures/entity")
GAME = os.path.join(os.path.dirname(__file__), "..", "build/moddev/artifacts/neoforge-21.1.266-client-extra-aka-minecraft-resources.jar")
MOBS = {}


def mob(name, base, w, h, boxes):
    def deco(fn):
        MOBS[name] = (base, w, h, boxes, fn)
        return fn
    return deco


def faces(uv, size):
    """Where each face sits on the sheet: side -> (u, v, w, h)."""
    (u, v), (w, h, d) = uv, size
    return {"right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h),
            "back": (u + 2 * d + w, v + d, w, h), "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d)}


def noise(h, w, cell, rng):
    """Smooth noise, 0 to 1."""
    gh, gw = h // cell + 2, w // cell + 2
    g = rng.random((gh, gw))
    y, x = np.arange(h) / cell, np.arange(w) / cell
    yi, xi = y.astype(int), x.astype(int)
    fy, fx = (y - yi)[:, None], (x - xi)[None]
    fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
    a, b, c, d = g[yi][:, xi], g[yi][:, xi + 1], g[yi + 1][:, xi], g[yi + 1][:, xi + 1]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


class Face:
    """One face of one box. One pixel is one of the game's: a pixel is painted or it isn't, nothing is softened."""

    def __init__(self, sheet, glow, rect, rng):
        u, v, w, h = rect
        self.c, self.g, self.w, self.h, self.rng = sheet[v:v + h, u:u + w], glow[v:v + h, u:u + w], w, h, rng

    def dot(self, x, y, colour, glow=None):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.c[y, x] = (*colour, 255)
            self.g[y, x] = (*glow, 255) if glow else 0

    def wash(self, colour, k):
        """The same tint on every pixel: the ordinary skin's own pixels stay as sharp as they were."""
        self.c[:] = (*colour, 255 * k)

    def patches(self, colours, share, cell=3):
        """Clumps of solid pixels, each in one of a few shades, over this share of the face."""
        n = noise(self.h, self.w, cell, self.rng) + self.rng.random((self.h, self.w)) * 0.2
        for y, x in np.argwhere(n > np.quantile(n, 1 - share)):
            self.dot(x, y, colours[self.rng.integers(len(colours))])

    def veins(self, n, colour, length=4):
        for _ in range(n):
            x, y = self.rng.integers(self.w), self.rng.integers(self.h)
            for _ in range(length):
                self.dot(x, y, colour)
                if self.rng.random() < 0.6:
                    y += 1
                else:
                    x += self.rng.choice([-1, 1])

    def art(self, x, y, rows, key):
        """Pixel by pixel. A dot leaves what's there; a key is a colour, or a colour and its glow."""
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != ".":
                    self.dot(x + i, y + j, *(key[ch] if isinstance(key[ch][0], tuple) else (key[ch],)))


def paint(name):
    _, w, h, boxes, fn = MOBS[name]
    sheet, glow = np.zeros((h * S, w * S, 4)), np.zeros((h * S, w * S, 4))
    done = set()
    for box in boxes:
        if (box[0].split(":")[0], box[1]) in done:   # legs share one part of the sheet
            continue
        done.add((box[0].split(":")[0], box[1]))
        for side, rect in faces(box[1], box[2]).items():
            fn(box[0].split(":")[0], side, Face(sheet, glow, rect, np.random.default_rng(zlib.crc32(f"{name}{box[0]}{side}".encode()))))
    return [Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)) for a in (sheet, glow)]


# ------------------------------------------------------------------------------------------------ the marks

INK, VEIN, BONE, SHADE = (12, 8, 18), (52, 28, 76), (232, 226, 206), (176, 166, 144)


CREEPER = [("head", (0, 0), (8, 8, 8), (-4, -8, -4), (0, 6, 0), 0), ("body", (16, 16), (8, 12, 4), (-4, 0, -2), (0, 6, 0), 0)] + [
    (f"leg:{i}", (0, 16), (4, 6, 4), (-2, 0, -2), p, 0) for i, p in enumerate([(-2, 18, 4), (2, 18, 4), (-2, 18, -4), (2, 18, -4)])]


@mob("wailer", ["creeper/creeper"], 64, 32, CREEPER)
def wailer(part, side, f):
    f.patches([(66, 78, 70), (84, 96, 86), (52, 60, 58)], 0.25)   # the green has gone out of it in patches
    f.veins({"head": 1, "body": 3}.get(part, 1), VEIN)
    key = {"K": INK, "B": BONE, "V": ((60, 24, 100), (130, 70, 200)), "v": ((70, 32, 112), (70, 34, 120))}
    if (part, side) == ("head", "front"):   # a creeper's own face, crying, with teeth in it
        f.art(0, 2, [".KK..KK.",
                     ".VK..KV.",
                     "...KK...",
                     ".KKKKKK.",
                     ".KBKKBK.",
                     ".K....K."], key)
    if (part, side) == ("body", "front"):
        f.art(2, 1, ["..v.", "..v.", ".vK.", ".v..", ".v..", "..v.", "..v.", "...v"], key)


BIPED = [("head", (0, 0), (8, 8, 8), (-4, -8, -4), (0, 0, 0), 0), ("body", (16, 16), (8, 12, 4), (-4, 0, -2), (0, 0, 0), 0)]


@mob("marrow_archer", ["skeleton/skeleton"], 64, 32, BIPED + [
    ("arm:r", (40, 16), (2, 12, 2), (-1, -2, -1), (-5, 2, 0), 0), ("arm:l", (40, 16), (2, 12, 2), (-1, -2, -1), (5, 2, 0), 0),
    ("leg:r", (0, 16), (2, 12, 2), (-1, 0, -1), (-2, 12, 0), 0), ("leg:l", (0, 16), (2, 12, 2), (-1, 0, -1), (2, 12, 0), 0)])
def marrow_archer(part, side, f):
    key = {"K": INK, "M": (150, 26, 44), "m": (104, 18, 34), "R": ((120, 20, 34), (220, 40, 60)), "r": ((160, 26, 46), (50, 6, 14)), "B": SHADE}
    if part == "head":
        f.patches([(176, 158, 140), (158, 136, 120)], 0.2)
        if side != "front":
            f.veins(1, key["m"])
        else:
            f.art(0, 0, ["....K...",
                         "....KK..",
                         ".....K..",
                         "........",
                         ".RK..KR.",
                         ".M....M.",
                         ".MKKKKM.",
                         ".m......"], key)
    elif part == "body":   # only on the bones: the gaps in its chest stay gaps
        if side in ("front", "back"):
            f.art(0, 0, ["", ".m....m.", "", "...r....", "...rr...", "...rr...", ".m....m.", "", "", "", "", "...mm..."], key)
    elif side not in ("top", "bottom"):   # the marrow shows through splits in the bone
        f.patches([(176, 158, 140), (150, 128, 114)], 0.2)
        x = int(f.rng.integers(2))
        for y in (1, 2, 3, 7, 8, 9):
            f.dot(x if y < 5 else 1 - x, y, *(key["r"] if side == "front" else (key["M"],)))


@mob("rot_hound", ["wolf/wolf"], 64, 32, [
    ("head", (0, 0), (6, 6, 4), (-2, -3, -2), (-1, 13.5, -7), 0), ("ear", (16, 14), (2, 2, 1), (-2, -5, 0), (-1, 13.5, -7), 0),
    ("ear:l", (16, 14), (2, 2, 1), (2, -5, 0), (-1, 13.5, -7), 0), ("snout", (0, 10), (3, 3, 4), (-0.5, -0.001, -5), (-1, 13.5, -7), 0),
    ("body", (18, 14), (6, 9, 6), (-3, -2, -3), (0, 14, 2), 1.5708), ("mane", (21, 0), (8, 6, 7), (-3, -3, -3), (-1, 14, -3), 1.5708),
    ("tail", (9, 18), (2, 8, 2), (0, 0, -1), (-1, 12, 8), 0.9)] + [
    (f"leg:{i}", (0, 18), (2, 8, 2), (0, 0, -1), p, 0) for i, p in enumerate([(-2.5, 16, 7), (0.5, 16, 7), (-2.5, 16, -4), (0.5, 16, -4)])])
def rot_hound(part, side, f):
    f.patches([(112, 118, 82), (90, 98, 64), (128, 126, 98)], 0.3)
    f.patches([(94, 58, 50), (74, 44, 40)], 0.06, 2)
    key = {"K": INK, "G": ((60, 110, 20), (120, 200, 60)), "B": BONE, "b": SHADE, "R": (96, 24, 28), "r": (66, 16, 22)}
    if part == "head" and side == "front":
        f.art(0, 2, ["KG..GK",
                     "KK..KK",
                     ".K..K.",
                     ".K...."], key)
    if part == "body" and side in ("left", "right"):   # ribs through the hide
        f.art(0, 1, [".rRRr.", "BBBBBb", "rRRRRr", "BBBBBb", "rRRRRr", "bBBBBb", ".rRRr."], key)
    if part == "snout" and side in ("left", "right", "front"):
        f.art(0, 1, ["KKKK"[:f.w], "BKBK"[:f.w]], key)
    if part == "leg" and side not in ("top", "bottom"):
        f.art(0, 5, ["K.", "KK", "KK"], key)


@mob("hollow_villager", ["villager/villager", "villager/type/plains"], 64, 64, [
    ("head", (0, 0), (8, 10, 8), (-4, -10, -4), (0, 0, 0), 0), ("nose", (24, 0), (2, 4, 2), (-1, -1, -6), (0, -2, 0), 0),
    ("body", (16, 20), (8, 12, 6), (-4, 0, -3), (0, 0, 0), 0), ("robe", (0, 38), (8, 20, 6), (-4, 0, -3.5), (0, 0, 0), 0),
    ("arm:r", (44, 22), (4, 8, 4), (-8, -2, -2), (0, 3, -1), -0.75), ("arm:l", (44, 22), (4, 8, 4), (4, -2, -2), (0, 3, -1), -0.75),
    ("hands", (40, 38), (8, 4, 4), (-4, 2, -2), (0, 3, -1), -0.75),
    ("leg:r", (0, 22), (4, 12, 4), (-2, 0, -2), (-2, 12, 0), 0), ("leg:l", (0, 22), (4, 12, 4), (-2, 0, -2), (2, 12, 0), 0)])
def hollow_villager(part, side, f):
    key = {"K": INK, "W": ((150, 144, 160), (100, 96, 110)), "B": BONE}
    if part in ("head", "nose", "arm", "hands"):
        f.wash((118, 122, 134), 0.55)   # the blood has left it
        f.patches([(104, 92, 104), (90, 78, 94)], 0.14)
    if part in ("robe", "body") and side not in ("top", "bottom"):
        f.patches([(52, 38, 44), (40, 30, 38)], 0.16)
    if part == "robe" and side not in ("top", "bottom"):   # the hem has rotted black
        for x in range(f.w):
            for y in range(20 - int(f.rng.integers(2, 7)), 20):
                f.dot(x, y, INK)
    if part == "head" and side not in ("top", "bottom"):
        f.veins(1, VEIN, 3)
        if side == "front":   # nobody home: two holes and a mouth that isn't a villager's
            f.art(0, 5, [".KK..KK.",
                         ".KW..WK.",
                         ".KK..KK.",
                         "KK....KK",
                         "KBKBBKBK"], key)


@mob("watcher", ["enderman/enderman"], 64, 32, [
    ("head", (0, 0), (8, 8, 8), (-4, -8, -4), (0, -13, 0), 0), ("jaw", (0, 16), (8, 8, 8), (-4, -8, -4), (0, -13.4, 0), 0), ("body", (32, 16), (8, 12, 4), (-4, 0, -2), (0, -14, 0), 0),
    ("limb:ar", (56, 0), (2, 30, 2), (-1, -2, -1), (-5, -12, 0), 0), ("limb:al", (56, 0), (2, 30, 2), (-1, -2, -1), (5, -12, 0), 0),
    ("limb:lr", (56, 0), (2, 30, 2), (-1, 0, -1), (-2, -5, 0), 0), ("limb:ll", (56, 0), (2, 30, 2), (-1, 0, -1), (2, -5, 0), 0)])
def watcher(part, side, f):
    key = {"W": ((200, 180, 214), (60, 50, 70)), "R": ((150, 16, 50), (120, 20, 50)), "K": INK, "p": (84, 40, 110)}
    if part == "jaw":
        return
    f.patches([(40, 26, 54), (54, 34, 72)], 0.25)
    if part == "limb":
        f.veins(1, (92, 30, 78), 5)
    if part == "head" and side == "front":   # an enderman's own eyes, and one more
        f.art(1, 0, [".pppp.", "pWRRWp", ".pWWp."], key)
    elif part == "head" and side in ("left", "right", "back"):
        f.art(1, 2, [".pppp.", "pWRRWp", ".pWWp."], key)
    elif part == "body" and side in ("front", "back"):
        f.art(0, 1, [".p......", "WRW.....", ".p...p..", "....WRW.", ".....p..", ".p......", "WRW.....", ".p...p..", "....WRW.", ".....p.."], key)


@mob("undertow", ["zombie/drowned", "zombie/drowned_outer_layer"], 64, 64, BIPED + [
    ("arm:r", (40, 16), (4, 12, 4), (-3, -2, -2), (-5, 2, 0), 0), ("arm:l", (32, 48), (4, 12, 4), (-1, -2, -2), (5, 2, 0), 0),
    ("leg:r", (0, 16), (4, 12, 4), (-2, 0, -2), (-1.9, 12, 0), 0), ("leg:l", (16, 48), (4, 12, 4), (-2, 0, -2), (1.9, 12, 0), 0)])
def undertow(part, side, f):
    f.patches([(24, 44, 58), (34, 58, 70), (18, 32, 46)], 0.28)
    key = {"K": INK, "C": ((40, 120, 130), (90, 200, 210)), "B": BONE, "b": SHADE, "t": (72, 188, 196), "n": (20, 30, 44)}
    if part != "head":
        f.veins(1, key["n"], 5)
    if (part, side) == ("head", "front"):
        f.art(0, 3, [".KK..KK.",
                     ".KC..CK.",
                     ".KK..KK.",
                     "KBKBKBKB",
                     "KKBKBKBK"], key)
    if part == "arm" and side not in ("top", "bottom"):   # hands drowned black, gripping
        f.art(0, 2, ["tttt", "....", "tttt"], key)
        f.art(0, 7, ["K..K", "KK.K", "KKKK", "KKKK", "KKKK"], key)
    if (part, side) == ("body", "front"):   # finger marks of whoever it held last
        f.art(1, 3, ["t.t.t.", "t.t.t.", "t.t.t.", "..t..."], key)


SHEEP_LEGS = [(-3, 12, 7), (3, 12, 7), (-3, 12, -5), (3, 12, -5)]


@mob("black_sheep", ["sheep/sheep"], 64, 32, [
    ("head", (0, 0), (6, 6, 8), (-3, -4, -6), (0, 6, -8), 0), ("body", (28, 8), (8, 16, 6), (-4, -10, -7), (0, 5, 2), 1.5708)] + [
    (f"leg:{i}", (0, 16), (4, 12, 4), (-2, 0, -2), p, 0) for i, p in enumerate(SHEEP_LEGS)])
def black_sheep(part, side, f):
    f.patches([(44, 34, 40), (58, 46, 50), (30, 24, 32)], 0.35)
    key = {"K": INK, "R": ((120, 16, 26), (220, 40, 40)), "B": BONE}
    if part == "head" and side == "front":
        f.art(0, 1, ["KK..KK",
                     "KR..RK",
                     "K....K",
                     "KBKKBK",
                     "BKBBKB"], key)
    if part == "leg" and side not in ("top", "bottom"):
        f.art(0, 9, ["K.KK", "KKKK", "KKKK"], key)


@mob("black_sheep_fur", ["sheep/sheep_fur"], 64, 32, [
    ("head", (0, 0), (6, 6, 6), (-3, -4, -4), (0, 6, -8), 0, 0.6), ("body", (28, 8), (8, 16, 6), (-4, -10, -7), (0, 5, 2), 1.5708, 1.75)] + [
    (f"leg:{i}", (0, 16), (4, 6, 4), (-2, 0, -2), p, 0, 0.5) for i, p in enumerate(SHEEP_LEGS)])
def black_sheep_fur(part, side, f):   # half its wool has gone black
    f.patches([(26, 20, 30), (36, 28, 42), (18, 14, 22), (46, 38, 52)], 0.5, 4)


@mob("gorger", ["slime/slime"], 64, 32, [
    ("inner", (0, 16), (6, 6, 6), (-3, 17, -3), (0, 0, 0), 0), ("inner:r", (32, 0), (2, 2, 2), (-3.25, 18, -3.5), (0, 0, 0), 0),
    ("inner:l", (32, 4), (2, 2, 2), (1.25, 18, -3.5), (0, 0, 0), 0), ("jelly", (0, 0), (8, 8, 8), (-4, 16, -4), (0, 0, 0), 0)])
def gorger(part, side, f):   # only the jelly: a slime's own eyes look out through it
    if part == "inner":
        return
    f.patches([(66, 96, 44), (54, 78, 40)], 0.18)
    f.veins(1, (74, 26, 54), 4)
    key = {"K": INK, "B": BONE, "b": SHADE, "R": (112, 26, 44), "r": ((120, 24, 50), (60, 8, 20))}
    if side == "front":   # all mouth
        f.art(0, 4, ["K......K",
                     "KBKBBKBK",
                     "KRrrrrRK",
                     ".BKBBKB."], key)
    if side in ("left", "right"):
        f.art(0 if side == "left" else 5, 4, ["K..", "BKB", "RRK", "KB."] if side == "left" else ["..K", "BKB", "KRR", ".BK"], key)


@mob("brood_mother", ["spider/spider"], 64, 32, [
    ("head", (32, 4), (8, 8, 8), (-4, -4, -8), (0, 15, -3), 0), ("thorax", (0, 0), (6, 6, 6), (-3, -3, -3), (0, 15, 0), 0),
    ("abdomen", (0, 12), (10, 8, 12), (-5, -4, -6), (0, 15, 9), 0)] + [
    (f"leg:{i}", (18, 0), (16, 2, 2), (-15 if i % 2 else -1, -1, -1), (-4 if i % 2 else 4, 15, 2 - i // 2),
     ((1 if i % 2 else -1) * (0.785, 0.393, -0.393, -0.785)[i // 2], (-1 if i % 2 else 1) * (0.785, 0.581, 0.581, 0.785)[i // 2])) for i in range(8)])
def brood_mother(part, side, f):
    key = {"K": INK, "V": ((70, 30, 110), (150, 80, 220)), "B": BONE, "b": SHADE, "R": (128, 24, 40), "r": (88, 18, 32)}
    f.patches([(58, 36, 62), (44, 28, 48)], 0.16)
    if part == "head" and side == "front":
        f.art(0, 1, [".V....V.",
                     "........",
                     "KVK..KVK",
                     ".K.VV.K.",
                     "...KK...",
                     ".BB..BB.",
                     ".Bb..bB."], key)
    if part == "abdomen" and side == "top":   # what she carries on her back
        f.art(1, 1, ["..BB....", ".BbBB.BB", ".BBbB.Bb", "..BB.BB.", "...RR...", "..RrrR..", "..RrrR..", "...RR...", ".BB..BB.", ".bB..Bb."], key)
    if part == "abdomen" and side in ("left", "right", "back"):
        f.art(1, 2, [".R....R.", "RrR..RrR", ".R....R."], key)
    if part == "leg" and side != "left" and side != "right":
        for x in (3, 4, 9, 10):
            f.dot(x, 0, BONE)
            f.dot(x, 1, SHADE)


@mob("sleepless", ["phantom"], 64, 64, [
    ("body", (0, 8), (5, 3, 9), (-3, -2, -8), (0, 0, 0), -0.1), ("head", (0, 0), (7, 3, 5), (-4, -2, -5), (0, 1, -7), 0.2),
    ("tail", (3, 20), (3, 2, 6), (-2, 0, 0), (0, -2, 1), -0.1), ("tip", (4, 29), (1, 1, 6), (-1, 0, 0), (0, -1.5, 7), -0.2),
    ("wing", (23, 12), (6, 2, 9), (0, 0, 0), (2, -2, -8), 0), ("wing:r", (23, 12), (6, 2, 9), (-6, 0, 0), (-3, -2, -8), 0),
    ("outer", (16, 24), (13, 1, 9), (0, 0, 0), (8, -2, -8), 0), ("outer:r", (16, 24), (13, 1, 9), (-13, 0, 0), (-9, -2, -8), 0)])
def sleepless(part, side, f):
    key = {"K": INK, "W": ((206, 196, 214), (50, 46, 60)), "R": ((150, 16, 50), (130, 20, 40)), "p": (74, 34, 92)}
    if part == "outer":   # (its torn edge stays torn: only the solid front of the wing)
        if side in ("top", "bottom"):
            for x in range(1, f.w, 3):
                f.dot(x, 8, key["p"])
                f.dot(x, 7, key["p"])
        return
    f.patches([(40, 40, 78), (54, 36, 86)], 0.2)
    if part == "head" and side == "front":   # wide open, both of them
        f.art(0, 0, ["WWK.KWW", "WRK.KRW", "KBKBKBK"], {**key, "B": BONE})
    if part == "body" and side == "top":   # and more down its back
        f.art(1, 0, [".p.", "WRW", ".p.", "...", "WRW", ".p.", "...", "WRW", ".p."], key)
    if part == "wing" and side in ("top", "bottom"):
        f.art(1, 3, [".pp.", "WRRW", "WRRW", ".pp."], key)


@mob("fallen_idol", ["iron_golem/iron_golem"], 128, 128, [
    ("head", (0, 0), (8, 10, 8), (-4, -12, -5.5), (0, -7, -2), 0), ("nose", (24, 0), (2, 4, 2), (-1, -5, -7.5), (0, -7, -2), 0),
    ("body", (0, 40), (18, 12, 11), (-9, -2, -6), (0, -7, 0), 0), ("waist", (0, 70), (9, 5, 6), (-4.5, 10, -3), (0, -7, 0), 0, 0.5),
    ("arm:r", (60, 21), (4, 30, 6), (-13, -2.5, -3), (0, -7, 0), 0), ("arm:l", (60, 58), (4, 30, 6), (9, -2.5, -3), (0, -7, 0), 0),
    ("leg:r", (37, 0), (6, 16, 5), (-3.5, -3, -3), (-4, 11, 0), 0), ("leg:l", (60, 0), (6, 16, 5), (-3.5, -3, -3), (5, 11, 0), 0)])
def fallen_idol(part, side, f):
    key = {"K": INK, "V": ((84, 34, 128), (150, 70, 220)), "v": (58, 28, 86), "B": BONE}
    f.patches([(108, 98, 100), (88, 80, 86), (126, 112, 106)], 0.3, 4)   # weathered, and the vines on it dead
    if side not in ("top", "bottom"):
        f.veins({"body": 3, "arm": 3, "leg": 2}.get(part, 0), INK, 6)   # cracks
    if part == "head" and side == "front":
        f.art(0, 3, ["K......K",
                     ".KK..KK.",
                     "KVK..KVK",
                     ".KV..VK.",
                     "..V..V..",
                     "..v..v..",
                     "..v....."], key)
    if part == "body" and side == "front":   # split open, with something lit inside
        f.art(5, 0, ["...K....",
                     "..KVK...",
                     "...KVK..",
                     "..KVVK..",
                     ".KVVVVK.",
                     "KVVKKVVK",
                     ".KVVVVK.",
                     "..KVVK..",
                     "...KVK..",
                     "..KVK...",
                     "...K...."], key)
    if part == "arm" and side not in ("top", "bottom"):   # fists black from it
        for x in range(f.w):
            for y in range(30 - int(f.rng.integers(5, 10)), 30):
                f.dot(x, y, INK if f.rng.random() < 0.75 else key["v"])


GHAST_ARMS = [(((i % 3 - i // 3 % 2 * 0.5 + 0.25) - 1) * 5, 24.6, (i // 3 - 1) * 5) for i in range(9)]


@mob("mourner", ["ghast/ghast"], 64, 32, [("body", (0, 0), (16, 16, 16), (-8, -8, -8), (0, 17.6, 0), 0)] + [
    (f"arm:{i}", (0, 0), (2, 11, 2), (-1, 0, -1), p, 0.4) for i, p in enumerate(GHAST_ARMS)])
def mourner(part, side, f):
    key = {"K": INK, "g": (58, 50, 72), "V": ((60, 30, 96), (110, 60, 170)), "T": ((44, 26, 70), (56, 34, 90))}
    if part == "arm":   # (shares its bit of the sheet with nothing: the body starts right of it)
        if side not in ("top", "bottom"):
            for y in range(5, 11):
                f.dot(0, y, INK if y > 7 else key["g"])
                f.dot(1, y, INK if y > 6 else key["g"])
        return
    f.patches([(178, 172, 190), (160, 152, 176)], 0.22, 4)
    if side == "front":   # what a ghast looks like it's crying, it's crying: down past the mouth, which stays the game's own
        f.art(2, 6, [".KKK...KKK..",
                     ".TKT...TKT..",
                     ".T.V...V.T..",
                     ".T.T...T.T..",
                     ".K.T...T.K..",
                     "...T...T....",
                     "...K...K....",
                     "...K...K....",
                     ".......K...."], key)
    if side in ("left", "right", "back"):
        f.veins(3, key["g"], 6)
        f.art(3, 4, ["K..K", "gKKg", ".gg."], key)
        f.art(9, 9, ["K..K", "gKKg", ".gg."], key)
    if side == "top":   # a veil
        for y in range(16):
            for x in range(16):
                if y < 13 and (x + y) % 2 == 0 or y < 9:
                    f.dot(x, y, INK if f.rng.random() < 0.7 else key["g"])
    if side in ("left", "right", "back"):
        for x in range(16):
            for y in range(int(f.rng.integers(1, 4))):
                f.dot(x, y, INK)


@mob("calamity_beast", ["illager/ravager"], 128, 128, [
    ("neck", (68, 73), (10, 10, 18), (-5, -1, -18), (0, -7, 5.5), 0), ("head", (0, 0), (16, 20, 16), (-8, -20, -14), (0, 9, -11.5), 0),
    ("nose", (0, 0), (4, 8, 4), (-2, -6, -18), (0, 9, -11.5), 0), ("horn:r", (74, 55), (2, 14, 4), (-10, -28, -10), (0, 9, -11.5), 0),
    ("horn:l", (74, 55), (2, 14, 4), (8, -28, -10), (0, 9, -11.5), 0), ("mouth", (0, 36), (16, 3, 16), (-8, -2, -14), (0, 9, -11.5), 0),
    ("body", (0, 55), (14, 16, 20), (-7, -10, -7), (0, 1, 2), 1.5708), ("rump", (0, 91), (12, 13, 18), (-6, 6, -7), (0, 1, 2), 1.5708)] + [
    (f"hind:{i}", (96, 0), (8, 37, 8), (-4, 0, -4), p, 0) for i, p in enumerate([(-8, -13, 18), (8, -13, 18)])] + [
    (f"fore:{i}", (64, 0), (8, 37, 8), (-4, 0, -4), p, 0) for i, p in enumerate([(-8, -13, -5), (8, -13, -5)])])
def calamity_beast(part, side, f):
    key = {"K": INK, "R": ((150, 20, 36), (220, 40, 50)), "r": ((104, 16, 30), (90, 14, 24)), "B": BONE, "b": SHADE}
    if part == "nose":
        return
    f.patches([(44, 30, 36), (60, 34, 40), (32, 24, 30)], 0.25, 4)
    if part == "head" and side == "front":   # a ravager's own eyes, burning, and two more pairs
        f.art(0, 8, ["................",
                     ".KRK........KRK.",
                     "..KK........KK..",
                     "................",
                     ".KKKK......KKKK.",
                     ".KRRRK....KRRRK.",
                     "..KKK......KKK..",
                     "..r..........r..",
                     ".r............r.",
                     "BKBKB......BKBKB",
                     "bKbKb......bKbKb"], key)
    if part == "head" and side in ("left", "right"):
        f.art(3, 6, ["..KKK...", ".KRRRK..", "..KKK...", "...r....", "..r.....", "..r.r...", "....r..."], key)
    if part == "horn" and side not in ("top", "bottom"):
        for y in range(5):
            for x in range(f.w):
                f.dot(x, y, INK if y < 3 or (x + y) % 2 else key["r"][0])
    if part in ("body", "rump") and side not in ("top", "bottom"):   # the hide has split over whatever is under it
        for x0 in range(2, f.w - 3, 7):
            y = int(f.rng.integers(1, 4))
            x = x0
            while y < f.h - 2:
                f.dot(x - 1, y, INK)
                f.dot(x, y, *key["R" if f.rng.random() < 0.6 else "r"])
                f.dot(x + 1, y, INK)
                y += 1
                x += int(f.rng.choice([-1, 0, 0, 1]))
    if part in ("hind", "fore") and side not in ("top", "bottom"):
        f.veins(2, key["r"][0], 7)
        for x in range(8):
            for y in range(37 - int(f.rng.integers(3, 8)), 37):
                f.dot(x, y, INK)
        f.art(0, 35, ["B.BB.BB.", "B.BB.BB."], key)


# ------------------------------------------------------------------------------------------------ pictures of them

def rot(p, turn):
    """A pitch, or a spider leg's (yaw, roll)."""
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    if isinstance(turn, tuple):
        (cy, sy), (cr, sr) = [(np.cos(a), np.sin(a)) for a in turn]
        x, z = x * cy + z * sy, z * cy - x * sy
        x, y = x * cr - y * sr, x * sr + y * cr
    else:
        c, s = np.cos(turn), np.sin(turn)
        y, z = y * c - z * s, y * s + z * c
    return np.stack([x, y, z], -1)


LOOK = {"watcher": (52, 2), "brood_mother": (46, 15), "sleepless": (48, 0), "gorger": (18, 20), "black_sheep": (38, 12),
        "fallen_idol": (50, 4), "mourner": (38, 20), "calamity_beast": (62, 4)}   # (how much fits in the picture, and its middle)


def view(name, yaw, cursed=True, size=420, tilt=0.18, over=None):
    """Every texel of every face, thrown at the screen and kept where it's nearest."""
    base, w, h, boxes, _ = MOBS[name]
    if name in ("brood_mother", "sleepless"):
        tilt = 0.6
    with zipfile.ZipFile(GAME) as z:   # only for the picture: the game's own skin, under ours
        under = Image.new("RGBA", (w * S, h * S))
        for b in base:
            under.alpha_composite(Image.open(io.BytesIO(z.read(f"assets/minecraft/textures/entity/{b}.png"))).convert("RGBA").resize((w * S, h * S), Image.NEAREST))
    skin, glow = paint(name)
    if cursed:
        under.alpha_composite(skin)
    tex = [np.asarray(under).astype(float), np.asarray(glow).astype(float) * cursed]
    img, dep = over or (np.full((size, size, 3), (38.0, 40, 46)), np.full((size, size), -1e9))
    wide, middle = LOOK.get(name.replace("_fur", ""), (36, 9))
    k = size / wide
    for _, uv, (bw, bh, bd), corner, pivot, pitch, *fat in boxes:
        for side, (u, v, fw, fh) in faces(uv, (bw, bh, bd)).items():
            ss = int(k * 1.7) + 1
            a, b = np.meshgrid((np.arange(int(fw * S * ss)) + 0.5) / S / ss, (np.arange(int(fh * S * ss)) + 0.5) / S / ss)
            z = np.zeros_like(a)
            p = {"front": (a, b, z), "back": (bw - a, b, z + bd), "right": (z, b, bd - a), "left": (z + bw, b, a),
                 "top": (a, z, bd - b), "bottom": (a, z + bh, bd - b)}[side]
            p = np.stack(p, -1)
            if fat:
                p = (p - np.array([bw, bh, bd]) / 2) * (1 + 2 * fat[0] / np.array([bw, bh, bd])) + np.array([bw, bh, bd]) / 2
            p = rot(p + corner, pitch) + pivot
            px, py = ((u + a) * S).astype(int), ((v + b) * S).astype(int)
            col = tex[0][py, px]
            shade = {"front": 0.95, "back": 0.75, "top": 1.0, "bottom": 0.5}.get(side, 0.8)
            rgb = np.clip(col[..., :3] * shade + tex[1][py, px, :3], 0, 255)
            x, y, zz = p[..., 0], p[..., 1] - middle, p[..., 2]
            cx, cz = x * np.cos(yaw) - zz * np.sin(yaw), x * np.sin(yaw) + zz * np.cos(yaw)
            cy, near = y * np.cos(tilt) - cz * np.sin(tilt), -(y * np.sin(tilt) + cz * np.cos(tilt))
            X, Y = (size / 2 - cx * k).astype(int), (size / 2 + cy * k).astype(int)
            jelly = col[..., 3] < 220
            ok = (col[..., 3] > 25) & (X >= 0) & (X < size) & (Y >= 0) & (Y < size)
            X, Y, near, rgb, jelly = X[ok], Y[ok], near[ok], rgb[ok], jelly[ok]
            order = np.argsort(near)
            X, Y, near, rgb, jelly = X[order], Y[order], near[order], rgb[order], jelly[order]
            front = near > dep[Y, X]
            img[Y[front], X[front]] = np.where(jelly[front][:, None], img[Y[front], X[front]] * 0.45 + rgb[front] * 0.55, rgb[front])
            dep[Y[front], X[front]] = near[front]
    if name + "_fur" in MOBS:
        return view(name + "_fur", yaw, cursed, size, tilt, (img, dep))
    return Image.fromarray(img.astype(np.uint8))


if __name__ == "__main__":
    for n in MOBS:
        skin, glow = paint(n)
        skin.save(os.path.join(OUT, n + ".png"))
        glow.save(os.path.join(OUT, n + "_glow.png"))
        if len(sys.argv) > 2 and not n.endswith("_fur"):
            views = [view(n, 0.6, False)] + [view(n, a) for a in (0, 0.6, 2.4)]   # the ordinary one first
            sheet = Image.new("RGB", (sum(i.width for i in views), views[0].height))
            for i, im in enumerate(views):
                sheet.paste(im, (i * im.width, 0))
            os.makedirs(sys.argv[2], exist_ok=True)
            sheet.save(os.path.join(sys.argv[2], n + ".png"))
        print(n, skin.size)
