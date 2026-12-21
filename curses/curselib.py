"""Tiny 3D model kit for the curses.

Writes GeckoLib/Blockbench (Bedrock) .geo.json models, painted textures (+ _glowmask), and .animation.json files,
and renders preview images so the designs can be checked without launching the game.

Model space = Blockbench space: 16 units per block, Y up, origin at the feet, the creature faces -Z (north).
Rotations are degrees, applied X then Y then Z (Blockbench's order). +X rotation swings a hanging limb forward,
-X rotation tips something that points up forward.
"""
import json, math, os, random
import numpy as np
from PIL import Image, ImageDraw

S = 2  # texture pixels per model unit

FACES = ["north", "south", "east", "west", "up", "down"]


def face_dims(face, size):
    w, h, d = size
    return {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}[face]


# --------------------------------------------------------------------------------------------- painting

def smooth_noise(W, H, cell, rng):
    gw, gh = max(2, int(W / cell) + 2), max(2, int(H / cell) + 2)
    g = rng.random((gh, gw)).astype(np.float32)
    img = Image.fromarray((g * 255).astype(np.uint8)).resize((max(1, int((gw - 1) * cell)), max(1, int((gh - 1) * cell))), Image.BICUBIC)
    a = np.asarray(img, dtype=np.float32)[:H, :W] / 255.0
    if a.shape != (H, W):
        a = np.pad(a, ((0, H - a.shape[0]), (0, W - a.shape[1])), mode="edge")
    return a


def C(c):
    return np.array(c[:3], dtype=np.float32)


class Mat:
    """A surface: base colour, a second colour for blotches, and a list of patterns."""

    def __init__(self, base, alt=None, noise=0.10, patterns=(), edge=0.22, glow_color=None, grad=0.16, seed=0):
        self.base, self.alt = C(base), C(alt if alt is not None else base)
        self.noise, self.patterns, self.edge, self.grad = noise, list(patterns), edge, grad
        self.glow_color = C(glow_color) if glow_color is not None else None
        self.seed = seed

    def variant(self, **kw):
        m = Mat((0, 0, 0))
        m.__dict__.update(self.__dict__)
        m.patterns = list(self.patterns)
        for k, v in kw.items():
            if k in ("base", "alt", "glow_color"):
                v = C(v)
            setattr(m, k, v)
        return m

    def paint(self, face, W, H, rng):
        rgb = np.empty((H, W, 3), np.float32)
        rgb[:] = self.base
        alpha = np.full((H, W), 255, np.uint8)
        glow = np.zeros((H, W, 4), np.uint8)
        n = smooth_noise(W, H, 3.0, rng)
        rgb *= (1 - self.noise + 2 * self.noise * n)[..., None]
        for p in self.patterns:
            name, args = (p, {}) if isinstance(p, str) else (p[0], p[1])
            PATTERNS[name](self, rgb, alpha, glow, face, W, H, rng, **args)
        if face in ("north", "south", "east", "west") and H > 2:
            ramp = np.linspace(1 + self.grad * 0.4, 1 - self.grad, H, dtype=np.float32)
            rgb *= ramp[:, None, None]
        elif face == "down":
            rgb *= 0.78
        if self.edge and W >= 4 and H >= 4:
            m = np.ones((H, W), np.float32)
            m[0, :] = m[-1, :] = m[:, 0] = m[:, -1] = 1 - self.edge
            rgb *= m[..., None]
        return rgb, alpha, glow


def p_mottle(m, rgb, alpha, glow, face, W, H, rng, cell=4.0, amount=0.55, thresh=0.55):
    n = smooth_noise(W, H, cell, rng)
    k = np.clip((n - thresh) / (1 - thresh), 0, 1) * amount
    rgb[:] = rgb * (1 - k[..., None]) + m.alt * k[..., None]


def p_speckle(m, rgb, alpha, glow, face, W, H, rng, amount=0.18, density=0.25):
    mask = rng.random((H, W)) < density
    f = 1 + (rng.random((H, W)) - 0.5) * 2 * amount
    rgb[mask] *= f[mask][:, None]


def _walk(W, H, rng, steps, start=None, wiggle=0.6, dir=None):
    x, y = start if start else (rng.uniform(0, W), rng.uniform(0, H))
    a = dir if dir is not None else rng.uniform(0, 2 * math.pi)
    pts = []
    for _ in range(steps):
        pts.append((int(x), int(y)))
        a += rng.normal(0, wiggle)
        x += math.cos(a)
        y += math.sin(a)
    return pts


def p_veins(m, rgb, alpha, glow, face, W, H, rng, count=2, color=None, glowing=False, length=None, branch=0.15):
    col = C(color) if color is not None else m.alt
    for _ in range(max(1, int(round(count * W * H / 900)))):
        pts = _walk(W, H, rng, length or int(max(W, H) * 0.8))
        for i, (x, y) in enumerate(pts):
            if 0 <= x < W and 0 <= y < H:
                rgb[y, x] = col
                if glowing:
                    glow[y, x] = (*col.astype(np.uint8), 255)
            if rng.random() < branch * 0.1:
                for (bx, by) in _walk(W, H, rng, 6, start=(x, y)):
                    if 0 <= bx < W and 0 <= by < H:
                        rgb[by, bx] = col
                        if glowing:
                            glow[by, bx] = (*col.astype(np.uint8), 255)


def p_fibers(m, rgb, alpha, glow, face, W, H, rng, amount=0.25, horizontal=False):
    if horizontal:
        f = 1 + (rng.random(H) - 0.5) * 2 * amount
        rgb *= f[:, None, None]
    else:
        f = 1 + (rng.random(W) - 0.5) * 2 * amount
        rgb *= f[None, :, None]


def p_bands(m, rgb, alpha, glow, face, W, H, rng, period=4, width=1, dark=0.6, vertical=False):
    if vertical:
        for x in range(0, W, period):
            rgb[:, x:x + width] *= dark
    else:
        for y in range(rng.integers(0, period), H, period):
            rgb[y:y + width] *= dark


def p_spots(m, rgb, alpha, glow, face, W, H, rng, density=0.02, r=(0.6, 1.6), glowing=False, color=None):
    col = C(color) if color is not None else m.alt
    yy, xx = np.mgrid[0:H, 0:W]
    for _ in range(max(1, int(W * H * density))):
        cx, cy, rr = rng.uniform(0, W), rng.uniform(0, H), rng.uniform(*r)
        mask = (xx - cx) ** 2 + (yy - cy) ** 2 <= rr * rr
        rgb[mask] = col * rng.uniform(0.85, 1.1)
        if glowing:
            glow[mask] = (*col.astype(np.uint8), 255)


def p_holes(m, rgb, alpha, glow, face, W, H, rng, density=0.012, r=(0.8, 2.0)):
    if face not in ("up", "down", "north", "south", "east", "west"):
        return
    yy, xx = np.mgrid[0:H, 0:W]
    for _ in range(int(W * H * density)):
        cx, cy, rr = rng.uniform(0, W), rng.uniform(0, H), rng.uniform(*r)
        alpha[(xx - cx) ** 2 + (yy - cy) ** 2 <= rr * rr] = 0


def p_hem(m, rgb, alpha, glow, face, W, H, rng, depth=3, edge="bottom"):
    """Ragged edge: tatters along one edge of side faces."""
    if face in ("up", "down"):
        return
    for x in range(W):
        d = int(rng.integers(0, depth + 1))
        if d:
            if edge == "bottom":
                alpha[H - d:, x] = 0
            else:
                alpha[:d, x] = 0


def p_cracks(m, rgb, alpha, glow, face, W, H, rng, count=3, color=(255, 120, 20), core=(255, 220, 120)):
    col, core = C(color), C(core)
    n = max(1, int(round(count * W * H / 1100)))
    for _ in range(n):
        pts = _walk(W, H, rng, int(max(W, H) * 0.6), wiggle=0.9)
        for i, (x, y) in enumerate(pts):
            if 0 <= x < W and 0 <= y < H:
                c = core if i % 3 == 0 else col
                rgb[y, x] = c
                glow[y, x] = (*c.astype(np.uint8), 255)


def p_wingveins(m, rgb, alpha, glow, face, W, H, rng, color=(40, 30, 40)):
    col = C(color)
    for k in range(5):
        y = int(H * (0.1 + 0.2 * k))
        for x in range(W):
            yy = int(y + math.sin(x * 0.3 + k) * 1.2 + x * (k - 2) * 0.12)
            if 0 <= yy < H:
                rgb[yy, x] = col
    rgb[:, :1] = col


def p_scales(m, rgb, alpha, glow, face, W, H, rng, size=3, dark=0.72):
    for y in range(H):
        for x in range(W):
            ox = (x + (size // 2 if (y // size) % 2 else 0)) % size
            if y % size == size - 1 or (ox == 0 and y % size > size // 2):
                rgb[y, x] *= dark


def p_teeth(m, rgb, alpha, glow, face, W, H, rng, point="down", width=5):
    """Cut a zig-zag row of teeth out of the face (for thin 'tooth strip' cubes)."""
    if face in ("up", "down"):
        return
    for x in range(W):
        k = abs((x % width) - (width - 1) / 2) / ((width - 1) / 2 + 1e-6)
        keep = int(round(H * (1 - 0.85 * k)))
        if point == "down":
            alpha[keep:, x] = 0
        else:
            alpha[:H - keep, x] = 0
    rgb *= np.linspace(1.05, 0.85, H)[:, None, None]


def p_lattice(m, rgb, alpha, glow, face, W, H, rng, period=5, bar=2, faces=("north", "south", "east", "west")):
    """Cut a woven grid of gaps (cage / wicker)."""
    if face not in faces:
        return
    for y in range(H):
        for x in range(W):
            if (x % period) >= bar and (y % period) >= bar and 0 < x < W - 1 and 0 < y < H - 1:
                alpha[y, x] = 0


PATTERNS = {"lattice": p_lattice, "mottle": p_mottle, "speckle": p_speckle, "veins": p_veins, "fibers": p_fibers, "bands": p_bands, "spots": p_spots,
            "holes": p_holes, "hem": p_hem, "cracks": p_cracks, "wingveins": p_wingveins, "scales": p_scales, "teeth": p_teeth}


# --------------------------------------------------------------------------------------------- decals
# Decals draw on one face of one cube, in that face's 0..1 coordinates (0,0 = top-left seen from outside).

def _px(W, H, x, y):
    return x * W, y * H


def d_eye(rgb, alpha, glow, W, H, cx, cy, r, iris=(255, 40, 40), sclera=(220, 205, 170), pupil="dot", glowing=True, lid=None, outline=(30, 12, 18)):
    x, y = _px(W, H, cx, cy)
    R = r * min(W, H) if r < 1 else r * S / 2
    yy, xx = np.mgrid[0:H, 0:W] + 0.5
    dd = ((xx - x) ** 2 + (yy - y) ** 2)
    whites = dd <= R * R
    irisr = R * 0.62
    ir = dd <= irisr * irisr
    ring = (dd <= (R + 0.8) ** 2) & ~whites
    if outline is not None:
        rgb[ring] = C(outline)
    if sclera is not None:
        rgb[whites] = C(sclera)
        if lid is not None:
            rgb[whites & (yy < y - R * 0.35)] = C(lid)
    rgb[ir] = C(iris)
    if glowing:
        glow[ir] = (*C(iris).astype(np.uint8), 255)
        if sclera is not None:
            glow[whites & ~ir] = (*(C(sclera) * 0.55).astype(np.uint8), 255)
    if pupil == "dot":
        pp = dd <= max(0.5, irisr * 0.35) ** 2
        rgb[pp] = (10, 5, 5)
        glow[pp] = (0, 0, 0, 0)
    elif pupil == "slit":
        pp = (abs(xx - x) <= max(0.5, R * 0.14)) & ir
        rgb[pp] = (10, 5, 5)
        glow[pp] = (0, 0, 0, 0)


def d_mouth(rgb, alpha, glow, W, H, cx, cy, w, h, inside=(55, 8, 14), teeth=(225, 215, 185), tooth=3, gums=(120, 30, 40), glowing=None):
    x0, y0 = int((cx - w / 2) * W), int((cy - h / 2) * H)
    x1, y1 = int((cx + w / 2) * W), int((cy + h / 2) * H)
    x0, y0, x1, y1 = max(0, x0), max(0, y0), min(W, max(x1, x0 + 1)), min(H, max(y1, y0 + 1))
    mh = y1 - y0
    for x in range(x0, x1):
        # rounded corners
        t = (x - x0 + 0.5) / max(1, x1 - x0)
        inset = int(round((1 - math.sin(t * math.pi) ** 0.5) * mh * 0.35))
        ya, yb = y0 + inset, y1 - inset
        if yb <= ya:
            continue
        rgb[ya:yb, x] = C(inside)
        if glowing is not None:
            glow[ya + 1:yb - 1, x] = (*C(glowing).astype(np.uint8), 255)
            rgb[ya + 1:yb - 1, x] = C(glowing)
        if teeth is not None and yb - ya >= 3:
            k = (x - x0) % tooth
            half = (tooth - 1) / 2
            f = 1 - abs(k - half) / (half + 1)
            tl = max(1, int(round((yb - ya) * 0.42 * f)))
            rgb[ya:ya + tl, x] = C(teeth)
            rgb[yb - tl:yb, x] = C(teeth) * 0.9
            glow[ya:ya + tl, x] = 0
            glow[yb - tl:yb, x] = 0
        if gums is not None:
            if ya - 1 >= 0:
                rgb[ya - 1, x] = C(gums)
            if yb < H:
                rgb[yb, x] = C(gums) * 0.8


def d_rect(rgb, alpha, glow, W, H, x0, y0, x1, y1, color, glowing=False, cut=False):
    a, b = int(x0 * W), int(y0 * H)
    c, d = max(a + 1, int(round(x1 * W))), max(b + 1, int(round(y1 * H)))
    if cut:
        alpha[b:d, a:c] = 0
        return
    rgb[b:d, a:c] = C(color)
    if glowing:
        glow[b:d, a:c] = (*C(color).astype(np.uint8), 255)


def d_line(rgb, alpha, glow, W, H, pts, color, width=1, glowing=False):
    img = Image.new("L", (W, H), 0)
    ImageDraw.Draw(img).line([(x * W, y * H) for x, y in pts], fill=255, width=width)
    mask = np.asarray(img) > 0
    rgb[mask] = C(color)
    if glowing:
        glow[mask] = (*C(color).astype(np.uint8), 255)


def d_glowspot(rgb, alpha, glow, W, H, cx, cy, r, color):
    x, y = _px(W, H, cx, cy)
    R = r * min(W, H)
    yy, xx = np.mgrid[0:H, 0:W] + 0.5
    m = (xx - x) ** 2 + (yy - y) ** 2 <= R * R
    rgb[m] = C(color)
    glow[m] = (*C(color).astype(np.uint8), 255)


def d_eyes(rgb, alpha, glow, W, H, n, seed, rmin=0.06, rmax=0.13, iris=(255, 210, 60), sclera=(230, 220, 190), pupil="dot", region=(0, 0, 1, 1), glowing=True):
    """Scatter many eyes (non-overlapping-ish) across a region of the face."""
    rng = random.Random(seed)
    placed = []
    for _ in range(n * 30):
        if len(placed) >= n:
            break
        r = rng.uniform(rmin, rmax)
        x = rng.uniform(region[0] + r, region[2] - r)
        y = rng.uniform(region[1] + r, region[3] - r)
        if all((x - a) ** 2 + (y - b) ** 2 > (r + c + 0.02) ** 2 for a, b, c in placed):
            placed.append((x, y, r))
    for x, y, r in placed:
        d_eye(rgb, alpha, glow, W, H, x, y, r, iris=iris, sclera=sclera, pupil=pupil, glowing=glowing)


def d_maw(rgb, alpha, glow, W, H, cx, cy, r, inside=(40, 6, 12), teeth=(232, 218, 186), gums=(150, 50, 60), n=12):
    """Round lamprey mouth: dark hole ringed with teeth pointing inward."""
    x, y = _px(W, H, cx, cy)
    R = r * min(W, H)
    yy, xx = np.mgrid[0:H, 0:W] + 0.5
    dx, dy = xx - x, yy - y
    d = np.sqrt(dx * dx + dy * dy)
    ang = np.arctan2(dy, dx)
    rgb[d <= R + 1] = C(gums)
    rgb[d <= R] = C(inside)
    k = (ang / (2 * math.pi) * n) % 1.0
    tooth = (d <= R) & (d >= R * (0.35 + 0.65 * np.abs(k - 0.5) * 2))
    rgb[tooth] = C(teeth)
    inner = (d <= R * 0.62) & (d >= R * (0.2 + 0.42 * np.abs(((ang / (2 * math.pi) * n + 0.5) % 1.0) - 0.5) * 2))
    rgb[inner] = C(teeth) * 0.85
    rgb[d <= R * 0.2] = (10, 2, 4)


DECALS = {"maw": d_maw, "eye": d_eye, "mouth": d_mouth, "rect": d_rect, "line": d_line, "glowspot": d_glowspot, "eyes": d_eyes}


# --------------------------------------------------------------------------------------------- model

class Cube:
    def __init__(self, bone, origin, size, mat, rot=None, pivot=None, inflate=0.0, decals=None, faces=None, double=False):
        self.bone, self.origin, self.size, self.mat = bone, list(origin), list(size), mat
        self.rot, self.pivot, self.inflate = rot, pivot, inflate
        self.decals = decals or {}
        thin = [i for i in range(3) if size[i] == 0]
        if faces is None:
            faces = list(FACES)
            if 0 in thin:
                faces = ["east", "west"]
            if 1 in thin:
                faces = ["up", "down"]
            if 2 in thin:
                faces = ["north", "south"]
        self.faces = faces
        self.uv = {}


class Bone:
    def __init__(self, model, name, parent, pivot, rot=None):
        self.model, self.name, self.parent, self.pivot, self.rot = model, name, parent, list(pivot), rot
        self.cubes = []

    def cube(self, origin, size, mat, **kw):
        c = Cube(self, origin, size, mat, **kw)
        self.cubes.append(c)
        return c

    def box(self, center, size, mat, **kw):
        """Cube by centre (x, z) and bottom y: center=(cx, y0, cz)."""
        cx, y0, cz = center
        return self.cube((cx - size[0] / 2, y0, cz - size[2] / 2), size, mat, **kw)

    def bone(self, name, pivot, rot=None):
        return self.model.bone(name, self.name, pivot, rot)


class Model:
    def __init__(self, name, seed=1):
        self.name, self.bones, self.anims = name, [], {}
        self.seed = seed
        self.yoff = 0  # shifts the whole model up at export (for hovering curses whose parts hang below the body)

    def bone(self, name, parent, pivot, rot=None):
        b = Bone(self, name, parent, pivot, rot)
        self.bones.append(b)
        return b

    def get(self, name):
        return next(b for b in self.bones if b.name == name)

    # ---- texture atlas
    def bake(self):
        rng = np.random.default_rng(self.seed)
        tiles = []
        for b in self.bones:
            for c in b.cubes:
                for f in c.faces:
                    du, dv = face_dims(f, c.size)
                    W, H = max(1, int(round(du * S))), max(1, int(round(dv * S)))
                    rgb, alpha, glow = c.mat.paint(f, W, H, rng)
                    for dec in c.decals.get(f, []):
                        kind, args = dec[0], dec[1:]
                        kw = args[-1] if args and isinstance(args[-1], dict) else {}
                        pos = args[:-1] if kw else args
                        DECALS[kind](rgb, alpha, glow, W, H, *pos, **kw)
                    tiles.append((c, f, W, H, rgb, alpha, glow))
        # shelf packing, tallest first
        order = sorted(range(len(tiles)), key=lambda i: (-tiles[i][3], -tiles[i][2]))
        area = sum((t[2] + 1) * (t[3] + 1) for t in tiles)
        AW = 64
        while AW * AW < area * 1.25:
            AW *= 2
        x = y = shelf = 0
        place = {}
        for i in order:
            W, H = tiles[i][2], tiles[i][3]
            if x + W > AW:
                x, y, shelf = 0, y + shelf + 1, 0
            place[i] = (x, y)
            x += W + 1
            shelf = max(shelf, H)
        AH = 16
        while AH < y + shelf + 1:
            AH *= 2
        tex = np.zeros((AH, AW, 4), np.uint8)
        gtex = np.zeros((AH, AW, 4), np.uint8)
        for i, (c, f, W, H, rgb, alpha, glow) in enumerate(tiles):
            px, py = place[i]
            tex[py:py + H, px:px + W, :3] = np.clip(rgb, 0, 255).astype(np.uint8)
            tex[py:py + H, px:px + W, 3] = alpha
            g = glow.copy()
            g[alpha == 0] = 0
            gtex[py:py + H, px:px + W] = g
            c.uv[f] = (px, py, W, H)
        self.atlas = (AW, AH)
        if not (gtex[..., 3] > 0).any():
            raise ValueError(self.name + ": GeckoLib needs at least one glowing pixel in the glowmask")
        self.tex, self.gtex = Image.fromarray(tex, "RGBA"), Image.fromarray(gtex, "RGBA")

    # ---- export
    def geo(self):
        AW, AH = self.atlas
        bones = []
        for b in self.bones:
            j = {"name": b.name, "pivot": [-b.pivot[0], b.pivot[1] + self.yoff, b.pivot[2]]}
            if b.parent:
                j["parent"] = b.parent
            if b.rot:
                j["rotation"] = [-b.rot[0], -b.rot[1], b.rot[2]]
            cubes = []
            for c in b.cubes:
                cj = {"origin": [round(-(c.origin[0] + c.size[0]), 4), c.origin[1] + self.yoff, c.origin[2]], "size": c.size}
                if c.inflate:
                    cj["inflate"] = c.inflate
                if c.rot:
                    p = c.pivot or [c.origin[i] + c.size[i] / 2 for i in range(3)]
                    cj["pivot"] = [-p[0], p[1] + self.yoff, p[2]]
                    cj["rotation"] = [-c.rot[0], -c.rot[1], c.rot[2]]
                uv = {}
                for f in c.faces:
                    px, py, W, H = c.uv[f]
                    # Blockbench mirrors X on export, which swaps which side is east/west
                    name = {"east": "west", "west": "east"}.get(f, f)
                    if f in ("up", "down"):
                        uv[name] = {"uv": [(px + W) / S, (py + H) / S], "uv_size": [-W / S, -H / S]}
                    else:
                        uv[name] = {"uv": [px / S, py / S], "uv_size": [W / S, H / S]}
                cj["uv"] = uv
                cubes.append(cj)
            if cubes:
                j["cubes"] = cubes
            bones.append(j)
        return {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": "geometry." + self.name, "texture_width": AW / S, "texture_height": AH / S,
                            "visible_bounds_width": 6, "visible_bounds_height": 6, "visible_bounds_offset": [0, 2, 0]},
            "bones": bones}]}

    def anim(self, name, length, loop=True):
        a = Anim(name, length, loop)
        self.anims[name] = a
        return a

    def animation_json(self):
        return {"format_version": "1.8.0", "animations": {n: a.json() for n, a in self.anims.items()}}

    def write(self, assets):
        self.bake()
        for sub in ("geo/entity", "animations/entity", "textures/entity"):
            os.makedirs(os.path.join(assets, sub), exist_ok=True)
        with open(os.path.join(assets, "geo/entity", self.name + ".geo.json"), "w") as f:
            json.dump(self.geo(), f, separators=(",", ":"))
        with open(os.path.join(assets, "animations/entity", self.name + ".animation.json"), "w") as f:
            json.dump(self.animation_json(), f, separators=(",", ":"))
        self.tex.save(os.path.join(assets, "textures/entity", self.name + ".png"))
        self.gtex.save(os.path.join(assets, "textures/entity", self.name + "_glowmask.png"))

    # ---- preview
    def pose(self, anim=None, t=0.0):
        """World matrices for every bone at time t of an animation."""
        mats = {}
        for b in self.bones:
            P = mats[b.parent] if b.parent else np.eye(4)
            rot = list(b.rot or [0, 0, 0])
            pos, scl = [0, 0, 0], [1, 1, 1]
            if anim:
                r, p, s = anim.sample(b.name, t)
                rot = [rot[i] + r[i] for i in range(3)]
                pos, scl = p, s
            M = P @ T(pos) @ T(b.pivot) @ R(rot) @ Sc(scl) @ T([-v for v in b.pivot])
            mats[b.name] = M
        return mats

    def render(self, anim=None, t=0.0, size=360, yaw=145, pitch=18, extent=None):
        if not hasattr(self, "tex"):
            self.bake()
        mats = self.pose(anim, t)
        cam = R([pitch, 0, 0]) @ R([0, yaw, 0])
        quads = []
        tex = np.asarray(self.tex)
        for b in self.bones:
            for c in b.cubes:
                M = cam @ mats[b.name]
                if c.rot:
                    p = c.pivot or [c.origin[i] + c.size[i] / 2 for i in range(3)]
                    M = M @ T(p) @ R(c.rot) @ T([-v for v in p])
                x0, y0, z0 = [c.origin[i] - c.inflate for i in range(3)]
                x1, y1, z1 = [c.origin[i] + c.size[i] + c.inflate for i in range(3)]
                corners = {  # each face: 4 corners in texture order TL, TR, BR, BL as seen from outside
                    "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
                    "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
                    "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
                    "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
                    "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
                    "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
                }
                shade = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}
                for f in c.faces:
                    pts = [M @ np.array([*v, 1.0]) for v in corners[f]]
                    quads.append((sum(p[2] for p in pts) / 4, [(p[0], p[1]) for p in pts], c.uv[f], shade[f], c.size[["x", "y", "z"].index("x")] == 0 or 0 in c.size))
        if extent is None:
            xs = [p[0] for q in quads for p in q[1]]
            ys = [p[1] for q in quads for p in q[1]]
            extent = (min(xs), max(xs), min(ys), max(ys))
        x0, x1, y0, y1 = extent
        span = max(x1 - x0, y1 - y0) * 1.08
        cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
        k = size / span
        out = Image.new("RGBA", (size, size), (34, 30, 44, 255))
        for depth, pts, uv, sh, thin in sorted(quads, key=lambda q: q[0]):  # camera looks down -Z: far = small z
            sp = [((x - cx) * k + size / 2, size / 2 - (y - cy) * k) for x, y in pts]
            area = sum(sp[i][0] * sp[(i + 1) % 4][1] - sp[(i + 1) % 4][0] * sp[i][1] for i in range(4))
            if area < 0 and not thin:  # back face
                continue
            px, py, W, H = uv
            tile = Image.fromarray(tex[py:py + H, px:px + W])
            if sh < 1:
                arr = np.asarray(tile).astype(np.float32)
                arr[..., :3] *= sh
                tile = Image.fromarray(arr.astype(np.uint8), "RGBA")
            bx0, by0 = int(min(p[0] for p in sp)), int(min(p[1] for p in sp))
            bx1, by1 = int(max(p[0] for p in sp)) + 1, int(max(p[1] for p in sp)) + 1
            if bx1 - bx0 < 1 or by1 - by0 < 1:
                continue
            src = [(0, 0), (W, 0), (W, H), (0, H)]
            dst = [(x - bx0, y - by0) for x, y in sp]
            try:
                coeffs = homography(dst, src)
            except np.linalg.LinAlgError:
                continue
            warped = tile.transform((bx1 - bx0, by1 - by0), Image.PERSPECTIVE, coeffs, Image.NEAREST)
            mask = Image.new("L", warped.size, 0)
            ImageDraw.Draw(mask).polygon(dst, fill=255)
            wa = np.asarray(warped).copy()
            wa[..., 3] = np.minimum(wa[..., 3], np.asarray(mask))
            out.alpha_composite(Image.fromarray(wa, "RGBA"), (bx0, by0)) if bx0 >= 0 and by0 >= 0 else out.paste(Image.fromarray(wa, "RGBA"), (bx0, by0), Image.fromarray(wa[..., 3]))
        return out


def homography(dst, src):
    A, B = [], []
    for (x, y), (u, v) in zip(dst, src):
        A.append([x, y, 1, 0, 0, 0, -u * x, -u * y]); B.append(u)
        A.append([0, 0, 0, x, y, 1, -v * x, -v * y]); B.append(v)
    return np.linalg.solve(np.array(A, float), np.array(B, float)).tolist()


def T(v):
    m = np.eye(4)
    m[:3, 3] = v
    return m


def Sc(s):
    return np.diag([s[0], s[1], s[2], 1.0])


def R(rot):
    x, y, z = [math.radians(a) for a in rot]
    rx = np.array([[1, 0, 0, 0], [0, math.cos(x), -math.sin(x), 0], [0, math.sin(x), math.cos(x), 0], [0, 0, 0, 1]])
    ry = np.array([[math.cos(y), 0, math.sin(y), 0], [0, 1, 0, 0], [-math.sin(y), 0, math.cos(y), 0], [0, 0, 0, 1]])
    rz = np.array([[math.cos(z), -math.sin(z), 0, 0], [math.sin(z), math.cos(z), 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]])
    return rz @ ry @ rx


# --------------------------------------------------------------------------------------------- animation

class Anim:
    def __init__(self, name, length, loop):
        self.name, self.length, self.loop = name, length, loop
        self.ch = {}  # (bone, channel) -> {t: [x,y,z]}

    def key(self, bone, channel, frames):
        d = self.ch.setdefault((bone, channel), {})
        for t, v in frames.items():
            d[round(t, 4)] = list(v)
        return self

    def rot(self, bone, frames):
        return self.key(bone, "rotation", frames)

    def pos(self, bone, frames):
        return self.key(bone, "position", frames)

    def scale(self, bone, frames):
        return self.key(bone, "scale", frames)

    def wave(self, bone, channel="rotation", amp=(0, 0, 0), cycles=1, phase=0.0, offset=(0, 0, 0), steps=None, shape="sin"):
        """A looping oscillation sampled into keyframes. phase is in cycles (0..1)."""
        steps = steps or max(8, int(8 * cycles))
        d = {}
        for i in range(steps + 1):
            t = self.length * i / steps
            a = 2 * math.pi * (cycles * i / steps + phase)
            s = math.sin(a) if shape == "sin" else (abs(math.sin(a)) * 2 - 1)
            base = d.get(round(t, 4))
            d[round(t, 4)] = [offset[k] + amp[k] * s for k in range(3)]
        prev = self.ch.get((bone, channel))
        if prev:  # add onto an existing wave on the same channel
            for t in list(d):
                pv = self.sample_ch(prev, t)
                d[t] = [d[t][k] + pv[k] for k in range(3)]
        self.ch[(bone, channel)] = d
        return self

    @staticmethod
    def sample_ch(frames, t):
        ts = sorted(frames)
        if t <= ts[0]:
            return frames[ts[0]]
        for a, b in zip(ts, ts[1:]):
            if a <= t <= b:
                f = (t - a) / (b - a) if b > a else 0
                f = f * f * (3 - 2 * f)
                return [frames[a][k] + (frames[b][k] - frames[a][k]) * f for k in range(3)]
        return frames[ts[-1]]

    def sample(self, bone, t):
        out = []
        for ch, dflt in (("rotation", [0, 0, 0]), ("position", [0, 0, 0]), ("scale", [1, 1, 1])):
            fr = self.ch.get((bone, ch))
            out.append(self.sample_ch(fr, t) if fr else dflt)
        return out

    def json(self):
        bones = {}
        for (bone, ch), frames in self.ch.items():
            kf = {}
            for t in sorted(frames):
                v = frames[t]
                if ch == "rotation":
                    v = [-v[0], -v[1], v[2]]
                elif ch == "position":
                    v = [-v[0], v[1], v[2]]
                kf[f"{t:.4f}".rstrip("0").rstrip(".") if t else "0.0"] = {"post": [round(x, 3) for x in v], "lerp_mode": "catmullrom"} if len(frames) > 2 else [round(x, 3) for x in v]
            bones.setdefault(bone, {})[ch] = kf
        return {"loop": True if self.loop is True else ("hold_on_last_frame" if self.loop == "hold" else False), "animation_length": self.length, "bones": bones}
