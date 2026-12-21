"""Paints the curse textures (original designs) to match the cube layouts in client/curse/*Model.java.
Each model lists its cubes as (texU, texV, w, h, d); faces use Minecraft's box-UV layout."""
import random, sys
from PIL import Image

OUT = sys.argv[1] if len(sys.argv) > 1 else "."
random.seed(13)

def faces(u, v, w, h, d):
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "west": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "east": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}

def clamp(c):
    return tuple(max(0, min(255, int(x))) for x in c)

def shade(c, k):
    return clamp((c[0] * k, c[1] * k, c[2] * k))

def paint_cube(img, cube, color, noise=14, spots=None):
    px = img.load()
    for name, (x0, y0, w, h) in faces(*cube).items():
        k = {"top": 1.12, "bottom": 0.7, "front": 1.0, "back": 0.85, "west": 0.92, "east": 0.92}[name]
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                g = 1.0 - 0.25 * ((y - y0) / max(1, h - 1)) if name not in ("top", "bottom") else 1.0
                n = random.randint(-noise, noise)
                c = shade(color, k * g)
                c = clamp((c[0] + n, c[1] + n, c[2] + n))
                if spots and random.random() < spots[0]:
                    c = shade(spots[1], k)
                edge = x in (x0, x0 + w - 1) or y in (y0, y0 + h - 1)
                if edge and w > 2 and h > 2:
                    c = shade(c, 0.78)
                px[x, y] = c + (255,)

def rect(img, x, y, w, h, c):
    px = img.load()
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            px[xx, yy] = clamp(c) + (255,)

def eye(img, glow, x, y, size, iris, pupil=(10, 0, 0)):
    """size 1: single bright pixel; 2: 2x2 eye with dark pupil."""
    if size == 1:
        rect(img, x, y, 1, 1, iris)
        rect(glow, x, y, 1, 1, iris)
    else:
        rect(img, x, y, size, size, (235, 225, 200))
        rect(img, x + size // 2 - (1 if size > 2 else 0), y + size // 2 - (1 if size > 2 else 0), max(1, size // 2), max(1, size // 2), iris)
        rect(glow, x, y, size, size, shade(iris, 0.6))
        rect(glow, x + size // 2 - (1 if size > 2 else 0), y + size // 2 - (1 if size > 2 else 0), max(1, size // 2), max(1, size // 2), iris)

def mouth(img, x, y, w, h, teeth=(230, 225, 205)):
    rect(img, x, y, w, h, (25, 5, 10))
    if h > 2:
        rect(img, x + 1, y + 1, w - 2, h - 2, (70, 10, 20))
    for xx in range(x, x + w, 2):  # jagged teeth top and bottom
        rect(img, xx, y, 1, 1, teeth)
        if h > 1:
            rect(img, min(x + w - 1, xx + 1), y + h - 1, 1, 1, teeth)

def new(w, h):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0)), Image.new("RGBA", (w, h), (0, 0, 0, 0))

def save(name, img, glow):
    img.save(f"{OUT}/{name}.png")
    glow.save(f"{OUT}/{name}_glow.png")

# ---------------------------------------------------------------- Fly Head (64x32)
img, glow = new(64, 32)
skin = (112, 118, 82)
head = (0, 0, 8, 8, 8)
paint_cube(img, head, skin, spots=(0.08, (90, 60, 70)))
f = faces(*head)["front"]
eye(img, glow, f[0] + 2, f[1] + 1, 4, (220, 30, 30))          # one big bloodshot eye
mouth(img, f[0] + 1, f[1] + 5, 6, 3)
# wings: translucent with veins (top+bottom faces of the 0-thick boxes)
for (u, v) in [(32, 0), (32, 8)]:
    for name, (x0, y0, w, h) in faces(u, v, 10, 0, 6).items():
        if h == 0 or w == 0:
            continue
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                vein = (x - x0) % 3 == 0 or y == y0
                img.load()[x, y] = (60, 50, 40, 230) if vein else (170, 180, 160, 120)
paint_cube(img, (0, 16, 1, 4, 1), (50, 40, 35), noise=6)
save("fly_head", img, glow)

# ---------------------------------------------------------------- Lurker (64x64)
img, glow = new(64, 64)
skin = (78, 66, 96)
spots = (0.06, (110, 60, 80))
head, body = (0, 0, 8, 8, 8), (16, 16, 8, 12, 4)
for c in [head, body, (40, 16, 3, 18, 3), (52, 16, 3, 18, 3), (0, 40, 2, 11, 2), (8, 40, 2, 11, 2), (16, 40, 4, 10, 4), (32, 40, 4, 10, 4)]:
    paint_cube(img, c, skin, spots=spots)
f = faces(*head)["front"]
for (ex, ey) in [(1, 1), (5, 1), (3, 2), (0, 3), (6, 3), (2, 0)]:
    eye(img, glow, f[0] + ex, f[1] + ey, 1, (240, 200, 40))
mouth(img, f[0] + 1, f[1] + 5, 6, 2)
b = faces(*body)["front"]
for (ex, ey) in [(2, 2), (5, 4), (3, 7)]:
    eye(img, glow, b[0] + ex, b[1] + ey, 2, (240, 200, 40))
save("lurker", img, glow)

# ---------------------------------------------------------------- Glutton (128x64)
img, glow = new(128, 64)
skin = (128, 92, 104)
body = (0, 0, 20, 16, 18)
for c in [body, (0, 34, 18, 3, 10), (76, 0, 6, 4, 6), (100, 0, 6, 4, 6), (76, 10, 3, 9, 3), (88, 10, 3, 9, 3)]:
    paint_cube(img, c, skin, spots=(0.05, (150, 70, 90)))
f = faces(*body)["front"]
mouth(img, f[0] + 1, f[1] + 5, 18, 11)                 # most of the front is mouth
for i in range(3):                                      # tongue
    rect(img, f[0] + 7 + i * 2, f[1] + 12, 2, 2, (190, 60, 90))
t = faces(*body)["top"]
for (ex, ey) in [(4, 3), (13, 4), (8, 8), (15, 12), (3, 13)]:
    eye(img, glow, t[0] + ex, t[1] + ey, 2, (120, 255, 120))
for (ex, ey) in [(4, 1), (14, 1)]:
    eye(img, glow, f[0] + ex, f[1] + ey, 2, (120, 255, 120))
jf = faces(0, 34, 18, 3, 10)["front"]
mouth(img, jf[0], jf[1], 18, 3)
save("glutton", img, glow)

# ---------------------------------------------------------------- Kuchisake-onna (64x64)
img, glow = new(64, 64)
skin, coat, hair = (226, 210, 196), (150, 24, 30), (16, 14, 18)
head, hairc, body = (0, 0, 8, 8, 8), (32, 0, 9, 17, 4), (0, 16, 8, 14, 4)
paint_cube(img, head, skin, noise=6)
paint_cube(img, hairc, hair, noise=8)
paint_cube(img, body, coat, noise=10)
for c in [(24, 22, 3, 13, 3), (36, 22, 3, 13, 3)]:
    paint_cube(img, c, coat, noise=10)
for c in [(0, 34, 3, 13, 3), (12, 34, 3, 13, 3)]:
    paint_cube(img, c, (40, 30, 34), noise=6)
for c in [(24, 38, 1, 1, 10), (24, 50, 1, 1, 10)]:
    paint_cube(img, c, (170, 175, 185), noise=10)
f = faces(*head)["front"]
rect(img, f[0], f[1], 8, 2, hair)                      # fringe
rect(img, f[0], f[1] + 2, 1, 4, hair); rect(img, f[0] + 7, f[1] + 2, 1, 4, hair)
eye(img, glow, f[0] + 2, f[1] + 3, 1, (200, 20, 20)); eye(img, glow, f[0] + 5, f[1] + 3, 1, (200, 20, 20))
rect(img, f[0] + 1, f[1] + 5, 6, 3, (240, 240, 236))   # surgical mask
rect(img, f[0] + 1, f[1] + 6, 6, 1, (215, 215, 210))
for side in ["west", "east", "top", "back"]:
    x0, y0, w, h = faces(*head)[side]
    rect(img, x0, y0, w, h if side == "top" else max(1, h - 3), hair)
save("kuchisake_onna", img, glow)

# ---------------------------------------------------------------- Finger Bearer (128x128)
img, glow = new(128, 128)
skin = (38, 32, 46)
spots = (0.07, (70, 30, 50))
body, head = (0, 0, 20, 16, 12), (64, 0, 10, 8, 10)
for c in [body, head, (0, 28, 5, 28, 5), (20, 28, 5, 28, 5), (40, 28, 6, 14, 6), (64, 28, 6, 14, 6)]:
    paint_cube(img, c, skin, spots=spots)
f = faces(*head)["front"]
for (ex, ey) in [(1, 1), (4, 0), (7, 1), (2, 3), (6, 3), (0, 5), (9, 4), (4, 4)]:
    eye(img, glow, f[0] + ex, f[1] + ey, 1, (230, 30, 60))
mouth(img, f[0] + 2, f[1] + 6, 6, 2)
b = faces(*body)["front"]
for i in range(5):                                      # exposed ribs
    rect(img, b[0] + 3, b[1] + 2 + i * 2, 14, 1, (95, 80, 90))
rect(img, b[0] + 9, b[1] + 1, 2, 11, (95, 80, 90))
paint_cube(img, (104, 0, 2, 6, 2), (150, 40, 50), noise=8)   # the finger
for name, (x0, y0, w, h) in faces(104, 0, 2, 6, 2).items():
    rect(glow, x0, y0, w, h, (200, 40, 60))
save("finger_bearer", img, glow)
print("textures written to", OUT)
