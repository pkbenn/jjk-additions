"""Ten Shadows shikigami: original designs (ink-and-shadow animals), same kit as the curses.
Run: python3 shikigami.py  (writes assets and /tmp/prev_<name>.png sheets)"""
import os, sys
from curselib import *
from PIL import ImageDraw

ASSETS = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk")

# ------------------------------------------------------------------ palette: ink, paper, shadow
FUR_WHITE = Mat((226, 224, 218), (186, 184, 182), noise=0.07, patterns=[("fibers", {"amount": 0.25}), ("mottle", {"amount": 0.25})], edge=0.14)
FUR_BLACK = Mat((40, 40, 48), (64, 64, 76), noise=0.08, patterns=[("fibers", {"amount": 0.3}), ("mottle", {"amount": 0.25})], edge=0.12)
FUR_DEEP = Mat((22, 22, 30), (46, 44, 58), noise=0.08, patterns=[("fibers", {"amount": 0.35}), ("mottle", {"amount": 0.3})], edge=0.12)
INK = Mat((14, 12, 18), (30, 26, 36), noise=0.06, patterns=[("hem", {"depth": 2})], edge=0.05)
MARK_WHITE = Mat((236, 234, 226), (210, 206, 200), noise=0.03, edge=0.05)
NOSE = Mat((24, 20, 26), (10, 8, 12), noise=0.05, edge=0.05)
CLAWS = Mat((210, 206, 196), (160, 156, 150), noise=0.05, edge=0.1)
FEATHER_DARK = Mat((36, 34, 44), (60, 58, 72), noise=0.08, patterns=[("bands", {"period": 3, "dark": 0.7}), ("hem", {"depth": 2})], edge=0.12)
FEATHER_TIP = Mat((210, 208, 214), (150, 148, 160), noise=0.06, patterns=[("hem", {"depth": 2})], edge=0.08)
FACE_DISC = Mat((228, 224, 212), (196, 190, 178), noise=0.05, patterns=[("fibers", {"amount": 0.15})], edge=0.2)
TALON = Mat((200, 170, 70), (150, 120, 40), noise=0.06, edge=0.15)
TOAD_SKIN = Mat((70, 82, 74), (40, 50, 46), noise=0.12, patterns=[("spots", {"density": 0.03, "r": (0.8, 2.0), "color": (20, 22, 26)}), ("speckle", {"amount": 0.2})])
TOAD_BELLY = Mat((196, 190, 160), (160, 152, 120), noise=0.07, patterns=[("mottle", {"amount": 0.3})])
TONGUE = Mat((196, 70, 96), (150, 40, 66), noise=0.08, edge=0.05)
MOUTH_IN = Mat((60, 14, 24), (30, 6, 12), noise=0.1, edge=0.05)
RABBIT_FUR = Mat((236, 234, 230), (204, 200, 198), noise=0.05, patterns=[("fibers", {"amount": 0.2})], edge=0.12)

GOLD_EYE = dict(iris=(255, 210, 70), sclera=(30, 24, 20), pupil="slit")
BLUE_EYE = dict(iris=(140, 210, 255), sclera=(20, 22, 30), pupil="slit")
RED_EYE = dict(iris=(255, 50, 60), sclera=(30, 8, 12), pupil="dot")


EAR_IN = Mat((150, 96, 104), (110, 70, 80), noise=0.06, edge=0.1)
FUR_LIGHT = Mat((240, 238, 232), (214, 210, 204), noise=0.05, patterns=[("fibers", {"amount": 0.2})], edge=0.12)
WART = Mat((52, 62, 56), (30, 38, 34), noise=0.1, patterns=[("speckle", {"amount": 0.3})], edge=0.2)
LID = Mat((60, 72, 64), (40, 50, 44), noise=0.08, edge=0.1)
SAC = Mat((214, 204, 170), (176, 164, 128), noise=0.06, patterns=[("mottle", {"amount": 0.25})], edge=0.15)


EYE_SOCKET = Mat((16, 12, 18), (16, 12, 18), noise=0.0, edge=0.0)


def eye_cube(bone, center, size, color, face):
    """A small solid eye that glows: at this texture size a painted eye is only a smudge."""
    bone.box(center, size, EYE_SOCKET, decals={face: [("rect", 0, 0, 1, 1, color, {"glowing": True})]})


def summon_rise(m, root, depth, length=0.9):
    """Climbing up out of the ink pool: starts sunk below the ground, shudders, settles."""
    a = m.anim("summon", length, loop=False)
    a.pos(root, {0: [0, -depth, 0], length * 0.55: [0, -depth * 0.12, 0], length * 0.75: [0, depth * 0.05, 0], length: [0, 0, 0]})
    a.scale(root, {0: [0.8, 0.6, 0.8], length * 0.55: [1.05, 0.95, 1.05], length: [1, 1, 1]})
    return a


def dog(name, fur, mark, eye, scale=1.0, seed=60, totality=False):
    """A lean, wolfish hound built from segments: chest, waist and haunch; jointed legs; a three-part tail. Faces -Z."""
    m = Model(name, seed)
    k = scale
    dark = fur is not FUR_WHITE
    line = (236, 234, 226) if dark else (22, 20, 28)
    body = m.bone("body", None, [0, 10 * k, 0])
    body.box((0, 7.0 * k, -3.6 * k), (6.4 * k, 7.0 * k, 6.6 * k), fur, decals={"up": [("line", [(0.5, 0.0), (0.5, 1.0)], line, 1)]})   # chest
    body.box((0, 8.0 * k, 2.1 * k), (5.0 * k, 5.4 * k, 5.4 * k), fur, decals={"up": [("line", [(0.5, 0.0), (0.5, 1.0)], line, 1)]})   # waist
    body.box((0, 7.6 * k, 5.9 * k), (6.0 * k, 6.0 * k, 3.4 * k), fur)                                     # haunch
    body.box((0, 6.7 * k, -3.2 * k), (5.2 * k, 0.6 * k, 5.6 * k), mark if dark else FUR_LIGHT)             # chest underside
    body.box((0, 8.6 * k, -7.2 * k), (7.4 * k, 6.4 * k, 2.2 * k), fur, inflate=0.15 * k)                  # neck ruff
    if totality:
        body.box((0, 9.0 * k, -5.5 * k), (8.6 * k, 6.8 * k, 5 * k), fur, inflate=0.2)                     # massive shoulders / mane
        for i in range(6):
            body.cube(((-3.8 + i * 1.5) * k, 15.2 * k, (-7.2 + i * 0.9) * k), (1.0 * k, 2.2 * k, 1.0 * k), INK, rot=[-25, 0, (i - 2.5) * 6],
                      pivot=[(-3.3 + i * 1.5) * k, 15.2 * k, (-6.7 + i * 0.9) * k])                    # ink spines along the back
    neck = body.bone("neck", [0, 12 * k, -6.5 * k])
    neck.cube((-2.1 * k, 10.2 * k, -10 * k), (4.2 * k, 4.6 * k, 4 * k), fur, rot=[-22, 0, 0], pivot=[0, 12 * k, -6.5 * k])
    head = neck.bone("head", [0, 13.5 * k, -10 * k])
    head.box((0, 11.6 * k, -13.6 * k), (5.0 * k, 4.6 * k, 4.4 * k), fur, decals={
        "up": [("line", [(0.5, 0.15), (0.5, 0.85)], line, 1), ("line", [(0.3, 0.2), (0.5, 0.45), (0.7, 0.2)], line, 1)]})
    ez = -16.05 if totality else -15.85
    for s in (1, -1):
        eye_cube(head, (1.3 * s * k, 14.0 * k, ez * k), (1.3 * k, 0.75 * k, 0.2 * k), eye["iris"], "north")
        head.cube(((0.5 if s > 0 else -2.1) * k, 14.85 * k, (ez - 0.05) * k), (1.6 * k, 0.4 * k, 0.25 * k), INK, rot=[0, 0, -14 * s],
                  pivot=[1.3 * s * k, 15 * k, ez * k])                                                     # brow
    head.box((0, 11.8 * k, -17.0 * k), (3.0 * k, 2.3 * k, 3.6 * k), fur)                                   # muzzle
    head.box((0, 13.4 * k, -17.4 * k), (2.4 * k, 0.7 * k, 2.6 * k), fur)                                   # bridge of the nose
    head.box((0, 13.2 * k, -18.9 * k), (1.6 * k, 1.0 * k, 0.6 * k), NOSE)
    for s in (1, -1):
        head.box((0.9 * s * k, 11.2 * k, -18.2 * k), (0.4 * k, 0.7 * k, 0.4 * k), CLAWS)                  # fangs
        head.cube(((1.9 if s > 0 else -3.1) * k, 11.4 * k, -13.4 * k), (1.2 * k, 2.6 * k, 2.8 * k), fur, rot=[0, 0, 18 * s],
                  pivot=[2.5 * s * k, 12.7 * k, -12 * k])                                                  # cheek tufts
        ear = head.bone("ear_" + ("l" if s > 0 else "r"), [1.6 * s * k, 16 * k, -12 * k])
        er = dict(rot=[-8, 0, -16 * s], pivot=[1.6 * s * k, 16 * k, -12 * k])
        ear.box((1.6 * s * k, 15.9 * k, -12 * k), (2.0 * k, 2.2 * k, 1.0 * k), fur, **er)
        ear.box((1.6 * s * k, 18.1 * k, -12 * k), (1.2 * k, 1.5 * k, 0.8 * k), fur, **er)
        ear.box((1.6 * s * k, 16.3 * k, -12.52 * k), (1.1 * k, 2.0 * k, 0.1 * k), EAR_IN, **er)
        ear.box((1.6 * s * k, 19.3 * k, -12 * k), (0.9 * k, 0.7 * k, 0.7 * k), INK, **er)
    jaw = head.bone("jaw", [0, 12.0 * k, -14 * k])
    jaw.box((0, 11.0 * k, -17.6 * k), (2.6 * k, 0.9 * k, 3.8 * k), fur)
    jaw.box((0, 11.9 * k, -17.4 * k), (2.3 * k, 0.15 * k, 3.4 * k), MOUTH_IN)
    if totality:
        head.box((0, 12.9 * k, -15.95 * k), (5.3 * k, 3.0 * k, 0.3 * k), mark)                              # white mask over the eyes
        head.box((0, 16.15 * k, -14.2 * k), (2.0 * k, 0.4 * k, 4.4 * k), mark)
    # tail: three segments that curl and whip
    t0 = body.bone("tail0", [0, 12.5 * k, 7.4 * k], rot=[28, 0, 0])
    t0.box((0, 11.7 * k, 7.4 * k), (1.8 * k, 1.8 * k, 3.0 * k), fur)
    t1 = t0.bone("tail1", [0, 12.6 * k, 10.2 * k])
    t1.box((0, 11.8 * k, 10.2 * k), (1.6 * k, 1.6 * k, 2.8 * k), fur, inflate=0.1)
    t2 = t1.bone("tail2", [0, 12.6 * k, 12.8 * k])
    t2.box((0, 11.9 * k, 12.8 * k), (1.3 * k, 1.3 * k, 2.4 * k), INK if not dark else mark)
    # legs: upper + lower, ink-dipped paws
    for i, (x, z, hind) in enumerate(((2.1, -4.6, False), (-2.1, -4.6, False), (2.2, 5.6, True), (-2.2, 5.6, True))):
        x, z = x * k, z * k
        w = (2.4 if totality and not hind else 2.0) * k
        up = body.bone(f"leg{i}", [x, 9.5 * k, z])
        if hind:
            up.box((x, 5.2 * k, z + 0.3 * k), (w + 0.6 * k, 5.0 * k, 3.2 * k), fur)                   # thigh
        else:
            up.box((x, 4.8 * k, z), (w, 5.2 * k, 2.2 * k), fur)
        lo = up.bone(f"leg{i}b", [x, 5.0 * k, z + (0.9 * k if hind else 0)])
        if hind:
            lo.cube((x - w * 0.42, 0.8 * k, z + 1.2 * k), (w * 0.84, 4.6 * k, 1.8 * k), fur, rot=[-14, 0, 0], pivot=[x, 5 * k, z + 2.1 * k])
        else:
            lo.box((x, 0.8 * k, z - 0.05 * k), (w * 0.85, 4.4 * k, 1.9 * k), fur)
        pz = z + (1.2 * k if hind else 0)
        lo.box((x, 0, pz - 0.3 * k), (w * 1.0, 0.9 * k, 2.6 * k), INK)
        lo.box((x, 0, pz - 1.75 * k), (w * 0.8, 0.45 * k, 0.4 * k), CLAWS)

    # ---- animations
    idle = m.anim("idle", 3.0)
    idle.wave("body", "scale", amp=(0.015, 0.025, 0.015), offset=(1, 1, 1), cycles=2)
    idle.wave("head", amp=(4, 10, 0), cycles=1)
    idle.wave("tail0", amp=(4, 16, 0), cycles=2)
    idle.wave("tail1", amp=(6, 12, 0), cycles=2, phase=0.15)
    idle.wave("tail2", amp=(8, 10, 0), cycles=2, phase=0.3)
    idle.rot("ear_l", {0: [0, 0, 0], 1.6: [0, 0, 0], 1.7: [-18, 0, 10], 1.85: [0, 0, 0], 3.0: [0, 0, 0]})
    idle.rot("jaw", {0: [0, 0, 0], 2.2: [0, 0, 0], 2.4: [10, 0, 0], 2.6: [0, 0, 0], 3.0: [0, 0, 0]})
    walk = m.anim("walk", 0.7)
    for i, ph in enumerate((0.0, 0.5, 0.5, 0.0)):
        walk.wave(f"leg{i}", amp=(28, 0, 0), phase=ph)
        walk.wave(f"leg{i}b", amp=(18, 0, 0), offset=(14 if i >= 2 else -14, 0, 0), phase=ph + 0.25)
    walk.wave("body", "position", amp=(0, 0.35 * k, 0), cycles=2, shape="abs")
    walk.wave("neck", amp=(4, 0, 0), cycles=2)
    walk.wave("tail0", amp=(0, 14, 0))
    walk.wave("tail2", amp=(0, 16, 0), phase=0.2)
    run = m.anim("run", 0.45)
    for i, ph in enumerate((0.0, 0.08, 0.5, 0.58)):   # gallop: fronts together, then hinds
        run.wave(f"leg{i}", amp=(55, 0, 0), phase=ph)
        run.wave(f"leg{i}b", amp=(30, 0, 0), offset=(20 if i >= 2 else -20, 0, 0), phase=ph + 0.25)
    run.wave("body", amp=(8, 0, 0), phase=0.25)
    run.wave("body", "position", amp=(0, 1.0 * k, 0), shape="abs")
    run.rot("ear_l", {0: [25, 0, 0], 0.45: [25, 0, 0]})
    run.rot("ear_r", {0: [25, 0, 0], 0.45: [25, 0, 0]})
    run.rot("tail0", {0: [-30, 0, 0], 0.45: [-30, 0, 0]})
    run.wave("tail2", amp=(10, 12, 0))
    a = m.anim("attack", 0.5, loop=False)
    a.rot("neck", {0: [0, 0, 0], 0.12: [-15, 0, 0], 0.24: [20, 0, 0], 0.5: [0, 0, 0]})
    a.rot("jaw", {0: [0, 0, 0], 0.12: [40, 0, 0], 0.24: [0, 0, 0], 0.5: [0, 0, 0]})
    a.pos("body", {0: [0, 0, 0], 0.12: [0, -0.6 * k, 1.5 * k], 0.24: [0, 0.4 * k, -3.0 * k], 0.5: [0, 0, 0]})
    a.rot("leg0", {0: [0, 0, 0], 0.24: [-40, 0, 0], 0.5: [0, 0, 0]})
    a.rot("leg1", {0: [0, 0, 0], 0.24: [-40, 0, 0], 0.5: [0, 0, 0]})
    p = m.anim("pounce", 0.8, loop=False)
    p.pos("body", {0: [0, 0, 0], 0.15: [0, -1.6 * k, 1.5 * k], 0.35: [0, 1.5 * k, -1 * k], 0.8: [0, 0, 0]})
    p.rot("body", {0: [0, 0, 0], 0.15: [10, 0, 0], 0.35: [-18, 0, 0], 0.6: [8, 0, 0], 0.8: [0, 0, 0]})
    for i in range(4):
        hind = i >= 2
        p.rot(f"leg{i}", {0: [0, 0, 0], 0.15: [20 if hind else -20, 0, 0], 0.35: [55 if hind else -70, 0, 0], 0.8: [0, 0, 0]})
        p.rot(f"leg{i}b", {0: [0, 0, 0], 0.15: [-40 if hind else 40, 0, 0], 0.35: [0, 0, 0], 0.8: [0, 0, 0]})
    p.rot("jaw", {0: [0, 0, 0], 0.3: [35, 0, 0], 0.6: [0, 0, 0], 0.8: [0, 0, 0]})
    h = m.anim("howl", 1.6, loop=False)
    h.rot("neck", {0: [0, 0, 0], 0.3: [-45, 0, 0], 1.3: [-48, 0, 0], 1.6: [0, 0, 0]})
    h.rot("head", {0: [0, 0, 0], 0.3: [-15, 0, 0], 1.3: [-18, 0, 0], 1.6: [0, 0, 0]})
    h.rot("jaw", {0: [0, 0, 0], 0.3: [28, 0, 0], 1.3: [24, 0, 0], 1.6: [0, 0, 0]})
    h.rot("body", {0: [0, 0, 0], 0.3: [-8, 0, 0], 1.3: [-8, 0, 0], 1.6: [0, 0, 0]})
    for i in (2, 3):
        h.rot(f"leg{i}", {0: [0, 0, 0], 0.3: [-20, 0, 0], 1.3: [-20, 0, 0], 1.6: [0, 0, 0]})
    sm = summon_rise(m, "body", 14 * k, 1.0)
    sm.rot("neck", {0: [-30, 0, 0], 0.6: [-30, 0, 0], 0.8: [-10, 0, 0], 1.0: [0, 0, 0]})
    sm.rot("jaw", {0: [0, 0, 0], 0.6: [25, 0, 0], 0.85: [0, 0, 0], 1.0: [0, 0, 0]})
    return m


def nue():
    """A great masked owl: layered wings that bend at the wrist and fan their primaries, feathered legs, gripping talons. Faces -Z."""
    m = Model("nue", 64)
    body = m.bone("body", None, [0, 16, 0])
    body.box((0, 11, -1), (8, 10, 7), FEATHER_DARK)                                   # torso
    body.box((0, 11.4, -4.2), (6.6, 7.4, 1.2), FEATHER_TIP)                           # pale chest
    body.box((0, 10.2, 0), (6, 1.6, 5), FEATHER_DARK, inflate=0.2)                    # belly fluff
    head = body.bone("head", [0, 21, -1])
    head.box((0, 21, -1), (7.4, 6, 6.4), FEATHER_DARK)
    head.box((0, 21.4, -4.35), (7.0, 5.2, 0.5), FACE_DISC, decals={"north": [("eye", 0.27, 0.48, 0.17, GOLD_EYE), ("eye", 0.73, 0.48, 0.17, GOLD_EYE)]})
    head.box((0, 25.6, -4.5), (7.6, 0.9, 1.0), INK)                                   # brow ridge
    head.box((0, 21.6, -5.4), (1.4, 2.2, 1.2), TALON)                                 # beak
    head.box((0, 21.1, -5.0), (1.0, 0.8, 0.8), TALON)
    for s in (1, -1):
        head.cube(((2.2 if s > 0 else -3.6), 26.6, -2.4), (1.4, 3.4, 1.4), FEATHER_DARK, rot=[-12, 0, -22 * s], pivot=[2.9 * s, 26.6, -1.7])   # ear tufts
    for s, n in ((1, "l"), (-1, "r")):
        x0 = 4 if s > 0 else -4
        w1 = body.bone("wing_" + n, [x0, 20, 0])
        w1.cube((x0 if s > 0 else x0 - 9, 18.6, -2.8), (9, 1.6, 7), FEATHER_DARK)               # arm with coverts
        w1.cube((x0 if s > 0 else x0 - 9, 18.2, 3.2), (9, 0.8, 2.5), FEATHER_TIP)                # trailing secondaries
        x1 = x0 + 9 * s
        w2 = w1.bone("wing2_" + n, [x1, 19.4, 0])
        w2.cube((x1 if s > 0 else x1 - 8, 18.9, -2.4), (8, 1.0, 6), FEATHER_DARK)
        w2.cube((x1 if s > 0 else x1 - 8, 18.7, 3.0), (8, 0.6, 2.2), FEATHER_TIP)
        x2 = x1 + 8 * s
        w3 = w2.bone("wing3_" + n, [x2, 19.3, 0])
        for f in range(5):   # primaries fanned out
            ang = (f - 1) * 12 * s
            w3.cube((x2 if s > 0 else x2 - 7, 19.0 + f * 0.05, -1.6 + f * 1.3), (7, 0.5, 1.3), FEATHER_TIP if f % 2 else FEATHER_DARK,
                    rot=[0, -ang, 0], pivot=[x2, 19.2, -1 + f * 1.3])
    t = body.bone("tail", [0, 12.5, 5.8])
    for f in range(5):
        t.cube((-0.8 + (f - 2) * 1.2, 11.8, 5.8), (1.6, 0.6, 6), FEATHER_DARK if f % 2 else FEATHER_TIP, rot=[-20, (f - 2) * 9, 0], pivot=[(f - 2) * 1.2, 12.1, 5.8])
    for s, n in ((1, "l"), (-1, "r")):
        lg = body.bone("leg_" + n, [1.9 * s, 11, 0])
        lg.box((1.9 * s, 8.2, 0), (2.4, 3.2, 2.4), FEATHER_TIP)                          # feathered thigh
        lg.box((1.9 * s, 4.6, 0), (1.2, 3.8, 1.2), TALON)
        toes = lg.bone("talon_" + n, [1.9 * s, 4.6, 0])
        for tt in range(3):
            toes.cube((1.9 * s - 1.1 + tt * 0.8, 4.0, -2.6), (0.5, 0.8, 2.6), TALON, rot=[-20, (tt - 1) * 15, 0], pivot=[1.9 * s, 4.6, 0])
            toes.cube((1.9 * s - 1.1 + tt * 0.8, 3.4, -2.9), (0.5, 0.8, 0.5), INK)
        toes.cube((1.9 * s - 0.25, 4.0, 0.2), (0.5, 0.8, 1.8), TALON, rot=[20, 0, 0], pivot=[1.9 * s, 4.6, 0])

    def flap(a, amp, base, cycles=1, lag=0.12):
        for s, n in ((1, "l"), (-1, "r")):
            a.wave("wing_" + n, amp=(0, 0, amp * s), offset=(0, 0, base * s), cycles=cycles)
            a.wave("wing2_" + n, amp=(0, 0, amp * 0.6 * s), offset=(0, 0, -base * 0.3 * s), cycles=cycles, phase=lag)
            a.wave("wing3_" + n, amp=(0, 0, amp * 0.5 * s), cycles=cycles, phase=lag * 2)

    idle = m.anim("idle", 1.2)   # hovering: slow, deep beats
    flap(idle, 34, 6)
    idle.wave("body", "position", amp=(0, 0.9, 0), phase=0.25)
    idle.wave("head", amp=(0, 14, 4), cycles=1, phase=0.1)
    idle.wave("tail", amp=(6, 0, 0), phase=0.3)
    for n in ("l", "r"):
        idle.wave("leg_" + n, amp=(6, 0, 0), offset=(12, 0, 0), phase=0.25)
    walk = m.anim("walk", 0.7)   # flying forward: pitched, faster, the legs tucked back
    flap(walk, 42, 4)
    walk.rot("body", {0: [22, 0, 0], 0.7: [22, 0, 0]})
    walk.rot("head", {0: [-18, 0, 0], 0.7: [-18, 0, 0]})
    for n in ("l", "r"):
        walk.rot("leg_" + n, {0: [55, 0, 0], 0.7: [55, 0, 0]})
    walk.wave("body", "position", amp=(0, 1.0, 0), phase=0.25)
    dive = m.anim("attack", 0.9, loop=False)   # rear up, fold the wings, drop with talons first, flare open on the strike
    dive.rot("body", {0: [0, 0, 0], 0.2: [-20, 0, 0], 0.45: [50, 0, 0], 0.65: [-10, 0, 0], 0.9: [0, 0, 0]})
    for s, n in ((1, "l"), (-1, "r")):
        dive.rot("wing_" + n, {0: [0, 0, 0], 0.2: [0, 0, 40 * s], 0.45: [0, 50 * s, -70 * s], 0.65: [0, 0, 40 * s], 0.9: [0, 0, 0]})
        dive.rot("wing2_" + n, {0: [0, 0, 0], 0.45: [0, 0, -60 * s], 0.65: [0, 0, 10 * s], 0.9: [0, 0, 0]})
        dive.rot("leg_" + n, {0: [0, 0, 0], 0.2: [20, 0, 0], 0.45: [-75, 0, 0], 0.65: [-60, 0, 0], 0.9: [0, 0, 0]})
        dive.rot("talon_" + n, {0: [0, 0, 0], 0.45: [-30, 0, 0], 0.6: [45, 0, 0], 0.9: [0, 0, 0]})
    dive.rot("tail", {0: [0, 0, 0], 0.45: [30, 0, 0], 0.65: [-20, 0, 0], 0.9: [0, 0, 0]})
    ride = m.anim("ride", 0.5)   # carrying its summoner: hard, fast beats, talons clenched below
    flap(ride, 48, 8, lag=0.1)
    ride.rot("body", {0: [10, 0, 0], 0.5: [10, 0, 0]})
    for n in ("l", "r"):
        ride.rot("leg_" + n, {0: [-12, 0, 0], 0.5: [-12, 0, 0]})
        ride.rot("talon_" + n, {0: [40, 0, 0], 0.5: [40, 0, 0]})
    ride.wave("body", "position", amp=(0, 1.2, 0), phase=0.25)
    sm = m.anim("summon", 1.2, loop=False)   # bursts up out of the ink with the wings wrapped, then throws them open
    sm.pos("body", {0: [0, -16, 0], 0.5: [0, -2, 0], 0.8: [0, 2, 0], 1.2: [0, 0, 0]})
    for s, n in ((1, "l"), (-1, "r")):
        sm.rot("wing_" + n, {0: [0, 60 * s, -80 * s], 0.5: [0, 60 * s, -80 * s], 0.75: [0, 0, 45 * s], 1.2: [0, 0, 0]})
        sm.rot("wing2_" + n, {0: [0, 0, -90 * s], 0.5: [0, 0, -90 * s], 0.75: [0, 0, 10 * s], 1.2: [0, 0, 0]})
    sm.rot("head", {0: [20, 0, 0], 0.6: [20, 0, 0], 0.8: [-25, 0, 0], 1.2: [0, 0, 0]})
    return m


def toad():
    """A huge warty toad: jointed legs, eyes with lids, a throat sac that swells, and a three-part tongue. Faces -Z."""
    m = Model("toad", 66)
    body = m.bone("body", None, [0, 6, 0])
    body.box((0, 3, 0), (16, 9, 15), TOAD_SKIN)
    body.box((0, 11.5, 1.5), (13, 2, 11), TOAD_SKIN)                                   # hunched back
    body.box((0, 2.5, -1), (13, 3, 12), TOAD_BELLY)
    r = __import__("random").Random(9)
    for i in range(16):   # warts
        x, z, sz = r.uniform(-6.5, 6.5), r.uniform(-4, 7), r.uniform(0.8, 1.6)
        body.box((x, 13.2 if abs(x) < 5.5 else 11.6, z), (sz, sz * 0.7, sz), WART)
    head = body.bone("head", [0, 9, -7.5])
    head.box((0, 7.5, -11.5), (15, 5.5, 7), TOAD_SKIN, decals={"north": [("line", [(0.04, 0.55), (0.5, 0.62), (0.96, 0.55)], (30, 24, 30), 1)]})
    for s, n in ((1, "l"), (-1, "r")):
        head.box((4.6 * s, 12.8, -11.5), (4.0, 2.6, 4.0), TOAD_SKIN)                 # eye mounds
        head.box((4.6 * s, 13.6, -11.7), (3.2, 3.0, 3.2), TOAD_SKIN)
        eye_cube(head, (4.6 * s, 14.4, -13.4), (2.0, 1.4, 0.2), (255, 206, 70), "north")
        eye_cube(head, (6.3 * s, 14.4, -11.9), (0.2, 1.4, 2.0), (255, 206, 70), "east" if s > 0 else "west")
        head.box((4.6 * s, 14.4, -13.55), (0.5, 1.4, 0.1), INK)                                   # slit pupil
        lid = head.bone("lid_" + n, [4.6 * s, 16.7, -11.7])
        lid.box((4.6 * s, 16.2, -11.7), (3.4, 0.6, 3.4), LID)
    jaw = head.bone("jaw", [0, 8.2, -8.5])
    jaw.box((0, 5.8, -11.4), (14.6, 2.4, 6.8), TOAD_BELLY)
    jaw.box((0, 8.2, -11.0), (13, 0.2, 5.8), MOUTH_IN)
    sac = jaw.bone("sac", [0, 5.8, -10])
    sac.box((0, 4.6, -11.5), (8, 2.2, 5), SAC)
    t0 = head.bone("tongue", [0, 8.4, -9])
    t0.box((0, 8.25, -10.0), (2.6, 0.9, 2.0), TONGUE)
    t1 = t0.bone("tongue1", [0, 8.5, -11.0])
    t1.box((0, 8.25, -12.0), (2.3, 0.8, 2.0), TONGUE)
    t2 = t1.bone("tongue2", [0, 8.5, -13.0])
    t2.box((0, 8.2, -13.9), (3.0, 1.0, 1.8), TONGUE)                                   # sticky tip, resting just inside the lips
    # front legs: arm + forearm + splayed hand; hind legs: thigh + shin + long foot
    for s, n in ((1, "l"), (-1, "r")):
        arm = body.bone("arm_" + n, [6.5 * s, 6, -5])
        arm.box((7.2 * s, 2.5, -5.2), (2.6, 4, 2.6), TOAD_SKIN)
        fa = arm.bone("forearm_" + n, [7.2 * s, 2.6, -5.2])
        fa.box((7.6 * s, 0.6, -5.6), (2.2, 2.2, 2.2), TOAD_SKIN)
        for f in range(3):
            fa.cube((7.6 * s - 1.4 + f * 1.1, 0, -8.2), (0.8, 0.6, 2.8), INK, rot=[0, (f - 1) * 20, 0], pivot=[7.6 * s, 0.3, -6.4])
        th = body.bone("thigh_" + n, [6.5 * s, 7, 4.5])
        th.cube((6.2 * s - 2.8, 2.2, 2.0), (5.6, 5, 7), TOAD_SKIN, rot=[0, -15 * s, 0], pivot=[6.5 * s, 4.5, 4.5])
        sh = th.bone("shin_" + n, [7.6 * s, 2.4, 0.8])
        sh.cube((7.8 * s - 1.8, 0.6, -1.2), (3.6, 2.4, 6), TOAD_SKIN, rot=[0, -10 * s, 0], pivot=[7.8 * s, 1.8, 0.8])
        ft = sh.bone("foot_" + n, [8.2 * s, 0.6, -1.4])
        ft.cube((8.2 * s - 2.2, 0, -5.2), (4.4, 0.7, 4.2), INK, rot=[0, -10 * s, 0], pivot=[8.2 * s, 0.3, -1.4])

    idle = m.anim("idle", 3.0)
    idle.wave("body", "scale", amp=(0.025, 0.04, 0.02), offset=(1, 1, 1), cycles=2)
    idle.scale("sac", {0: [1, 1, 1], 0.4: [1.25, 1.6, 1.15], 0.8: [1, 1, 1], 1.6: [1, 1, 1], 2.0: [1.25, 1.6, 1.15], 2.4: [1, 1, 1], 3.0: [1, 1, 1]})
    for n in ("l", "r"):
        idle.pos("lid_" + n, {0: [0, 0, 0], 2.5: [0, 0, 0], 2.6: [0, -2.2, 0], 2.75: [0, 0, 0], 3.0: [0, 0, 0]})
    idle.wave("head", amp=(0, 6, 0), cycles=1)
    walk = m.anim("walk", 0.9)   # a heavy hop: push off with the hind legs, land on the hands
    walk.pos("body", {0: [0, 0, 0], 0.15: [0, -0.8, 0], 0.35: [0, 4.5, -2], 0.55: [0, 0.5, -1], 0.65: [0, -0.6, 0], 0.9: [0, 0, 0]})
    walk.rot("body", {0: [0, 0, 0], 0.15: [6, 0, 0], 0.35: [-14, 0, 0], 0.55: [8, 0, 0], 0.9: [0, 0, 0]})
    for n in ("l", "r"):
        walk.rot("thigh_" + n, {0: [0, 0, 0], 0.15: [-10, 0, 0], 0.35: [50, 0, 0], 0.6: [0, 0, 0], 0.9: [0, 0, 0]})
        walk.rot("shin_" + n, {0: [0, 0, 0], 0.15: [10, 0, 0], 0.35: [-35, 0, 0], 0.6: [0, 0, 0], 0.9: [0, 0, 0]})
        walk.rot("arm_" + n, {0: [0, 0, 0], 0.35: [-40, 0, 0], 0.55: [-10, 0, 0], 0.65: [10, 0, 0], 0.9: [0, 0, 0]})
    a = m.anim("attack", 0.9, loop=False)   # rear back, gape, and fire the tongue out
    a.rot("head", {0: [0, 0, 0], 0.12: [-14, 0, 0], 0.7: [-12, 0, 0], 0.9: [0, 0, 0]})
    a.rot("jaw", {0: [0, 0, 0], 0.12: [42, 0, 0], 0.7: [40, 0, 0], 0.9: [0, 0, 0]})
    a.rot("tongue", {0: [0, 0, 0], 0.12: [-12, 0, 0], 0.2: [10, 0, 0], 0.7: [10, 0, 0], 0.9: [0, 0, 0]})
    # the segments share one pivot at the back of the mouth, so stretching the root carries the rest out unbroken
    a.scale("tongue", {0: [1, 1, 1], 0.12: [1, 1, 1], 0.22: [1, 1, 4.5], 0.5: [1, 1, 4.5], 0.7: [1, 1, 1], 0.9: [1, 1, 1]})
    a.rot("tongue2", {0: [0, 0, 0], 0.22: [-25, 0, 0], 0.4: [15, 0, 0], 0.5: [0, 0, 0], 0.9: [0, 0, 0]})
    a.scale("sac", {0: [1, 1, 1], 0.12: [1.2, 1.3, 1.1], 0.4: [1, 1, 1], 0.9: [1, 1, 1]})
    c = m.anim("croak", 1.0, loop=False)
    c.scale("sac", {0: [1, 1, 1], 0.2: [1.6, 2.4, 1.4], 0.45: [1.1, 1.2, 1.05], 0.6: [1.6, 2.4, 1.4], 0.85: [1, 1, 1], 1.0: [1, 1, 1]})
    c.rot("head", {0: [0, 0, 0], 0.2: [-10, 0, 0], 0.6: [-10, 0, 0], 1.0: [0, 0, 0]})
    c.rot("jaw", {0: [0, 0, 0], 0.2: [6, 0, 0], 0.6: [6, 0, 0], 1.0: [0, 0, 0]})
    sm = summon_rise(m, "body", 14, 1.1)
    sm.scale("sac", {0: [1, 1, 1], 0.8: [1, 1, 1], 0.95: [1.6, 2.4, 1.4], 1.1: [1, 1, 1]})
    return m


def rabbit():
    """One of Rabbit Escape's swarm: round and quick, with two-part ears and spring-loaded hind legs."""
    m = Model("rabbit_escape", 68)
    body = m.bone("body", None, [0, 3, 0])
    body.box((0, 1.4, 0), (3.8, 3.6, 5), RABBIT_FUR)
    body.box((0, 1.6, 2.6), (3.4, 3.0, 1.2), RABBIT_FUR, inflate=0.1)                  # rump
    body.box((0, 3.0, 3.1), (1.6, 1.6, 1.2), FUR_LIGHT, inflate=0.15)                  # tail puff
    head = body.bone("head", [0, 4.4, -2.4])
    head.box((0, 3.4, -4.6), (3.2, 3.0, 3.0), RABBIT_FUR)
    for s in (1, -1):
        eye_cube(head, (1.65 * s, 4.7, -5.0), (0.2, 0.9, 1.0), (255, 50, 60), "east" if s > 0 else "west")
    head.box((0, 3.6, -5.3), (1.8, 1.4, 0.8), FUR_LIGHT)                                # muzzle
    nose = head.bone("nose", [0, 4.6, -5.6])
    nose.box((0, 4.3, -5.75), (0.6, 0.5, 0.3), EAR_IN)
    for s, n in ((1, "l"), (-1, "r")):
        e = head.bone("ear_" + n, [0.8 * s, 6.3, -3.6])
        e.box((0.8 * s, 6.3, -3.6), (1.1, 2.0, 0.6), RABBIT_FUR)
        e.box((0.8 * s, 6.6, -3.93), (0.6, 1.5, 0.1), EAR_IN)
        e2 = e.bone("ear2_" + n, [0.8 * s, 8.3, -3.6])
        e2.box((0.8 * s, 8.3, -3.6), (1.0, 1.8, 0.55), RABBIT_FUR)
        e2.box((0.8 * s, 9.4, -3.6), (1.05, 0.8, 0.6), INK)
    for s, n in ((1, "l"), (-1, "r")):
        fl = body.bone("front_" + n, [1.0 * s, 2.0, -1.8])
        fl.box((1.0 * s, 0, -2.0), (1.0, 2.0, 1.0), RABBIT_FUR)
        fl.box((1.0 * s, 0, -2.3), (1.0, 0.35, 0.6), INK)
        hl = body.bone("hind_" + n, [1.4 * s, 2.6, 1.6])
        hl.box((1.4 * s, 1.0, 1.6), (1.2, 2.4, 2.2), RABBIT_FUR)                          # haunch
        hf = hl.bone("foot_" + n, [1.4 * s, 1.0, 1.6])
        hf.box((1.4 * s, 0, 0.6), (1.1, 0.7, 3.0), RABBIT_FUR)
        hf.box((1.4 * s, 0, -0.3), (1.1, 0.4, 0.7), INK)

    idle = m.anim("idle", 2.0)
    idle.pos("nose", {0: [0, 0, 0], 0.1: [0, 0.15, 0], 0.2: [0, 0, 0], 0.3: [0, 0.15, 0], 0.4: [0, 0, 0], 2.0: [0, 0, 0]})
    idle.wave("head", amp=(5, 12, 0), cycles=1)
    for s, n in ((1, "l"), (-1, "r")):
        idle.wave("ear_" + n, amp=(8, 0, 6 * s), phase=0.3 * (s > 0))
        idle.wave("ear2_" + n, amp=(14, 0, 0), phase=0.3 * (s > 0) + 0.15)
    idle.wave("body", "scale", amp=(0.03, 0.04, 0.03), offset=(1, 1, 1), cycles=3)
    def hop(a, L, height):
        a.pos("body", {0: [0, 0, 0], L * 0.3: [0, height, 0], L * 0.6: [0, 0, 0], L: [0, 0, 0]})
        a.rot("body", {0: [0, 0, 0], L * 0.15: [-12, 0, 0], L * 0.45: [10, 0, 0], L * 0.6: [0, 0, 0], L: [0, 0, 0]})
        for n in ("l", "r"):
            a.rot("hind_" + n, {0: [0, 0, 0], L * 0.15: [40, 0, 0], L * 0.45: [-10, 0, 0], L: [0, 0, 0]})
            a.rot("foot_" + n, {0: [0, 0, 0], L * 0.15: [-30, 0, 0], L * 0.45: [10, 0, 0], L: [0, 0, 0]})
            a.rot("front_" + n, {0: [0, 0, 0], L * 0.3: [-50, 0, 0], L * 0.55: [20, 0, 0], L: [0, 0, 0]})
            a.rot("ear_" + n, {0: [0, 0, 0], L * 0.3: [35, 0, 0], L * 0.6: [10, 0, 0], L: [0, 0, 0]})
            a.rot("ear2_" + n, {0: [0, 0, 0], L * 0.3: [25, 0, 0], L * 0.7: [-10, 0, 0], L: [0, 0, 0]})
    hop(m.anim("walk", 0.45), 0.45, 1.8)
    hop(m.anim("run", 0.3), 0.3, 2.6)
    a = m.anim("attack", 0.35, loop=False)
    a.rot("head", {0: [0, 0, 0], 0.1: [30, 0, 0], 0.2: [0, 0, 0], 0.28: [25, 0, 0], 0.35: [0, 0, 0]})
    a.pos("body", {0: [0, 0, 0], 0.1: [0, 0, -1], 0.35: [0, 0, 0]})
    summon_rise(m, "body", 7, 0.7)
    return m


MAHO_SKIN = Mat((30, 28, 38), (50, 46, 60), noise=0.08, patterns=[("mottle", {"amount": 0.3}), ("fibers", {"amount": 0.15})], edge=0.14)
MAHO_PLATE = Mat((208, 202, 188), (164, 158, 146), noise=0.06, patterns=[("hem", {"depth": 2}), ("speckle", {"amount": 0.12})], edge=0.22)
MAHO_DARK = Mat((16, 14, 22), (34, 30, 44), noise=0.06, patterns=[("hem", {"depth": 2})], edge=0.12)
SEAL_GLOW = (255, 226, 150)


def mahoraga():
    """Mahoraga, Ten Shadows' strongest shikigami: an original take, a towering colossus of layered ink and bone-white plate.
    Eight empty seal sockets sit across its chest; one burns alight each time it adapts. Faces -Z."""
    m = Model("mahoraga", 70)
    body = m.bone("body", None, [0, 24, 0])
    body.box((0, 21, 0), (14, 7, 9), MAHO_SKIN)                                              # hips
    for nm, (x, z, w, d, rx, rz) in {"skirt_f": (0, -4.8, 11, 0.8, 0, 0), "skirt_b": (0, 4.8, 12, 0.8, 0, 0),
                                     "skirt_l": (7.3, 0, 0.8, 7, 0, 0), "skirt_r": (-7.3, 0, 0.8, 7, 0, 0)}.items():
        sk = body.bone(nm, [x, 23.5, z])
        sk.box((x, 13.5, z), (w, 10, d), MAHO_PLATE if nm in ("skirt_f", "skirt_b") else MAHO_DARK)
    for s, n in ((1, "l"), (-1, "r")):
        th = body.bone("leg_" + n, [4.2 * s, 22, 0])
        th.box((4.2 * s, 13, 0), (6.4, 10, 6.4), MAHO_SKIN)
        th.box((4.2 * s, 13.2, -3.4), (5.6, 2.6, 0.8), MAHO_PLATE)                              # knee guard
        sh = th.bone("shin_" + n, [4.2 * s, 13.5, 0])
        sh.box((4.2 * s, 2, 0.4), (5.4, 11.6, 5.4), MAHO_SKIN)
        sh.box((4.2 * s, 3.5, -2.6), (5.8, 9, 0.9), MAHO_PLATE)                                # shin plate
        sh.box((4.2 * s, 0, -0.8), (6.4, 2.4, 8.4), MAHO_DARK)                                # foot
    torso = body.bone("torso", [0, 28, 0], rot=[10, 0, 0])   # hunched forward
    torso.box((0, 27.5, 0), (12, 6.5, 8), MAHO_SKIN, decals={"north": [("line", [(0.5, 0.1), (0.5, 0.9)], (14, 12, 20), 1),
                                                                         ("line", [(0.15, 0.5), (0.85, 0.5)], (14, 12, 20), 1)]})   # abdomen
    torso.box((0, 33.5, -0.5), (20, 9.5, 11), MAHO_SKIN)                                     # chest
    for s in (1, -1):
        torso.box((4.3 * s, 33.6, -6.4), (7.6, 8.4, 0.8), MAHO_PLATE)                        # pectoral plates
    torso.box((0, 33.0, -6.6), (1.2, 9.6, 0.8), MAHO_DARK)                                  # centre ridge
    # the eight seals run down the chest in two columns, like ribs: empty sockets until they burn alight
    SEAL_AT = [(4.3 * (1 if i % 2 == 0 else -1), 39.6 - (i // 2) * 2.0) for i in range(8)]
    for x, y in SEAL_AT:
        torso.box((x, y, -6.85), (4.6, 1.2, 0.1), MAHO_DARK)
    seals = torso.bone("seals", [0, 37, -7])
    for i, (x, y) in enumerate(SEAL_AT):
        sb = seals.bone(f"seal{i}", [x, y + 0.6, -7])
        eye_cube(sb, (x, y + 0.15, -7.0), (4.2, 0.9, 0.3), SEAL_GLOW, "north")
    for i in range(4):   # plates down the spine
        torso.cube((-1.5, 31 + i * 3, 5.0), (3, 2.6, 2 + i * 0.4), MAHO_PLATE if i % 2 else MAHO_DARK, rot=[25, 0, 0], pivot=[0, 32 + i * 3, 5.0])
    head = torso.bone("head", [0, 43, -1], rot=[-10, 0, 0])
    head.box((0, 42.4, -1.2), (7, 7, 7), MAHO_SKIN)
    head.box((0, 42.6, -5.0), (6.6, 6.2, 0.7), MAHO_PLATE)                                  # smooth mask
    eye_cube(head, (0, 46.0, -5.45), (4.8, 0.7, 0.2), (210, 240, 255), "north")              # a single slit of light
    head.box((0, 41.6, -4.4), (5.2, 1.6, 2.4), MAHO_DARK)                                   # chin guard
    for i in range(5):   # a ridge of fins sweeping back off the skull and down the neck
        h, z, y = 5.2 - i * 0.7, -3.0 + i * 1.9, 49.2 - i * 0.9
        head.cube((-0.45, y, z - 0.7), (0.9, h, 1.4), MAHO_PLATE if i % 2 == 0 else MAHO_DARK, rot=[-62, 0, 0], pivot=[0, y + 0.2, z])
    for s, n in ((1, "l"), (-1, "r")):
        arm = torso.bone("arm_" + n, [11 * s, 40, 0])
        arm.cube((11 * s - 4.5, 39.6, -4.5), (9, 3, 9), MAHO_PLATE, rot=[0, 0, -14 * s], pivot=[11 * s, 41, 0])      # pauldron
        arm.cube((12 * s - 4.2, 37.6, -4.2), (8.4, 2.4, 8.4), MAHO_DARK, rot=[0, 0, -22 * s], pivot=[11 * s, 39, 0])
        arm.cube((13 * s - 3.8, 35.8, -3.8), (7.6, 2.0, 7.6), MAHO_PLATE, rot=[0, 0, -30 * s], pivot=[11 * s, 37.5, 0])
        arm.box((12.6 * s, 29.5, 0), (5.6, 10, 5.6), MAHO_SKIN)                                 # upper arm
        fa = arm.bone("forearm_" + n, [12.6 * s, 30, 0])
        fa.box((12.6 * s, 21, 0), (5.8, 9.5, 5.8), MAHO_SKIN)
        fa.box((12.6 * s, 21.5, 0), (7.0, 6.5, 7.0), MAHO_PLATE)                               # gauntlet
        fa.box((12.6 * s, 16.4, -0.3), (6.8, 5.0, 6.8), MAHO_DARK)                             # fist
        for f in range(2):   # bony fins along the outside of the forearm
            fa.cube((15.6 * s - 0.4 + (0.3 * s), 22 + f * 3.2, -1.2), (0.8, 2.6, 4.0), MAHO_PLATE, rot=[0, 0, -28 * s], pivot=[15.6 * s, 22 + f * 3.2, 0])
        for kk in range(4):
            fa.box((12.6 * s + (kk - 1.5) * 1.6, 16.6, -3.9), (1.2, 1.4, 0.6), MAHO_PLATE)       # knuckle studs

    idle = m.anim("idle", 3.2)
    idle.wave("torso", "scale", amp=(0.02, 0.015, 0.025), offset=(1, 1, 1), cycles=2)
    idle.wave("head", amp=(4, 14, 0), cycles=1)
    for s, n in ((1, "l"), (-1, "r")):
        idle.wave("arm_" + n, amp=(3, 0, 2 * s), offset=(-6, 0, 3 * s), cycles=2, phase=0.1)
        idle.wave("forearm_" + n, amp=(3, 0, 0), offset=(-10, 0, 0), cycles=2, phase=0.2)
    for nm in ("skirt_f", "skirt_b"):
        idle.wave(nm, amp=(2, 0, 0), cycles=2, phase=0.3)
    walk = m.anim("walk", 1.4)
    for s, n in ((1, "l"), (-1, "r")):
        ph = 0.0 if s > 0 else 0.5
        walk.wave("leg_" + n, amp=(24, 0, 0), phase=ph)
        walk.wave("shin_" + n, amp=(16, 0, 0), offset=(16, 0, 0), phase=ph + 0.25)
        walk.wave("arm_" + n, amp=(16, 0, 0), offset=(-6, 0, 3 * s), phase=ph + 0.5)
        walk.wave("forearm_" + n, amp=(8, 0, 0), offset=(-14, 0, 0), phase=ph + 0.6)
    walk.wave("body", "position", amp=(0, -0.9, 0), cycles=2, shape="abs")
    walk.wave("torso", amp=(3, 7, 0))
    walk.wave("skirt_f", amp=(10, 0, 0), cycles=2)
    a = m.anim("attack", 1.0, loop=False)   # a hammer-fist from overhead
    a.rot("arm_r", {0: [0, 0, 0], 0.4: [-165, 10, 0], 0.55: [-40, 0, 0], 0.8: [-30, 0, 0], 1.0: [0, 0, 0]})
    a.rot("forearm_r", {0: [0, 0, 0], 0.4: [-40, 0, 0], 0.55: [-5, 0, 0], 1.0: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.4: [-10, -15, 0], 0.55: [22, 10, 0], 0.8: [18, 5, 0], 1.0: [0, 0, 0]})
    a.rot("arm_l", {0: [0, 0, 0], 0.4: [-30, 0, 20], 0.55: [10, 0, 10], 1.0: [0, 0, 0]})
    sl = m.anim("slam", 1.7, loop=False)    # both fists up, then down into the ground
    for s, n in ((1, "l"), (-1, "r")):
        sl.rot("arm_" + n, {0: [0, 0, 0], 0.6: [-170, 0, -15 * s], 0.85: [-40, 0, 0], 1.3: [-40, 0, 0], 1.7: [0, 0, 0]})
        sl.rot("forearm_" + n, {0: [0, 0, 0], 0.6: [-30, 0, 0], 0.85: [0, 0, 0], 1.7: [0, 0, 0]})
        sl.rot("leg_" + n, {0: [0, 0, 0], 0.6: [-10, 0, 0], 0.85: [-35, 0, 6 * s], 1.3: [-35, 0, 6 * s], 1.7: [0, 0, 0]})
        sl.rot("shin_" + n, {0: [0, 0, 0], 0.85: [45, 0, 0], 1.3: [45, 0, 0], 1.7: [0, 0, 0]})
    sl.rot("torso", {0: [0, 0, 0], 0.6: [-18, 0, 0], 0.85: [40, 0, 0], 1.3: [38, 0, 0], 1.7: [0, 0, 0]})
    sl.pos("body", {0: [0, 0, 0], 0.6: [0, 1.5, 0], 0.85: [0, -6, 0], 1.3: [0, -6, 0], 1.7: [0, 0, 0]})
    sl.rot("head", {0: [0, 0, 0], 0.6: [-20, 0, 0], 0.85: [-25, 0, 0], 1.7: [0, 0, 0]})
    ad = m.anim("adapt", 1.6, loop=False)   # the plates ratchet open and lock shut again in a new arrangement
    ad.scale("torso", {0: [1, 1, 1], 0.3: [1.06, 1.04, 1.08], 0.9: [1.06, 1.04, 1.08], 1.0: [0.98, 0.98, 0.98], 1.2: [1, 1, 1]})
    for s, n in ((1, "l"), (-1, "r")):
        ad.rot("arm_" + n, {0: [0, 0, 0], 0.3: [-10, 0, 35 * s], 0.6: [-10, 0, 28 * s], 0.9: [-10, 0, 40 * s], 1.0: [0, 0, 5 * s], 1.6: [0, 0, 0]})
        ad.rot("forearm_" + n, {0: [0, 0, 0], 0.3: [-50, 0, 0], 0.9: [-50, 0, 0], 1.0: [-10, 0, 0], 1.6: [0, 0, 0]})
    for nm, ax in (("skirt_f", (-30, 0, 0)), ("skirt_b", (30, 0, 0)), ("skirt_l", (0, 0, -30)), ("skirt_r", (0, 0, 30))):
        ad.rot(nm, {0: [0, 0, 0], 0.3: list(ax), 0.6: [v * 0.7 for v in ax], 0.9: list(ax), 1.0: [0, 0, 0], 1.6: [0, 0, 0]})
    ad.rot("head", {0: [0, 0, 0], 0.3: [-25, 0, 0], 0.9: [-28, 0, 0], 1.05: [6, 0, 0], 1.6: [0, 0, 0]})
    ad.scale("seals", {0: [1, 1, 1], 0.9: [1, 1, 1], 1.0: [1.25, 1.25, 1.25], 1.3: [1, 1, 1], 1.6: [1, 1, 1]})
    ro = m.anim("roar", 1.8, loop=False)
    ro.rot("head", {0: [0, 0, 0], 0.3: [-35, 0, 0], 1.4: [-38, 0, 0], 1.8: [0, 0, 0]})
    ro.rot("torso", {0: [0, 0, 0], 0.3: [-14, 0, 0], 1.4: [-14, 0, 0], 1.8: [0, 0, 0]})
    for s, n in ((1, "l"), (-1, "r")):
        ro.rot("arm_" + n, {0: [0, 0, 0], 0.3: [-20, 0, 50 * s], 1.4: [-22, 0, 55 * s], 1.8: [0, 0, 0]})
        ro.rot("forearm_" + n, {0: [0, 0, 0], 0.3: [-40, 0, 0], 1.4: [-45, 0, 0], 1.8: [0, 0, 0]})
    sm = summon_rise(m, "body", 52, 1.6)
    sm.rot("head", {0: [30, 0, 0], 1.0: [30, 0, 0], 1.3: [-30, 0, 0], 1.6: [0, 0, 0]})
    for s, n in ((1, "l"), (-1, "r")):
        sm.rot("arm_" + n, {0: [-60, 0, -40 * s], 1.0: [-60, 0, -40 * s], 1.3: [-20, 0, 45 * s], 1.6: [0, 0, 0]})
    return m


ALL = [lambda: dog("divine_dog_white", FUR_WHITE, MARK_WHITE, GOLD_EYE, 1.0, 60),
       lambda: dog("divine_dog_black", FUR_BLACK, MARK_WHITE, BLUE_EYE, 1.0, 61),
       lambda: dog("divine_dog_totality", FUR_DEEP, MARK_WHITE, GOLD_EYE, 1.55, 62, totality=True),
       nue, toad, rabbit, mahoraga]

if __name__ == "__main__":
    tiles = []
    for fn in ALL:
        m = fn()
        m.write(ASSETS)
        frames = [m.render(size=300)]
        for nm in ("walk", "run", "attack", "slam", "adapt", "pounce", "ride", "croak", "summon"):
            a = m.anims.get(nm)
            if a: frames.append(m.render(a, a.length * 0.3, size=300))
        frames.append(m.render(size=300, yaw=215))
        row = Image.new("RGBA", (300 * len(frames), 320), (24, 22, 30, 255))
        names = ["rest"] + [nm for nm in ("walk", "run", "attack", "slam", "adapt", "pounce", "ride", "croak", "summon") if nm in m.anims] + ["back"]
        for i, f in enumerate(frames):
            row.paste(f, (300 * i, 20))
            ImageDraw.Draw(row).text((300 * i + 6, 300), names[i], fill=(200, 200, 210))
        ImageDraw.Draw(row).text((6, 4), f"{m.name}  atlas {m.atlas[0]}x{m.atlas[1]}", fill=(230, 230, 230))
        row.save(f"/tmp/prev_{m.name}.png")
        print(m.name, m.atlas, len(m.bones), "bones")
