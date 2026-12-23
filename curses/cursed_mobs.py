"""
Skins for the cursed versions of ordinary mobs. Each is painted from nothing onto the ordinary mob's own UV layout, at
8 pixels a texel, so it lies over the game's model (client/curse/CursedMobRenderer.java). No game texture is copied.

    python3 curses/cursed_mobs.py              # write every skin
    python3 curses/cursed_mobs.py preview DIR  # and a picture of each

A box is (name, uv, size, corner, pivot, pitch): the same numbers as in the Java models.
"""
import os
import sys
import zlib

import numpy as np
from PIL import Image

S = 8
OUT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk/textures/entity")
MOBS = {}


def mob(name, w, h, boxes):
    def deco(fn):
        MOBS[name] = (w, h, boxes, fn)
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
    """One face of one box, in pixels, with soft-edged brushes that take texel coordinates."""

    def __init__(self, sheet, glow, rect, rng):
        u, v, w, h = [int(k * S) for k in rect]
        self.c, self.g, self.w, self.h, self.rng = sheet[v:v + h, u:u + w], glow[v:v + h, u:u + w], w, h, rng
        self.y, self.x = np.mgrid[0:h, 0:w] / S + 0.5 / S

    def fill(self, dark, light, grain=0.12, shade=0.25):
        n = noise(self.h, self.w, 20, self.rng) * 0.6 + noise(self.h, self.w, 7, self.rng) * 0.4
        k = np.clip(n + (self.rng.random((self.h, self.w)) - 0.5) * grain - shade * self.y / (self.h / S) + shade / 2, 0, 1)[..., None]
        k = np.round(k * 6) / 6   # a small palette, no smooth gradients
        self.c[..., :3] = np.array(dark) * (1 - k) + np.array(light) * k
        self.c[..., 3] = 255

    def put(self, mask, colour, k=1.0):
        m = (np.clip(mask, 0, 1) * k)[..., None]
        self.c[..., :3] = self.c[..., :3] * (1 - m) + np.array(colour) * m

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

    def cut(self, mask):
        self.c[..., 3] = np.where(mask > 0.5, 0, self.c[..., 3])


def paint(name):
    w, h, boxes, fn = MOBS[name]
    sheet, glow = np.zeros((h * S, w * S, 4)), np.zeros((h * S, w * S, 4))
    done = set()
    for box in boxes:
        if (box[0].split(":")[0], box[1]) in done:   # legs share one part of the sheet
            continue
        done.add((box[0].split(":")[0], box[1]))
        for side, rect in faces(box[1], box[2]).items():
            fn(box[0].split(":")[0], side, Face(sheet, glow, rect, np.random.default_rng(zlib.crc32(f"{name}{box[0]}{side}".encode()))))
    return [Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)) for a in (sheet, glow)]


# ------------------------------------------------------------------------------------------------ the Wailer

ASH, BONE, PIT, VIOLET, TEAR = (92, 100, 104), (176, 180, 172), (14, 10, 18), (176, 110, 255), (38, 30, 46)
CREEPER = [("head", (0, 0), (8, 8, 8), (-4, -8, -4), (0, 6, 0), 0), ("body", (16, 16), (8, 12, 4), (-4, 0, -2), (0, 6, 0), 0)] + [
    (f"leg:{i}", (0, 16), (4, 6, 4), (-2, 0, -2), p, 0) for i, p in enumerate([(-2, 18, 4), (2, 18, 4), (-2, 18, -4), (2, 18, -4)])]


@mob("wailer", 64, 32, CREEPER + [
    ("jaw", (40, 16), (6, 5, 4), (-3, 0, -4), (0, 5, -0.5), 0.12), ("hair", (32, 0), (9, 14, 1), (-4.5, 0, 0), (0, -2.3, 3.6), 0.06),
    ("lock:r", (53, 0), (1, 11, 4), (-1, 0, -1.5), (-3.7, -2.3, 0), 0), ("lock:l", (53, 0), (1, 11, 4), (0, 0, -1.5), (3.7, -2.3, 0), 0)])
def wailer(part, side, f):
    W, H = f.w / S, f.h / S
    if part in ("hair", "lock"):
        f.fill((12, 10, 16), (44, 38, 54), 0.1, 0.1)
        for x in np.arange(0.2, W, 0.55):
            f.put(f.stroke([(x, 0), (x + f.rng.normal(0, 0.3), H)], 0.14), (74, 66, 92), 0.7)
        if side == "bottom":
            f.cut(np.ones_like(f.x))
        elif side != "top":   # ragged ends
            for x in np.arange(0, W, 0.5):
                end = H - f.rng.uniform(0, 4.5)
                f.cut(((f.x >= x) & (f.x < x + 0.5) & (f.y > end)).astype(float))
        return
    f.fill(ASH, BONE)
    for _ in range(2 if part != "body" else 4):
        f.put(f.crack(f.rng.uniform(0, W), f.rng.uniform(0, H), f.rng.uniform(0, 6.28), f.rng.uniform(2, 4)), (58, 52, 70), 0.75)
    if part == "head":
        if side == "front":
            for x in (2, 6):
                f.put(f.oval(x, 3, 1.45, 1.75, 0.5), (60, 52, 66), 0.8)
                f.put(f.oval(x, 3, 1.05, 1.35), PIT)
                f.light(f.oval(x, 3.2, 0.34, 0.42, 0.5), VIOLET)
                for k in (-0.55, 0.1, 0.6):   # what it has been crying
                    f.put(f.stroke([(x + k, 3.8), (x + k * 1.3 + f.rng.normal(0, 0.15), 8)], 0.34), TEAR, 0.9)
            f.put(f.oval(4, 8.2, 1.9, 2.7), PIT)   # the mouth starts here and goes on down the jaw
            f.light(f.oval(4, 8.4, 1.1, 1.6, 0.9), (70, 30, 120))
            for x in np.arange(2.5, 5.8, 0.75):
                f.put(f.stroke([(x, 5.75 + abs(x - 4) * 0.35), (x + 0.04, 6.7 + abs(x - 4) * 0.2)], 0.36), (222, 214, 190))
        elif side in ("left", "right"):
            f.put(f.stroke([(0, 6.3), (4, 5.4), (8, 5.8)], 0.3), (60, 52, 66), 0.7)
    elif part == "jaw":
        if side == "front":
            f.put(f.oval(3, 0, 2.2, 3.5), PIT)
            f.light(f.oval(3, 0, 1.3, 2.4, 0.9), (70, 30, 120))
            for x in (1.2, 1.95, 2.7, 3.45, 4.2, 4.95):
                f.put(f.stroke([(x, 3.6 - abs(x - 3) * 0.8), (x, 2.5 - abs(x - 3) * 0.6)], 0.36), (222, 214, 190))
        elif side == "top":
            f.fill((40, 8, 26), (96, 26, 50))
        else:
            for x in np.arange(0.4, W, 0.8):   # torn cheek
                f.put(f.stroke([(x, 0), (x + 0.1, 1.6)], 0.25), (96, 30, 52), 0.9)
    elif part == "body":
        if side in ("front", "back"):
            for i in range(4):   # ribs
                y = 1.6 + i * 1.7
                f.put(f.stroke([(0.6, y + 0.7), (2.4, y), (3.6, y + 0.35)], 0.5), (206, 206, 192), 0.85)
                f.put(f.stroke([(7.4, y + 0.7), (5.6, y), (4.4, y + 0.35)], 0.5), (206, 206, 192), 0.85)
                f.put(f.stroke([(0.6, y + 1.35), (2.4, y + 0.65), (3.6, y + 1)], 0.45), (54, 48, 62), 0.8)
                f.put(f.stroke([(7.4, y + 1.35), (5.6, y + 0.65), (4.4, y + 1)], 0.45), (54, 48, 62), 0.8)
            if side == "front":   # and what is about to come out
                line = f.stroke([(4, 0.8), (3.8, 3), (4.25, 5), (3.9, 7.5), (4.1, 10)], 0.42)
                f.put(line, PIT)
                f.light(line * 0.9, (150, 80, 235))
    elif part == "leg" and side not in ("top", "bottom"):
        for x in np.arange(0.5, 4, 1):
            f.put(f.stroke([(x, H), (x + 0.1, H - f.rng.uniform(0.8, 2.6))], 0.5), TEAR, 0.85)


# ------------------------------------------------------------------------------------------------ pictures of them

def rot(p, pitch):
    c, s = np.cos(pitch), np.sin(pitch)
    return np.stack([p[..., 0], p[..., 1] * c - p[..., 2] * s, p[..., 1] * s + p[..., 2] * c], -1)


def view(name, yaw, size=520, tilt=0.22):
    """Every texel of every face, thrown at the screen and kept where it's nearest."""
    w, h, boxes, _ = MOBS[name]
    tex = [np.asarray(i).astype(float) for i in paint(name)]
    img, dep = np.full((size, size, 3), (38.0, 40, 46)), np.full((size, size), -1e9)
    k = size / 34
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
            x, y, zz = p[..., 0], p[..., 1] - 12, p[..., 2]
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
            views = [view(n, a) for a in (0, 0.6, 2.4)]
            sheet = Image.new("RGB", (sum(i.width for i in views), views[0].height))
            for i, im in enumerate(views):
                sheet.paste(im, (i * im.width, 0))
            os.makedirs(sys.argv[2], exist_ok=True)
            sheet.save(os.path.join(sys.argv[2], n + ".png"))
        print(n, skin.size)
