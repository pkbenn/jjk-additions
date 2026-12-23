"""
Skins for the cursed versions of ordinary mobs. Each is painted from nothing onto the ordinary mob's own UV layout, at
4 pixels a texel and mostly see-through, so the ordinary skin still shows: it lies over the game's model (client/curse/CursedMobRenderer.java). No game texture is copied.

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

S = 4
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
    """One face of one box, in pixels, with brushes that take texel coordinates. Bare pixels let the ordinary skin show."""

    def __init__(self, sheet, glow, rect, rng):
        u, v, w, h = [int(k * S) for k in rect]
        self.c, self.g, self.w, self.h, self.rng = sheet[v:v + h, u:u + w], glow[v:v + h, u:u + w], w, h, rng
        self.y, self.x = np.mgrid[0:h, 0:w] / S + 0.5 / S

    def put(self, mask, colour, k=1.0):
        """Paint over what's there, as opaque as mask * k."""
        a = (np.round(np.clip(mask, 0, 1) * 3) / 3 * k)[..., None]
        under = self.c[..., 3:] / 255
        out = a + under * (1 - a)
        self.c[..., :3] = np.where(out > 0, (np.array(colour) * a + self.c[..., :3] * under * (1 - a)) / np.maximum(out, 1e-6), 0)
        self.c[..., 3:] = out * 255

    def stain(self, colour, k, cell=2.5):
        """Blotches of a colour, k at the most: the ordinary skin stays readable under it."""
        self.put(np.clip(noise(self.h, self.w, int(cell * S), self.rng) * 1.6 - 0.5, 0, 1), colour, k)

    def light(self, mask, colour):
        m = np.clip(mask, 0, 1)[..., None]
        self.g[..., :3] = np.maximum(self.g[..., :3], np.array(colour) * m)
        self.g[..., 3] = np.where(self.g[..., :3].max(-1) > 6, 255, self.g[..., 3])

    def oval(self, x, y, rx, ry, soft=0.12):
        d = np.sqrt(((self.x - x) / rx) ** 2 + ((self.y - y) / ry) ** 2)
        return np.clip((1 - d) / soft, 0, 1)

    def stroke(self, pts, width, soft=0.15):
        m = np.zeros((self.h, self.w))
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            dx, dy = x1 - x0, y1 - y0
            t = np.clip(((self.x - x0) * dx + (self.y - y0) * dy) / (dx * dx + dy * dy + 1e-9), 0, 1)
            m = np.maximum(m, np.clip((width / 2 - np.hypot(self.x - x0 - t * dx, self.y - y0 - t * dy)) / soft + 0.5, 0, 1))
        return m

    def crack(self, x, y, angle, length, width=0.22):
        pts = [(x, y)]
        for _ in range(int(length / 0.7)):
            angle += self.rng.normal(0, 0.5)
            x, y = x + np.cos(angle) * 0.7, y + np.sin(angle) * 0.7
            pts.append((x, y))
        return self.stroke(pts, width, 0.1)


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

INK, VEIN, VIOLET, BONE = (12, 8, 18), (58, 30, 84), (186, 112, 255), (226, 218, 196)


def veins(f, n, colour=VEIN):
    for _ in range(n):
        f.put(f.crack(f.rng.uniform(0, f.w / S), f.rng.uniform(0, f.h / S), f.rng.uniform(0, 6.28), f.rng.uniform(2, 4.5), 0.4), colour, 0.85)


def tears(f, x, y, length, w=0.45):
    f.put(f.stroke([(x, y), (x + f.rng.normal(0, 0.15), y + length)], w), INK, 0.9)


def eye(f, x, y, r=0.45, colour=VIOLET):
    f.light(f.oval(x, y, r, r, 0.6), colour)


CREEPER = [("head", (0, 0), (8, 8, 8), (-4, -8, -4), (0, 6, 0), 0), ("body", (16, 16), (8, 12, 4), (-4, 0, -2), (0, 6, 0), 0)] + [
    (f"leg:{i}", (0, 16), (4, 6, 4), (-2, 0, -2), p, 0) for i, p in enumerate([(-2, 18, 4), (2, 18, 4), (-2, 18, -4), (2, 18, -4)])]


@mob("wailer", ["creeper/creeper"], 64, 32, CREEPER)
def wailer(part, side, f):
    f.stain((70, 78, 74), 0.7, 3)   # the green has gone out of it in patches
    f.stain((34, 26, 44), 0.55, 1.8)
    veins(f, {"head": 2, "body": 4}.get(part, 2))
    if (part, side) == ("head", "front"):   # a creeper's own face, crying, with a mouthful of teeth
        for x in (2, 6):
            eye(f, x, 3)
            tears(f, x - 0.6, 4, 3.6)
            tears(f, x + 0.5, 4, 2.4)
        for x in (2.5, 3.5, 4.5, 5.5):
            f.put(f.stroke([(x, 6.05), (x, 6.6)], 0.5), BONE)
            f.put(f.stroke([(x, 8), (x, 7.5)], 0.5), BONE)
        f.light(f.oval(4, 6.9, 1.6, 0.5, 0.8), (90, 36, 150))
    if (part, side) == ("body", "front"):
        crack = f.stroke([(4, 0.6), (3.6, 3), (4.4, 5), (3.8, 7.5), (4.2, 10)], 0.7)
        f.put(crack, INK)
        f.light(crack, (120, 60, 200))


BIPED = [("head", (0, 0), (8, 8, 8), (-4, -8, -4), (0, 0, 0), 0), ("body", (16, 16), (8, 12, 4), (-4, 0, -2), (0, 0, 0), 0)]


@mob("marrow_archer", ["skeleton/skeleton"], 64, 32, BIPED + [
    ("arm:r", (40, 16), (2, 12, 2), (-1, -2, -1), (-5, 2, 0), 0), ("arm:l", (40, 16), (2, 12, 2), (-1, -2, -1), (5, 2, 0), 0),
    ("leg:r", (0, 16), (2, 12, 2), (-1, 0, -1), (-2, 12, 0), 0), ("leg:l", (0, 16), (2, 12, 2), (-1, 0, -1), (2, 12, 0), 0)])
def marrow_archer(part, side, f):
    MARROW = (150, 26, 44)
    if side in ("top", "bottom") and part != "head":
        return
    if part == "head":
        f.stain((120, 84, 70), 0.35)
        veins(f, 2, (96, 22, 36))
        if side == "front":
            for x in (2, 6):
                eye(f, x, 4.5, 0.5, (255, 70, 90))
            f.put(f.crack(4.6, 0, 1.4, 3.6, 0.6), INK)
            for x in (1.4, 6.5):
                f.put(f.stroke([(x, 5), (x, 7.6)], 0.5), MARROW, 0.9)
        return
    # the marrow shows through splits in the bone (the gaps in its chest stay gaps)
    if part != "body":
        f.stain((96, 62, 54), 0.5, 2)
    mid = f.w / S / 2
    for a, b in ((0.6, 3.6), (5, 8), (9, 11.4)) if part != "body" else ((0.4, 11.6),):
        line = f.stroke([(mid + f.rng.normal(0, 0.15), a), (mid + f.rng.normal(0, 0.15), b)], 0.6)
        f.put(line, MARROW, 0.95)
        if side == "front":
            f.light(line * 0.4, (150, 20, 40))


@mob("rot_hound", ["wolf/wolf"], 64, 32, [
    ("head", (0, 0), (6, 6, 4), (-2, -3, -2), (-1, 13.5, -7), 0), ("ear", (16, 14), (2, 2, 1), (-2, -5, 0), (-1, 13.5, -7), 0),
    ("ear:l", (16, 14), (2, 2, 1), (2, -5, 0), (-1, 13.5, -7), 0), ("snout", (0, 10), (3, 3, 4), (-0.5, -0.001, -5), (-1, 13.5, -7), 0),
    ("body", (18, 14), (6, 9, 6), (-3, -2, -3), (0, 14, 2), 1.5708), ("mane", (21, 0), (8, 6, 7), (-3, -3, -3), (-1, 14, -3), 1.5708),
    ("tail", (9, 18), (2, 8, 2), (0, 0, -1), (-1, 12, 8), 0.9)] + [
    (f"leg:{i}", (0, 18), (2, 8, 2), (0, 0, -1), p, 0) for i, p in enumerate([(-2.5, 16, 7), (0.5, 16, 7), (-2.5, 16, -4), (0.5, 16, -4)])])
def rot_hound(part, side, f):
    f.stain((72, 84, 40), 0.55, 2)
    f.stain((60, 34, 30), 0.45, 1.6)
    if part == "head" and side == "front":
        for x in (1.5, 4.5):
            f.put(f.oval(x, 2.5, 0.75, 0.75), INK)
            eye(f, x, 2.5, 0.5, (170, 255, 90))
            tears(f, x, 3, 2.4)
    if part == "body" and side in ("left", "right"):   # ribs through the hide
        f.put(f.oval(3, 4, 2.7, 3.2), (74, 18, 24), 0.95)
        for y in (1.8, 3.4, 5, 6.4):
            f.put(f.stroke([(0.8, y), (5.2, y + 0.3)], 0.6), BONE)
    if part == "snout" and side in ("left", "right", "front"):
        for x in np.arange(0.4, f.w / S, 0.9):
            f.put(f.stroke([(x, 1.6), (x, 2.6)], 0.4), BONE)
    if part == "leg" and side not in ("top", "bottom"):
        f.put(np.clip((f.y - 5.5) / 1.5, 0, 1), INK, 0.7)


@mob("hollow_villager", ["villager/villager", "villager/type/plains"], 64, 64, [
    ("head", (0, 0), (8, 10, 8), (-4, -10, -4), (0, 0, 0), 0), ("nose", (24, 0), (2, 4, 2), (-1, -1, -6), (0, -2, 0), 0),
    ("body", (16, 20), (8, 12, 6), (-4, 0, -3), (0, 0, 0), 0), ("robe", (0, 38), (8, 20, 6), (-4, 0, -3.5), (0, 0, 0), 0),
    ("arm:r", (44, 22), (4, 8, 4), (-8, -2, -2), (0, 3, -1), -0.75), ("arm:l", (44, 22), (4, 8, 4), (4, -2, -2), (0, 3, -1), -0.75),
    ("hands", (40, 38), (8, 4, 4), (-4, 2, -2), (0, 3, -1), -0.75),
    ("leg:r", (0, 22), (4, 12, 4), (-2, 0, -2), (-2, 12, 0), 0), ("leg:l", (0, 22), (4, 12, 4), (-2, 0, -2), (2, 12, 0), 0)])
def hollow_villager(part, side, f):
    if part in ("head", "nose", "arm", "hands"):
        f.put(np.ones_like(f.x), (122, 122, 134), 0.5)   # the blood has left it
        f.stain((60, 48, 70), 0.5, 2)
    if part == "robe" and side not in ("top", "bottom"):
        f.stain((26, 18, 36), 0.5)
        for x in np.arange(0.5, f.w / S, 1):
            f.put(f.stroke([(x, 20), (x, 20 - f.rng.uniform(1, 6))], 0.9), INK, 0.8)
    if part == "head":
        veins(f, 2)
        if side == "front":   # nobody home: two holes and a mouth that isn't a villager's
            for x in (2, 6):
                f.put(f.oval(x, 6.3, 1.25, 1.35, 0.2), INK)
                eye(f, x, 6.4, 0.32, (235, 225, 255))
                tears(f, x, 7.2, 2.6)
            f.put(f.stroke([(0.9, 8.6), (2.6, 9.3), (5.4, 9.3), (7.1, 8.6)], 0.8), INK)
            for x in (1.6, 2.6, 5.4, 6.4):
                f.put(f.stroke([(x, 8.8), (x, 9.3)], 0.35), BONE)


@mob("watcher", ["enderman/enderman"], 64, 32, [
    ("head", (0, 0), (8, 8, 8), (-4, -8, -4), (0, -13, 0), 0), ("jaw", (0, 16), (8, 8, 8), (-4, -8, -4), (0, -13.4, 0), 0), ("body", (32, 16), (8, 12, 4), (-4, 0, -2), (0, -14, 0), 0),
    ("limb:ar", (56, 0), (2, 30, 2), (-1, -2, -1), (-5, -12, 0), 0), ("limb:al", (56, 0), (2, 30, 2), (-1, -2, -1), (5, -12, 0), 0),
    ("limb:lr", (56, 0), (2, 30, 2), (-1, 0, -1), (-2, -5, 0), 0), ("limb:ll", (56, 0), (2, 30, 2), (-1, 0, -1), (2, -5, 0), 0)])
def watcher(part, side, f):
    WHITE = (244, 236, 250)

    def open_eye(x, y, r):
        f.put(f.oval(x, y, r, r * 0.62, 0.25), WHITE)
        f.put(f.oval(x, y, r * 0.42, r * 0.5, 0.3), (160, 20, 60))
        f.put(f.oval(x, y, r * 0.18, r * 0.4, 0.3), INK)
        f.light(f.oval(x, y, r, r * 0.62, 0.25) * 0.55, (200, 150, 220))
        f.light(f.oval(x, y, r * 0.42, r * 0.5, 0.3), (255, 40, 90))

    if part == "jaw":
        return
    f.stain((70, 44, 88), 0.7, 3)
    if part == "limb":
        veins(f, 5, (120, 40, 90))
    if part == "head" and side == "front":   # an enderman's own eyes, and one more
        open_eye(4, 2.1, 1.7)
    elif part == "head" and side in ("left", "right", "back"):
        open_eye(4, 4, 1.4)
    elif part == "body" and side in ("front", "back"):
        for x, y, r in ((2.4, 2.4, 1.3), (5.6, 4.6, 1.5), (2.8, 7.4, 1.4), (5.7, 9.8, 1.0)):
            open_eye(x, y, r)


@mob("undertow", ["zombie/drowned", "zombie/drowned_outer_layer"], 64, 64, BIPED + [
    ("arm:r", (40, 16), (4, 12, 4), (-3, -2, -2), (-5, 2, 0), 0), ("arm:l", (32, 48), (4, 12, 4), (-1, -2, -2), (5, 2, 0), 0),
    ("leg:r", (0, 16), (4, 12, 4), (-2, 0, -2), (-1.9, 12, 0), 0), ("leg:l", (16, 48), (4, 12, 4), (-2, 0, -2), (1.9, 12, 0), 0)])
def undertow(part, side, f):
    f.stain((14, 26, 44), 0.75)
    f.stain((120, 150, 150), 0.35, 2)
    veins(f, 2, (16, 26, 44))
    if (part, side) == ("head", "front"):
        for x in (2, 6):
            f.put(f.oval(x, 4.5, 1.15, 0.8, 0.2), INK)
            eye(f, x, 4.5, 0.5, (110, 240, 255))
        f.put(f.stroke([(1.2, 6.6), (6.8, 6.6)], 1.3), INK)
        for x in np.arange(1.4, 7, 0.8):
            f.put(f.stroke([(x, 6.1), (x + 0.2, 6.9)], 0.35), BONE)
    if part == "arm" and side not in ("top", "bottom"):   # hands drowned black, gripping
        f.put(np.clip((f.y - 7) / 1.5, 0, 1), INK, 0.85)
        for y in (3, 5):
            f.put(f.stroke([(0, y), (4, y + 0.4)], 0.5), (70, 190, 200), 0.6)
    if (part, side) == ("body", "front"):
        for i in range(3):   # finger marks of whoever it held last
            f.put(f.stroke([(1 + i * 1.2, 3), (1.6 + i * 1.2, 6)], 0.6), (70, 190, 200), 0.55)


# ------------------------------------------------------------------------------------------------ pictures of them

def rot(p, pitch):
    c, s = np.cos(pitch), np.sin(pitch)
    return np.stack([p[..., 0], p[..., 1] * c - p[..., 2] * s, p[..., 1] * s + p[..., 2] * c], -1)


def view(name, yaw, cursed=True, size=420, tilt=0.18):
    """Every texel of every face, thrown at the screen and kept where it's nearest."""
    base, w, h, boxes, _ = MOBS[name]
    with zipfile.ZipFile(GAME) as z:   # only for the picture: the game's own skin, under ours
        under = Image.new("RGBA", (w * S, h * S))
        for b in base:
            under.alpha_composite(Image.open(io.BytesIO(z.read(f"assets/minecraft/textures/entity/{b}.png"))).convert("RGBA").resize((w * S, h * S), Image.NEAREST))
    skin, glow = paint(name)
    if cursed:
        under.alpha_composite(skin)
    tex = [np.asarray(under).astype(float), np.asarray(glow).astype(float) * cursed]
    img, dep = np.full((size, size, 3), (38.0, 40, 46)), np.full((size, size), -1e9)
    k = size / (52 if name == "watcher" else 36)
    for _, uv, (bw, bh, bd), corner, pivot, pitch in boxes:
        for side, (u, v, fw, fh) in faces(uv, (bw, bh, bd)).items():
            ss = 3
            a, b = np.meshgrid((np.arange(int(fw * S * ss)) + 0.5) / S / ss, (np.arange(int(fh * S * ss)) + 0.5) / S / ss)
            z = np.zeros_like(a)
            p = {"front": (a, b, z), "back": (bw - a, b, z + bd), "right": (z, b, bd - a), "left": (z + bw, b, a),
                 "top": (a, z, bd - b), "bottom": (a, z + bh, bd - b)}[side]
            p = rot(np.stack(p, -1) + corner, pitch) + pivot
            px, py = ((u + a) * S).astype(int), ((v + b) * S).astype(int)
            col = tex[0][py, px]
            shade = {"front": 0.95, "back": 0.75, "top": 1.0, "bottom": 0.5}.get(side, 0.8)
            rgb = np.clip(col[..., :3] * shade + tex[1][py, px, :3], 0, 255)
            x, y, zz = p[..., 0], p[..., 1] - (2 if name == "watcher" else 9), p[..., 2]
            cx, cz = x * np.cos(yaw) - zz * np.sin(yaw), x * np.sin(yaw) + zz * np.cos(yaw)
            cy, near = y * np.cos(tilt) - cz * np.sin(tilt), -(y * np.sin(tilt) + cz * np.cos(tilt))
            X, Y = (size / 2 - cx * k).astype(int), (size / 2 + cy * k).astype(int)
            ok = (col[..., 3] > 25) & (X >= 0) & (X < size) & (Y >= 0) & (Y < size)
            X, Y, near, rgb = X[ok], Y[ok], near[ok], rgb[ok]
            order = np.argsort(near)
            X, Y, near, rgb = X[order], Y[order], near[order], rgb[order]
            front = near > dep[Y, X]
            img[Y[front], X[front]] = rgb[front]
            dep[Y[front], X[front]] = near[front]
    return Image.fromarray(img.astype(np.uint8))


if __name__ == "__main__":
    for n in MOBS:
        skin, glow = paint(n)
        skin.save(os.path.join(OUT, n + ".png"))
        glow.save(os.path.join(OUT, n + "_glow.png"))
        if len(sys.argv) > 2:
            views = [view(n, 0.6, False)] + [view(n, a) for a in (0, 0.6, 2.4)]   # the ordinary one first
            sheet = Image.new("RGB", (sum(i.width for i in views), views[0].height))
            for i, im in enumerate(views):
                sheet.paste(im, (i * im.width, 0))
            os.makedirs(sys.argv[2], exist_ok=True)
            sheet.save(os.path.join(sys.argv[2], n + ".png"))
        print(n, skin.size)
