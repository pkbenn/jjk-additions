"""Cursed armour textures: the four sets' armour layers (128x64, twice vanilla resolution) and 16x16 item icons.
Original designs: Chitin (segmented insect plates), Sinew (wrapped red fibre), Ossuary (bone plates, ribs, a skull
helm), Calamity (black shell split by burning violet cracks, an eye on the chest).   python3 curses/armor.py"""
import os
import numpy as np
from PIL import Image
from curselib import Mat, PATTERNS, smooth_noise

ASSETS = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk")
S = 2  # texture scale over vanilla's 64x32

# ---- vanilla humanoid armour UV boxes (x, y, w, h, d) at 64x32
HEAD = (0, 0, 8, 8, 8)
BODY = (16, 16, 8, 12, 4)
ARM = (40, 16, 4, 12, 4)
LEG = (0, 16, 4, 12, 4)


def faces(box):
    """Face rectangles of a box in the UV layout: name -> (x, y, w, h) in 64x32 pixels."""
    x, y, w, h, d = box
    return {"up": (x + d, y, w, d), "down": (x + d + w, y, w, d),
            "east": (x, y + d, d, h), "north": (x + d, y + d, w, h),
            "west": (x + d + w, y + d, d, h), "south": (x + d + w + d, y + d, w, h)}


SETS = {
    "chitin": dict(
        mat=Mat((58, 62, 46), (92, 98, 64), noise=0.12, patterns=[("bands", {"period": 5, "dark": 0.55}), ("speckle", {"amount": 0.15})], edge=0.3, grad=0.2),
        trim=(150, 156, 96), accent=(120, 70, 150)),
    "sinew": dict(
        mat=Mat((128, 40, 40), (176, 82, 70), noise=0.1, patterns=[("fibers", {"amount": 0.35}), ("bands", {"period": 6, "width": 2, "dark": 0.45})], edge=0.25, grad=0.18),
        trim=(214, 196, 160), accent=(60, 18, 22)),
    "ossuary": dict(
        mat=Mat((214, 204, 176), (170, 156, 124), noise=0.08, patterns=[("mottle", {"amount": 0.35}), ("speckle", {"amount": 0.1})], edge=0.35, grad=0.2),
        trim=(96, 84, 70), accent=(30, 24, 26)),
    "calamity": dict(
        mat=Mat((28, 22, 34), (60, 40, 70), noise=0.1, patterns=[("mottle", {"amount": 0.4}), ("cracks", {"count": 2, "color": (170, 40, 220), "core": (255, 170, 255)})], edge=0.3, grad=0.15),
        trim=(110, 30, 150), accent=(255, 120, 230)),
}


def paint_box(img, box, mat, rng, deco=None, rows=None):
    """Paint every face of a box (optionally only the rows [y0, y1) of the side faces, for boots and leggings)."""
    for face, (fx, fy, fw, fh) in faces(box).items():
        if rows and face not in ("up", "down"):
            y0, y1 = rows
            fy2, fh2 = fy + y0, y1 - y0
        else:
            fy2, fh2 = fy, fh
        W, H = fw * S, fh2 * S
        rgb, alpha, _ = mat.paint(face, W, H, rng)
        if deco:
            deco(face, rgb, W, H, rng)
        tile = np.dstack([np.clip(rgb, 0, 255).astype(np.uint8), alpha])
        img[fy2 * S:fy2 * S + H, fx * S:fx * S + W] = tile


def line(rgb, x0, y0, x1, y1, col, w=1):
    n = int(max(abs(x1 - x0), abs(y1 - y0)) * 2) + 1
    H, W = rgb.shape[:2]
    for t in np.linspace(0, 1, n):
        x, y = int(round(x0 + (x1 - x0) * t)), int(round(y0 + (y1 - y0) * t))
        for dx in range(w):
            for dy in range(w):
                if 0 <= x + dx < W and 0 <= y + dy < H:
                    rgb[y + dy, x + dx] = col


def rect(rgb, x0, y0, x1, y1, col):
    H, W = rgb.shape[:2]
    rgb[max(0, y0):min(H, y1), max(0, x0):min(W, x1)] = col


def disc(rgb, cx, cy, r, col):
    H, W = rgb.shape[:2]
    yy, xx = np.mgrid[0:H, 0:W]
    rgb[(xx - cx + 0.5) ** 2 + (yy - cy + 0.5) ** 2 <= r * r] = col


# ---- per-set decorations of the front faces ("north" is the front in the armour layout)
def deco_for(name, part):
    s = SETS[name]
    trim, acc = np.array(s["trim"], np.float32), np.array(s["accent"], np.float32)

    def chitin(face, rgb, W, H, rng):
        if face in ("north", "south", "east", "west"):
            for y in range(3, H, 5):  # segment rims
                rgb[y, :] = rgb[y, :] * 0.4 + trim * 0.6
            if part == "head" and face == "north":   # a split visor with two violet slits
                rect(rgb, 2, 6, W - 2, 8, (20, 18, 16))
                rect(rgb, 3, 6, 6, 7, acc); rect(rgb, W - 6, 6, W - 3, 7, acc)
                line(rgb, W // 2, 0, W // 2, H - 1, (30, 32, 24))
            if part == "body" and face == "north":
                line(rgb, W // 2, 0, W // 2, H - 1, (30, 32, 24), 2)
                for y in range(4, H - 2, 6):
                    line(rgb, 2, y, W // 2 - 2, y + 3, trim); line(rgb, W - 3, y, W // 2 + 1, y + 3, trim)

    def sinew(face, rgb, W, H, rng):
        if face in ("north", "south", "east", "west"):
            for y in range(int(rng.integers(0, 4)), H, 7):  # pale bindings wound round
                rect(rgb, 0, y, W, y + 2, trim * (0.85 + 0.15 * rng.random()))
                rgb[min(H - 1, y + 2), :] *= 0.6
            if part == "head" and face == "north":
                rect(rgb, 2, 6, W - 2, 9, (40, 12, 14))      # a wrapped face with one slit
                rect(rgb, 3, 7, W - 3, 8, (230, 70, 60))
            if part == "body" and face == "north":           # crossed straps over the chest
                line(rgb, 1, 1, W - 2, H - 2, trim, 2); line(rgb, W - 2, 1, 1, H - 2, trim, 2)
                disc(rgb, W / 2, H / 2, 2.5, acc)

    def ossuary(face, rgb, W, H, rng):
        gap = np.array((40, 32, 30), np.float32)
        if part == "head" and face == "north":   # a skull: brow, sockets, nose, a row of teeth
            disc(rgb, W * 0.3, H * 0.45, 2.6, gap); disc(rgb, W * 0.7, H * 0.45, 2.6, gap)
            disc(rgb, W * 0.3, H * 0.45, 0.8, (200, 40, 40)); disc(rgb, W * 0.7, H * 0.45, 0.8, (200, 40, 40))
            rect(rgb, W // 2 - 1, int(H * 0.6), W // 2 + 1, int(H * 0.7), gap)
            for x in range(3, W - 3, 2):
                rect(rgb, x, int(H * 0.8), x + 1, int(H * 0.92), gap)
        if part == "body" and face in ("north", "south"):   # ribs either side of a spine
            rect(rgb, W // 2 - 1, 0, W // 2 + 1, H, rgb[2, W // 2] * 0.85)
            for y in range(3, H - 3, 4):
                line(rgb, W // 2 - 2, y, 1, y + 2, gap)
                line(rgb, W // 2 + 1, y, W - 2, y + 2, gap)
        if part in ("arm", "leg", "boot") and face in ("north", "south", "east", "west"):
            for y in range(2, H, 6):   # joint plates
                rgb[y, :] = gap

    def calamity(face, rgb, W, H, rng):
        hot, core = np.array((170, 40, 220), np.float32), np.array((255, 170, 255), np.float32)
        if face in ("north", "south", "east", "west"):
            rect(rgb, 0, 0, W, 1, trim); rect(rgb, 0, H - 1, W, H, trim)
        if part == "head" and face == "north":   # a crowned visor, two burning eyes
            for x in range(1, W, 3):
                rect(rgb, x, 0, x + 1, 2, (80, 20, 110))
            rect(rgb, 2, 6, W - 2, 9, (8, 4, 12))
            disc(rgb, W * 0.3, 7.5, 1.4, core); disc(rgb, W * 0.7, 7.5, 1.4, core)
        if part == "body" and face == "north":   # one great eye on the chest, cracks running from it
            cx, cy = W / 2, H * 0.4
            for a in np.linspace(0, 2 * np.pi, 7)[:-1]:
                line(rgb, cx, cy, cx + np.cos(a) * W * 0.6, cy + np.sin(a) * H * 0.5, hot)
            disc(rgb, cx, cy, 4.2, (10, 4, 14)); disc(rgb, cx, cy, 3.2, hot); disc(rgb, cx, cy, 1.6, core)
            rect(rgb, int(cx) - 0, int(cy) - 3, int(cx) + 1, int(cy) + 3, (10, 4, 14))
        if part in ("arm", "leg", "boot") and face == "north":
            line(rgb, W / 2, 0, W / 2 + 1, H - 1, hot)

    return {"chitin": chitin, "sinew": sinew, "ossuary": ossuary, "calamity": calamity}[name]


def armour_layers(name, seed):
    rng = np.random.default_rng(seed)
    mat = SETS[name]["mat"]
    l1 = np.zeros((32 * S, 64 * S, 4), np.uint8)
    paint_box(l1, HEAD, mat, rng, deco_for(name, "head"))
    paint_box(l1, BODY, mat, rng, deco_for(name, "body"))
    paint_box(l1, ARM, mat, rng, deco_for(name, "arm"))
    paint_box(l1, LEG, mat, rng, deco_for(name, "boot"), rows=(8, 12))   # boots: the bottom third of the leg box
    l2 = np.zeros((32 * S, 64 * S, 4), np.uint8)
    paint_box(l2, BODY, mat, rng, deco_for(name, "waist"), rows=(7, 12))  # leggings: the waist band...
    paint_box(l2, LEG, mat, rng, deco_for(name, "leg"), rows=(0, 9))     # ...and the legs to the shin
    out = os.path.join(ASSETS, "textures/models/armor")
    os.makedirs(out, exist_ok=True)
    Image.fromarray(l1, "RGBA").save(os.path.join(out, f"{name}_layer_1.png"))
    Image.fromarray(l2, "RGBA").save(os.path.join(out, f"{name}_layer_2.png"))


# ---- 16x16 icons: silhouettes (# fill, + highlight, o outline-dark, * accent), shaded with the set's material
ICONS = {
    "helmet": [
        "................",
        "................",
        "....oooooooo....",
        "...o++++####o...",
        "..o+########o...",
        "..o#########o...",
        "..o##*oooo*#o...",
        "..o##o....o#o...",
        "..o##o....o#o...",
        "..ooo......ooo..",
        "................", "................", "................", "................", "................", "................"],
    "chestplate": [
        "................",
        "..oooo....oooo..",
        ".o+##o....o##+o.",
        ".o###oooooo###o.",
        ".o#####**#####o.",
        ".o####*##*####o.",
        ".oo###*##*###oo.",
        "..o####**####o..",
        "..o##########o..",
        "..o##########o..",
        "..o##########o..",
        "..o##########o..",
        "..oooooooooooo..",
        "................", "................", "................"],
    "leggings": [
        "................",
        "...oooooooooo...",
        "...o+*****##o...",
        "...o########o...",
        "...o###oo###o...",
        "...o###oo###o...",
        "...o##o..o##o...",
        "...o##o..o##o...",
        "...o##o..o##o...",
        "...o##o..o##o...",
        "...o##o..o##o...",
        "...o##o..o##o...",
        "...oooo..oooo...",
        "................", "................", "................"],
    "boots": [
        "................", "................", "................", "................", "................",
        "..oooo....oooo..",
        "..o+#o....o+#o..",
        "..o##o....o##o..",
        "..o##o....o##o..",
        ".o*##o...o*##o..",
        "o###oo..o###oo..",
        "oooooo..oooooo..",
        "................", "................", "................", "................"],
}

MATERIAL_ICONS = {
    "curse_chitin": ("chitin", [
        "................",
        "................",
        "......oo........",
        ".....o++o.......",
        "....o+##+o......",
        "...o+####*o.....",
        "...o##**###o....",
        "..o###**####o...",
        "..o#########o...",
        "...o#**####o....",
        "....o#####o.....",
        ".....ooooo......",
        "................", "................", "................", "................"]),
    "cursed_sinew": ("sinew", [
        "................",
        "................",
        "...oooo.........",
        "..o+##*o........",
        "..o#oo##o.......",
        "...o..o##o......",
        "......o#*#o.....",
        ".....o##oo#o....",
        "....o#*o..o#o...",
        "....o#o....o#o..",
        ".....o......oo..",
        "................", "................", "................", "................", "................"]),
    "curse_bone": ("ossuary", [
        "................",
        "...........oo...",
        "..........o++o..",
        "..........o##o..",
        ".........o##o...",
        "........o##o....",
        ".......o##o.....",
        "......o##o......",
        ".....o##o.......",
        "....o##o........",
        "..oo##o.........",
        ".o++#o..........",
        ".o##o...........",
        "..oo............",
        "................", "................"]),
    "calamity_core": ("calamity", [
        "................",
        "................",
        ".....oooooo.....",
        "....o+####*o....",
        "...o##*##*###o..",
        "...o#**+***##o..",
        "...o#*+++*###o..",
        "...o##***#*##o..",
        "...o###*##*##o..",
        "....o#*####*o...",
        ".....oooooo.....",
        "................", "................", "................", "................", "................"]),
}


def icon(rows, set_name, seed):
    rng = np.random.default_rng(seed)
    s = SETS[set_name]
    rgb, _, _ = s["mat"].paint("north", 16, 16, rng)
    out = np.zeros((16, 16, 4), np.uint8)
    trim, acc = np.array(s["trim"]), np.array(s["accent"])
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            c = {"#": rgb[y, x], "+": np.minimum(255, rgb[y, x] * 1.45 + 30), "o": rgb[y, x] * 0.35,
                 "*": acc if set_name in ("calamity", "chitin") else trim}[ch]
            out[y, x, :3] = np.clip(c, 0, 255)
            out[y, x, 3] = 255
    return Image.fromarray(out, "RGBA")


def write_item_model(name):
    os.makedirs(os.path.join(ASSETS, "models/item"), exist_ok=True)
    with open(os.path.join(ASSETS, "models/item", name + ".json"), "w") as f:
        f.write('{\n  "parent": "minecraft:item/generated",\n  "textures": {"layer0": "jjk:item/%s"}\n}\n' % name)


def effect_icon():
    """18x18 status icon for Corruption: a violet crack through a dark eye."""
    img = np.zeros((18, 18, 4), np.uint8)
    rgb = np.zeros((18, 18, 3), np.float32)
    disc(rgb, 9, 9, 7.5, (30, 10, 40)); disc(rgb, 9, 9, 6.5, (90, 20, 120)); disc(rgb, 9, 9, 4, (200, 80, 240)); disc(rgb, 9, 9, 2, (20, 0, 30))
    line(rgb, 2, 3, 16, 15, (255, 190, 255))
    mask = rgb.sum(axis=2) > 0
    img[..., :3] = rgb.astype(np.uint8)
    img[..., 3] = mask * 255
    os.makedirs(os.path.join(ASSETS, "textures/mob_effect"), exist_ok=True)
    Image.fromarray(img, "RGBA").save(os.path.join(ASSETS, "textures/mob_effect/corruption.png"))


if __name__ == "__main__":
    items = os.path.join(ASSETS, "textures/item")
    for i, name in enumerate(SETS):
        armour_layers(name, 40 + i)
        for j, piece in enumerate(["helmet", "chestplate", "leggings", "boots"]):
            icon(ICONS[piece], name, 90 + i * 7 + j).save(os.path.join(items, f"{name}_{piece}.png"))
            write_item_model(f"{name}_{piece}")
    for k, (item, (set_name, rows)) in enumerate(MATERIAL_ICONS.items()):
        icon(rows, set_name, 300 + k).save(os.path.join(items, item + ".png"))
        write_item_model(item)
    effect_icon()
    print("armour textures written")
