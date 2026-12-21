"""Textures for the Prison Realm: the flesh walls of a cell, the eyes set into them, the cube itself and its gate.
Everything is drawn here from noise and shapes (no source art). Run: python3 prison_textures.py src/main/resources/assets/jjk"""
import json, math, os, sys
import numpy as np
from PIL import Image

ROOT = sys.argv[1]
rng = np.random.default_rng(1307)


def tile_noise(n, octaves=((2, 1.0), (4, 0.5), (8, 0.25)), seed=0):
    """Tileable value noise: sums of random periodic sinusoids."""
    r = np.random.default_rng(seed)
    y, x = np.mgrid[0:n, 0:n] / n
    out = np.zeros((n, n))
    for f, a in octaves:
        for _ in range(3):
            fx, fy = r.integers(-f, f + 1), r.integers(1, f + 1)
            out += a * np.sin(2 * np.pi * (fx * x + fy * y) + r.uniform(0, 2 * np.pi))
    out -= out.min()
    return out / out.max()


def lerp(a, b, t):
    a, b = np.array(a, float), np.array(b, float)
    return a + (b - a) * t[..., None]


def ramp(t, stops):
    """Colour ramp: stops = [(pos, (r,g,b)), ...]."""
    out = np.zeros(t.shape + (3,))
    for (p0, c0), (p1, c1) in zip(stops, stops[1:]):
        m = (t >= p0) & (t <= p1)
        k = np.clip((t - p0) / max(p1 - p0, 1e-6), 0, 1)
        out[m] = lerp(c0, c1, k)[m]
    out[t < stops[0][0]] = stops[0][1]
    out[t > stops[-1][0]] = stops[-1][1]
    return out


def save(rel, rgb, alpha=None):
    path = os.path.join(ROOT, "textures", rel + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    rgb = np.clip(rgb, 0, 255).astype(np.uint8)
    if alpha is None:
        Image.fromarray(rgb, "RGB").convert("RGBA").save(path)
    else:
        a = np.clip(alpha, 0, 255).astype(np.uint8)
        Image.fromarray(np.dstack([rgb, a]), "RGBA").save(path)


def anim(rel, frametime, interpolate=True):
    with open(os.path.join(ROOT, "textures", rel + ".png.mcmeta"), "w") as f:
        json.dump({"animation": {"frametime": frametime, "interpolate": interpolate}}, f)


FLESH = [(0.0, (70, 6, 18)), (0.35, (122, 22, 36)), (0.65, (168, 52, 62)), (0.85, (196, 92, 96)), (1.0, (214, 128, 124))]
DARK = [(0.0, (34, 2, 10)), (0.4, (66, 8, 20)), (0.75, (98, 20, 34)), (1.0, (130, 44, 54))]


def flesh_base(n, seed, stops):
    """Mottled flesh with darker creases where the noise folds."""
    a = tile_noise(n, seed=seed)
    b = tile_noise(n, ((3, 1.0), (6, 0.6)), seed=seed + 1)
    crease = 1 - np.clip(np.abs(b - 0.5) * 9, 0, 1)    # thin dark lines along a contour
    t = np.clip(a * 0.85 + 0.15 - crease * 0.35, 0, 1)
    return ramp(t, stops), crease


# ---------------------------------------------------------------- blocks (16x16)

n = 16
# living flesh: 8 frames that swell and darken, so the walls seem to breathe
frames = []
base, crease = flesh_base(n, 3, FLESH)
for i in range(8):
    k = 0.5 + 0.5 * math.sin(2 * math.pi * i / 8)
    f = base * (0.86 + 0.18 * k)
    f[..., 0] += 10 * k
    frames.append(f)
save("block/prison_flesh", np.concatenate(frames, axis=0))
anim("block/prison_flesh", 4)

dark, _ = flesh_base(n, 11, DARK)
save("block/prison_flesh_dark", dark)

# veins: flesh with a bright branching vessel through it, pulsing
vein_frames = []
vb, _ = flesh_base(n, 21, DARK)
mask = np.zeros((n, n))
pts = [(0, 6), (4, 7), (7, 5), (10, 8), (13, 7), (15, 9)]
branches = [[(7, 5), (8, 2), (9, 0)], [(10, 8), (9, 12), (11, 15)], [(4, 7), (2, 11), (3, 15)]]
def draw(path, w):
    for (x0, y0), (x1, y1) in zip(path, path[1:]):
        for s in np.linspace(0, 1, 24):
            x, y = x0 + (x1 - x0) * s, y0 + (y1 - y0) * s
            yy, xx = np.mgrid[0:n, 0:n]
            d = np.hypot(xx - x, yy - y)
            mask[:] = np.maximum(mask, np.clip(w - d, 0, 1))
draw(pts, 1.3)
for b in branches:
    draw(b, 0.9)
for i in range(4):
    k = 0.5 + 0.5 * math.sin(2 * math.pi * i / 4)
    glow = lerp((200, 40, 30), (255, 150, 90), mask * (0.6 + 0.4 * k))
    f = vb * (1 - mask[..., None]) + glow * mask[..., None]
    vein_frames.append(f)
save("block/prison_vein", np.concatenate(vein_frames, axis=0))
anim("block/prison_vein", 6)

# bone: pale, ridged like a rib
yy, xx = np.mgrid[0:n, 0:n]
ridge = 0.5 + 0.5 * np.sin(yy / n * 2 * np.pi * 3 + tile_noise(n, seed=31) * 2.5)
bone = ramp(np.clip(ridge * 0.7 + tile_noise(n, ((4, 1.0), (8, 0.6)), seed=33) * 0.3, 0, 1),
            [(0, (150, 128, 100)), (0.5, (212, 196, 164)), (1, (238, 228, 204))])
save("block/prison_bone", bone)

# pustule: a swollen glowing sac on flesh
pb, _ = flesh_base(n, 41, FLESH)
pus_frames = []
d = np.hypot(xx - 7.5, yy - 8)
for i in range(4):
    k = 0.5 + 0.5 * math.sin(2 * math.pi * i / 4)
    r = 5.6 + 0.5 * k
    sac = np.clip(1 - d / r, 0, 1)
    col = ramp(sac, [(0, (150, 60, 30)), (0.4, (230, 140, 50)), (0.8, (255, 220, 120)), (1, (255, 250, 200))])
    m = (d < r)[..., None]
    rim = (np.abs(d - r) < 0.8)[..., None]
    f = np.where(m, col, pb)
    f = np.where(rim, pb * 0.55, f)
    pus_frames.append(f)
save("block/prison_pustule", np.concatenate(pus_frames, axis=0))
anim("block/prison_pustule", 8)

# eye (front): bloodshot sclera in a lid of flesh. The iris is drawn in-game so it can track you.
eb, _ = flesh_base(n, 51, DARK)
cx, cy = 7.5, 7.5
ell = np.hypot((xx - cx) / 6.6, (yy - cy) / 4.8)
sclera = ramp(np.clip(ell, 0, 1), [(0, (246, 238, 226)), (0.7, (226, 204, 190)), (1, (180, 120, 112))])
vr = np.random.default_rng(5)
vmask = np.zeros((n, n))
for _ in range(6):   # thin red vessels creeping in from the edge
    a0 = vr.uniform(0, 2 * np.pi)
    x, y = cx + math.cos(a0) * 6, cy + math.sin(a0) * 4.4
    for s in range(3):
        x += (cx - x) * 0.18 + vr.uniform(-0.8, 0.8)
        y += (cy - y) * 0.18 + vr.uniform(-0.8, 0.8)
        ix, iy = int(round(x)), int(round(y))
        if 0 <= ix < n and 0 <= iy < n:
            vmask[iy, ix] = 1
sclera = sclera * (1 - vmask[..., None] * 0.45) + np.array([180, 40, 44]) * vmask[..., None] * 0.45
lid = (ell >= 1) & (ell < 1.25)
eye = np.where((ell < 1)[..., None], sclera, eb)
eye = np.where(lid[..., None], eb * 0.5, eye)
save("block/prison_eye", eye)

# ---------------------------------------------------------------- the cube (item, 16x16 faces)

def cube_face(seed, eye_state=None, cracks=0):
    """A panel of hardened, leathery flesh with bone stitching round the edge; the front carries one eye."""
    f, _ = flesh_base(n, seed, [(0, (44, 26, 30)), (0.5, (82, 50, 54)), (1, (120, 84, 82))])
    edge = (xx == 0) | (yy == 0) | (xx == n - 1) | (yy == n - 1)
    stitch = edge & (((xx + yy) % 3) == 0)
    f = np.where(edge[..., None], f * 0.55, f)
    f = np.where(stitch[..., None], np.array([210, 196, 170]), f)
    if eye_state is not None:
        e2 = np.hypot((xx - 7.5) / 4.6, (yy - 7.5) / 2.7)
        if eye_state == "open":
            iris = np.hypot(xx - 7.5, yy - 7.5)
            col = np.where((iris < 2.2)[..., None], np.array([30, 6, 10]), np.array([236, 226, 214]))
            col = np.where(((iris >= 2.2) & (iris < 2.8))[..., None], np.array([140, 20, 30]), col)
            f = np.where((e2 < 1)[..., None], col, f)
            f = np.where(((e2 >= 1) & (e2 < 1.3))[..., None], np.array([20, 10, 12]), f)
        else:   # shut: a seam with lashes of stitching
            seam = (np.abs(yy - 7.5) < 0.6) & (np.abs(xx - 7.5) < 4.6)
            f = np.where(seam[..., None], np.array([16, 8, 10]), f)
            f = np.where(((np.abs(yy - 8.5) < 0.6) & (np.abs(xx - 7.5) < 4) & (xx % 2 == 0))[..., None], np.array([200, 186, 160]), f)
    cr = np.random.default_rng(seed * 7 + 3)
    for c in range(cracks):   # glowing red fractures, more with every phase they've won
        x, y = cr.uniform(2, 13), 0.0 if c % 2 == 0 else 15.0
        for s in range(9):
            ix, iy = int(round(x)), int(round(y))
            if 0 <= ix < n and 0 <= iy < n:
                f[iy, ix] = [255, 70, 50]
                if ix + 1 < n: f[iy, ix + 1] = f[iy, ix + 1] * 0.4 + np.array([160, 20, 20]) * 0.6
            x += cr.uniform(-1.3, 1.3)
            y += 1.4 if c % 2 == 0 else -1.4
    return f


for state in ("closed", "open"):
    for k in range(4):
        if state == "closed" and k > 0:
            continue
        suffix = "" if k == 0 else f"_c{k}"
        save(f"item/prison_cube_{state}{suffix}", cube_face(61, state, k))
        save(f"item/prison_cube_side{suffix if state == 'open' else ''}", cube_face(62, None, k))

# ---------------------------------------------------------------- in-world effects (gate, cell irises)

m = 32
y2, x2 = np.mgrid[0:m, 0:m]
dd = np.hypot(x2 - 15.5, y2 - 15.5)
# a whole eyeball for the gate ring: sclera with iris and pupil; alpha outside the ball
gi = ramp(np.clip(dd / 15.5, 0, 1), [(0, (250, 244, 236)), (0.75, (232, 214, 200)), (1, (176, 110, 104))])
gi = np.where((dd < 7)[..., None], ramp(np.clip(dd / 7, 0, 1), [(0, (20, 0, 4)), (0.45, (20, 0, 4)), (0.5, (120, 10, 24)), (1, (190, 40, 50))]), gi)
save("fx/gate_eye", gi, np.where(dd < 15.5, 255, 0))
# iris alone (drawn over the eye blocks so it can follow the prisoner)
ir = ramp(np.clip(dd / 15.5, 0, 1), [(0, (12, 0, 2)), (0.42, (12, 0, 2)), (0.48, (110, 8, 22)), (0.85, (176, 34, 46)), (1, (90, 10, 20))])
ring = (np.sin(np.arctan2(y2 - 15.5, x2 - 15.5) * 14) * 0.5 + 0.5) * ((dd > 7.5) & (dd < 14))
ir = ir * (1 - 0.25 * ring[..., None])
save("fx/iris", ir, np.where(dd < 15.5, 255, 0))
# eyelid flesh (for the gate eyes blinking)
lidc, _ = flesh_base(m, 71, FLESH)
seam = np.abs(y2 - 15.5) < 1.0          # where the two lids meet
lidc = np.where(seam[..., None], np.array([30, 4, 8]), lidc)
lidc = lidc * (0.7 + 0.3 * np.clip(1 - dd / 15.5, 0, 1))[..., None]   # rounded: darker toward the rim
save("fx/lid", lidc, np.where(dd < 15.5, 255, 0))
print("prison textures written")
