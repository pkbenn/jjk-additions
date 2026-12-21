"""Ground mark textures (radial, transparent edges): scorch, frost, crack, blood.  -> assets/jjk/textures/fx/mark_*.png"""
import math, os, random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
OUT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk/textures/fx")
N = 128
yy, xx = np.mgrid[0:N, 0:N]
cx = cy = (N - 1) / 2
R = np.hypot(xx - cx, yy - cy) / (N / 2)
ANG = np.arctan2(yy - cy, xx - cx)

def noise(scale, seed):
    rng = np.random.default_rng(seed)
    small = rng.random((N // scale + 2, N // scale + 2))
    img = Image.fromarray((small * 255).astype(np.uint8)).resize((N, N), Image.BICUBIC)
    return np.asarray(img) / 255.0

def ragged_edge(seed, base=0.82, amp=0.14):
    rng = np.random.default_rng(seed)
    k = rng.random(12) * 6.28
    wob = sum(np.sin(ANG * (i + 3) + k[i]) / (i + 2) for i in range(8))
    return base + amp * wob / 1.6

def save(name, rgb, a):
    a = np.clip(a, 0, 1)
    img = np.dstack([np.clip(rgb, 0, 255), a * 255]).astype(np.uint8)
    Image.fromarray(img, "RGBA").save(os.path.join(OUT, f"mark_{name}.png"))

# scorch: black char in the middle, browned and sooty toward a ragged edge, embers speckled in
edge = ragged_edge(1)
n1, n2 = noise(8, 2), noise(3, 3)
inside = np.clip((edge - R) / 0.25, 0, 1)
a = inside * (0.8 + 0.2 * n1) * np.clip(1.2 - R * 0.5, 0, 1)
char = np.clip(1 - R / edge, 0, 1)
rgb = np.dstack([18 + 50 * (1 - char) * n2, 14 + 34 * (1 - char) * n2, 12 + 24 * (1 - char) * n2])
emb = (np.random.default_rng(4).random((N, N)) > 0.992) & (R < 0.6)
rgb[emb] = [255, 120, 30]; a[emb] = 1
save("scorch", rgb, a)

# frost: pale crystalline streaks radiating out, a white rime in the middle
edge = ragged_edge(5, 0.86, 0.1)
streak = np.abs(np.sin(ANG * 23 + noise(6, 6) * 3)) ** 6 + np.abs(np.sin(ANG * 37 + 1.3)) ** 10
inside = np.clip((edge - R) / 0.2, 0, 1)
a = inside * np.clip(0.75 * streak + 0.25 * (1 - R) ** 2 + 0.15 * noise(4, 7) - 0.05, 0, 0.9)
rgb = np.dstack([215 + 30 * streak, 235 + 15 * streak, 255 + 0 * R])
save("frost", rgb, a)

# crack: dark jagged fissures radiating from a crushed centre
img = Image.new("L", (N, N), 0)
d = ImageDraw.Draw(img)
rng = random.Random(9)
for i in range(11):
    ang = i * 6.283 / 11 + rng.uniform(-0.25, 0.25)
    x, y, w = cx, cy, 5
    length = rng.uniform(0.55, 0.95) * N / 2
    steps = 9
    for s in range(steps):
        ang += rng.uniform(-0.35, 0.35)
        nx, ny = x + math.cos(ang) * length / steps, y + math.sin(ang) * length / steps
        d.line([(x, y), (nx, ny)], fill=255, width=max(1, int(w)))
        if rng.random() < 0.3:
            b = ang + rng.choice((-1, 1)) * rng.uniform(0.5, 1.0)
            d.line([(nx, ny), (nx + math.cos(b) * 10, ny + math.sin(b) * 10)], fill=255, width=1)
        x, y, w = nx, ny, w * 0.8
d.ellipse((cx - 9, cy - 9, cx + 9, cy + 9), fill=255)
cr = np.asarray(img) / 255.0
shadow = np.asarray(img.filter(ImageFilter.GaussianBlur(3))) / 255.0
a = np.clip(cr * 0.95 + shadow * 0.45 + np.clip(0.35 - R, 0, 1) * 0.6 * noise(5, 10), 0, 1)
rgb = np.dstack([25 + 30 * (1 - cr), 20 + 26 * (1 - cr), 18 + 22 * (1 - cr)])
save("crack", rgb, a)

# blood: a dark splash with droplets thrown outward
img = Image.new("L", (N, N), 0)
d = ImageDraw.Draw(img)
rng = random.Random(12)
for i in range(18):
    ang, r = rng.uniform(0, 6.283), rng.uniform(4, 22)
    x, y = cx + math.cos(ang) * r * 0.6, cy + math.sin(ang) * r * 0.6
    d.ellipse((x - r, y - r * 0.8, x + r, y + r * 0.8), fill=255)
for i in range(40):
    ang, dist, r = rng.uniform(0, 6.283), rng.uniform(26, 58), rng.uniform(1.5, 4.5)
    x, y = cx + math.cos(ang) * dist, cy + math.sin(ang) * dist
    d.ellipse((x - r, y - r, x + r, y + r), fill=255)
m = np.asarray(img.filter(ImageFilter.GaussianBlur(1))) / 255.0
a = np.clip(m * 1.2, 0, 0.95)
n = noise(4, 13)
rgb = np.dstack([80 + 35 * n, 6 + 8 * n, 10 + 8 * n])
save("blood", rgb, a)
prev = Image.new("RGBA", (N * 4 + 30, N + 10), (90, 120, 60, 255))
for i, k in enumerate(("scorch", "frost", "crack", "blood")):
    im = Image.open(os.path.join(OUT, f"mark_{k}.png"))
    prev.alpha_composite(im, (5 + i * (N + 6), 5))
prev.save("/tmp/marks.png")
print("ok")
