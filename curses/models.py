"""All curse designs. Original creatures in the style of the manga's cursed spirits.
Run build.py to write assets and preview sheets."""
from curselib import *

# ------------------------------------------------------------------ palette
SKIN = Mat((122, 98, 132), (72, 54, 88), noise=0.12, patterns=[("mottle", {"cell": 4}), ("speckle", {})])
SKIN_DARK = SKIN.variant(base=(84, 66, 96), alt=(52, 38, 64))
PALE = Mat((208, 200, 188), (164, 150, 146), noise=0.07, patterns=[("mottle", {"cell": 5, "amount": 0.4}), ("veins", {"count": 1, "color": (150, 120, 140)})])
CORPSE = Mat((176, 182, 172), (120, 130, 128), noise=0.1, patterns=[("mottle", {"amount": 0.5}), ("veins", {"count": 1, "color": (110, 90, 120)})])
MOUTH = Mat((70, 12, 20), (40, 5, 10), noise=0.15, patterns=["mottle"], edge=0.1)
TEETH = Mat((228, 216, 182), (190, 170, 130), noise=0.05, patterns=[("teeth", {"point": "down"})], edge=0, grad=0.1)
TEETH_UP = TEETH.variant(patterns=[("teeth", {"point": "up"})])
BONE = Mat((214, 202, 172), (170, 152, 118), noise=0.08, patterns=["mottle"])
CLAW = Mat((42, 34, 40), (20, 16, 20), noise=0.1, edge=0.1)
HAIR = Mat((24, 22, 28), (46, 40, 52), noise=0.08, patterns=[("fibers", {"amount": 0.35})], edge=0.1)
HAIR_RAG = HAIR.variant(patterns=[("fibers", {"amount": 0.35}), ("hem", {"depth": 4})])
RED_COAT = Mat((152, 30, 36), (92, 14, 20), noise=0.08, patterns=[("fibers", {"amount": 0.12}), ("mottle", {"amount": 0.3})])
RED_HEM = RED_COAT.variant(patterns=[("fibers", {"amount": 0.12}), ("hem", {"depth": 3})])
MASK = Mat((236, 234, 226), (205, 205, 200), noise=0.03, edge=0.12, grad=0.08)
METAL = Mat((168, 170, 178), (96, 98, 110), noise=0.06, patterns=[("bands", {"period": 6, "dark": 0.85})], edge=0.15)
WING = Mat((150, 156, 136), (110, 118, 104), noise=0.08, patterns=[("wingveins", {}), ("holes", {"density": 0.01})], edge=0, grad=0)
DARKHIDE = Mat((66, 58, 70), (38, 32, 44), noise=0.12, patterns=[("mottle", {}), ("veins", {"count": 2, "color": (120, 24, 36)}), ("speckle", {})])
SHOE = Mat((26, 24, 28), (10, 10, 12), noise=0.05)
GRUB = Mat((214, 198, 168), (176, 154, 120), noise=0.08, patterns=[("bands", {"period": 3, "dark": 0.8}), ("mottle", {"amount": 0.3})])
PORCELAIN = Mat((234, 228, 218), (196, 188, 176), noise=0.04, patterns=[("veins", {"count": 2, "color": (70, 62, 66), "length": 10})], edge=0.12)
DRESS = Mat((112, 88, 112), (72, 54, 74), noise=0.1, patterns=[("fibers", {"amount": 0.15}), ("mottle", {})])
DRESS_HEM = DRESS.variant(patterns=[("fibers", {"amount": 0.15}), ("mottle", {}), ("hem", {"depth": 3})])
LACE = Mat((226, 220, 206), (190, 180, 170), noise=0.05, patterns=[("hem", {"depth": 1})], edge=0)
AUBURN = HAIR.variant(base=(92, 46, 36), alt=(60, 28, 24))
AUBURN_RAG = AUBURN.variant(patterns=[("fibers", {"amount": 0.3}), ("hem", {"depth": 3})])
FLESH = Mat((158, 112, 122), (110, 66, 84), noise=0.12, patterns=[("mottle", {}), ("veins", {"count": 2, "color": (112, 52, 70)})])
SCLERA = Mat((232, 222, 204), (210, 190, 180), noise=0.04, patterns=[("veins", {"count": 2, "color": (190, 60, 60), "length": 5})], edge=0.05)
UNIFORM = Mat((40, 46, 74), (26, 30, 52), noise=0.08, patterns=[("fibers", {"amount": 0.1})])
UNIFORM_RAG = UNIFORM.variant(patterns=[("fibers", {"amount": 0.1}), ("hem", {"depth": 3})])
GORE = Mat((80, 16, 22), (40, 6, 10), noise=0.2, patterns=["mottle", ("hem", {"depth": 2})])
KIMONO = Mat((44, 42, 78), (196, 140, 168), noise=0.08, patterns=[("spots", {"density": 0.015, "r": (0.6, 1.3)}), ("fibers", {"amount": 0.08})])
KIMONO_HEM = KIMONO.variant(patterns=[("spots", {"density": 0.015, "r": (0.6, 1.3)}), ("hem", {"depth": 2})])
OBI = Mat((168, 36, 40), (214, 170, 60), noise=0.06, patterns=[("bands", {"period": 3, "dark": 0.7})])
GOLD = Mat((222, 182, 70), (160, 120, 40), noise=0.08)
CHITIN = Mat((62, 50, 42), (34, 28, 24), noise=0.1, patterns=[("mottle", {}), ("speckle", {})])
CHITIN_BAND = CHITIN.variant(alt=(196, 180, 150), patterns=[("bands", {"period": 4, "width": 1, "dark": 0.55}), ("spots", {"density": 0.01, "r": (0.7, 1.4)})])
BASALT = Mat((54, 47, 45), (30, 26, 26), noise=0.14, patterns=[("mottle", {}), ("cracks", {"count": 2}), ("speckle", {})])
BASALT_HOT = BASALT.variant(patterns=[("mottle", {}), ("cracks", {"count": 5}), ("speckle", {})])
LAVA = Mat((255, 150, 40), (255, 220, 120), noise=0.2, patterns=[("cracks", {"count": 4, "color": (255, 200, 80), "core": (255, 245, 190)})], edge=0, grad=0)
BARK = Mat((90, 68, 50), (56, 40, 30), noise=0.12, patterns=[("fibers", {"amount": 0.3}), ("mottle", {"amount": 0.35})])
WICKER = BARK.variant(patterns=[("fibers", {"amount": 0.3}), ("lattice", {"period": 5, "bar": 2})])
MOSS = Mat((78, 112, 56), (48, 80, 38), noise=0.15, patterns=[("speckle", {"amount": 0.3, "density": 0.5})])
SEED = Mat((236, 226, 120), (255, 255, 200), noise=0.15, patterns=[("cracks", {"count": 3, "color": (255, 250, 170), "core": (255, 255, 230)})], edge=0)
SEA = Mat((48, 86, 94), (26, 54, 62), noise=0.12, patterns=[("mottle", {}), ("spots", {"density": 0.012, "color": (196, 194, 172), "r": (0.6, 1.5)})])
BELLY = Mat((180, 186, 164), (140, 150, 128), noise=0.06, patterns=[("bands", {"period": 3, "dark": 0.75})])
FIN = Mat((66, 120, 128), (40, 80, 90), noise=0.1, patterns=[("wingveins", {"color": (30, 60, 70)}), ("hem", {"depth": 3, "edge": "top"})], edge=0, grad=0)
WAX = Mat((176, 170, 186), (124, 104, 140), noise=0.08, patterns=[("mottle", {"cell": 6, "amount": 0.45}), ("veins", {"count": 2, "color": (60, 220, 200), "glowing": True})])
WAX_DARK = WAX.variant(base=(138, 126, 150))
BLADE = Mat((226, 222, 210), (60, 230, 210), noise=0.05, patterns=[("veins", {"count": 1, "color": (60, 230, 210), "glowing": True})], edge=0.15)


def xo(s, a, w):
    """x origin of a cube spanning [a, a+w] on the +X side, mirrored for s = -1."""
    return a if s > 0 else -(a + w)


SIDES = ((1, "l"), (-1, "r"))

RED_EYE = dict(iris=(255, 40, 40), sclera=(30, 8, 12), pupil="slit")
YEL_EYE = dict(iris=(255, 214, 60), sclera=(236, 226, 196), pupil="dot")


# ================================================================== Grade 4

def fly_head():
    m = Model("fly_head", 11)
    m.yoff = 4.5
    root = m.bone("root", None, [0, 6, 0])
    head = root.bone("head", [0, 6, 0])
    skull = head.bone("skull", [0, 6, 0])
    skull.cube((-5, 4, -5), (10, 7, 9), SKIN, decals={"north": [
        ("eye", 0.28, 0.38, 0.26, {"iris": (255, 50, 40), "pupil": "slit"}),
        ("eye", 0.70, 0.30, 0.15, {"iris": (255, 50, 40)}),
        ("eye", 0.82, 0.60, 0.10, {"iris": (255, 50, 40)}),
    ], "up": [("eyes", 2, 4, {"iris": (255, 60, 40), "rmin": 0.07, "rmax": 0.1})]})
    skull.cube((-5.5, 8.5, -5.6), (11, 2, 2.5), SKIN_DARK)  # brow
    for s, n in SIDES:
        skull.cube((xo(s, 5, 1.5), 5, -3.5), (1.5, 4, 5), SKIN_DARK)  # cheek lumps
        skull.cube((xo(s, 1.5, 1), 11, -2 + s), (1, 2.5, 1), CLAW, rot=[0, 0, -15 * s])  # bristles
    skull.cube((-4, 2.5, -4.8), (8, 2, 6), MOUTH)
    skull.cube((-4, 2.6, -5.05), (8, 1.6, 0), TEETH)
    jaw = skull.bone("jaw", [0, 4, 2])
    jaw.cube((-4.5, 1, -4.6), (9, 2, 7), SKIN)
    jaw.cube((-4, 3, -4.7), (8, 1.4, 0), TEETH_UP)
    for s, n in SIDES:
        w1 = root.bone("wing_" + n, [2.5 * s, 10.5, 0.5], rot=[0, 0, 22 * s])
        w1.cube((xo(s, 2.5, 11), 10.5, -1.5), (11, 0, 5), WING)
        w2 = root.bone("wing2_" + n, [2.5 * s, 10.2, 2.5], rot=[0, -18 * s, 12 * s])
        w2.cube((xo(s, 2.5, 8), 10.2, 2), (8, 0, 4), WING)
    for i, (x, z) in enumerate(((-2.5, -2), (0.5, 0), (3, -1))):
        d = root.bone(f"dangle{i}", [x, 1.5, z])
        d.cube((x - 0.5, -2.5, z - 0.5), (1, 4, 1), SKIN_DARK)
        d.cube((x - 0.3, -4, z - 0.3), (0.6, 1.5, 0.6), CLAW)

    idle = m.anim("idle", 1.0)
    for s, n in SIDES:
        idle.wave("wing_" + n, amp=(0, 0, 34 * s), cycles=10, steps=40)
        idle.wave("wing2_" + n, amp=(0, 0, 28 * s), cycles=10, phase=0.25, steps=40)
    idle.wave("root", "position", amp=(0, 0.7, 0), cycles=1)
    for i in range(3):
        idle.wave(f"dangle{i}", amp=(16, 0, 8), cycles=1, phase=i * 0.3)
    idle.wave("jaw", amp=(5, 0, 0), offset=(-6, 0, 0), cycles=3)
    walk = m.anim("walk", 1.0)
    walk.ch = {k: dict(v) for k, v in idle.ch.items()}
    walk.rot("root", {0: [-14, 0, 0], 1: [-14, 0, 0]})
    a = m.anim("attack", 0.5, loop=False)
    a.rot("skull", {0: [0, 0, 0], 0.15: [22, 0, 0], 0.28: [-25, 0, 0], 0.5: [0, 0, 0]})
    a.rot("jaw", {0: [0, 0, 0], 0.15: [-40, 0, 0], 0.28: [0, 0, 0], 0.5: [0, 0, 0]})
    a.pos("root", {0: [0, 0, 0], 0.15: [0, 0, 2], 0.28: [0, 0, -4], 0.5: [0, 0, 0]})
    return m


GRUB_PALE = Mat((224, 210, 182), (188, 166, 134), noise=0.08, patterns=[("mottle", {"amount": 0.35}), ("veins", {"count": 1, "color": (176, 116, 112)}), ("speckle", {})], edge=0.3)
GRUB_BELLY = GRUB_PALE.variant(base=(204, 184, 150), alt=(170, 146, 112))
GRUB_PLATE = Mat((118, 66, 52), (74, 38, 30), noise=0.1, patterns=[("mottle", {}), ("speckle", {})], edge=0.3)
GRUB_LIP = Mat((184, 104, 104), (128, 56, 64), noise=0.1, patterns=[("mottle", {}), ("veins", {"count": 1, "color": (100, 30, 40)})], edge=0.25)
GRUB_MAW = Mat((70, 12, 20), (40, 5, 10), noise=0.15, patterns=["mottle"], edge=0.1)
GRUB_TOOTH = Mat((236, 226, 196), (200, 184, 150), noise=0.05, edge=0.1, grad=0.1)
GRUB_CLAW = Mat((52, 36, 34), (24, 16, 16), noise=0.1, edge=0.1)

# (name, centre z, width, height, depth, bottom y)
SEGS = [("head", -9.5, 5.0, 4.6, 3.2, 1.2), ("seg1", -6.6, 6.4, 5.4, 3.0, 0.6), ("seg2", -3.6, 7.4, 6.2, 3.2, 0.4),
        ("body", -0.3, 8.0, 6.8, 3.4, 0.3), ("seg4", 3.0, 7.4, 6.2, 3.2, 0.4), ("seg5", 6.1, 6.2, 5.2, 3.0, 0.6),
        ("seg6", 8.9, 4.6, 4.0, 2.6, 0.9), ("tail", 11.2, 2.6, 2.4, 2.0, 1.4)]


def segment(b, zc, w, h, d, y0, plate=True, eyes=None):
    """A rounded segment: a core with narrower caps above and below, so it reads as a tube, not a box."""
    z0 = zc - d / 2
    b.cube((-w / 2, y0 + 0.8, z0), (w, h - 1.6, d), GRUB_PALE, decals=eyes)
    b.cube((-w / 2 + 1, y0 + h - 0.8, z0 + 0.1), (w - 2, 0.8, d - 0.2), GRUB_PALE)
    b.cube((-w / 2 + 1, y0, z0 + 0.1), (w - 2, 0.8, d - 0.2), GRUB_BELLY)
    if plate and w > 5:
        b.cube((-w / 2 + 1.6, y0 + h - 0.1, z0 + 0.4), (w - 3.2, 0.5, d - 0.8), GRUB_PLATE)


def grub():
    m = Model("gnawing_grub", 12)
    bones = {}
    body = m.bone("body", None, [0, 3.6, -0.3])
    bones["body"] = body
    front = [("seg2", -2.0), ("seg1", -5.1), ("head", -8.0)]
    prev = body
    for name, z in front:
        prev = prev.bone(name, [0, 3.4, z])
        bones[name] = prev
    prev = body
    for name, z in (("seg4", 1.4), ("seg5", 4.6), ("seg6", 7.6), ("tail", 10.2)):
        prev = prev.bone(name, [0, 3.2, z])
        bones[name] = prev

    eye = dict(iris=(255, 50, 36), sclera=(40, 8, 12), pupil="dot")
    for name, zc, w, h, d, y0 in SEGS:
        b = bones[name]
        eyes = None
        if name == "head":
            eyes = {"north": [("eye", 0.1, 0.18, 0.1, eye), ("eye", 0.9, 0.18, 0.1, eye), ("eye", 0.08, 0.72, 0.07, eye), ("eye", 0.92, 0.72, 0.07, eye)],
                    "east": [("eye", 0.3, 0.4, 0.13, eye)], "west": [("eye", 0.7, 0.4, 0.13, eye)]}
        segment(b, zc, w, h, d, y0, plate=name not in ("head", "tail"), eyes=eyes)
        if name in ("seg2", "body", "seg4"):   # a short spine on the bigger plates
            b.cube((-0.3, y0 + h + 0.3, zc - 0.3), (0.6, 1.1, 0.6), GRUB_PLATE, rot=[25, 0, 0], pivot=[0, y0 + h + 0.3, zc])
    # the tail's breathing hole
    bones["tail"].cube((-0.6, 2.0, 12.21), (1.2, 1.2, 0), GRUB_MAW)

    # the mouth: a toothed disc set into the head, four petals hinged around it
    head = bones["head"]
    head.cube((-1.8, 1.7, -11.3), (3.6, 3.6, 0.4), GRUB_MAW, decals={"north": [("maw", 0.5, 0.5, 0.5, {"n": 9})]})
    lips = {
        "lip_t": ([0, 5.3, -11.1], (-2.0, 5.0, -13.3), (4.0, 0.6, 2.2), [(-1.2, 4.4, -13.1), (0, 4.4, -12.6), (1.2, 4.4, -13.1)], (0.5, 0.7, 0.5)),
        "lip_b": ([0, 1.7, -11.1], (-2.0, 1.4, -13.3), (4.0, 0.6, 2.2), [(-1.2, 2.0, -13.1), (0, 2.0, -12.6), (1.2, 2.0, -13.1)], (0.5, 0.7, 0.5)),
        "lip_l": ([1.8, 3.5, -11.1], (1.6, 1.5, -13.3), (0.6, 4.0, 2.2), [(1.0, 2.4, -13.1), (1.0, 4.0, -12.7)], (0.7, 0.5, 0.5)),
        "lip_r": ([-1.8, 3.5, -11.1], (-2.2, 1.5, -13.3), (0.6, 4.0, 2.2), [(-1.6, 2.4, -13.1), (-1.6, 4.0, -12.7)], (0.7, 0.5, 0.5)),
    }
    for name, (pv, o, sz, teeth, tsz) in lips.items():
        lb = head.bone(name, pv)
        lb.cube(o, sz, GRUB_LIP)
        for t in teeth:
            lb.cube((t[0] - tsz[0] / 2 + (0.25 if name == "lip_l" else 0) , t[1] - tsz[1] / 2 + 0.3, t[2]), tsz, GRUB_TOOTH)

    # three pairs of jointed legs on the front segments, stubby prolegs behind
    for i, seg in enumerate(("seg1", "seg2", "body"), start=1):
        _, zc, w, h, d, y0 = next(s for s in SEGS if s[0] == seg)
        for s, n in SIDES:
            lg = bones[seg].bone(f"leg{i}_{n}", [s * (w / 2 - 0.6), y0 + 1.2, zc])
            x0 = w / 2 - 0.8
            lg.cube((x0 if s > 0 else -(x0 + 1.8), y0 + 0.8, zc - 0.4), (1.8, 0.7, 0.8), GRUB_PALE)
            lg.cube(((x0 + 1.2) if s > 0 else -(x0 + 1.8), 0, zc - 0.3), (0.6, y0 + 1.1, 0.6), GRUB_CLAW, rot=[0, 0, -12 * s], pivot=[s * (x0 + 1.5), y0 + 1.1, zc])
    for seg in ("seg4", "seg5", "seg6"):
        _, zc, w, h, d, y0 = next(s for s in SEGS if s[0] == seg)
        for s, n in SIDES:
            bones[seg].cube((s * (w / 2 - 1.6) - 0.6, 0, zc - 0.6), (1.2, y0 + 0.4, 1.2), GRUB_BELLY)

    def lips_open(a, frames):
        """frames: {t: degrees open}"""
        a.rot("lip_t", {t: [v, 0, 0] for t, v in frames.items()})
        a.rot("lip_b", {t: [-v, 0, 0] for t, v in frames.items()})
        a.rot("lip_l", {t: [0, -v, 0] for t, v in frames.items()})
        a.rot("lip_r", {t: [0, v, 0] for t, v in frames.items()})

    chain_f = ["seg2", "seg1", "head"]
    chain_b = ["seg4", "seg5", "seg6", "tail"]
    idle = m.anim("idle", 1.6)
    for i, n in enumerate(chain_b[::-1] + ["body"] + chain_f):
        idle.wave(n, "scale", amp=(0.04, 0.06, 0), offset=(1, 1, 1), phase=i * 0.1)
    idle.wave("head", amp=(5, 9, 0))
    lips_open(idle, {0: 14, 0.4: 26, 0.8: 14, 1.2: 22, 1.6: 14})
    for i in (1, 2, 3):
        for s, n in SIDES:
            idle.wave(f"leg{i}_{n}", amp=(0, 0, 8 * s), phase=i * 0.2 + (0.5 if s < 0 else 0), cycles=2)

    walk = m.anim("walk", 0.8)
    for i, n in enumerate(chain_f):
        walk.wave(n, amp=(0, 7 + i * 3, 0), phase=-(i + 1) * 0.12)
    for i, n in enumerate(chain_b):
        walk.wave(n, amp=(0, -(6 + i * 3), 0), phase=(i + 1) * 0.12)
    for i, n in enumerate(chain_b[::-1] + ["body"] + chain_f):   # peristalsis: a squeeze that runs from tail to head
        walk.wave(n, "scale", amp=(0.05, 0.03, 0.14), offset=(1, 1, 1), phase=-i * 0.11)
    walk.wave("body", "position", amp=(0, 0.35, 0), cycles=2, shape="abs")
    for i in (1, 2, 3):
        for s, n in SIDES:
            walk.wave(f"leg{i}_{n}", amp=(38, 0, 0), phase=(i % 2) * 0.5 + (0.5 if s < 0 else 0), cycles=2)
    lips_open(walk, {0: 18, 0.4: 30, 0.8: 18})

    a = m.anim("attack", 0.5, loop=False)
    a.rot("head", {0: [0, 0, 0], 0.16: [-34, 0, 0], 0.28: [24, 0, 0], 0.5: [0, 0, 0]})
    a.rot("seg1", {0: [0, 0, 0], 0.16: [-16, 0, 0], 0.28: [10, 0, 0], 0.5: [0, 0, 0]})
    a.rot("seg2", {0: [0, 0, 0], 0.16: [-8, 0, 0], 0.28: [4, 0, 0], 0.5: [0, 0, 0]})
    a.pos("body", {0: [0, 0, 0], 0.16: [0, 0, 1], 0.28: [0, 0, -3.5], 0.5: [0, 0, 0]})
    lips_open(a, {0: 18, 0.16: 70, 0.26: 70, 0.3: -8, 0.42: -8, 0.5: 18})

    b = m.anim("burrow", 0.8, loop="hold")
    b.rot("body", {0: [0, 0, 0], 0.3: [-35, 0, 0], 0.8: [-50, 0, 0]})
    b.pos("body", {0: [0, 0, 0], 0.3: [0, -3, -2], 0.8: [0, -16, -4]})
    lips_open(b, {0: 18, 0.3: 60, 0.8: 60})
    e = m.anim("emerge", 0.6, loop=False)
    e.rot("body", {0: [55, 0, 0], 0.3: [30, 0, 0], 0.6: [0, 0, 0]})
    e.pos("body", {0: [0, -14, 0], 0.25: [0, 2, 0], 0.6: [0, 0, 0]})
    e.rot("head", {0: [0, 0, 0], 0.25: [-30, 0, 0], 0.6: [0, 0, 0]})
    lips_open(e, {0: 60, 0.3: 70, 0.6: 18})
    return m


# ================================================================== Grade 3

def lurker():
    m = Model("lurker", 13)
    body = m.bone("body", None, [0, 19, 0])
    for s, n in SIDES:
        leg = body.bone("leg_" + n, [3 * s, 19, 0])
        leg.cube((xo(s, 1.75, 2.5), 11, -1.5), (2.5, 9, 3), SKIN)
        knee = leg.bone("knee_" + n, [3 * s, 11, 0])
        knee.cube((xo(s, 2, 2), 1.5, -0.5), (2, 10, 2), SKIN, rot=[12, 0, 0], pivot=[3 * s, 11, 0])
        knee.cube((xo(s, 1.6, 2.8), 0, -4), (2.8, 1.5, 4.5), SKIN_DARK)
        for k in range(3):
            knee.cube((xo(s, 1.7 + k * 0.95, 0.6), 0, -5.2), (0.6, 0.8, 1.4), CLAW)
    torso = body.bone("torso", [0, 19, 0], rot=[-24, 0, 0])
    torso.cube((-3.5, 18, -2), (7, 3, 4), SKIN_DARK)
    torso.cube((-2.75, 21, -1.75), (5.5, 4, 3.5), SKIN, decals={"north": [("rect", 0.3, 0.2, 0.7, 0.3, (60, 40, 70)), ("rect", 0.25, 0.6, 0.75, 0.7, (60, 40, 70))]})
    torso.cube((-4.5, 25, -2.75), (9, 8, 5.5), SKIN.variant(patterns=[("mottle", {}), ("bands", {"period": 3, "dark": 0.6})]),
               decals={"north": [("eyes", 3, 21, {"iris": (255, 214, 60), "rmin": 0.06, "rmax": 0.09, "region": (0.1, 0.5, 0.9, 0.95)})]})
    for k in range(4):
        torso.cube((-0.75, 20 + k * 3.2, 2.2 + k * 0.25), (1.5, 1.5, 1.6), BONE)
    head = torso.bone("head", [0, 33, -1], rot=[24, 0, 0])
    skull = head.bone("skull", [0, 33, -1])
    skull.cube((-3, 32.5, -6.5), (6, 6.5, 7), SKIN, decals={"north": [
        ("eyes", 5, 7, {"iris": (255, 214, 60), "rmin": 0.08, "rmax": 0.14, "region": (0.05, 0.02, 0.95, 0.5)}),
        ("mouth", 0.5, 0.74, 0.92, 0.36, {"tooth": 2}),
    ], "up": [("rect", 0.45, 0, 0.55, 1, (50, 30, 60))]})
    for k in range(3):
        skull.cube((-0.5, 38.5 + k * 0.6, -4 + k * 2.5), (1, 2.5 - k * 0.5, 1), CLAW, rot=[-30, 0, 0])
    for s, n in SIDES:
        md = skull.bone("mand_" + n, [2.5 * s, 34, -6])
        md.cube((xo(s, 2, 1.2), 31, -7.5), (1.2, 3.5, 1.2), BONE, rot=[0, 0, -12 * s], pivot=[2.5 * s, 34, -6.5])
        arm = torso.bone("arm_" + n, [5.25 * s, 31.5, 0], rot=[24, 0, 4 * s])
        arm.cube((xo(s, 4, 2.5), 20, -1.25), (2.5, 12, 2.5), SKIN)
        el = arm.bone("elbow_" + n, [5.25 * s, 20.5, 0])
        el.cube((xo(s, 4.25, 2), 10, -1), (2, 11, 2), SKIN)
        el.cube((xo(s, 4, 2.5), 8, -1.25), (2.5, 2, 2.5), SKIN_DARK)
        for k in range(3):
            el.cube((xo(s, 4.05 + k * 0.85, 0.5), 3, -0.9 + k * 0.4), (0.5, 5, 0.5), CLAW, rot=[-10, 0, 0], pivot=[0, 8, 0])

    idle = m.anim("idle", 2.4)
    idle.wave("torso", amp=(2.5, 0, 0))
    for s, n in SIDES:
        idle.wave("arm_" + n, amp=(3, 0, 2 * s), phase=0.1 if s > 0 else 0.6)
        idle.wave("mand_" + n, amp=(0, 0, 8 * s), cycles=3)
    idle.rot("skull", {0: [0, 0, 0], 1.0: [0, 0, 0], 1.08: [0, 28, 14], 1.6: [0, 28, 14], 1.7: [0, 0, 0], 2.4: [0, 0, 0]})
    walk = m.anim("walk", 1.0)
    for s, n in SIDES:
        ph = 0 if s > 0 else 0.5
        walk.wave("leg_" + n, amp=(32, 0, 0), phase=ph)
        walk.wave("knee_" + n, amp=(16, 0, 0), offset=(-16, 0, 0), phase=ph + 0.25)
        walk.wave("arm_" + n, amp=(24, 0, 0), phase=ph + 0.5)
        walk.wave("elbow_" + n, amp=(10, 0, 0), offset=(-10, 0, 0), phase=ph + 0.6)
    walk.wave("body", "position", amp=(0, 0.8, 0), cycles=2)
    walk.wave("skull", amp=(0, 6, 4), cycles=1)
    a = m.anim("attack", 0.6, loop=False)
    for s, n, d in ((1, "l", 0), (-1, "r", 0.08)):
        a.rot("arm_" + n, {0: [0, 0, 0], 0.18 + d: [135, 0, -15 * s], 0.34 + d: [25, 0, 10 * s], 0.6: [0, 0, 0]})
        a.rot("elbow_" + n, {0: [0, 0, 0], 0.18 + d: [-40, 0, 0], 0.34 + d: [0, 0, 0], 0.6: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.18: [12, 0, 0], 0.38: [-14, 0, 0], 0.6: [0, 0, 0]})
    a.rot("skull", {0: [0, 0, 0], 0.18: [20, 0, 0], 0.38: [-10, 0, 0], 0.6: [0, 0, 0]})
    lp = m.anim("leap", 0.7, loop=False)
    for s, n in SIDES:
        lp.rot("leg_" + n, {0: [0, 0, 0], 0.2: [40, 0, 0], 0.45: [-30, 0, 0], 0.7: [0, 0, 0]})
        lp.rot("knee_" + n, {0: [0, 0, 0], 0.2: [-50, 0, 0], 0.45: [0, 0, 0], 0.7: [0, 0, 0]})
        lp.rot("arm_" + n, {0: [0, 0, 0], 0.2: [-55, 0, 20 * s], 0.45: [120, 0, -10 * s], 0.7: [0, 0, 0]})
    lp.pos("body", {0: [0, 0, 0], 0.2: [0, -4, 0], 0.45: [0, 1, 0], 0.7: [0, 0, 0]})
    lp.rot("torso", {0: [0, 0, 0], 0.2: [-18, 0, 0], 0.45: [8, 0, 0], 0.7: [0, 0, 0]})
    return m


def weeping_doll():
    m = Model("weeping_doll", 14)
    body = m.bone("body", None, [0, 6, 0])
    for s, n in SIDES:
        leg = body.bone("leg_" + n, [1.25 * s, 6, 0])
        leg.cube((xo(s, 0.4, 1.8), 1, -0.9), (1.8, 5.5, 1.8), PORCELAIN)
        leg.cube((xo(s, 0.25, 2.1), 0, -1.6), (2.1, 1.2, 2.6), SHOE)
    torso = body.bone("torso", [0, 6, 0])
    torso.cube((-4, 4.5, -3), (8, 6.5, 6), DRESS_HEM)
    torso.cube((-3, 11, -2), (6, 5, 4), DRESS, decals={"north": [("rect", 0.42, 0, 0.58, 1, (70, 50, 70))]})
    torso.cube((-3.3, 15.5, -2.3), (6.6, 1, 4.6), LACE)
    torso.cube((-4.3, 10.5, -3.3), (8.6, 1, 6.6), LACE.variant(patterns=[("hem", {"depth": 1})]))
    al = torso.bone("arm_l", [3.6, 15, 0])
    al.cube((3, 9, -0.75), (1.5, 6.5, 1.5), PORCELAIN)
    al.cube((2.85, 8, -0.9), (1.8, 1.4, 1.8), PORCELAIN)
    ar = torso.bone("arm_r", [-3.6, 15, 0], rot=[0, 0, -6])
    ar.cube((-4.6, 4, -0.8), (1.6, 11.5, 1.6), PORCELAIN.variant(patterns=[("veins", {"count": 3, "color": (60, 50, 56), "length": 12})]))
    ar.cube((-5.2, 1.5, -1.4), (2.8, 2.8, 2.8), PORCELAIN)
    for k in range(3):
        ar.cube((-5 + k * 0.9, -1.5, -1.2 + k * 0.3), (0.5, 3.2, 0.5), CLAW)
    head = torso.bone("head", [0, 16.5, 0])
    skull = head.bone("skull", [0, 16.5, 0])
    skull.cube((-4.5, 16.5, -4.5), (9, 9, 9), PORCELAIN, decals={"north": [
        ("eye", 0.3, 0.46, 0.17, {"iris": (255, 30, 30), "sclera": (14, 8, 10), "pupil": None, "outline": (60, 50, 56)}),
        ("eye", 0.7, 0.46, 0.17, {"iris": (255, 30, 30), "sclera": (14, 8, 10), "pupil": None, "outline": (60, 50, 56)}),
        ("line", [(0.28, 0.6), (0.27, 0.8), (0.3, 1.0)], (20, 14, 16), 2),
        ("line", [(0.72, 0.6), (0.74, 0.85), (0.71, 1.0)], (20, 14, 16), 2),
        ("line", [(0.55, 0.0), (0.6, 0.18), (0.52, 0.3)], (60, 50, 56), 1),
        ("mouth", 0.5, 0.78, 0.18, 0.1, {"teeth": None}),
        ("rect", 0.12, 0.6, 0.22, 0.66, (220, 150, 160)), ("rect", 0.78, 0.6, 0.88, 0.66, (220, 150, 160)),
    ]})
    skull.cube((-4.75, 24.5, -4.75), (9.5, 1.6, 9.5), AUBURN)
    skull.cube((-4.75, 18, 3.6), (9.5, 7, 1.4), AUBURN_RAG)
    skull.cube((-4.75, 21.5, -4.9), (9.5, 3, 1), AUBURN_RAG)
    for s, n in SIDES:
        skull.cube((xo(s, 4.4, 0.7), 19, -3.5), (0.7, 6, 7.5), AUBURN_RAG)
        pg = skull.bone("pig_" + n, [4.8 * s, 23, 1])
        pg.cube((xo(s, 4.6, 2), 15, 0), (2, 8, 2), AUBURN_RAG)
    skull.cube((1.5, 25.5, -1), (3.5, 2, 1.5), RED_COAT, rot=[0, 0, 15])

    idle = m.anim("idle", 2.2)
    idle.rot("skull", {0: [0, 0, 0], 0.8: [0, 0, 0], 0.84: [0, 0, 28], 1.5: [0, 0, 28], 1.54: [0, -15, 0], 1.9: [0, -15, 0], 1.94: [0, 0, 0], 2.2: [0, 0, 0]})
    for s, n in SIDES:
        idle.wave("pig_" + n, amp=(5, 0, 4 * s), phase=0.2 * s)
    idle.wave("arm_r", amp=(4, 0, 2))
    walk = m.anim("walk", 0.7)
    walk.wave("body", amp=(0, 0, 9))
    walk.wave("leg_l", amp=(26, 0, 0))
    walk.wave("leg_r", amp=(26, 0, 0), phase=0.5)
    walk.wave("arm_r", amp=(8, 0, 0), offset=(-14, 0, 0))
    walk.wave("arm_l", amp=(20, 0, 0), phase=0.5)
    walk.wave("skull", amp=(0, 0, 6), phase=0.25)
    a = m.anim("attack", 0.5, loop=False)
    a.rot("arm_r", {0: [0, 0, 0], 0.15: [-40, 0, -70], 0.3: [85, 0, 12], 0.5: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.15: [0, -20, 0], 0.3: [0, 25, 0], 0.5: [0, 0, 0]})
    w = m.anim("wail", 1.0, loop=False)
    w.rot("skull", {0: [0, 0, 0], 0.15: [32, 0, 0], 0.85: [32, 0, 0], 1.0: [0, 0, 0]})
    w.wave("head", amp=(0, 9, 0), cycles=8, steps=40)
    w.rot("arm_l", {0: [0, 0, 0], 0.15: [160, 0, -20], 0.85: [160, 0, -20], 1.0: [0, 0, 0]})
    w.rot("arm_r", {0: [0, 0, 0], 0.15: [150, 0, 25], 0.85: [150, 0, 25], 1.0: [0, 0, 0]})
    return m


def hundred_eye():
    m = Model("hundred_eye", 15)
    m.yoff = 10
    root = m.bone("root", None, [0, 10, 0])
    head = root.bone("head", [0, 10, 0])
    blob = head.bone("blob", [0, 10, 0])
    eyes = lambda seed, n: [("eyes", n, seed, {"iris": (200, 80, 255), "rmin": 0.06, "rmax": 0.12, "sclera": (228, 218, 200)})]
    blob.cube((-6, 4, -6), (12, 11, 12), FLESH, decals={"east": eyes(1, 6), "west": eyes(2, 6), "up": eyes(3, 5), "south": eyes(4, 6),
                                                         "north": [("eyes", 5, 5, {"iris": (200, 80, 255), "rmin": 0.05, "rmax": 0.08, "region": (0, 0, 1, 0.12)})]})
    blob.cube((-7.6, 6, -3), (1.6, 6, 6), FLESH, decals={"west": eyes(6, 2)})
    blob.cube((6, 7, -2), (2.2, 5, 5), FLESH, decals={"east": eyes(7, 2)})
    blob.cube((-3, 15, -3.5), (6, 2, 6), FLESH, decals={"up": eyes(8, 2)})
    blob.cube((-4, 5.5, 6), (8, 7, 1.6), FLESH, decals={"south": eyes(9, 3)})
    blob.cube((-4, 2.6, -4), (8, 1.4, 8), FLESH)
    eye = blob.bone("eye", [0, 10, -6])
    eye.cube((-3.5, 6.5, -7.4), (7, 7, 2), SCLERA, decals={"north": [("eye", 0.5, 0.5, 0.46, {"iris": (180, 60, 255), "sclera": None, "pupil": "slit", "outline": None})]})
    lt = blob.bone("lid_top", [0, 13, -7])
    lt.cube((-4, 12.6, -8.2), (8, 1.6, 2.4), FLESH.variant(base=(130, 86, 100)))
    lb = blob.bone("lid_bot", [0, 7, -7])
    lb.cube((-4, 5.8, -8.2), (8, 1.6, 2.4), FLESH.variant(base=(130, 86, 100)))
    for i, (x, z) in enumerate(((-3, -3), (3, -3), (-3.5, 3), (3.5, 3), (0, 0))):
        p = root
        for k, (h, w) in enumerate(((4, 1.8), (4, 1.4), (4, 1.0))):
            y = 4 - 4 * k
            b = p.bone(f"t{i}_{k}", [x, y, z])
            b.cube((x - w / 2, y - h, z - w / 2), (w, h, w), FLESH)
            p = b
        p.cube((x - 0.3, -9.5, z - 0.8), (0.6, 1.5, 1.2), CLAW)

    idle = m.anim("idle", 2.0)
    idle.wave("root", "position", amp=(0, 1, 0))
    idle.wave("blob", amp=(3, 6, 2), phase=0.1)
    idle.wave("blob", "scale", amp=(0.03, 0.03, 0.03), offset=(1, 1, 1), cycles=2)
    for i in range(5):
        for k in range(3):
            idle.wave(f"t{i}_{k}", amp=(14 + k * 6, 0, 8), phase=i * 0.2 + k * 0.15)
    idle.pos("lid_top", {0: [0, 0, 0], 1.3: [0, 0, 0], 1.4: [0, -3.4, 0], 1.5: [0, 0, 0], 2.0: [0, 0, 0]})
    idle.pos("lid_bot", {0: [0, 0, 0], 1.3: [0, 0, 0], 1.4: [0, 3.4, 0], 1.5: [0, 0, 0], 2.0: [0, 0, 0]})
    walk = m.anim("walk", 2.0)
    walk.ch = {k: dict(v) for k, v in idle.ch.items()}
    walk.rot("root", {0: [-12, 0, 0], 2: [-12, 0, 0]})
    a = m.anim("attack", 0.6, loop=False)
    for i in (0, 1):
        a.rot(f"t{i}_0", {0: [0, 0, 0], 0.15: [-40, 0, 0], 0.3: [95, 0, 0], 0.6: [0, 0, 0]})
        a.rot(f"t{i}_1", {0: [0, 0, 0], 0.15: [-30, 0, 0], 0.3: [40, 0, 0], 0.6: [0, 0, 0]})
    g = m.anim("gaze", 1.0, loop=False)
    g.pos("eye", {0: [0, 0, 0], 0.4: [0, 0, -2.5], 0.9: [0, 0, -2.5], 1.0: [0, 0, 0]})
    g.scale("eye", {0: [1, 1, 1], 0.4: [1.25, 1.25, 1.25], 0.9: [1.25, 1.25, 1.25], 1.0: [1, 1, 1]})
    g.pos("lid_top", {0: [0, 0, 0], 0.4: [0, 1.4, 0], 0.9: [0, 1.4, 0], 1.0: [0, 0, 0]})
    g.pos("lid_bot", {0: [0, 0, 0], 0.4: [0, -1.4, 0], 0.9: [0, -1.4, 0], 1.0: [0, 0, 0]})
    g.wave("blob", amp=(0, 0, 3), cycles=10, steps=40)
    return m


# ================================================================== Grade 2

GLUT = Mat((158, 130, 140), (100, 80, 98), noise=0.12, patterns=[("mottle", {}), ("veins", {"count": 2, "color": (112, 70, 96)}), ("speckle", {})], edge=0.26)
GLUT_FOLD = GLUT.variant(base=(130, 104, 118), alt=(84, 64, 82))
GLUT_PALE = GLUT.variant(base=(178, 154, 156), alt=(130, 106, 116))
GUMS = Mat((152, 60, 78), (102, 30, 48), noise=0.1, patterns=["mottle"], edge=0.15)
TONGUE = Mat((200, 96, 116), (150, 56, 78), noise=0.1, patterns=[("mottle", {}), ("veins", {"count": 1, "color": (120, 40, 60)})], edge=0.2)
DROOL = Mat((214, 228, 206), (176, 204, 176), noise=0.05, edge=0, grad=0)
BOIL = FLESH.variant(base=(196, 150, 128), alt=(160, 108, 92))
FANG = Mat((236, 226, 198), (196, 178, 140), noise=0.05, edge=0.14, grad=0.2)


def glutton():
    m = Model("glutton", 16)
    body = m.bone("body", None, [0, 6, 0])
    for i, (x, z) in enumerate(((9, -7), (-9, -7), (9, 7), (-9, 7))):
        lg = body.bone(f"leg{i}", [x, 7, z])
        lg.cube((x - 3, 0, z - 3), (6, 5.5, 6), GLUT)
        lg.cube((x - 3.6, 5, z - 3.6), (7.2, 2.4, 7.2), GLUT_FOLD)   # the fat hanging over each ankle
        for k in range(3):
            lg.cube((x - 2.3 + k * 1.6, 0, z - 4.0), (1.0, 1.1, 1.3), CLAW)

    belly = body.bone("belly", [0, 6, 0])
    # the lower jaw, hinged at the back
    jaw = belly.bone("jaw", [0, 12, 8])
    jaw.cube((-11, 5, -10), (22, 2.2, 18), GLUT_FOLD)                   # sagging chin
    jaw.cube((-13, 7, -12), (26, 5, 21), GLUT)
    jaw.cube((-12, 11.6, -11.5), (24, 0.6, 18), GUMS)                   # floor of the mouth
    for i, x in enumerate(range(-10, 11, 2)):                          # lower fangs, between the upper ones
        ln = 1.6 + ((i * 7) % 3) * 0.6
        jaw.cube((x - 0.45, 12, -11.9), (0.9, ln, 0.9), FANG)
    for s in (1, -1):
        for z in (-8, -4, 0):
            jaw.cube((s * 11.4 - 0.45, 12, z), (0.9, 1.4, 0.9), FANG)
    tongue = jaw.bone("tongue", [0, 12.4, 4])
    tongue.cube((-5, 12.0, -11), (10, 1.2, 15), TONGUE)
    tongue.cube((-3.5, 7.2, -12.9), (7, 6.0, 1.0), TONGUE)          # lolls out over the chin

    # the upper body: mouth cavity, overbite, then the bulging mass, narrowing to the crown
    belly.cube((-12, 8, -11), (24, 6.5, 19), MOUTH)
    belly.cube((-13.5, 12.8, -12.6), (27, 3.4, 22.6), GLUT_FOLD)        # upper lip
    for i, x in enumerate(range(-11, 12, 2)):                          # upper fangs hang in front of the lower lip
        ln = 2.0 + ((i * 5) % 3) * 0.8
        belly.cube((x - 0.5, 12.9 - ln, -12.9), (1.0, ln, 1.0), FANG)
        belly.cube((x - 0.3, 12.9 - ln - 0.6, -12.8), (0.6, 0.6, 0.6), FANG)
    for s in (1, -1):
        for z in (-9, -5, -1, 3):
            belly.cube((s * 12.2 - 0.5, 11.2, z), (1.0, 1.7, 1.0), FANG)
    eye = {"iris": (120, 255, 120), "rmin": 0.05, "rmax": 0.09}
    belly.cube((-14.5, 16, -13), (29, 8.4, 24), GLUT, decals={
        "north": [("eyes", 6, 31, dict(eye, region=(0.04, 0.08, 0.96, 0.85)))],
        "east": [("mouth", 0.5, 0.5, 0.55, 0.32, {"tooth": 2}), ("eyes", 2, 7, dict(eye, region=(0.1, 0.05, 0.9, 0.3)))],
        "west": [("mouth", 0.5, 0.5, 0.55, 0.32, {"tooth": 2}), ("eyes", 2, 9, dict(eye, region=(0.1, 0.05, 0.9, 0.3)))]})
    for s in (1, -1):   # love handles
        belly.cube((xo(s, 14.5, 1.2), 16.6, -10), (1.2, 6, 17), GLUT_FOLD)
    belly.cube((-14, 15.2, -13.3), (28, 1.4, 1), GLUT_FOLD)                 # a fold of fat over the lip
    belly.cube((-13.5, 24.4, -12), (27, 3.6, 22), GLUT, decals={"north": [("eyes", 3, 41, dict(eye, region=(0.1, 0.1, 0.9, 0.9)))]})
    belly.cube((-11.5, 28, -10), (23, 2.6, 18), GLUT_PALE)
    belly.cube((-8, 30.6, -7), (16, 1.6, 12), GLUT_PALE)
    for k, (x, z, r) in enumerate(((-7, 2, 2.6), (6, -2, 2.2), (2, 5, 3), (-3, -5, 1.6), (9, 6, 2.2), (-10, -4, 1.8))):
        y = 32.2 if abs(x) < 8 and abs(z) < 6 else 30.6
        belly.cube((x - r / 2, y, z - r / 2), (r, r * 0.7, r), BOIL)
    for x, ln in ((-8, 3.0), (-2, 4.6), (4, 2.2), (10, 3.6)):          # strings of drool off the teeth
        belly.cube((x - 0.2, 10.4 - ln, -13.0), (0.4, ln, 0.4), DROOL)
    for i, (x, z, h) in enumerate(((-6, -4, 5), (-1.5, -6, 7), (3.5, -3, 4), (7.5, 1, 6))):
        st = belly.bone(f"stalk{i}", [x, 31, z])
        st.cube((x - 0.75, 31, z - 0.75), (1.5, h, 1.5), GLUT)
        st.cube((x - 1.0, 31 + h * 0.45, z - 1.0), (2, 1, 2), GLUT_FOLD)
        st.cube((x - 1.7, 31 + h, z - 1.7), (3.4, 3.4, 3.4), SCLERA, decals={"north": [("eye", 0.5, 0.5, 0.38, {"iris": (90, 255, 110), "sclera": None, "pupil": "slit"})]})
    for s, n in SIDES:
        arm = belly.bone("arm_" + n, [15 * s, 20, -6])
        arm.cube((xo(s, 14, 3), 13, -7.5), (3, 7, 3), GLUT, rot=[0, 0, 12 * s], pivot=[15 * s, 20, -6])
        arm.cube((xo(s, 13.8, 3.4), 18.4, -7.7), (3.4, 2, 3.4), GLUT_FOLD, rot=[0, 0, 12 * s], pivot=[15 * s, 20, -6])
        for k in range(3):
            arm.cube((xo(s, 14.3 + k * 0.9, 0.5), 10.6, -7.3), (0.5, 3, 0.5), CLAW, rot=[0, 0, 12 * s], pivot=[15 * s, 20, -6])

    idle = m.anim("idle", 2.4)
    idle.wave("belly", "scale", amp=(0.03, 0.035, 0.03), offset=(1, 1, 1))
    idle.wave("jaw", amp=(4, 0, 0), offset=(-7, 0, 0), cycles=2)
    idle.wave("tongue", amp=(6, 6, 0), cycles=2, phase=0.2)
    for i in range(4):
        idle.wave(f"stalk{i}", amp=(10, 0, 12), phase=i * 0.27)
    for s, n in SIDES:
        idle.wave("arm_" + n, amp=(10, 0, 0), phase=0.5 * (s > 0))
    walk = m.anim("walk", 1.2)
    for i in range(4):
        walk.wave(f"leg{i}", amp=(26, 0, 0), phase=0.5 * (i in (1, 2)))
    walk.wave("belly", amp=(0, 0, 5))
    walk.wave("body", "position", amp=(0, 0.9, 0), cycles=2, shape="abs")
    walk.wave("belly", "scale", amp=(0.03, -0.03, 0.03), offset=(1, 1, 1), cycles=2, shape="abs")
    walk.wave("jaw", amp=(4, 0, 0), offset=(-6, 0, 0), cycles=2)
    walk.wave("tongue", amp=(10, 4, 0), cycles=2, phase=0.25)
    for i in range(4):
        walk.wave(f"stalk{i}", amp=(14, 0, 10), phase=i * 0.27, cycles=2)
    a = m.anim("attack", 0.6, loop=False)
    a.rot("jaw", {0: [-7, 0, 0], 0.22: [-46, 0, 0], 0.34: [0, 0, 0], 0.6: [-7, 0, 0]})
    a.rot("tongue", {0: [0, 0, 0], 0.22: [-20, 0, 0], 0.34: [10, 0, 0], 0.6: [0, 0, 0]})
    a.rot("belly", {0: [0, 0, 0], 0.22: [10, 0, 0], 0.34: [-8, 0, 0], 0.6: [0, 0, 0]})
    a.pos("belly", {0: [0, 0, 0], 0.22: [0, 0, 2], 0.34: [0, 0, -3], 0.6: [0, 0, 0]})
    sl = m.anim("slam", 0.9, loop=False)
    sl.pos("body", {0: [0, 0, 0], 0.2: [0, -2, 0], 0.45: [0, 7, 0], 0.62: [0, -1.5, 0], 0.9: [0, 0, 0]})
    sl.scale("belly", {0: [1, 1, 1], 0.2: [1.1, 0.85, 1.1], 0.45: [0.94, 1.1, 0.94], 0.62: [1.2, 0.8, 1.2], 0.9: [1, 1, 1]})
    sl.rot("jaw", {0: [-7, 0, 0], 0.45: [-28, 0, 0], 0.62: [-10, 0, 0], 0.9: [-7, 0, 0]})
    for s, n in SIDES:
        sl.rot("arm_" + n, {0: [0, 0, 0], 0.45: [0, 0, 60 * s], 0.62: [0, 0, -10 * s], 0.9: [0, 0, 0]})
    return m


def teke_teke():
    m = Model("teke_teke", 17)
    body = m.bone("body", None, [0, 4, 0])
    torso = body.bone("torso", [0, 3, 2], rot=[-58, 0, 0])
    torso.cube((-3.5, 3, 0), (7, 8, 4), UNIFORM_RAG)
    torso.cube((-3.8, 9, -0.3), (7.6, 2, 4.6), LACE.variant(base=(220, 222, 226)), decals={"north": [("rect", 0.4, 0.3, 0.6, 1, (170, 30, 40))]})
    torso.cube((-3, 1.5, 0.5), (6, 1.6, 3), GORE)
    head = torso.bone("head", [0, 11, 2], rot=[58, 0, 0])
    skull = head.bone("skull", [0, 11, 2])
    skull.cube((-2.5, 11, -0.5), (5, 5, 5), PALE, decals={"north": [("eye", 0.68, 0.42, 0.13, {"iris": (255, 30, 30), "sclera": (220, 210, 200), "pupil": "dot"}),
                                                              ("mouth", 0.5, 0.8, 0.6, 0.18, {"tooth": 2})]})
    skull.cube((-2.9, 8.5, -1.0), (5.8, 7.8, 0.4), HAIR_RAG, decals={"north": [("rect", 0.56, 0.28, 0.82, 0.56, None, {"cut": True})],
                                                                     "south": [("rect", 0.18, 0.28, 0.44, 0.56, None, {"cut": True})]})
    skull.cube((-2.9, 16, -0.9), (5.8, 0.9, 6.2), HAIR)
    skull.cube((-2.9, 4.5, 4.6), (5.8, 11.8, 0.7), HAIR_RAG)
    for s, n in SIDES:
        skull.cube((xo(s, 2.6, 0.5), 7.5, -0.8), (0.5, 8.6, 5.6), HAIR_RAG)
        arm = body.bone("arm_" + n, [4.2 * s, 7, -3.5], rot=[22, 0, -6 * s])
        arm.cube((xo(s, 3.2, 2), 3, -4.5), (2, 4.5, 2), UNIFORM)
        arm.cube((xo(s, 3.3, 1.8), 0.8, -4.4), (1.8, 2.5, 1.8), PALE)
        arm.cube((xo(s, 3, 2.4), 0, -6.3), (2.4, 1, 3), PALE)
        for k in range(3):
            arm.cube((xo(s, 3.05 + k * 0.85, 0.45), 0, -7.6), (0.45, 0.6, 1.4), CLAW)

    idle = m.anim("idle", 2.0)
    idle.wave("torso", amp=(3, 0, 0))
    idle.rot("skull", {0: [0, 0, 0], 1.1: [0, 0, 0], 1.14: [0, 0, -22], 1.6: [0, 0, -22], 1.64: [0, 0, 0], 2.0: [0, 0, 0]})
    for s, n in SIDES:
        idle.wave("arm_" + n, amp=(4, 0, 0), phase=0.3 * s)
    walk = m.anim("walk", 0.4)
    for s, n in SIDES:
        walk.wave("arm_" + n, amp=(42, 0, 0), phase=0 if s > 0 else 0.5)
    walk.wave("body", amp=(0, 0, 8))
    walk.wave("body", "position", amp=(0, 0.6, 0), cycles=2, shape="abs")
    walk.wave("skull", amp=(0, 0, 10), cycles=2)
    a = m.anim("attack", 0.5, loop=False)
    for s, n in SIDES:
        a.rot("arm_" + n, {0: [0, 0, 0], 0.15: [-60, 0, 0], 0.3: [100, 0, 10 * s], 0.5: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.15: [20, 0, 0], 0.3: [-15, 0, 0], 0.5: [0, 0, 0]})
    d = m.anim("dash", 0.6, loop=False)
    for s, n in SIDES:
        d.rot("arm_" + n, {0: [0, 0, 0], 0.15: [-70, 0, 15 * s], 0.45: [-70, 0, 15 * s], 0.6: [0, 0, 0]})
    d.rot("torso", {0: [0, 0, 0], 0.15: [-20, 0, 0], 0.45: [-20, 0, 0], 0.6: [0, 0, 0]})
    d.pos("body", {0: [0, 0, 0], 0.15: [0, -1.5, 0], 0.45: [0, -1.5, 0], 0.6: [0, 0, 0]})
    return m


def rokurokubi():
    m = Model("rokurokubi", 18)
    body = m.bone("body", None, [0, 14, 0])
    for s, n in SIDES:
        f = body.bone("foot_" + n, [1.4 * s, 1, 0])
        f.cube((xo(s, 0.4, 2), 0, -1.6), (2, 1, 3), BONE)
    body.cube((-3.5, 1, -2.5), (7, 13, 5), KIMONO_HEM)
    torso = body.bone("torso", [0, 14, 0])
    torso.cube((-3.7, 12.5, -2.7), (7.4, 3, 5.4), OBI)
    torso.cube((-3, 15.5, -2), (6, 7, 4), KIMONO, decals={"north": [("line", [(0.2, 0), (0.5, 0.7)], (226, 220, 210), 2), ("line", [(0.8, 0), (0.5, 0.7)], (226, 220, 210), 2)]})
    for s, n in SIDES:
        arm = torso.bone("arm_" + n, [3.5 * s, 21.5, 0], rot=[25, 0, 0])
        arm.cube((xo(s, 3, 3), 13, -2), (3, 8.5, 4), KIMONO_HEM)
        arm.cube((xo(s, 3.6, 1.6), 11.5, -0.8), (1.6, 2, 1.6), PALE)
    rest = [-14, -22, 30, 28, -18]
    p = torso
    for i in range(5):
        y = 22 + 4 * i
        b = p.bone(f"neck{i}", [0, y, 0], rot=[rest[i], 0, 0])
        b.cube((-1, y, -1), (2, 4.2, 2), PALE, decals={"north": [("rect", 0, 0.45, 1, 0.55, (176, 160, 156))]})
        p = b
    head = p.bone("head", [0, 42, 0], rot=[-sum(rest), 0, 0])
    skull = head.bone("skull", [0, 42, 0])
    skull.cube((-3, 42, -3), (6, 7, 6), PALE, decals={"north": [
        ("eye", 0.3, 0.45, 0.1, {"iris": (255, 40, 40), "sclera": (24, 10, 14), "pupil": None}),
        ("eye", 0.7, 0.45, 0.1, {"iris": (255, 40, 40), "sclera": (24, 10, 14), "pupil": None}),
        ("mouth", 0.5, 0.78, 0.36, 0.12, {"teeth": (20, 20, 22), "inside": (120, 20, 30), "tooth": 1}),
    ]})
    skull.cube((-3.3, 43, 1.6), (6.6, 6.3, 1.8), HAIR)
    skull.cube((-3.3, 48.8, -3.3), (6.6, 1.4, 6.6), HAIR)
    skull.cube((-3.4, 47.2, -3.4), (6.8, 1.8, 1), HAIR)
    for s, n in SIDES:
        skull.cube((xo(s, 3, 0.5), 44, -2.8), (0.5, 5, 5), HAIR)
    skull.cube((-2.2, 50, -1.2), (4.4, 3, 4), HAIR)
    skull.cube((-4.5, 51.2, 0.4), (9, 0.5, 0.5), GOLD, rot=[0, 0, -12])
    skull.cube((-0.25, 51, -2.2), (0.5, 0.5, 5.5), GOLD, rot=[25, 0, 0])

    idle = m.anim("idle", 3.0)
    for i in range(5):
        idle.wave(f"neck{i}", amp=(5, 0, 7), phase=i * 0.12)
    idle.wave("skull", amp=(0, 14, 6), phase=0.6)
    walk = m.anim("walk", 1.2)
    for s, n in SIDES:
        walk.wave("foot_" + n, "position", amp=(0, 0, 1.6), phase=0 if s > 0 else 0.5)
    walk.wave("body", amp=(0, 0, 3))
    for i in range(5):
        walk.wave(f"neck{i}", amp=(4, 0, 6), phase=i * 0.15)
    a = m.anim("attack", 0.8, loop=False)
    back = {i: [rest[i] * 0 + 12, 0, 0] for i in range(5)}
    a.rot("neck0", {0: [0, 0, 0], 0.2: [22, 0, 0], 0.38: [-62, 0, 0], 0.6: [-62, 0, 0], 0.8: [0, 0, 0]})
    for i in range(1, 5):
        a.rot(f"neck{i}", {0: [0, 0, 0], 0.2: [8, 0, 0], 0.38: [-rest[i], 0, 0], 0.6: [-rest[i], 0, 0], 0.8: [0, 0, 0]})
        a.pos(f"neck{i}", {0: [0, 0, 0], 0.2: [0, 0, 0], 0.38: [0, 11, 0], 0.6: [0, 11, 0], 0.8: [0, 0, 0]})
    a.rot("skull", {0: [0, 0, 0], 0.38: [-sum(-rest[i] for i in range(1, 5)) * 0 + 62 - rest[0] * 0, 0, 0], 0.6: [62, 0, 0], 0.8: [0, 0, 0]})
    a.pos("head", {0: [0, 0, 0], 0.38: [0, 6, 0], 0.6: [0, 6, 0], 0.8: [0, 0, 0]})
    for s, n in SIDES:
        a.rot("arm_" + n, {0: [0, 0, 0], 0.38: [-20, 0, 25 * s], 0.6: [-20, 0, 25 * s], 0.8: [0, 0, 0]})
    return m


# ================================================================== Grade 1

def kuchisake_onna():
    m = Model("kuchisake_onna", 19)
    STOCK = Mat((44, 40, 48), (28, 26, 30), noise=0.06)
    body = m.bone("body", None, [0, 15, 0])
    for s, n in SIDES:
        leg = body.bone("leg_" + n, [1.25 * s, 15, 0])
        leg.cube((xo(s, 0.5, 1.5), 1, -0.75), (1.5, 14, 1.5), STOCK)
        leg.cube((xo(s, 0.3, 1.9), 0, -1.5), (1.9, 1.3, 2.6), SHOE)
    skirt = body.bone("skirt", [0, 18, 0])
    skirt.cube((-4.3, 8, -3.2), (8.6, 10, 6.4), RED_HEM)
    torso = body.bone("torso", [0, 18, 0])
    torso.cube((-3.5, 18, -2), (7, 10, 4), RED_COAT, decals={"north": [("rect", 0.47, 0.1, 0.53, 1, (90, 14, 20)),
                                                                      ("rect", 0.36, 0.5, 0.42, 0.56, (30, 20, 20)), ("rect", 0.36, 0.25, 0.42, 0.31, (30, 20, 20))]})
    torso.cube((-3.6, 19, -2.1), (7.2, 1.2, 4.2), SHOE)
    torso.cube((-3.2, 27.2, -2.5), (6.4, 2.2, 5), RED_COAT.variant(base=(120, 20, 26)))
    for s, n in SIDES:
        arm = torso.bone("arm_" + n, [4.4 * s, 27.5, 0], rot=[18 if s < 0 else 0, 0, 3 * s])
        arm.cube((xo(s, 3.5, 2), 15, -1), (2, 12.5, 2), RED_COAT)
        hand = arm.bone("hand_" + n, [4.5 * s, 15, 0])
        hand.cube((xo(s, 3.75, 1.5), 12.5, -0.75), (1.5, 2.6, 1.5), PALE)
        for k in range(2):
            hand.cube((xo(s, 3.9 + k * 0.8, 0.4), 10, -0.5), (0.4, 2.6, 0.4), PALE)
    sc = m.get("hand_r").bone("scissors", [-4.5, 13.2, 0])
    sc.cube((-6.2, 12.4, -0.6), (1.6, 1.6, 1.2), RED_COAT.variant(base=(70, 16, 22)))
    sc.cube((-4.0, 12.4, -0.6), (1.6, 1.6, 1.2), RED_COAT.variant(base=(70, 16, 22)))
    ba = sc.bone("blade_a", [-4.5, 13.2, -0.5])
    ba.cube((-4.9, 12.7, -14.5), (0.5, 1.3, 14), METAL)
    bb = sc.bone("blade_b", [-4.5, 13.2, -0.5])
    bb.cube((-4.4, 12.5, -14.5), (0.5, 1.3, 14), METAL)
    head = torso.bone("head", [0, 29, 0])
    skull = head.bone("skull", [0, 29, 0])
    skull.cube((-0.75, 28.5, -0.75), (1.5, 1.5, 1.5), PALE)
    skull.cube((-3, 29.5, -3), (6, 7, 6), PALE, decals={"north": [
        ("eye", 0.3, 0.42, 0.12, {"iris": (255, 30, 30), "sclera": (226, 214, 204), "pupil": "dot", "lid": (60, 30, 40)}),
        ("eye", 0.7, 0.42, 0.12, {"iris": (255, 30, 30), "sclera": (226, 214, 204), "pupil": "dot", "lid": (60, 30, 40)}),
        ("line", [(0.18, 0.3), (0.42, 0.34)], (30, 20, 24), 1), ("line", [(0.82, 0.3), (0.58, 0.34)], (30, 20, 24), 1)]})
    skull.cube((-3.15, 29.7, -3.3), (6.3, 3, 0.5), MASK, decals={"north": [("line", [(0.0, 0.5), (0.15, 0.62), (0.5, 0.66), (0.85, 0.62), (1.0, 0.5)], (170, 20, 30), 1)]})
    for s, n in SIDES:
        skull.cube((xo(s, 3.05, 0.1), 31.6, -3), (0.1, 0.3, 3.5), MASK)
        skull.cube((xo(s, 3, 0.8), 29.5, -2.6), (0.8, 7.6, 5.2), HAIR_RAG)
    skull.cube((-3.5, 36.5, -3.4), (7, 1.2, 6.8), HAIR)
    skull.cube((-3.3, 34.4, -3.5), (6.6, 2.2, 0.6), HAIR_RAG)
    hb = skull.bone("hair", [0, 36, 2.5])
    hb.cube((-3.6, 21, 2.4), (7.2, 15.5, 1.4), HAIR_RAG)

    idle = m.anim("idle", 3.0)
    idle.rot("skull", {0: [0, 0, 0], 1.2: [0, 0, 18], 2.2: [0, 0, 18], 3.0: [0, 0, 0]})
    idle.rot("blade_a", {0: [0, 0, 0], 2.3: [0, 0, 0], 2.4: [0, 14, 0], 2.5: [0, 0, 0], 3.0: [0, 0, 0]})
    idle.rot("blade_b", {0: [0, 0, 0], 2.3: [0, 0, 0], 2.4: [0, -14, 0], 2.5: [0, 0, 0], 3.0: [0, 0, 0]})
    idle.wave("hair", amp=(3, 0, 1.5))
    walk = m.anim("walk", 1.2)
    walk.wave("leg_l", amp=(22, 0, 0))
    walk.wave("leg_r", amp=(22, 0, 0), phase=0.5)
    walk.wave("arm_l", amp=(10, 0, 0), phase=0.5)
    walk.wave("arm_r", amp=(5, 0, 0))
    walk.wave("skirt", amp=(0, 0, 2.5))
    walk.wave("hair", amp=(6, 0, 0), offset=(5, 0, 0), cycles=2)
    walk.wave("skull", amp=(0, 0, 4))
    a = m.anim("attack", 0.6, loop=False)
    a.rot("arm_r", {0: [0, 0, 0], 0.15: [55, -25, 0], 0.32: [85, 10, 0], 0.6: [0, 0, 0]})
    a.rot("blade_a", {0: [0, 0, 0], 0.15: [0, 22, 0], 0.32: [0, -2, 0], 0.6: [0, 0, 0]})
    a.rot("blade_b", {0: [0, 0, 0], 0.15: [0, -22, 0], 0.32: [0, 2, 0], 0.6: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.15: [0, 20, 0], 0.32: [-8, -15, 0], 0.6: [0, 0, 0]})
    b = m.anim("blink", 0.4, loop=False)
    b.rot("skull", {0: [0, 0, 0], 0.06: [0, 0, 45], 0.2: [0, 0, -30], 0.4: [0, 0, 0]})
    b.rot("torso", {0: [0, 0, 0], 0.06: [-25, 0, 0], 0.2: [10, 0, 0], 0.4: [0, 0, 0]})
    return m


def tsuchigumo():
    m = Model("tsuchigumo", 20)
    root = m.bone("root", None, [0, 9, 0])
    root.cube((-5, 6, -8), (10, 6, 9), CHITIN)
    ab = root.bone("abdomen", [0, 9, 1], rot=[12, 0, 0])
    ab.cube((-7, 5.5, 1), (14, 10, 15), CHITIN_BAND, decals={"up": [("line", [(0.5, 0.1), (0.5, 0.9)], (210, 196, 160), 2),
                                                                   ("eyes", 4, 77, {"iris": (255, 60, 40), "rmin": 0.05, "rmax": 0.08, "sclera": (40, 20, 20)})]})
    ab.cube((-5, 7, 15.5), (10, 7, 2), CHITIN)
    ab.cube((-1.5, 8, 17.4), (3, 3, 1), CLAW)
    head = root.bone("head", [0, 10, -8])
    mask = head.bone("mask", [0, 10, -8])
    MASKB = MASK.variant(base=(224, 212, 190), patterns=[("veins", {"count": 1, "color": (150, 120, 110), "length": 8})])
    mask.cube((-4.5, 5.5, -10), (9, 8.5, 2), MASKB, decals={"north": [
        ("eye", 0.27, 0.36, 0.13, {"iris": (255, 40, 30), "sclera": (20, 8, 8), "pupil": "slit"}),
        ("eye", 0.73, 0.36, 0.13, {"iris": (255, 40, 30), "sclera": (20, 8, 8), "pupil": "slit"}),
        ("eye", 0.42, 0.14, 0.06, {"iris": (255, 60, 40), "sclera": None}), ("eye", 0.58, 0.14, 0.06, {"iris": (255, 60, 40), "sclera": None}),
        ("line", [(0.12, 0.2), (0.4, 0.3)], (120, 20, 30), 1), ("line", [(0.88, 0.2), (0.6, 0.3)], (120, 20, 30), 1),
        ("mouth", 0.5, 0.76, 0.66, 0.24, {"tooth": 2}),
    ]})
    for s, n in SIDES:
        HORN = BONE.variant(base=(120, 104, 84), alt=(70, 58, 46))
        mask.cube((xo(s, 3.4, 1.6), 12.6, -9.8), (1.6, 2.6, 1.6), HORN, rot=[-10, 0, -55 * s], pivot=[4.2 * s, 13.2, -9])
        mask.cube((xo(s, 5.6, 1.1), 13.8, -9.6), (1.1, 2.2, 1.1), HORN, rot=[-15, 0, -20 * s], pivot=[6.1 * s, 14, -9])
        fg = mask.bone("fang_" + n, [1.8 * s, 6, -9.5])
        fg.cube((xo(s, 1.1, 1.4), 3, -10.3), (1.4, 3.2, 1.4), CHITIN)
        fg.cube((xo(s, 1.3, 1), 1.6, -10.1), (1, 1.6, 1), BONE)
    yaws = [38, 12, -12, -38]
    for i, z in enumerate((-6.8, -4.4, -2, 0.2)):
        for s, n in SIDES:
            lg = root.bone(f"leg{i}_{n}", [4.5 * s, 9, z], rot=[0, yaws[i] * s, 30 * s])
            lg.cube((xo(s, 4.5, 11), 8.2, z - 0.8), (11, 1.6, 1.6), CHITIN_BAND.variant(patterns=[("bands", {"period": 4, "dark": 0.6, "vertical": True})]))
            kn = lg.bone(f"knee{i}_{n}", [15.5 * s, 9, z], rot=[0, 0, -45 * s])
            kn.cube((15.5 * s - 0.65, -6, z - 0.65), (1.3, 15, 1.3), CHITIN)
            kn.cube((15.5 * s - 0.35, -7.5, z - 0.35), (0.7, 1.6, 0.7), BONE)

    idle = m.anim("idle", 2.0)
    idle.wave("abdomen", amp=(3, 0, 0))
    idle.wave("abdomen", "scale", amp=(0.03, 0.04, 0.03), offset=(1, 1, 1))
    for s, n in SIDES:
        idle.wave("fang_" + n, amp=(10, 0, 0), cycles=3, phase=0.5 * (s > 0))
    idle.wave("mask", amp=(0, 6, 4), phase=0.3)
    walk = m.anim("walk", 0.6)
    for i in range(4):
        for s, n in SIDES:
            ph = 0.5 * ((i + (s < 0)) % 2)
            walk.wave(f"leg{i}_{n}", amp=(0, 14 * s, 0), phase=ph)
            walk.wave(f"leg{i}_{n}", amp=(0, 0, 12 * s), phase=ph + 0.25)
    walk.wave("root", "position", amp=(0, 0.5, 0), cycles=2)
    a = m.anim("attack", 0.6, loop=False)
    a.rot("root", {0: [0, 0, 0], 0.2: [24, 0, 0], 0.35: [-8, 0, 0], 0.6: [0, 0, 0]})
    for s, n in SIDES:
        a.rot(f"leg0_{n}", {0: [0, 0, 0], 0.2: [0, -20 * s, 45 * s], 0.35: [0, 10 * s, -15 * s], 0.6: [0, 0, 0]})
        a.rot("fang_" + n, {0: [0, 0, 0], 0.2: [-30, 0, 0], 0.35: [20, 0, 0], 0.6: [0, 0, 0]})
    w = m.anim("web", 0.8, loop=False)
    w.rot("abdomen", {0: [0, 0, 0], 0.3: [-40, 0, 0], 0.55: [-40, 0, 0], 0.8: [0, 0, 0]})
    w.rot("root", {0: [0, 0, 0], 0.3: [-10, 0, 0], 0.55: [-10, 0, 0], 0.8: [0, 0, 0]})
    w.scale("abdomen", {0: [1, 1, 1], 0.4: [1.1, 0.9, 1.1], 0.5: [0.95, 1.05, 0.95], 0.8: [1, 1, 1]})
    return m


# ================================================================== Special grade

def finger_bearer():
    m = Model("finger_bearer", 21)
    FINGER = Mat((150, 110, 90), (100, 70, 60), noise=0.12, patterns=[("bands", {"period": 3, "dark": 0.7})])
    body = m.bone("body", None, [0, 14, 0])
    for s, n in SIDES:
        leg = body.bone("leg_" + n, [5 * s, 14, 0], rot=[0, 0, 8 * s])
        leg.cube((xo(s, 2.5, 5.5), 7, -3), (5.5, 8, 6), DARKHIDE)
        kn = leg.bone("knee_" + n, [5.3 * s, 7.5, 0], rot=[0, 0, -8 * s])
        kn.cube((xo(s, 2.8, 5), 1.5, -2.5), (5, 7, 5), DARKHIDE)
        kn.cube((xo(s, 2.3, 6), 0, -5.5), (6, 2, 7.5), DARKHIDE)
        for k in range(3):
            kn.cube((xo(s, 2.5 + k * 2, 1.2), 0, -7.2), (1.2, 1.4, 2), BONE)
    torso = body.bone("torso", [0, 14, 0], rot=[-16, 0, 0])
    torso.cube((-8, 13, -6), (16, 11, 11), DARKHIDE, decals={"north": [("mouth", 0.5, 0.55, 0.72, 0.36, {"tooth": 3}),
                                                                      ("eyes", 3, 51, {"iris": (255, 40, 40), "rmin": 0.05, "rmax": 0.07, "region": (0.05, 0.05, 0.95, 0.3)})]})
    torso.cube((-10.5, 23, -6.5), (21, 11, 12), DARKHIDE, decals={"north": [
        ("mouth", 0.24, 0.66, 0.3, 0.26, {"tooth": 2}), ("mouth", 0.78, 0.6, 0.26, 0.22, {"tooth": 2}),
        ("rect", 0.42, 0.18, 0.58, 0.62, (255, 40, 50), {"glowing": True}), ("rect", 0.45, 0.22, 0.55, 0.58, (255, 170, 160), {"glowing": True}),
        ("eyes", 4, 52, {"iris": (255, 40, 40), "rmin": 0.04, "rmax": 0.06, "region": (0.05, 0.05, 0.4, 0.4)})]})
    torso.cube((-0.9, 26.5, -8.2), (1.8, 4.2, 2), FINGER)
    torso.cube((-0.75, 30.4, -8.0), (1.5, 1.2, 1.6), BONE)
    for s, n in SIDES:
        torso.cube((xo(s, 6.5, 7), 30, -4.5), (7, 5.5, 8.5), DARKHIDE)
    for k in range(5):
        torso.cube((-0.8, 17 + k * 3.6, 4.6), (1.6, 2.8, 2.6), BONE, rot=[35, 0, 0], pivot=[0, 17 + k * 3.6, 5])
    head = torso.bone("head", [0, 34, -3], rot=[16, 0, 0])
    skull = head.bone("skull", [0, 34, -3])
    skull.cube((-4.5, 33.5, -10.5), (9, 7, 9), DARKHIDE, decals={"north": [("eyes", 7, 53, {"iris": (255, 30, 30), "sclera": (20, 6, 10), "pupil": "slit", "rmin": 0.07, "rmax": 0.12, "region": (0.05, 0.05, 0.95, 0.62)})]})
    skull.cube((-5, 38.5, -11), (10, 2, 3), DARKHIDE)
    skull.cube((-4, 32, -10.4), (8, 2, 7), MOUTH)
    skull.cube((-4, 32, -10.55), (8, 1.6, 0), TEETH)
    for s, n in SIDES:
        skull.cube((xo(s, 4, 1.6), 39, -6), (1.6, 4.5, 1.6), BONE, rot=[-25, 0, -20 * s], pivot=[4.8 * s, 39, -5])
    jaw = skull.bone("jaw", [0, 33.5, -3])
    jaw.cube((-4.2, 30.5, -10.7), (8.4, 3, 8), DARKHIDE)
    jaw.cube((-3.8, 33.5, -10.8), (7.6, 1.6, 0), TEETH_UP)
    for s, n in SIDES:
        arm = torso.bone("arm_" + n, [11.5 * s, 31.5, 0], rot=[16, 0, 6 * s])
        arm.cube((xo(s, 9.5, 5.5), 20, -2.75), (5.5, 11.5, 5.5), DARKHIDE)
        fa = arm.bone("fore_" + n, [12.3 * s, 20.5, 0])
        fa.cube((xo(s, 9, 6.6), 9, -3.3), (6.6, 12, 6.6), DARKHIDE, decals={"north": [("mouth", 0.5, 0.5, 0.6, 0.3, {"tooth": 2})]})
        fa.cube((xo(s, 9.2, 6.2), 5, -3.6), (6.2, 4, 7), DARKHIDE)
        for k in range(3):
            fa.cube((xo(s, 9.5 + k * 2.1, 1.1), 1.5, -3.4 + k * 0.6), (1.1, 4, 1.1), CLAW, rot=[-15, 0, 0], pivot=[0, 5, 0])

    idle = m.anim("idle", 3.0)
    idle.wave("torso", amp=(2.5, 0, 0))
    idle.wave("torso", "scale", amp=(0.02, 0.025, 0.02), offset=(1, 1, 1))
    idle.wave("jaw", amp=(5, 0, 0), offset=(-5, 0, 0), cycles=2)
    for s, n in SIDES:
        idle.wave("arm_" + n, amp=(3, 0, 2 * s), phase=0.5 * (s > 0))
    walk = m.anim("walk", 1.6)
    for s, n in SIDES:
        ph = 0 if s > 0 else 0.5
        walk.wave("leg_" + n, amp=(20, 0, 0), phase=ph)
        walk.wave("knee_" + n, amp=(12, 0, 0), offset=(-12, 0, 0), phase=ph + 0.25)
        walk.wave("arm_" + n, amp=(16, 0, 0), phase=ph + 0.5)
    walk.wave("torso", amp=(0, 4, 4))
    walk.wave("body", "position", amp=(0, 1, 0), cycles=2, shape="abs")
    a = m.anim("attack", 0.9, loop=False)
    for s, n in SIDES:
        a.rot("arm_" + n, {0: [0, 0, 0], 0.35: [150, 0, -12 * s], 0.55: [35, 0, 6 * s], 0.9: [0, 0, 0]})
        a.rot("fore_" + n, {0: [0, 0, 0], 0.35: [-30, 0, 0], 0.55: [0, 0, 0], 0.9: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.35: [12, 0, 0], 0.55: [-16, 0, 0], 0.9: [0, 0, 0]})
    a.rot("jaw", {0: [0, 0, 0], 0.35: [-30, 0, 0], 0.55: [-10, 0, 0], 0.9: [0, 0, 0]})
    b = m.anim("beam", 1.4, loop=False)
    b.rot("torso", {0: [0, 0, 0], 0.8: [14, 0, 0], 1.0: [-8, 0, 0], 1.3: [-8, 0, 0], 1.4: [0, 0, 0]})
    b.rot("skull", {0: [0, 0, 0], 0.8: [18, 0, 0], 1.0: [-6, 0, 0], 1.3: [-6, 0, 0], 1.4: [0, 0, 0]})
    b.rot("jaw", {0: [0, 0, 0], 0.8: [-18, 0, 0], 1.0: [-48, 0, 0], 1.3: [-48, 0, 0], 1.4: [0, 0, 0]})
    for s, n in SIDES:
        b.rot("arm_" + n, {0: [0, 0, 0], 0.8: [-15, 0, 40 * s], 1.3: [-15, 0, 40 * s], 1.4: [0, 0, 0]})
    sm = m.anim("summon", 1.2, loop=False)
    for s, n in SIDES:
        sm.rot("arm_" + n, {0: [0, 0, 0], 0.4: [40, 0, 75 * s], 0.9: [40, 0, 75 * s], 1.2: [0, 0, 0]})
    sm.rot("skull", {0: [0, 0, 0], 0.4: [30, 0, 0], 0.9: [30, 0, 0], 1.2: [0, 0, 0]})
    sm.rot("jaw", {0: [0, 0, 0], 0.4: [-45, 0, 0], 0.9: [-45, 0, 0], 1.2: [0, 0, 0]})
    sm.wave("torso", amp=(0, 0, 3), cycles=6, steps=30)
    return m


def cinder_disaster():
    m = Model("cinder_disaster", 22)
    body = m.bone("body", None, [0, 12, 0])
    for s, n in SIDES:
        leg = body.bone("leg_" + n, [4.5 * s, 12, 0], rot=[14, 0, 0])
        leg.cube((xo(s, 2.5, 4.2), 6, -2.6), (4.2, 7, 5.2), BASALT)
        kn = leg.bone("knee_" + n, [4.6 * s, 6.5, -0.5], rot=[-26, 0, 0])
        kn.cube((xo(s, 2.8, 3.6), 1.2, -2.6), (3.6, 6, 4.2), BASALT_HOT)
        ft = kn.bone("foot_" + n, [4.6 * s, 1.2, -0.5], rot=[12, 0, 0])
        ft.cube((xo(s, 2.2, 4.8), 0, -5), (4.8, 2, 6.5), BASALT)
        for k in range(3):
            ft.cube((xo(s, 2.4 + k * 1.6, 0.9), 0, -6.2), (0.9, 1.1, 1.5), CLAW)
    torso = body.bone("torso", [0, 12, 0], rot=[-22, 0, 0])
    torso.cube((-5, 11, -3.5), (10, 4, 7), BASALT)
    torso.cube((-7.5, 15, -5), (15, 13, 10), BASALT_HOT)
    FURN = MOUTH.variant(base=(255, 140, 30), alt=(255, 210, 90), patterns=[("mottle", {})], edge=0)
    torso.cube((-4.5, 17, -5.6), (9, 7.5, 1), FURN, decals={"north": [("rect", 0, 0, 1, 1, (255, 150, 40), {"glowing": True}),
                                                                     ("rect", 0.2, 0.25, 0.8, 0.75, (255, 230, 150), {"glowing": True})] +
                                                                    [("rect", x, 0, x + 0.09, 1, (34, 28, 26)) for x in (0.0, 0.22, 0.45, 0.68, 0.91)]})
    for s, n in SIDES:
        torso.cube((xo(s, 6, 6), 23.5, -4.8), (6, 5.5, 9.6), BASALT_HOT)
        torso.cube((xo(s, 7.5, 2), 28.5, -2), (2, 3, 2), BASALT, rot=[0, 0, -20 * s])
    for k, (x, z, h) in enumerate(((-3.2, 1.5, 5), (1.2, 2.5, 4), (-0.8, 4, 3.5))):
        v = torso.bone(f"vent{k}", [x + 1.2, 27, z + 1.2], rot=[22, 0, 0])
        v.cube((x, 27, z), (2.4, h, 2.4), BASALT, decals={"up": [("rect", 0.15, 0.15, 0.85, 0.85, (255, 120, 30), {"glowing": True})]})
    head = torso.bone("head", [0, 27.5, -4], rot=[22, 0, 0])
    skull = head.bone("skull", [0, 27.5, -4])
    skull.cube((-3.5, 25.5, -10.5), (7, 6, 7), BASALT, decals={"north": [
        ("line", [(0.12, 0.3), (0.42, 0.42)], (255, 190, 70), 2, {"glowing": True}),
        ("line", [(0.88, 0.3), (0.58, 0.42)], (255, 190, 70), 2, {"glowing": True})]})
    skull.cube((-2.5, 25.8, -12.6), (5, 3.4, 2.2), BASALT)
    skull.cube((-2.2, 25.2, -12.2), (4.4, 0.8, 6), LAVA, decals={"north": [("rect", 0, 0, 1, 1, (255, 170, 60), {"glowing": True})]})
    for s, n in SIDES:
        hn = skull.bone("horn_" + n, [3.5 * s, 30, -7])
        hn.cube((xo(s, 3, 1.8), 29.2, -8), (1.8, 1.8, 7), BASALT, rot=[-28, 14 * s, 0], pivot=[3.9 * s, 30, -7])
        hn.cube((xo(s, 3.6, 1.2), 32.2, -2), (1.2, 1.2, 4.5), BASALT_HOT, rot=[-55, 14 * s, 0], pivot=[4.2 * s, 32.8, -1.5])
    jaw = skull.bone("jaw", [0, 26, -5])
    jaw.cube((-3, 23.6, -11.8), (6, 2, 7), BASALT)
    for s, n in SIDES:
        arm = torso.bone("arm_" + n, [8.5 * s, 26.5, 0], rot=[22, 0, 8 * s])
        arm.cube((xo(s, 7.2, 4.6), 17.5, -2.3), (4.6, 9, 4.6), BASALT)
        fa = arm.bone("fore_" + n, [9.5 * s, 18, 0])
        fa.cube((xo(s, 6.8, 6.4), 7, -3.3), (6.4, 11, 6.6), BASALT_HOT)
        fa.cube((xo(s, 7, 6), 2.5, -3.5), (6, 4.5, 7), BASALT, decals={"north": [("rect", 0.1, 0.1, 0.9, 0.3, (255, 150, 40), {"glowing": True})],
                                                                       "down": [("rect", 0.2, 0.2, 0.8, 0.8, (255, 130, 30), {"glowing": True})]})

    idle = m.anim("idle", 3.0)
    idle.wave("torso", amp=(2.5, 0, 0))
    for k in range(3):
        idle.wave(f"vent{k}", "scale", amp=(0.12, 0.2, 0.12), offset=(1, 1, 1), cycles=2, phase=k * 0.3)
    idle.wave("jaw", amp=(4, 0, 0), offset=(-4, 0, 0))
    for s, n in SIDES:
        idle.wave("arm_" + n, amp=(3, 0, 2 * s), phase=0.5 * (s > 0))
    walk = m.anim("walk", 1.4)
    for s, n in SIDES:
        ph = 0 if s > 0 else 0.5
        walk.wave("leg_" + n, amp=(20, 0, 0), phase=ph)
        walk.wave("knee_" + n, amp=(14, 0, 0), offset=(-6, 0, 0), phase=ph + 0.25)
        walk.wave("arm_" + n, amp=(16, 0, 0), phase=ph + 0.5)
    walk.wave("torso", amp=(0, 5, 4))
    walk.wave("body", "position", amp=(0, 0.9, 0), cycles=2, shape="abs")
    a = m.anim("attack", 0.8, loop=False)
    a.rot("arm_r", {0: [0, 0, 0], 0.3: [100, 40, -30], 0.48: [60, -40, 10], 0.8: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.3: [0, -25, 0], 0.48: [-10, 25, 0], 0.8: [0, 0, 0]})
    f = m.anim("fireball", 0.8, loop=False)
    f.rot("arm_r", {0: [0, 0, 0], 0.28: [-55, 0, -20], 0.45: [140, 0, 0], 0.8: [0, 0, 0]})
    f.rot("torso", {0: [0, 0, 0], 0.28: [10, 20, 0], 0.45: [-15, -15, 0], 0.8: [0, 0, 0]})
    f.rot("jaw", {0: [0, 0, 0], 0.45: [-30, 0, 0], 0.8: [0, 0, 0]})
    e = m.anim("eruption", 1.4, loop=False)
    for s, n in SIDES:
        e.rot("arm_" + n, {0: [0, 0, 0], 0.55: [175, 0, -15 * s], 0.8: [70, 0, 5 * s], 1.15: [70, 0, 5 * s], 1.4: [0, 0, 0]})
    e.rot("torso", {0: [0, 0, 0], 0.55: [15, 0, 0], 0.8: [-32, 0, 0], 1.15: [-32, 0, 0], 1.4: [0, 0, 0]})
    e.pos("body", {0: [0, 0, 0], 0.55: [0, 2, 0], 0.8: [0, -3, 0], 1.15: [0, -3, 0], 1.4: [0, 0, 0]})
    e.rot("jaw", {0: [0, 0, 0], 0.55: [-35, 0, 0], 0.8: [-10, 0, 0], 1.4: [0, 0, 0]})
    return m


def grove_disaster():
    m = Model("grove_disaster", 23)
    PETAL = [Mat((236, 170, 196), (255, 220, 230), noise=0.08, edge=0), Mat((240, 236, 220), (255, 255, 255), noise=0.05, edge=0), Mat((240, 210, 90), (255, 240, 160), noise=0.08, edge=0)]
    body = m.bone("body", None, [0, 22, 0])
    for s, n in SIDES:
        leg = body.bone("leg_" + n, [2.5 * s, 22, 0])
        leg.cube((xo(s, 1.2, 2.6), 12, -1.3), (2.6, 10, 2.6), BARK)
        kn = leg.bone("knee_" + n, [2.5 * s, 12.5, 0])
        kn.cube((xo(s, 1.5, 2), 1.5, -1), (2, 11, 2), BARK)
        for (dx, dz, w, d, ry) in ((0, -4.5, 1, 4.5, 0), (1.5, -0.8, 3.5, 1, 0), (0.2, 0.8, 1, 3.5, 0), (-0.5, -3.5, 1, 3.5, 30 * s)):
            kn.cube((xo(s, 1.7 + dx, w), 0, dz), (w, 1.5, d), BARK, rot=[0, ry, 0] if ry else None, pivot=[2.5 * s, 0.7, 0])
    torso = body.bone("torso", [0, 22, 0], rot=[-6, 0, 0])
    torso.cube((-3, 21, -2), (6, 3, 4), BARK)
    torso.cube((-1, 24, -1), (2, 11, 2), BARK)
    torso.cube((-4.5, 24, -3), (9, 10, 6), WICKER)
    heart = torso.bone("heart", [0, 28.5, 0])
    heart.cube((-1.6, 26.8, -1.4), (3.2, 3.6, 2.8), SEED, decals={"north": [("rect", 0, 0, 1, 1, (240, 230, 130), {"glowing": True})], "south": [("rect", 0, 0, 1, 1, (240, 230, 130), {"glowing": True})],
                                                                 "east": [("rect", 0, 0, 1, 1, (240, 230, 130), {"glowing": True})], "west": [("rect", 0, 0, 1, 1, (240, 230, 130), {"glowing": True})]})
    rng = random.Random(5)
    for s, n in SIDES:
        torso.cube((xo(s, 3, 4.5), 33, -2.8), (4.5, 2, 5.6), MOSS)
        br = torso.bone("branch_" + n, [2.5 * s, 33, 1.5], rot=[-15, 0, -28 * s])
        br.cube((xo(s, 2, 1.3), 33, 0.9), (1.3, 10, 1.3), BARK)
        br.cube((xo(s, 2.2, 0.9), 39, 1.1), (0.9, 5, 0.9), BARK, rot=[0, 0, -40 * s], pivot=[2.6 * s, 39, 1.5])
        br.cube((xo(s, 0.8, 4), 42, -0.5), (4, 3, 4), MOSS)
        br.cube((xo(s, 4.3, 3), 41.5, 0), (3, 2.2, 3), MOSS)
    for k in range(9):
        x, y, z = rng.uniform(-4, 4), rng.uniform(25, 35), rng.uniform(2.6, 3.6)
        torso.cube((x - 0.6, y, z), (1.2, 1.2, 1.2), PETAL[k % 3])
    for k in range(6):
        s = 1 if k % 2 else -1
        torso.cube((xo(s, rng.uniform(2.5, 5.5), 1.1), 35, rng.uniform(-2.5, 1.8)), (1.1, 1, 1.1), PETAL[k % 3])
    head = torso.bone("head", [0, 35, 0])
    cage = head.bone("cage", [0, 35, 0])
    cage.cube((-3, 35, -3), (6, 1, 6), BARK)
    cage.cube((-3, 41.5, -3), (6, 1, 6), BARK)
    for x, z in ((-3, -3), (2, -3), (-3, 2), (2, 2)):
        cage.cube((x, 36, z), (1, 5.5, 1), BARK)
    cage.cube((-0.4, 36, -3.1), (0.8, 5.5, 0.8), BARK)
    cage.cube((-3.1, 38.2, -0.4), (0.8, 0.8, 0.8), BARK)
    cage.cube((2.3, 38.2, -0.4), (0.8, 0.8, 0.8), BARK)
    seed = cage.bone("seed", [0, 38.5, 0])
    seed.cube((-1.2, 37, -1.2), (2.4, 3, 2.4), SEED, decals={f: [("rect", 0, 0, 1, 1, (255, 240, 140), {"glowing": True})] for f in FACES})
    for s, n in SIDES:
        cage.cube((xo(s, 1.2, 1), 42.5, -0.5), (1, 5, 1), BARK, rot=[0, 0, -28 * s], pivot=[1.7 * s, 42.5, 0])
        cage.cube((xo(s, 3.3, 0.8), 46, -0.4), (0.8, 3, 0.8), BARK, rot=[0, 0, -60 * s], pivot=[3.6 * s, 46, 0])
        cage.cube((xo(s, 2.6, 0.7), 47, -0.35), (0.7, 3, 0.7), BARK, rot=[0, 0, -5 * s], pivot=[2.9 * s, 47, 0])
    for s, n in SIDES:
        arm = torso.bone("arm_" + n, [4.8 * s, 33, 0], rot=[0, 0, 8 * s])
        arm.cube((xo(s, 4, 2), 23, -1), (2, 10, 2), BARK)
        fa = arm.bone("fore_" + n, [5 * s, 23.5, 0])
        fa.cube((xo(s, 4.25, 1.5), 14, -0.75), (1.5, 10, 1.5), BARK)
        tn = fa.bone("tendrils_" + n, [5 * s, 14.5, 0])
        for k, (dx, dz) in enumerate(((-0.6, -0.5), (0.5, -0.6), (0.2, 0.5), (-0.5, 0.5))):
            tn.cube((5 * s + dx - 0.25, 6 - k, dz - 0.25), (0.5, 8.5 + k, 0.5), BARK, rot=[(-8 + k * 5), 0, (6 - k * 4) * s], pivot=[5 * s, 14.5, 0])

    idle = m.anim("idle", 4.0)
    idle.wave("body", amp=(0, 0, 2.5))
    idle.wave("torso", amp=(2, 3, 0), phase=0.25)
    for s, n in SIDES:
        idle.wave("branch_" + n, amp=(3, 0, 4 * s), cycles=2, phase=0.3 * s)
        idle.wave("tendrils_" + n, amp=(10, 0, 6 * s), cycles=2, phase=0.2 * s)
    idle.wave("seed", "scale", amp=(0.15, 0.15, 0.15), offset=(1, 1, 1), cycles=2)
    idle.wave("heart", "scale", amp=(0.1, 0.1, 0.1), offset=(1, 1, 1), cycles=4)
    idle.wave("seed", amp=(0, 90, 0), cycles=1)
    walk = m.anim("walk", 1.8)
    for s, n in SIDES:
        ph = 0 if s > 0 else 0.5
        walk.wave("leg_" + n, amp=(18, 0, 0), phase=ph)
        walk.wave("knee_" + n, amp=(10, 0, 0), offset=(-10, 0, 0), phase=ph + 0.25)
        walk.wave("arm_" + n, amp=(12, 0, 0), phase=ph + 0.5)
        walk.wave("tendrils_" + n, amp=(14, 0, 0), phase=ph + 0.7)
    walk.wave("torso", amp=(0, 6, 3))
    walk.wave("seed", "scale", amp=(0.12, 0.12, 0.12), offset=(1, 1, 1), cycles=2)
    a = m.anim("attack", 0.7, loop=False)
    a.rot("arm_r", {0: [0, 0, 0], 0.25: [125, 0, -25], 0.42: [25, 30, 10], 0.7: [0, 0, 0]})
    a.rot("tendrils_r", {0: [0, 0, 0], 0.25: [-40, 0, 0], 0.42: [50, 0, 0], 0.7: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.25: [0, -20, 0], 0.42: [-8, 20, 0], 0.7: [0, 0, 0]})
    r = m.anim("roots", 1.2, loop=False)
    for s, n in SIDES:
        r.rot("arm_" + n, {0: [0, 0, 0], 0.4: [150, 0, -10 * s], 0.7: [55, 0, 5 * s], 1.0: [55, 0, 5 * s], 1.2: [0, 0, 0]})
        r.rot("tendrils_" + n, {0: [0, 0, 0], 0.7: [20, 0, 0], 1.2: [0, 0, 0]})
    r.rot("torso", {0: [0, 0, 0], 0.4: [10, 0, 0], 0.7: [-38, 0, 0], 1.0: [-38, 0, 0], 1.2: [0, 0, 0]})
    r.pos("body", {0: [0, 0, 0], 0.7: [0, -3, 0], 1.0: [0, -3, 0], 1.2: [0, 0, 0]})
    sp = m.anim("spores", 1.2, loop=False)
    for s, n in SIDES:
        sp.rot("arm_" + n, {0: [0, 0, 0], 0.35: [0, 0, 75 * s], 0.95: [0, 0, 75 * s], 1.2: [0, 0, 0]})
        sp.rot("branch_" + n, {0: [0, 0, 0], 0.35: [0, 0, 20 * s], 0.95: [0, 0, 20 * s], 1.2: [0, 0, 0]})
    sp.rot("cage", {0: [0, 0, 0], 0.35: [25, 0, 0], 0.95: [25, 0, 0], 1.2: [0, 0, 0]})
    sp.wave("torso", amp=(0, 0, 3), cycles=6, steps=30)
    return m


def tide_disaster():
    m = Model("tide_disaster", 24)
    LURE = Mat((150, 255, 236), (220, 255, 250), noise=0.1, edge=0)
    body = m.bone("body", None, [0, 12, 0])
    for s, n in SIDES:
        leg = body.bone("leg_" + n, [5 * s, 12, 1])
        leg.cube((xo(s, 3, 4.2), 5, -1.8), (4.2, 8, 5.4), SEA)
        kn = leg.bone("knee_" + n, [5 * s, 5.5, 1])
        kn.cube((xo(s, 3.2, 3.8), 1.2, -1.4), (3.8, 4.8, 4.8), SEA)
        kn.cube((xo(s, 2.7, 4.8), 0, -4.8), (4.8, 1.4, 6.5), SEA.variant(base=(40, 72, 80)))
        for k in range(3):
            kn.cube((xo(s, 2.9 + k * 1.6, 0.8), 0, -5.8), (0.8, 1, 1.4), CLAW)
    torso = body.bone("torso", [0, 12, 0], rot=[-26, 0, 0])
    torso.cube((-8, 11, -6), (16, 12, 12), SEA)
    torso.cube((-6, 12, -6.6), (12, 10, 1), BELLY)
    torso.cube((-9, 22, -6.5), (18, 9, 12), SEA, decals={"east": [("rect", x, 0.3, x + 0.06, 0.85, (20, 30, 34)) for x in (0.1, 0.22, 0.34)],
                                                        "west": [("rect", x, 0.3, x + 0.06, 0.85, (20, 30, 34)) for x in (0.6, 0.72, 0.84)]})
    torso.cube((-6.5, 25, 2.5), (13, 6.5, 6), SEA.variant(patterns=[("mottle", {}), ("spots", {"density": 0.04, "color": (200, 198, 176), "r": (0.7, 1.7)})]))
    for k in range(5):
        f = torso.bone(f"fin{k}", [0, 19 + k * 3, 6 + (k > 1) * 2])
        f.cube((0, 19 + k * 3, 4 + (k > 1) * 2.5), (0, 6 - abs(k - 2), 5), FIN)
    head = torso.bone("head", [0, 29.5, -5], rot=[26, 0, 0])
    skull = head.bone("skull", [0, 29.5, -5])
    skull.cube((-6, 28.5, -13.5), (12, 5.5, 10), SEA, decals={"north": [
        ("eye", 0.13, 0.32, 0.13, {"iris": (230, 255, 150), "sclera": (20, 30, 30), "pupil": "dot"}),
        ("eye", 0.87, 0.32, 0.13, {"iris": (230, 255, 150), "sclera": (20, 30, 30), "pupil": "dot"})],
        "east": [("eye", 0.3, 0.35, 0.12, {"iris": (230, 255, 150), "sclera": (20, 30, 30)})], "west": [("eye", 0.7, 0.35, 0.12, {"iris": (230, 255, 150), "sclera": (20, 30, 30)})]})
    skull.cube((-5.5, 26.6, -13.6), (11, 2, 0), TEETH.variant(patterns=[("teeth", {"point": "down", "width": 2})]))
    skull.cube((-5.4, 26, -13.2), (10.8, 2.6, 9), MOUTH)
    jaw = skull.bone("jaw", [0, 28.5, -4.5])
    jaw.cube((-6.5, 24, -14.5), (13, 3.5, 11), SEA.variant(base=(40, 72, 80)))
    jaw.cube((-6, 27.5, -14.55), (12, 2.4, 0), TEETH_UP.variant(patterns=[("teeth", {"point": "up", "width": 2})]))
    for s, n in SIDES:
        jaw.cube((xo(s, 6.05, 0), 27.5, -14), (0, 2, 8), TEETH_UP.variant(patterns=[("teeth", {"point": "up", "width": 2})]))
    l0 = skull.bone("lure0", [0, 34, -8], rot=[-30, 0, 0])
    l0.cube((-0.4, 34, -8.4), (0.8, 6, 0.8), SEA)
    l1 = l0.bone("lure1", [0, 40, -8], rot=[-65, 0, 0])
    l1.cube((-0.35, 40, -8.35), (0.7, 4, 0.7), SEA)
    l1.cube((-1.3, 43.6, -9.3), (2.6, 2.6, 2.6), LURE, decals={f: [("glowspot", 0.5, 0.5, 0.48, (150, 255, 236))] for f in FACES})
    for s, n in SIDES:
        arm = torso.bone("arm_" + n, [9.5 * s, 29, -1], rot=[26, 0, 6 * s])
        arm.cube((xo(s, 8.5, 4.2), 17, -3.1), (4.2, 12, 4.8), SEA)
        fa = arm.bone("fore_" + n, [10.6 * s, 17.5, -0.6])
        fa.cube((xo(s, 8.8, 3.6), 6, -2.6), (3.6, 11.5, 4), SEA)
        fa.cube((xo(s, 8.5, 0), 6, 1.2), (0, 9, 3.5), FIN)
        hd = fa.bone("hand_" + n, [10.6 * s, 6, -0.6])
        hd.cube((xo(s, 8.6, 4), 2, -3.2), (4, 4, 5), SEA)
        for k in range(3):
            hd.cube((xo(s, 8.9 + k * 1.4, 0.8), -3, -2.8 + k * 1.3), (0.8, 5.2, 0.8), CLAW)
        hd.cube((xo(s, 10.6, 0), -2.5, -3), (0, 4.6, 4.2), FIN)

    idle = m.anim("idle", 3.0)
    idle.wave("lure0", amp=(6, 0, 10))
    idle.wave("lure1", amp=(12, 0, 6), phase=0.3)
    idle.wave("jaw", amp=(5, 0, 0), offset=(-6, 0, 0), cycles=2)
    idle.wave("torso", amp=(2, 0, 0))
    for k in range(5):
        idle.wave(f"fin{k}", amp=(0, 0, 10), cycles=2, phase=k * 0.12)
    walk = m.anim("walk", 1.6)
    for s, n in SIDES:
        ph = 0 if s > 0 else 0.5
        walk.wave("leg_" + n, amp=(22, 0, 0), phase=ph)
        walk.wave("knee_" + n, amp=(12, 0, 0), offset=(-12, 0, 0), phase=ph + 0.25)
        walk.wave("arm_" + n, amp=(18, 0, 0), phase=ph + 0.5)
    walk.wave("torso", amp=(0, 5, 5))
    walk.wave("lure0", amp=(14, 0, 8), cycles=2)
    walk.wave("body", "position", amp=(0, 0.9, 0), cycles=2, shape="abs")
    for k in range(5):
        walk.wave(f"fin{k}", amp=(0, 0, 10), cycles=2, phase=k * 0.12)
    a = m.anim("attack", 0.7, loop=False)
    a.rot("arm_r", {0: [0, 0, 0], 0.25: [120, 30, -30], 0.42: [40, -30, 15], 0.7: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.25: [0, -20, 0], 0.42: [-8, 22, 0], 0.7: [0, 0, 0]})
    a.rot("jaw", {0: [0, 0, 0], 0.25: [-25, 0, 0], 0.42: [0, 0, 0], 0.7: [0, 0, 0]})
    sw = m.anim("swarm", 1.2, loop=False)
    sw.rot("jaw", {0: [0, 0, 0], 0.3: [-50, 0, 0], 1.0: [-50, 0, 0], 1.2: [0, 0, 0]})
    sw.rot("skull", {0: [0, 0, 0], 0.3: [-12, 0, 0], 1.0: [-12, 0, 0], 1.2: [0, 0, 0]})
    sw.wave("skull", amp=(0, 4, 0), cycles=8, steps=40)
    for s, n in SIDES:
        sw.rot("arm_" + n, {0: [0, 0, 0], 0.3: [-30, 0, 30 * s], 1.0: [-30, 0, 30 * s], 1.2: [0, 0, 0]})
    su = m.anim("surge", 1.0, loop=False)
    for s, n in SIDES:
        su.rot("arm_" + n, {0: [0, 0, 0], 0.3: [100, -30 * s, 0], 0.55: [70, 70 * s, 20 * s], 0.8: [70, 70 * s, 20 * s], 1.0: [0, 0, 0]})
    su.rot("torso", {0: [0, 0, 0], 0.3: [-10, 0, 0], 0.55: [12, 0, 0], 1.0: [0, 0, 0]})
    su.rot("jaw", {0: [0, 0, 0], 0.55: [-40, 0, 0], 1.0: [0, 0, 0]})
    return m


STITCH = Mat((40, 30, 44), (20, 14, 26), noise=0.05, edge=0.05, grad=0)
SKIN_W = Mat((182, 176, 190), (132, 114, 148), noise=0.08, patterns=[("mottle", {"cell": 6, "amount": 0.45}), ("veins", {"count": 1, "color": (60, 220, 200), "glowing": True, "length": 6})])
SKIN_DARK = SKIN_W.variant(base=(140, 128, 152))
PATCH = Mat((150, 124, 146), (102, 80, 106), noise=0.09, patterns=[("mottle", {"cell": 5, "amount": 0.4}), ("veins", {"count": 2, "color": (80, 50, 80)})], edge=0.3)
TEAL = (60, 240, 220)


def stitches(b, x, y0, y1, z, step=1.6, w=1.4):
    for y in [y0 + i * step for i in range(int((y1 - y0) / step) + 1)]:
        b.cube((x - w / 2, y, z - 0.2), (w, 0.3, 0.3), STITCH)


def flesh_disaster():
    m = Model("flesh_disaster", 25)
    body = m.bone("body", None, [0, 15, 0])

    # legs: a straight left, a bent, digitigrade right that it limps on
    ll = body.bone("leg_l", [2.2, 15, 0])
    ll.cube((1.0, 8.0, -1.3), (2.6, 7.4, 2.6), SKIN_W)
    sl = ll.bone("shin_l", [2.3, 8.2, 0])
    sl.cube((1.2, 1.2, -1.1), (2.2, 7.2, 2.2), SKIN_W)
    sl.cube((0.9, 0, -2.9), (2.8, 1.3, 4.1), SKIN_DARK)
    lr = body.bone("leg_r", [-2.2, 15, 0], rot=[18, 0, 0])
    lr.cube((-3.5, 8.0, -1.3), (2.6, 7.4, 2.6), PATCH)
    kr = lr.bone("knee_r", [-2.2, 8.4, 0], rot=[-38, 0, 0])
    kr.cube((-3.3, 2.4, -1.1), (2.2, 6.4, 2.2), SKIN_W)
    shr = kr.bone("shin_r", [-2.2, 2.8, 0], rot=[20, 0, 0])
    shr.cube((-3.2, -0.4, -1.0), (2.0, 3.4, 2.0), SKIN_W)
    shr.cube((-3.5, -0.6, -2.9), (2.6, 1.1, 3.8), SKIN_DARK)
    for k in range(3):
        shr.cube((-3.4 + k * 0.8, -0.6, -3.7), (0.4, 0.6, 0.9), CLAW)

    # the torso: pelvis, a starved waist, the ribs (with a mouth), lopsided shoulders, hunched forward
    torso = body.bone("torso", [0, 15, 0], rot=[14, 0, 0])
    torso.cube((-2.8, 14, -1.6), (5.6, 2.8, 3.2), SKIN_DARK)
    torso.cube((-2.3, 16.6, -1.4), (4.6, 3.0, 2.8), SKIN_W)
    torso.cube((-3.8, 19.4, -2.4), (7.6, 6.4, 4.8), SKIN_W, decals={
        "north": [("mouth", 0.42, 0.5, 0.62, 0.2, {"tooth": 2, "glowing": TEAL}),
                  ("line", [(0.12, 0.2), (0.32, 0.26)], (110, 90, 120), 1), ("line", [(0.12, 0.78), (0.3, 0.72)], (110, 90, 120), 1)],
        "south": [("line", [(0.5, 0.0), (0.5, 1.0)], (110, 90, 120), 1)]})
    torso.cube((1.2, 20.0, -2.65), (2.4, 3.4, 0.25), PATCH)          # a sewn-on patch
    stitches(torso, 1.2, 20.2, 23.2, -2.7, step=1.0, w=0.8)
    torso.cube((-4.4, 25.2, -2.0), (8.8, 1.6, 4.0), SKIN_DARK)        # collar
    torso.cube((-7.6, 23.4, -2.8), (3.8, 4.6, 5.6), SKIN_W)             # the swollen right shoulder
    torso.cube((3.8, 24.0, -1.8), (2.2, 2.4, 3.6), SKIN_W)              # the thin left one
    for y in (16.8, 19.2, 21.6, 24.0):                               # vertebrae down the back
        torso.cube((-0.6, y, 2.2), (1.2, 1.0, 0.9), SKIN_DARK)
    xa = torso.bone("xarm", [2, 24, 2.2], rot=[-48, 0, 34])            # a stray arm out of the back
    xa.cube((1.4, 17, 1.6), (1.2, 7, 1.2), WAX)
    xa.cube((1.2, 15, 1.4), (1.6, 2, 1.6), WAX_DARK)
    for k in range(3):
        xa.cube((1.2 + k * 0.6, 12.6, 1.8), (0.35, 2.6, 0.35), CLAW)

    # the head: two halves that don't match, sewn together down the middle
    head = torso.bone("head", [0, 26.6, -0.6], rot=[-10, 0, 0])
    head.cube((-0.8, 26.2, -1.8), (1.6, 2.4, 1.8), SKIN_DARK)          # neck
    skull = head.bone("skull", [0, 28.4, -1])
    fl = skull.bone("face_l", [0, 28.6, -1])
    fl.cube((0.15, 28.4, -4.0), (3.4, 6.6, 5.8), SKIN_W, decals={"north": [
        ("eye", 0.45, 0.34, 0.24, {"iris": TEAL, "sclera": (236, 232, 236), "pupil": "dot"}),
        ("mouth", 0.36, 0.8, 0.78, 0.13, {"tooth": 2})]})
    fl.cube((-0.1, 35.0, -4.3), (3.9, 1.0, 6.4), HAIR)                # hair on one half only
    fl.cube((3.5, 30.8, -4.2), (0.6, 4.4, 4.6), HAIR)
    fl.cube((1.0, 34.0, -4.35), (2.4, 1.2, 0.4), HAIR)
    fr = skull.bone("face_r", [0, 28.0, -1], rot=[0, 0, -7])
    fr.cube((-3.75, 27.6, -4.4), (3.6, 7.4, 6.2), PATCH, decals={"north": [
        ("eye", 0.5, 0.5, 0.21, {"iris": TEAL, "sclera": (236, 232, 236), "pupil": "slit"}),
        ("eye", 0.62, 0.19, 0.1, {"iris": TEAL, "sclera": None}),
        ("mouth", 0.6, 0.83, 0.8, 0.12, {"tooth": 2})]})
    fr.cube((-0.3, 27.8, -4.6), (0.45, 7.0, 0.3), STITCH)            # the seam
    for y in (28.6, 30.2, 31.8, 33.4):
        fr.cube((-1.0, y, -4.75), (1.8, 0.3, 0.3), STITCH)

    # the thin left arm: long, jointed, long fingers
    al = torso.bone("arm_l", [5.0, 25.4, 0], rot=[0, 0, 3])
    al.cube((4.3, 18.2, -0.8), (1.6, 7.6, 1.6), SKIN_W)
    el = al.bone("elbow_l", [5.1, 18.6, 0])
    el.cube((4.35, 10.8, -0.75), (1.5, 8.0, 1.5), SKIN_W)
    el.cube((4.15, 9.4, -1.0), (1.9, 1.6, 2.0), SKIN_DARK)
    for k in range(3):
        el.cube((4.25 + k * 0.6, 5.0, -0.8 + k * 0.35), (0.4, 4.6, 0.4), SKIN_DARK)

    # the swollen right arm: hangs to the knee, eyes in the forearm, a mouth at the wrist, the blade inside it
    ar = torso.bone("arm_r", [-5.8, 25.6, 0], rot=[0, 0, -6])
    ar.cube((-8.0, 18.4, -2.0), (4.0, 7.4, 4.0), SKIN_W)
    fa = ar.bone("fore_r", [-6.0, 18.8, 0])
    fa.cube((-7.6, 16.2, -1.8), (3.2, 2.8, 3.6), SKIN_DARK)
    fa.cube((-9.0, 9.4, -3.0), (6.0, 7.0, 6.0), WAX, decals={
        "north": [("eyes", 3, 61, {"iris": TEAL, "rmin": 0.09, "rmax": 0.14})],
        "west": [("eyes", 2, 17, {"iris": TEAL, "rmin": 0.09, "rmax": 0.13})], "east": [("eye", 0.5, 0.4, 0.14, {"iris": TEAL, "pupil": "slit"})]})
    fa.cube((-8.0, 6.8, -2.2), (4.0, 2.8, 4.4), SKIN_DARK, decals={"north": [("mouth", 0.5, 0.5, 0.86, 0.5, {"tooth": 2})]})
    stitches(fa, -6.0, 9.8, 15.4, -3.05, step=1.4, w=1.6)
    bl = fa.bone("blade", [-6.0, 7.0, 0])
    bl.cube((-6.5, 2.4, -1.4), (1.0, 4.8, 2.8), BLADE)

    idle = m.anim("idle", 3.0)
    idle.rot("skull", {0: [0, 0, 0], 0.7: [0, 0, 0], 0.74: [10, 0, -24], 1.4: [10, 0, -24], 1.45: [0, 18, 6], 2.2: [0, 18, 6], 2.25: [0, 0, 0], 3: [0, 0, 0]})
    idle.wave("face_l", "position", amp=(0, 0.5, 0), cycles=2)
    idle.wave("face_r", "position", amp=(0, -0.5, 0), cycles=2)
    idle.wave("xarm", amp=(12, 0, 10), cycles=3)
    idle.wave("torso", amp=(2, 0, 2))
    idle.wave("torso", "scale", amp=(0.03, 0.02, 0.03), offset=(1, 1, 1), cycles=2)
    idle.wave("arm_r", amp=(4, 0, -2))
    idle.wave("fore_r", "scale", amp=(0.06, 0.03, 0.06), offset=(1, 1, 1), cycles=3)
    idle.wave("elbow_l", amp=(6, 0, 0), phase=0.3)
    walk = m.anim("walk", 1.4)
    walk.wave("leg_l", amp=(26, 0, 0))
    walk.wave("shin_l", amp=(14, 0, 0), offset=(12, 0, 0), phase=0.25)
    walk.wave("leg_r", amp=(16, 0, 0), phase=0.5)
    walk.wave("knee_r", amp=(14, 0, 0), phase=0.75)
    walk.wave("torso", amp=(5, 6, 8))
    walk.wave("arm_l", amp=(22, 0, 0), phase=0.5)
    walk.wave("elbow_l", amp=(10, 0, 0), offset=(-10, 0, 0), phase=0.6)
    walk.wave("arm_r", amp=(10, 0, 0), offset=(-4, 0, 0))
    walk.wave("xarm", amp=(18, 0, 14), cycles=2)
    walk.wave("head", amp=(0, 8, 6), phase=0.2)
    walk.wave("body", "position", amp=(0, 0.9, 0), cycles=2, shape="abs")
    a = m.anim("attack", 0.9, loop=False)   # the blade slides out, the arm rises behind it and cuts down across
    a.pos("blade", {0: [0, 0, 0], 0.15: [0, -2, 0], 0.75: [0, -2, 0], 0.9: [0, 0, 0]})
    a.scale("blade", {0: [1, 1, 1], 0.15: [1, 2.6, 1], 0.75: [1, 2.6, 1], 0.9: [1, 1, 1]})
    a.rot("arm_r", {0: [0, 0, 0], 0.3: [-150, 0, -20], 0.48: [20, 40, 10], 0.75: [20, 40, 10], 0.9: [0, 0, 0]})
    a.rot("fore_r", {0: [0, 0, 0], 0.3: [-20, 0, 0], 0.48: [-10, 0, 0], 0.9: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.3: [-6, -25, 0], 0.48: [12, 35, 0], 0.75: [12, 35, 0], 0.9: [0, 0, 0]})
    a.scale("fore_r", {0: [1, 1, 1], 0.12: [1.25, 0.9, 1.25], 0.28: [1, 1, 1], 0.9: [1, 1, 1]})
    sm = m.anim("summon", 1.2, loop=False)
    sm.rot("torso", {0: [0, 0, 0], 0.4: [-28, 0, 0], 0.9: [-28, 0, 0], 1.2: [0, 0, 0]})
    sm.rot("arm_l", {0: [0, 0, 0], 0.4: [-40, 0, 70], 0.9: [-40, 0, 70], 1.2: [0, 0, 0]})
    sm.rot("arm_r", {0: [0, 0, 0], 0.4: [-40, 0, -70], 0.9: [-40, 0, -70], 1.2: [0, 0, 0]})
    sm.scale("torso", {0: [1, 1, 1], 0.5: [1.12, 0.95, 1.12], 0.7: [0.95, 1.05, 0.95], 0.9: [1.1, 0.96, 1.1], 1.2: [1, 1, 1]})
    sm.wave("skull", amp=(0, 12, 0), cycles=6, steps=30)
    wp = m.anim("warp", 0.6, loop=False)
    wp.scale("body", {0: [1, 1, 1], 0.15: [1.15, 0.88, 1.15], 0.3: [0.9, 1.12, 0.9], 0.45: [1.06, 0.95, 1.06], 0.6: [1, 1, 1]})
    wp.wave("skull", amp=(0, 20, 15), cycles=4, steps=24)
    wp.scale("fore_r", {0: [1, 1, 1], 0.2: [1.3, 0.9, 1.3], 0.4: [0.9, 1.1, 0.9], 0.6: [1, 1, 1]})
    return m


# ------------------------------------------------------------------ Rika (original design: a towering veiled spirit)
R_PORCELAIN = Mat((238, 232, 234), (206, 196, 204), noise=0.04, patterns=[("veins", {"count": 2, "color": (255, 95, 180), "glowing": True, "length": 12})], edge=0.1, grad=0.08)
R_PORCELAIN_DIM = R_PORCELAIN.variant(base=(214, 206, 212))
R_VEIL = Mat((70, 62, 78), (44, 38, 52), noise=0.1, patterns=[("fibers", {"amount": 0.2}), ("mottle", {"amount": 0.35}), ("holes", {"density": 0.006})], edge=0.05)
R_VEIL_HEM = R_VEIL.variant(patterns=[("fibers", {"amount": 0.2}), ("mottle", {"amount": 0.35}), ("hem", {"depth": 4}), ("holes", {"density": 0.01})])
R_LACE = Mat((232, 226, 236), (200, 190, 210), noise=0.05, patterns=[("hem", {"depth": 2}), ("holes", {"density": 0.02, "r": (0.5, 0.9)})], edge=0)
R_RIBBON = Mat((214, 70, 130), (150, 30, 90), noise=0.06, patterns=[("bands", {"period": 4, "dark": 0.8})])
R_CLAW = Mat((40, 30, 44), (20, 14, 26), noise=0.08, edge=0.1)
R_RING = Mat((250, 196, 150), (255, 230, 200), noise=0.05, edge=0)
RING_GLOW = {f: [("rect", 0, 0, 1, 1, (255, 190, 150), {"glowing": True})] for f in FACES}


def rika():
    m = Model("rika", 77)
    m.yoff = 0
    body = m.bone("body", None, [0, 30, 0])
    # the veil she floats on: tiers widening to a ragged hem that never quite touches the ground
    veil = body.bone("veil", [0, 30, 0])
    for i, (y, w, h) in enumerate([(4, 24, 7), (11, 21, 7), (18, 17, 6), (24, 14, 6)]):
        veil.box((0, y, 0.5), (w, h, w * 0.8), R_VEIL_HEM if i == 0 else R_VEIL)
    hem = veil.bone("hem", [0, 6, 0])
    for k in range(10):   # loose strips hanging below the hem
        a = k * 2 * math.pi / 10
        hem.box((math.cos(a) * 10, 0, math.sin(a) * 8.5), (3, 5, 0.6 if k % 2 else 3), R_VEIL_HEM)
    # the ring: a band of cursed energy around her waist (spins)
    ring = body.bone("ring", [0, 31, 0])
    for k in range(24):   # tangential segments, so it reads as one continuous band
        a = k * 2 * math.pi / 24
        cx, cz = math.cos(a) * 11, math.sin(a) * 11
        ring.cube((cx - 1.6, 30.6, cz - 0.6), (3.2, 1.0, 1.2), R_RING, rot=[0, -math.degrees(a) - 90, 0], pivot=[cx, 31, cz], decals=RING_GLOW)
    # torso: slender porcelain with a lace collar and a ribbon sash
    torso = body.bone("torso", [0, 30, 0], rot=[8, 0, 0])
    torso.box((0, 29, 0), (11, 9, 7), R_PORCELAIN)
    torso.box((0, 37, 0), (13, 10, 8), R_PORCELAIN, decals={"north": [("line", [(0.5, 0.1), (0.45, 0.5), (0.55, 0.9)], (255, 95, 180), 1, {"glowing": True})]})
    torso.box((0, 32, 0), (12, 2, 7.6), R_RIBBON)
    torso.box((0, 46, 0), (15, 2.5, 9), R_LACE)
    # two small arms folded across the chest, as if praying (an extra pair)
    for side in (-1, 1):
        fa = torso.bone(f"fold_{'l' if side > 0 else 'r'}", [side * 5, 43, -3], rot=[-60, 0, side * -40])
        fa.cube((side * 5 - 0.8, 36, -3.8), (1.6, 7, 1.6), R_PORCELAIN_DIM)
        fa.cube((side * 5 - 1.0, 34.5, -4.0), (2.0, 1.6, 2.0), R_CLAW)
    # head: an elongated porcelain mask, featureless but for a seam that opens into a glowing slit, and two pinpoints
    neck = torso.bone("neck", [0, 48, 0])
    neck.box((0, 47.5, 0), (4, 3, 4), R_PORCELAIN_DIM)
    head = neck.bone("head", [0, 50, -0.5])
    head.box((0, 50, -0.5), (9, 13, 8.5), R_PORCELAIN,
             decals={"north": [("rect", 0.47, 0.2, 0.53, 0.88, (255, 80, 170), {"glowing": True}),
                               ("eye", 0.3, 0.26, 0.06, {"iris": (255, 90, 180), "sclera": None, "pupil": "dot"}),
                               ("eye", 0.7, 0.26, 0.06, {"iris": (255, 90, 180), "sclera": None, "pupil": "dot"}),
                               ("line", [(0.2, 0.55), (0.35, 0.7)], (120, 100, 120), 1),
                               ("line", [(0.8, 0.4), (0.68, 0.62), (0.74, 0.8)], (120, 100, 120), 1)]})
    jaw = head.bone("jaw", [0, 52, -4.5])
    jaw.cube((-1.2, 50.5, -5.2), (2.4, 5, 0.6), Mat((40, 8, 26)), decals={"north": [("rect", 0, 0, 1, 1, (255, 70, 160), {"glowing": True})]})
    hood = head.bone("hood", [0, 62, 0])
    hood.box((0, 61, 1.5), (10.5, 3, 10), R_VEIL)
    hood.box((0, 62.5, 2), (11.5, 1.5, 9), R_LACE)
    for side in (-1, 1):   # the veil falls past the mask on both sides
        hood.cube((side * 5.3 - 0.5, 49, -4), (1, 13, 10), R_VEIL_HEM)
    train = hood.bone("train", [0, 62, 6], rot=[-10, 0, 0])
    train.cube((-6, 34, 5.5), (12, 28, 1), R_VEIL_HEM)
    # the great arms: long enough to drag their knuckles, huge hands with five long claws
    for side, n in ((1, "l"), (-1, "r")):
        sh = torso.bone(f"arm_{n}", [side * 8, 46, 0], rot=[0, 0, side * 8])
        sh.box((side * 9.5, 33, 0), (4.4, 14, 4.4), R_PORCELAIN)
        sh.box((side * 9.5, 43, 0), (5.4, 4, 5.4), R_RIBBON)
        fore = sh.bone(f"fore_{n}", [side * 9.5, 34, 0])
        fore.box((side * 9.5, 18, 0), (3.8, 16, 3.8), R_PORCELAIN_DIM)
        fore.box((side * 9.5, 30, 0), (4.6, 1.5, 4.6), R_RIBBON)
        hand = fore.bone(f"hand_{n}", [side * 9.5, 18, 0])
        hand.box((side * 9.5, 12, -0.5), (6, 6, 5), R_PORCELAIN)
        for f in range(5):
            fx = side * 9.5 + (f - 2) * 1.2
            hand.cube((fx - 0.4, 4.5, -2.6 + abs(f - 2) * 0.5), (0.8, 7.5, 0.8), R_CLAW)

    idle = m.anim("idle", 4.0)
    idle.wave("body", "position", amp=(0, 1.4, 0), cycles=1)
    idle.wave("veil", amp=(2, 0, 2), cycles=1, phase=0.25)
    idle.wave("hem", amp=(6, 0, 4), cycles=2)
    idle.rot("ring", {0: [0, 0, 0], 2: [0, 180, 0], 4: [0, 360, 0]})
    idle.wave("torso", amp=(3, 0, 1.5), cycles=1, phase=0.5, offset=(8, 0, 0))
    idle.rot("head", {0: [0, 0, 0], 1.6: [0, 0, 0], 1.8: [6, 0, -16], 2.6: [6, 0, -16], 2.8: [0, 0, 0], 4: [0, 0, 0]})
    idle.wave("arm_l", amp=(5, 0, 3), cycles=1)
    idle.wave("arm_r", amp=(5, 0, -3), cycles=1, phase=0.4)
    idle.wave("train", amp=(4, 0, 0), cycles=1, offset=(-10, 0, 0))
    walk = m.anim("walk", 1.6)
    walk.wave("body", "position", amp=(0, 1.0, 0), cycles=2)
    walk.rot("torso", {0: [22, 0, 0], 1.6: [22, 0, 0]})
    walk.wave("veil", amp=(10, 0, 3), cycles=1, offset=(-14, 0, 0))
    walk.wave("hem", amp=(14, 0, 6), cycles=2, offset=(-16, 0, 0))
    walk.rot("ring", {0: [0, 0, 0], 0.8: [0, 180, 0], 1.6: [0, 360, 0]})
    walk.wave("arm_l", amp=(18, 0, 0), offset=(-20, 0, 6))
    walk.wave("arm_r", amp=(18, 0, 0), phase=0.5, offset=(-20, 0, -6))
    walk.wave("train", amp=(6, 0, 0), cycles=2, offset=(-28, 0, 0))
    a = m.anim("attack", 0.8, loop=False)   # a claw from the right
    a.rot("arm_r", {0: [0, 0, 0], 0.25: [-150, -20, -30], 0.45: [-40, 40, 10], 0.8: [0, 0, 0]})
    a.rot("fore_r", {0: [0, 0, 0], 0.25: [-30, 0, 0], 0.45: [0, 0, 0], 0.8: [0, 0, 0]})
    a.rot("torso", {0: [8, 0, 0], 0.25: [0, -25, 0], 0.45: [16, 30, 0], 0.8: [8, 0, 0]})
    sw = m.anim("sweep", 1.2, loop=False)   # a wide sweep of the left arm
    sw.rot("arm_l", {0: [0, 0, 0], 0.35: [-10, 0, 95], 0.9: [-10, 0, 95], 1.2: [0, 0, 0]})   # the arm held out level...
    sw.rot("fore_l", {0: [0, 0, 0], 0.35: [0, 0, 10], 0.9: [0, 0, 10], 1.2: [0, 0, 0]})
    sw.rot("torso", {0: [8, 0, 0], 0.5: [8, 50, 0], 0.75: [12, -75, 0], 0.95: [12, -75, 0], 1.2: [8, 0, 0]})   # ...and the body swings it across
    sw.rot("head", {0: [0, 0, 0], 0.5: [0, -20, 0], 0.75: [0, 30, 0], 1.2: [0, 0, 0]})
    gr = m.anim("grab", 2.8, loop=False)   # reach, seize, hold up, crush, throw
    gr.rot("arm_r", {0: [0, 0, 0], 0.4: [-110, 0, -10], 0.55: [-80, 0, -10], 2.4: [-80, 0, -10], 2.6: [-150, 0, 20], 2.8: [0, 0, 0]})
    gr.rot("fore_r", {0: [0, 0, 0], 0.55: [-30, 0, 0], 2.4: [-30, 0, 0], 2.8: [0, 0, 0]})
    gr.scale("hand_r", {0: [1, 1, 1], 0.5: [1.2, 1.2, 1.2], 0.6: [1, 0.85, 1], 1.0: [0.95, 0.8, 0.95], 1.4: [1, 0.85, 1], 1.8: [0.95, 0.8, 0.95], 2.4: [1, 0.85, 1], 2.8: [1, 1, 1]})
    gr.rot("head", {0: [0, 0, 0], 0.6: [-10, 0, 10], 2.4: [-10, 0, 10], 2.8: [0, 0, 0]})
    lu = m.anim("lunge", 1.0, loop=False)
    lu.rot("torso", {0: [8, 0, 0], 0.3: [-10, 0, 0], 0.5: [30, 0, 0], 0.85: [24, 0, 0], 1.0: [8, 0, 0]})
    lu.rot("arm_l", {0: [0, 0, 0], 0.3: [40, 0, 20], 0.5: [-120, 0, 10], 1.0: [0, 0, 0]})
    lu.rot("arm_r", {0: [0, 0, 0], 0.3: [40, 0, -20], 0.5: [-120, 0, -10], 1.0: [0, 0, 0]})
    lu.rot("veil", {0: [0, 0, 0], 0.5: [-18, 0, 0], 1.0: [0, 0, 0]})
    sc = m.anim("scream", 1.6, loop=False)
    sc.rot("head", {0: [0, 0, 0], 0.7: [-35, 0, 0], 0.95: [20, 0, 0], 1.4: [20, 0, 0], 1.6: [0, 0, 0]})
    sc.scale("jaw", {0: [1, 1, 1], 0.9: [1, 1, 1], 0.95: [2.6, 1.5, 1], 1.4: [2.6, 1.5, 1], 1.6: [1, 1, 1]})
    sc.rot("arm_l", {0: [0, 0, 0], 0.7: [10, 0, 40], 0.95: [-30, 0, 100], 1.4: [-30, 0, 100], 1.6: [0, 0, 0]})
    sc.rot("arm_r", {0: [0, 0, 0], 0.7: [10, 0, -40], 0.95: [-30, 0, -100], 1.4: [-30, 0, -100], 1.6: [0, 0, 0]})
    sc.rot("torso", {0: [8, 0, 0], 0.7: [-14, 0, 0], 0.95: [20, 0, 0], 1.4: [20, 0, 0], 1.6: [8, 0, 0]})
    cp = m.anim("copy", 1.5, loop=False)   # hands to the mask: she takes it in
    cp.rot("arm_l", {0: [0, 0, 0], 0.5: [-75, -35, 0], 1.1: [-75, -35, 0], 1.5: [0, 0, 0]})
    cp.rot("arm_r", {0: [0, 0, 0], 0.5: [-75, 35, 0], 1.1: [-75, 35, 0], 1.5: [0, 0, 0]})
    cp.rot("fore_l", {0: [0, 0, 0], 0.5: [-95, 0, 0], 1.1: [-95, 0, 0], 1.5: [0, 0, 0]})
    cp.rot("fore_r", {0: [0, 0, 0], 0.5: [-95, 0, 0], 1.1: [-95, 0, 0], 1.5: [0, 0, 0]})
    cp.scale("ring", {0: [1, 1, 1], 0.5: [1.5, 1, 1.5], 0.8: [0.7, 1, 0.7], 1.5: [1, 1, 1]})
    cp.rot("head", {0: [0, 0, 0], 0.6: [15, 0, 0], 1.1: [15, 0, 0], 1.5: [0, 0, 0]})
    ca = m.anim("cast", 1.0, loop=False)   # thrusting a copied technique out with both hands
    ca.rot("arm_l", {0: [0, 0, 0], 0.4: [-60, 20, 30], 0.6: [-95, -10, 0], 1.0: [0, 0, 0]})
    ca.rot("arm_r", {0: [0, 0, 0], 0.4: [-60, -20, -30], 0.6: [-95, 10, 0], 1.0: [0, 0, 0]})
    ca.rot("torso", {0: [8, 0, 0], 0.4: [-8, 0, 0], 0.6: [24, 0, 0], 1.0: [8, 0, 0]})
    ca.scale("ring", {0: [1, 1, 1], 0.6: [1.4, 1, 1.4], 1.0: [1, 1, 1]})
    mf = m.anim("manifest", 2.0, loop=False)
    mf.pos("body", {0: [0, 0, 0], 0.8: [0, 6, 0], 1.6: [0, 6, 0], 2.0: [0, 0, 0]})
    mf.rot("arm_l", {0: [0, 0, 0], 0.8: [-20, 0, 120], 1.6: [-20, 0, 120], 2.0: [0, 0, 0]})
    mf.rot("arm_r", {0: [0, 0, 0], 0.8: [-20, 0, -120], 1.6: [-20, 0, -120], 2.0: [0, 0, 0]})
    mf.rot("head", {0: [0, 0, 0], 0.8: [-40, 0, 0], 1.6: [-40, 0, 0], 2.0: [0, 0, 0]})
    mf.scale("jaw", {0: [1, 1, 1], 0.8: [2.6, 1.6, 1], 1.6: [2.6, 1.6, 1], 2.0: [1, 1, 1]})
    mf.scale("ring", {0: [1, 1, 1], 0.8: [2, 1, 2], 1.6: [2, 1, 2], 2.0: [1, 1, 1]})
    return m


ALL = [fly_head, grub, lurker, weeping_doll, hundred_eye, glutton, teke_teke, rokurokubi, kuchisake_onna, tsuchigumo,
       finger_bearer, cinder_disaster, grove_disaster, tide_disaster, flesh_disaster, rika]
