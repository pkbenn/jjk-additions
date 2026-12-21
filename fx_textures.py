"""Tileable textures for the energy spheres. RGB is white; the pattern lives in the alpha channel,
so the same texture works for glowing (additive) and solid (transparent) layers and is tinted by vertex color."""
import math, random, sys
from PIL import Image
out = sys.argv[1]
N = 128
random.seed(7)

def tile_noise(freqs):
    waves = [(random.randint(1, f), random.randint(-f, f), random.random() * 6.283, 1.0 / f) for f in freqs for _ in range(3)]
    return lambda u, v: sum(a * math.sin(6.283 * (fx * u + fy * v) + ph) for fx, fy, ph, a in waves)

def save(name, vals, lo_alpha=0.0, gamma=1.0):
    lo, hi = min(vals), max(vals)
    img = Image.new("RGBA", (N, N))
    px = img.load()
    for i, val in enumerate(vals):
        t = ((val - lo) / (hi - lo)) ** gamma
        a = lo_alpha + (1 - lo_alpha) * t
        px[i % N, i // N] = (255, 255, 255, int(255 * a))
    img.save(f"{out}/{name}.png")

warp = tile_noise([2, 3, 4])
swirl = []
for y in range(N):
    for x in range(N):
        u, v = x / N, y / N
        w = warp(u, v)
        s = math.sin(6.283 * (3 * u + 1 * v) + 1.6 * w)
        s2 = math.sin(6.283 * (5 * u - 2 * v) + 2.2 * w)
        swirl.append(max(0, s) ** 3 * 0.75 + max(0, s2) ** 6 * 0.6)
save("swirl", swirl)                      # streaks on nothing

cloud = tile_noise([1, 2])
cl = [cloud(x / N, y / N) for y in range(N) for x in range(N)]
save("cloud", cl, gamma=1.8)              # wispy haze
save("body", cl, lo_alpha=0.55, gamma=1.0)  # mostly solid surface with mottling

Image.new("RGBA", (16, 16), (255, 255, 255, 255)).save(f"{out}/white.png")
print("ok")
