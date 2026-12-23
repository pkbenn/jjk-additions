"""JJK Additions, Phase 7: nineteen original curses. Folklore names, our own shapes and colours.
Run: python3 curses/additions.py [name ...]   (writes assets, previews to /tmp/prev_<name>.png)"""
import sys
from models import *
from reactions import add as reactions


def M(base, alt, *pat, **kw):
    return Mat(base, alt, patterns=list(pat), **kw)


MOT, FIB, SPK = ("mottle", {}), ("fibers", {"amount": 0.2}), ("speckle", {})


def hem(d):
    return ("hem", {"depth": d})


def eye(x, y, r, iris=(255, 70, 40), **kw):
    return ("eye", x, y, r, dict({"iris": iris}, **kw))


def chain(parent, name, pts, sizes, mats, pre=0):
    """Bones end to end: pts are pivots, sizes (w, h, d) cubes that run from each pivot to the next."""
    out, p = [], parent
    for i in range(len(pts) - 1):
        a, b = pts[i], pts[i + 1]
        p = p.bone(f"{name}{i + pre}", list(a))
        out.append(p)
        lo = [min(a[k], b[k]) for k in range(3)]
        ln = [abs(a[k] - b[k]) for k in range(3)]
        w = sizes[i]
        ax = ln.index(max(ln))
        o, s = [0, 0, 0], [0, 0, 0]
        dims = iter(w)
        for k in range(3):
            if k == ax:
                o[k], s[k] = lo[k] - 0.25, ln[k] + 0.5
            else:
                d = next(dims)
                o[k], s[k] = (a[k] + b[k]) / 2 - d / 2, d
        p.cube(o, s, mats[i % len(mats)] if isinstance(mats, (list, tuple)) else mats)
    return out


def sway(m, name, n, length, amp, start=0, ph=0.12, cycles=1, names=("idle", "walk"), axis=1):
    for an in names:
        a = m.anims.get(an) or m.anim(an, length)
        for i in range(start, n):
            v = [0, 0, 0]
            v[axis] = amp * (0.6 + i * 0.12)
            a.wave(f"{name}{i}", amp=v, phase=-i * ph, cycles=cycles)


def biped(m, length=1.0, legs=True, arms=("arm_l", "arm_r"), stride=28, bob=0.6, root="body"):
    idle, walk = m.anim("idle", 2.4), m.anim("walk", length)
    idle.wave("torso", amp=(2, 0, 0))
    idle.wave("skull", amp=(3, 0, 2), phase=0.3)
    for i, a in enumerate(arms):
        idle.wave(a, amp=(3, 0, 3 if i == 0 else -3), phase=0.2 + 0.4 * i)
        walk.wave(a, amp=(stride * 0.7, 0, 0), phase=0.5 * (i + 1))
    if legs:
        for s, n in SIDES:
            walk.wave("leg_" + n, amp=(stride, 0, 0), phase=0 if s > 0 else 0.5)
    walk.wave(root, "position", amp=(0, bob, 0), cycles=2)
    walk.wave("skull", amp=(0, 0, 3))
    return idle, walk


def swing(m, arm="arm_r", other=None, t=0.5):
    a = m.anim("attack", t, loop=False)
    a.rot(arm, {0: [0, 0, 0], t * 0.32: [150, 0, -18], t * 0.6: [15, 0, 14], t: [0, 0, 0]})
    if other:
        a.rot(other, {0: [0, 0, 0], t * 0.4: [140, 0, 18], t * 0.68: [15, 0, -14], t: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], t * 0.32: [10, 14, 0], t * 0.6: [-16, -14, 0], t: [0, 0, 0]})
    return a


def legs(body, x, top, w, mat, shoe, foot=3.4):
    for s, n in SIDES:
        l = body.bone("leg_" + n, [x * s, top, 0])
        l.cube((x * s - w / 2, 1, -w / 2), (w, top - 0.5, w), mat)
        l.cube((x * s - w / 2 - 0.2, 0, -foot + w / 2 + 0.6), (w + 0.4, 1.4, foot), shoe)


# ================================================================== Special Grade

def courtesan():
    m = Model("nine_tailed_courtesan", 701)
    ROBE = M((44, 32, 70), (92, 60, 120), ("spots", {"density": 0.012, "r": (0.7, 1.5), "color": (226, 168, 190)}), ("fibers", {"amount": 0.1}))
    INNER = M((222, 170, 182), (190, 120, 146), FIB)
    SILVER = M((206, 210, 220), (150, 156, 178), ("fibers", {"amount": 0.28}))
    TAILM = M((198, 200, 214), (120, 118, 152), ("fibers", {"amount": 0.3}), SPK)
    TIP = M((96, 226, 214), (190, 255, 244), ("spots", {"density": 0.05, "glowing": True, "color": (150, 255, 240)}), SPK)
    FACE = M((236, 226, 220), (214, 196, 196), noise=0.03)
    BROC = M((196, 154, 74), (110, 44, 74), ("bands", {"period": 4, "dark": 0.7}))
    body = m.bone("body", None, [0, 16, 0])
    # a bell of skirts in four stepped tiers, trailing at the back
    for i, (w, y, h, mt) in enumerate(((15, 0, 5, ROBE.variant(patterns=ROBE.patterns + [hem(2)])), (12.6, 5, 5, ROBE), (10, 10, 4, ROBE), (8, 14, 3, ROBE))):
        body.cube((-w / 2, y, -w / 2 + 0.5), (w, h, w), mt)
    body.cube((-1.6, 0.4, -7.3), (3.2, 14, 0.6), INNER)
    body.cube((-6, 0, 7), (12, 3, 8), ROBE.variant(patterns=ROBE.patterns + [hem(2)]))
    torso = body.bone("torso", [0, 17, 0])
    torso.cube((-4.4, 16.6, -3), (8.8, 5, 6), BROC)
    torso.cube((-3.4, 16.2, -3.8), (6.8, 5.6, 1), BROC.variant(base=(120, 44, 78)))   # knot at the front
    torso.cube((-1, 14, -4.1), (2, 6, 0.6), INNER)
    torso.cube((-4.2, 21.4, -2.7), (8.4, 6.4, 5.4), ROBE)
    torso.cube((-1.8, 22, -3), (3.6, 6, 0.5), FACE)
    torso.cube((-5.4, 26.4, -3), (10.8, 1.6, 6), INNER)
    for s, n in SIDES:
        arm = torso.bone("arm_" + n, [5 * s, 26.6, 0], rot=[18, 0, 10 * s])
        arm.cube((xo(s, 4.2, 3), 18, -1.8), (3, 9.4, 3.6), ROBE)
        fore = arm.bone("fore_" + n, [5.7 * s, 18.5, 0], rot=[42, 0, 0])
        fore.cube((xo(s, 3.6, 4.2), 9, -3), (4.2, 10, 6.4), ROBE.variant(patterns=ROBE.patterns + [hem(3)]))
        fore.cube((xo(s, 4, 3.4), 8.6, -2.4), (3.4, 1, 5.2), INNER)
        fore.cube((xo(s, 4.8, 1.8), 6.4, -1), (1.8, 3, 1.6), FACE)
        for k in range(3):
            fore.cube((xo(s, 4.7 + k * 0.7, 0.4), 4.6, -0.9 + k * 0.3), (0.4, 2, 0.4), TIP)
    head = torso.bone("head", [0, 28, 0])
    k = head.bone("skull", [0, 28, 0])
    k.cube((-3.4, 28, -3.4), (6.8, 7.4, 6.8), FACE, decals={"north": [
        ("line", [(0.18, 0.5), (0.42, 0.56)], (60, 20, 50), 1), ("line", [(0.58, 0.56), (0.82, 0.5)], (60, 20, 50), 1),
        ("rect", 0.44, 0.8, 0.56, 0.88, (170, 30, 60))]})
    # a fox half-mask, pushed down over the eyes: silver, with its own lit slits
    k.cube((-3.8, 31, -4.2), (7.6, 3.6, 1.2), SILVER, decals={"north": [
        ("line", [(0.12, 0.72), (0.40, 0.5)], (70, 240, 220), 2, {"glowing": True}), ("line", [(0.60, 0.5), (0.88, 0.72)], (70, 240, 220), 2, {"glowing": True}),
        ("line", [(0.5, 0.0), (0.5, 0.3)], (150, 40, 84), 2)]})
    k.cube((-1, 30.4, -5.6), (2, 1.8, 1.6), SILVER)
    for s, n in SIDES:
        k.cube((xo(s, 1.8, 2.4), 35, -3.4), (2.4, 4, 1.4), SILVER, rot=[0, 0, -14 * s], pivot=[3 * s, 35, -3], decals={"north": [("rect", 0.3, 0.3, 0.7, 0.9, (190, 110, 140))]})
        k.cube((xo(s, 3.2, 2.2), 27, -2.6), (2.2, 7, 5.4), HAIR)
        k.cube((xo(s, 4.6, 5), 37.2, 0), (5, 0.6, 0.6), GOLD, rot=[0, 0, 16 * s], pivot=[4 * s, 37, 0])
        k.cube((xo(s, 9, 0.8), 34.8, -0.2), (0.8, 3.4, 0.8), TIP)
    k.cube((-4, 34.6, -3), (8, 3, 7.4), HAIR)
    k.cube((-5.4, 36.4, -1), (10.8, 3, 5), HAIR)
    k.cube((-2.4, 38.6, -0.4), (4.8, 3.4, 3.8), HAIR)
    k.cube((-3.8, 28, 2.6), (7.6, 8, 1.4), HAIR)
    k.cube((-2.8, 16, 3.4), (5.6, 13, 1.4), HAIR_RAG)
    # nine tails in a fan. 7, 8 and 9 are the outermost pair and the middle one: a copy without them looks wrong at a glance
    order = {0: 8, 1: 1, -1: 2, 2: 3, -2: 4, 3: 5, -3: 6, 4: 7, -4: 9}
    for i in range(-4, 5):
        nme = f"tail{order[i]}"
        t = body.bone(nme, [i * 0.9, 14, 5], rot=[52 - abs(i) * 5, 0, -i * 19])
        t.cube((i * 0.9 - 1.3, 13, 4), (2.6, 10, 2.6), TAILM)
        t2 = t.bone(nme + "b", [i * 0.9, 23, 5.3], rot=[-14, 0, -i * 2])
        t2.cube((i * 0.9 - 2, 22.6, 3.4), (4, 10, 4), TAILM)
        t3 = t2.bone(nme + "c", [i * 0.9, 32.4, 5.4], rot=[-20, 0, -i * 2])
        t3.cube((i * 0.9 - 1.5, 32, 3.9), (3, 6, 3), TAILM)
        t3.cube((i * 0.9 - 1, 37.6, 4.4), (2, 5, 2), TIP)
    idle, walk = biped(m, 1.6, legs=False, stride=6, bob=0.4)
    for a in (idle, walk):
        for i in range(1, 10):
            a.wave(f"tail{i}", amp=(6, 0, 4), phase=i * 0.11)
            a.wave(f"tail{i}b", amp=(9, 0, 6), phase=i * 0.11 - 0.12)
            a.wave(f"tail{i}c", amp=(12, 0, 8), phase=i * 0.11 - 0.24)
    walk.rot("body", {0: [-5, 0, 0], 1.6: [-5, 0, 0]})
    swing(m, "arm_r", "arm_l", 0.6)
    f = m.anim("foxfire", 1.0, loop=False)
    for s, n in SIDES:
        f.rot("arm_" + n, {0: [0, 0, 0], 0.4: [70, 0, 42 * s], 0.8: [60, 0, 10 * s], 1.0: [0, 0, 0]})
    f.rot("skull", {0: [0, 0, 0], 0.4: [18, 0, 0], 0.8: [-12, 0, 0], 1.0: [0, 0, 0]})
    l = m.anim("lash", 0.9, loop=False)
    l.rot("body", {0: [0, 0, 0], 0.45: [0, -50, 0], 0.72: [0, 310, 0], 0.9: [0, 360, 0]})
    for i in range(1, 10):
        l.rot(f"tail{i}", {0: [0, 0, 0], 0.4: [-20, 0, 0], 0.7: [36, 0, 0], 0.9: [0, 0, 0]})
    return m


def pox_mother():
    m = Model("pox_mother", 702)
    HABIT = M((64, 74, 54), (36, 44, 34), FIB, MOT)
    HABIT_H = HABIT.variant(patterns=[FIB, MOT, hem(4)])
    VEIL = M((168, 170, 132), (110, 118, 88), ("fibers", {"amount": 0.16}), ("spots", {"density": 0.012, "color": (120, 60, 50), "r": (0.6, 1.2)}), hem(4))
    SKINP = M((150, 146, 112), (108, 100, 76), ("spots", {"density": 0.05, "color": (196, 84, 66), "r": (0.6, 1.4)}), MOT)
    WOOD = M((74, 52, 40), (44, 30, 24), ("fibers", {"amount": 0.35}))
    IRON = M((86, 90, 92), (52, 54, 58), SPK)
    GLOWP = M((186, 232, 96), (120, 180, 60), ("spots", {"density": 0.08, "glowing": True, "color": (220, 255, 130)}))
    body = m.bone("body", None, [0, 14, 0])
    for w, y, h, mt in ((15, 0, 7, HABIT_H), (12, 6.5, 6, HABIT), (9.4, 12, 4, HABIT)):
        body.cube((-w / 2, y, -w * 0.42), (w, h, w * 0.84), mt)
    torso = body.bone("torso", [0, 15, 0], rot=[-22, 0, 0])
    torso.cube((-4.6, 14, -3.2), (9.2, 9, 6.4), HABIT)
    torso.cube((-6.2, 21, -3.8), (12.4, 6, 7.6), HABIT)
    for j in range(6):   # a rope of little bells and teeth
        torso.cube((-3.4 + j * 1.2, 18.6 - (1.6 - abs(j - 2.5) * 0.6), -4), (0.8, 1.4, 0.8), BONE if j % 2 else GOLD)
    # the coffin on her back, roped on: six-sided, lid ajar, something lit inside
    cof = torso.bone("coffin", [0, 18, 4.2], rot=[-6, 0, 5])
    cof.cube((-5, 4, 4), (10, 27, 6), WOOD, decals={"south": [("line", [(0.5, 0.12), (0.5, 0.5)], (40, 26, 20), 2), ("line", [(0.3, 0.24), (0.7, 0.24)], (40, 26, 20), 2)]})
    cof.cube((-6.4, 20, 4.2), (12.8, 6, 5.6), WOOD)
    cof.cube((-4.6, 5, 9.9), (9.2, 25.4, 0.3), GLOWP)
    cof.cube((-5.4, 4, 10.4), (10.8, 27.4, 1.2), WOOD, rot=[0, 7, 0], pivot=[-5.4, 18, 10])
    for y in (9, 24):
        cof.cube((-6.7, y, 3.8), (13.4, 1, 8), M((150, 124, 84), (100, 78, 50), ("bands", {"period": 3, "dark": 0.7})))
    head = torso.bone("head", [0, 26.5, -2], rot=[22, 0, 0])
    k = head.bone("skull", [0, 26.5, -2])
    k.cube((-3.2, 26, -6), (6.4, 7.4, 6.6), SKINP, decals={"north": [
        ("rect", 0.14, 0.34, 0.4, 0.44, (30, 24, 20)), ("rect", 0.6, 0.34, 0.86, 0.44, (30, 24, 20)),
        ("glowspot", 0.27, 0.39, 0.05, (210, 255, 120)), ("glowspot", 0.73, 0.39, 0.05, (210, 255, 120)),
        ("mouth", 0.5, 0.76, 0.5, 0.16, {"tooth": 2})]})
    k.cube((-4, 32.6, -6.6), (8, 2, 8), HABIT)
    k.cube((-5.2, 33.6, -5.6), (10.4, 1.4, 6.8), VEIL.variant(patterns=VEIL.patterns[:2]))
    k.cube((-4.2, 29.6, -6.9), (8.4, 4.6, 0.3), VEIL)
    for s, n in SIDES:
        k.cube((xo(s, 3.7, 0.5), 21, -6.4), (0.5, 13, 7.6), VEIL)
    k.cube((-4.2, 19, 1), (8.4, 15, 0.6), VEIL)
    al = torso.bone("arm_l", [6.2, 25, 0], rot=[84, 0, 8])
    ar = torso.bone("arm_r", [-6.2, 25, 0], rot=[52, 0, -4])
    for s, a in ((1, al), (-1, ar)):
        a.cube((xo(s, 4.6, 3.6), 16.4, -2), (3.6, 9.4, 4), HABIT)
        a.cube((xo(s, 4, 4.8), 11, -2.8), (4.8, 6.4, 5.6), HABIT_H)
        a.cube((xo(s, 5.4, 1.8), 6, -0.9), (1.8, 6, 1.8), SKINP)
        for q in range(4):
            a.cube((xo(s, 5 + q * 0.65, 0.45), 2.6, -1 + (q % 2) * 0.5), (0.45, 3.8, 0.45), BONE)
    # a censer swinging from one hand
    cen = al.bone("censer", [6.4, 4, 0], rot=[-62, 0, 0])
    cen.cube((6.2, -4, -0.2), (0.4, 8, 0.4), IRON)
    cen.cube((4.4, -8, -2), (4, 4, 4), IRON, decals={f: [("rect", 0.3, 0.25, 0.7, 0.8, (200, 250, 110), {"glowing": True})] for f in ("north", "south", "east", "west")})
    cen.cube((5, -4.2, -1.4), (2.8, 1, 2.8), IRON)
    idle, walk = biped(m, 1.6, legs=False, stride=8, bob=0.6)
    for a in (idle, walk):
        a.wave("censer", amp=(20, 0, 8))
        a.wave("coffin", amp=(0, 0, 2.5), phase=0.2, cycles=2)
    swing(m, "arm_r", None, 0.7)
    c = m.anim("coffin", 1.6, loop=False)
    for s, n in SIDES:
        c.rot("arm_" + n, {0: [0, 0, 0], 0.6: [40, 0, -26 * s], 1.15: [40, 0, -26 * s], 1.25: [40, 0, 14 * s], 1.6: [0, 0, 0]})
    c.rot("torso", {0: [0, 0, 0], 0.6: [10, 0, 0], 1.2: [-14, 0, 0], 1.6: [0, 0, 0]})
    c.rot("coffin", {0: [0, 0, 0], 0.6: [0, 0, 10], 0.9: [0, 0, -10], 1.2: [0, 0, 10], 1.6: [0, 0, 0]})
    q = m.anim("miasma", 1.2, loop=False)
    q.rot("arm_l", {0: [0, 0, 0], 0.5: [70, 0, 10], 0.8: [-20, 0, 0], 1.2: [0, 0, 0]})
    q.rot("censer", {0: [0, 0, 0], 0.5: [-60, 0, 0], 0.8: [90, 0, 0], 1.2: [0, 0, 0]})
    return m


def gashadokuro():
    m = Model("gashadokuro", 703)
    m.scale = 2
    OLD = M((210, 198, 160), (150, 132, 96), MOT, ("veins", {"count": 1, "color": (110, 90, 64)}), noise=0.12)
    DARK = OLD.variant(base=(166, 150, 116))
    COAL = M((40, 24, 26), (90, 26, 22), ("cracks", {"count": 4, "color": (230, 70, 40), "core": (255, 170, 90)}))
    RAG = M((74, 40, 44), (44, 24, 30), FIB, hem(6))
    body = m.bone("body", None, [0, 50, 0])
    # legs
    for s, n in SIDES:
        l = body.bone("leg_" + n, [8 * s, 50, 0], rot=[8, 0, 3 * s])
        l.cube((8 * s - 2.4, 27, -2.4), (4.8, 24, 4.8), OLD)
        l.cube((8 * s - 3.2, 47, -3.2), (6.4, 5, 6.4), DARK)
        kn = l.bone("knee_" + n, [8 * s, 27, 0], rot=[-14, 0, 0])
        kn.cube((8 * s - 3.4, 24, -3.6), (6.8, 5.4, 6.6), DARK)
        kn.cube((8 * s - 2.2, 4, -1), (2.4, 21, 3), OLD)
        kn.cube((8 * s + 0.6, 4, -0.4), (1.6, 21, 2), DARK)
        kn.cube((8 * s - 3.4, 0, -6), (6.8, 4.4, 10), OLD)
        for t in range(4):
            kn.cube((8 * s - 3.3 + t * 1.8, 0, -11), (1.3, 2.4, 5.4), DARK)
    body.cube((-10, 46, -4.4), (20, 7, 8.8), DARK)
    body.cube((-6, 41, -3), (12, 6, 6), OLD)
    body.cube((-9, 33, -4.8), (18, 14, 0.6), RAG)
    body.cube((-9, 30, 4.2), (18, 17, 0.6), RAG)
    torso = body.bone("torso", [0, 52, 0], rot=[-10, 0, 0])
    for i in range(4):
        torso.cube((-2.4, 52 + i * 4.4, -1.4), (4.8, 3.6, 4.8), OLD if i % 2 else DARK)
    # rib cage around a burning coal of everyone who died there
    core = torso.bone("core", [0, 78, 0])
    core.cube((-5, 73, -4), (10, 11, 8), COAL)
    for i in range(6):
        y, w = 69 + i * 3.6, 22 - abs(i - 3) * 2.2
        torso.cube((-w / 2, y, -8), (w, 1.7, 1.7), OLD)
        torso.cube((-w / 2, y + 0.8, 5.6), (w, 1.7, 1.7), DARK)
        for s, _ in SIDES:
            torso.cube((xo(s, w / 2 - 1.2, 1.7), y + 0.3, -7.4), (1.7, 1.8, 13.6), OLD)
    torso.cube((-1.8, 68, -8.8), (3.6, 22, 2), DARK)
    torso.cube((-14.5, 89, -4), (29, 4, 7), OLD)
    for i in range(3):   # skulls of its dead strung across the shoulders
        x = (-9, 0.4, 8)[i]
        torso.cube((x - 2.6, 92.6, -5), (5, 5, 5), BONE, decals={"north": [("rect", 0.15, 0.35, 0.4, 0.6, (24, 14, 14)), ("rect", 0.6, 0.35, 0.85, 0.6, (24, 14, 14)), ("rect", 0.2, 0.8, 0.8, 0.88, (60, 40, 34))]})
    head = torso.bone("head", [0, 93, -2], rot=[10, 0, 0])
    k = head.bone("skull", [0, 95, -3])
    k.cube((-2.4, 91, -3), (4.8, 7, 4.8), DARK)
    sock = [("rect", 0.1, 0.34, 0.42, 0.66, (22, 10, 12)), ("rect", 0.58, 0.34, 0.9, 0.66, (22, 10, 12)),
            ("glowspot", 0.27, 0.51, 0.075, (255, 96, 50)), ("glowspot", 0.73, 0.51, 0.075, (255, 96, 50)),
            ("rect", 0.45, 0.68, 0.55, 0.84, (22, 10, 12)), ("line", [(0.62, 0), (0.7, 0.16), (0.6, 0.3)], (84, 64, 44), 1)]
    k.cube((-9, 101, -13), (18, 15, 17), OLD, decals={"north": sock})
    k.cube((-7.6, 115.4, -11), (15.2, 2.4, 13), OLD)
    k.cube((-7, 97, -13.4), (14, 4.6, 9), OLD)
    k.cube((-6.6, 95, -13.6), (13.2, 2.6, 0.4), TEETH)
    for s, _ in SIDES:
        k.cube((xo(s, 7, 2.6), 99, -11), (2.6, 4.6, 8), DARK)
    jaw = k.bone("jaw", [0, 99, -2], rot=[-12, 0, 0])
    jaw.cube((-7.4, 90.4, -12.6), (14.8, 4, 11), OLD)
    jaw.cube((-6.6, 94.2, -12.8), (13.2, 2.4, 0.4), TEETH_UP)
    for s, _ in SIDES:
        jaw.cube((xo(s, 6, 1.8), 93.5, -4), (1.8, 7, 3), DARK)
    for s, n in SIDES:
        a = torso.bone("arm_" + n, [15.5 * s, 90.5, 0], rot=[14, 0, 9 * s])
        a.cube((15.5 * s - 3.2, 87.6, -3.4), (6.4, 6, 6.6), DARK)
        a.cube((15.5 * s - 2, 66, -2), (4, 23, 4), OLD)
        e = a.bone("elbow_" + n, [15.5 * s, 66, 0], rot=[28, 0, 0])
        e.cube((15.5 * s - 2.8, 63.6, -2.8), (5.6, 5, 5.6), DARK)
        e.cube((15.5 * s - 2.2, 44, -1.6), (2.2, 20, 2.6), OLD)
        e.cube((15.5 * s + 0.5, 44, -1), (1.7, 20, 2), DARK)
        h = e.bone("hand_" + n, [15.5 * s, 44, 0])
        h.cube((15.5 * s - 3.6, 38.6, -2), (7.2, 6, 3.6), OLD)
        for q in range(4):
            f = h.bone(f"fing{q}_{n}", [15.5 * s - 2.7 + q * 1.8, 39, -0.2], rot=[14, 0, 0])
            f.cube((15.5 * s - 3.3 + q * 1.8, 32.6, -0.9), (1.2, 6.6, 1.4), DARK)
            f.cube((15.5 * s - 3.2 + q * 1.8, 27, -0.8), (1, 6, 1.1), OLD, rot=[16, 0, 0], pivot=[0, 32.8, 0])
        h.cube((15.5 * s - (4.6 if s > 0 else -3.4), 33, -3.4), (1.2, 7, 1.4), DARK, rot=[20, 0, 0])
    idle, walk = biped(m, 2.4, stride=20, bob=1.6)
    walk.wave("knee_l", amp=(12, 0, 0), offset=(-10, 0, 0), phase=0.25)
    walk.wave("knee_r", amp=(12, 0, 0), offset=(-10, 0, 0), phase=0.75)
    for a in (idle, walk):
        a.wave("core", "scale", amp=(0.06, 0.06, 0.06), offset=(1, 1, 1), cycles=2)
        a.wave("jaw", amp=(4, 0, 0), cycles=3)
    swing(m, "arm_r", None, 0.9)
    st = m.anim("stomp", 1.5, loop=False)
    st.rot("leg_r", {0: [0, 0, 0], 0.7: [62, 0, 0], 1.0: [62, 0, 0], 1.12: [16, 0, 0], 1.5: [0, 0, 0]})
    st.rot("knee_r", {0: [0, 0, 0], 0.7: [-60, 0, 0], 1.0: [-60, 0, 0], 1.12: [0, 0, 0], 1.5: [0, 0, 0]})
    st.rot("body", {0: [0, 0, 0], 0.8: [8, 0, 5], 1.12: [-8, 0, 0], 1.5: [0, 0, 0]})
    g = m.anim("grab", 2.2, loop=False)
    g.rot("torso", {0: [0, 0, 0], 0.9: [-40, 0, 0], 1.2: [-52, 0, 0], 1.7: [4, 0, 0], 2.2: [0, 0, 0]})
    for s, n in SIDES:
        g.rot("arm_" + n, {0: [0, 0, 0], 0.9: [50, 0, 16 * s], 1.2: [44, 0, -16 * s], 1.7: [58, 0, -22 * s], 2.2: [0, 0, 0]})
        g.rot("elbow_" + n, {0: [0, 0, 0], 1.2: [-10, 0, 0], 1.7: [46, 0, 0], 2.2: [0, 0, 0]})
    b = m.anim("bonefall", 1.6, loop=False)
    b.rot("skull", {0: [0, 0, 0], 0.4: [34, 0, 0], 1.2: [30, 0, 0], 1.6: [0, 0, 0]})
    b.rot("jaw", {0: [0, 0, 0], 0.4: [-36, 0, 0], 1.2: [-36, 0, 0], 1.6: [0, 0, 0]})
    for s, n in SIDES:
        b.rot("arm_" + n, {0: [0, 0, 0], 0.4: [30, 0, 60 * s], 1.2: [30, 0, 66 * s], 1.6: [0, 0, 0]})
    return m


def quake_catfish():
    m = Model("quake_catfish", 704)
    m.scale = 1.4
    HIDE = M((62, 56, 88), (34, 30, 52), MOT, ("spots", {"density": 0.008, "color": (212, 186, 84), "r": (0.8, 1.8)}), SPK)
    BEL = M((186, 180, 150), (140, 132, 112), ("bands", {"period": 4, "dark": 0.8}))
    STONE = M((196, 194, 142), (150, 150, 104), MOT, SPK)
    FINM = M((96, 84, 128), (60, 52, 88), ("wingveins", {"color": (40, 34, 60)}), hem(3), edge=0, grad=0)
    WHISK = M((232, 200, 72), (180, 140, 40), ("bands", {"period": 3, "dark": 0.75}))
    body = m.bone("body", None, [0, 10, 0])
    torso = body.bone("torso", [0, 10, 0])
    torso.cube((-10, 3, -6), (20, 14, 20), HIDE)
    torso.cube((-8, 1.4, -5), (16, 2.4, 18), BEL)
    torso.cube((-7, 16.6, -4), (14, 2, 16), HIDE)
    for i in range(4):   # slabs of the island it lives under, grown into its back
        torso.cube((-5 + (i % 2) * 4, 18, -3 + i * 4), (6, 2 + (i % 3), 5), STONE, rot=[0, 14 * (i - 1.5), 6 * (i % 2)])
    head = torso.bone("head", [0, 9, -6])
    k = head.bone("skull", [0, 9, -6])
    k.cube((-11.5, 6, -19), (23, 9, 14), HIDE, decals={"north": [eye(0.09, 0.3, 0.12, (255, 206, 60)), eye(0.91, 0.3, 0.12, (255, 206, 60))],
                                                       "up": [("line", [(0.5, 0.1), (0.5, 0.9)], (232, 200, 72), 1, {"glowing": True}), ("line", [(0.3, 0.3), (0.42, 0.8)], (232, 200, 72), 1, {"glowing": True}), ("line", [(0.7, 0.3), (0.58, 0.8)], (232, 200, 72), 1, {"glowing": True})]})
    k.cube((-9.5, 14.4, -17), (19, 2, 11), HIDE)
    k.cube((-10.6, 5.2, -19.4), (21.2, 1.4, 1), TEETH)
    jaw = k.bone("jaw", [0, 6, -7], rot=[-6, 0, 0])
    jaw.cube((-11, 1.4, -18.6), (22, 4, 13), BEL)
    jaw.cube((-10, 5, -17.6), (20, 0.8, 11), MOUTH)
    for s, n in SIDES:
        p = k
        for q, (ln, w) in enumerate(((9, 1.6), (9, 1.2), (9, 0.8))):
            x = 10.5 + q * 8.6
            p = p.bone(f"whisk{q}_{n}", [x * s, 8 - q * 0.4, -16], rot=[0, 18 * s, -10 * s] if q == 0 else [0, 16 * s, 6 * s])
            p.cube((xo(s, x - 0.3, ln), 8 - q * 0.4 - w / 2, -16 - w / 2), (ln, w, w), WHISK)
        c = jaw.bone("chin_" + n, [5 * s, 2, -18], rot=[62, 0, 0])
        c.cube((5 * s - 0.5, -5, -18.6), (1, 7.4, 1), WHISK)
        f = torso.bone("fin_" + n, [10 * s, 6, 0], rot=[0, 0, 18 * s])
        f.cube((xo(s, 9.4, 12), 5.6, -3), (12, 0.8, 9), FINM)
    pts = [(0, 10, 13), (0, 10, 25), (0, 9.6, 37), (0, 9.4, 48), (0, 9.4, 58)]
    tl = chain(torso, "tail", pts, [(16, 12), (12, 9.6), (8, 7), (5, 5)], HIDE)
    tl[0].cube((-0.4, 15, 14), (0.8, 7, 10), FINM.variant(patterns=[("wingveins", {"color": (40, 34, 60)}), ("hem", {"depth": 4, "edge": "top"})]))
    tl[3].cube((-0.4, 2, 54), (0.8, 16, 14), FINM.variant(patterns=[("wingveins", {"color": (40, 34, 60)})]))
    sway(m, "tail", 4, 2.0, 8)
    for a in (m.anims["idle"], m.anims["walk"]):
        a.wave("skull", amp=(2, 5, 0))
        a.wave("jaw", amp=(5, 0, 0), cycles=1)
        for s, n in SIDES:
            a.wave("fin_" + n, amp=(0, 0, 14 * s), cycles=2)
            for q in range(3):
                a.wave(f"whisk{q}_{n}", amp=(0, 8 * s, 10), phase=-q * 0.15 + (0.3 if s > 0 else 0), cycles=1)
    at = m.anim("attack", 0.6, loop=False)
    at.rot("skull", {0: [0, 0, 0], 0.2: [24, 0, 0], 0.36: [-14, 0, 0], 0.6: [0, 0, 0]})
    at.rot("jaw", {0: [0, 0, 0], 0.2: [-34, 0, 0], 0.36: [4, 0, 0], 0.6: [0, 0, 0]})
    q = m.anim("quake", 1.4, loop=False)
    q.pos("body", {0: [0, 0, 0], 0.7: [0, 9, 0], 0.95: [0, 11, 0], 1.02: [0, -3, 0], 1.4: [0, 0, 0]})
    q.rot("body", {0: [0, 0, 0], 0.7: [22, 0, 0], 1.02: [-6, 0, 0], 1.4: [0, 0, 0]})
    b = m.anim("breach", 0.9, loop="hold")
    b.pos("body", {0: [0, 0, 0], 0.3: [0, 5, 0], 0.9: [0, -30, -8]})
    b.rot("body", {0: [0, 0, 0], 0.3: [16, 0, 0], 0.9: [-50, 0, 0]})
    e = m.anim("emerge", 0.9, loop=False)
    e.pos("body", {0: [0, -26, 0], 0.25: [0, 14, 0], 0.6: [0, 0, 0], 0.9: [0, 0, 0]})
    e.rot("body", {0: [70, 0, 0], 0.25: [48, 0, 0], 0.6: [-5, 0, 0], 0.9: [0, 0, 0]})
    e.rot("jaw", {0: [-44, 0, 0], 0.3: [-44, 0, 0], 0.6: [0, 0, 0], 0.9: [0, 0, 0]})
    return m


# ================================================================== the big and the rideable

def falling_daruma():
    m = Model("falling_daruma", 705)
    LACQ = M((158, 34, 30), (104, 16, 20), ("mottle", {"amount": 0.3}), ("veins", {"count": 2, "color": (58, 10, 12), "length": 14}), SPK)
    PAPER = M((226, 210, 172), (190, 168, 126), ("mottle", {"amount": 0.35}), ("veins", {"count": 1, "color": (140, 110, 80)}))
    GOLDP = M((206, 160, 66), (150, 104, 36), SPK)
    body = m.bone("body", None, [0, 15, 0])
    b = body.bone("torso", [0, 15, 0])
    b.cube((-14, 5, -13), (28, 18, 26), LACQ, decals={"south": [("line", [(0.5, 0), (0.44, 0.4), (0.56, 0.7), (0.5, 1)], (40, 6, 8), 2)]})
    b.cube((-11, 22.8, -10.4), (22, 6, 21), LACQ)
    b.cube((-7, 28.6, -6.6), (14, 2.8, 13), LACQ)
    b.cube((-11.4, 0, -10.6), (22.8, 5.2, 21.2), LACQ.variant(base=(120, 24, 24)))
    for s, n in SIDES:
        b.cube((xo(s, 13.6, 1.8), 8, -9), (1.8, 12, 18), LACQ, decals={"east": [("line", [(0.2, 0.2), (0.5, 0.5), (0.2, 0.8)], (214, 170, 74), 2)], "west": [("line", [(0.8, 0.2), (0.5, 0.5), (0.8, 0.8)], (214, 170, 74), 2)]})
    head = b.bone("head", [0, 16, -12])
    k = head.bone("skull", [0, 16, -12])
    k.cube((-10, 8, -14.6), (20, 15.4, 2), PAPER, decals={"north": [
        eye(0.28, 0.42, 0.22, (255, 60, 30), sclera=(244, 236, 214), pupil="dot", outline=(20, 14, 14)),
        ("eye", 0.72, 0.42, 0.22, {"iris": (232, 222, 196), "sclera": (244, 236, 214), "pupil": None, "outline": (20, 14, 14), "glowing": False}),
        ("line", [(0.72, 0.2), (0.78, 0.42), (0.7, 0.64)], (96, 70, 52), 1),
        ("mouth", 0.5, 0.82, 0.66, 0.2, {"tooth": 5})]})
    for s, n in SIDES:   # brows like cranes' wings, a moustache of rope
        k.cube((xo(s, 1.4, 8.6), 21, -15.6), (8.6, 2.2, 1.6), HAIR, rot=[0, 0, 15 * s], pivot=[2 * s, 21, -15])
        k.cube((xo(s, 7.6, 2), 19.6, -15.8), (2, 4.4, 1.4), HAIR, rot=[0, 0, -22 * s])
        k.cube((xo(s, 1, 9), 10.4, -15.6), (9, 1.8, 1.4), HAIR, rot=[0, 0, -20 * s], pivot=[1 * s, 11.6, -15])
    k.cube((-2.4, 25, -12.6), (4.8, 4.2, 1.2), GOLDP)
    idle = m.anim("idle", 2.0)
    idle.wave("body", amp=(3, 0, 5))
    walk = m.anim("walk", 1.0)
    walk.wave("body", amp=(0, 0, 15))
    walk.wave("body", "position", amp=(0, 1.6, 0), cycles=2, shape="abs", offset=(0, 1.6, 0))
    a = m.anim("attack", 0.5, loop=False)
    a.rot("body", {0: [0, 0, 0], 0.18: [22, 0, 0], 0.32: [-34, 0, 0], 0.5: [0, 0, 0]})
    l = m.anim("leap", 1.2, loop=False)
    l.scale("body", {0: [1, 1, 1], 0.45: [1.16, 0.7, 1.16], 0.65: [0.86, 1.24, 0.86], 1.2: [1, 1, 1]})
    d = m.anim("land", 0.5, loop=False)
    d.scale("body", {0: [1, 1, 1], 0.06: [1.3, 0.55, 1.3], 0.25: [0.92, 1.12, 0.92], 0.5: [1, 1, 1]})
    return m


def hollow_worm():
    m = Model("hollow_worm", 706)
    RING = M((184, 146, 132), (140, 96, 92), MOT, ("bands", {"period": 6, "width": 2, "dark": 0.66}), ("veins", {"count": 1, "color": (120, 60, 70)}))
    SAD = RING.variant(base=(150, 96, 96))
    HOLE = M((44, 14, 20), (24, 6, 10), MOT)
    body = m.bone("body", None, [0, 12, 0])
    seg = [body]
    head = body.bone("head", [0, 12, -8])
    k = head.bone("skull", [0, 12, -8])
    k.cube((-13, 0.6, -18), (26, 25, 12), RING)
    k.cube((-11, 25, -17), (22, 2.4, 10), SAD)
    k.cube((-10.4, 3, -18.5), (20.8, 20, 0.6), HOLE, decals={"north": [("maw", 0.5, 0.5, 0.47, {"n": 18}), ("glowspot", 0.5, 0.5, 0.06, (255, 110, 70))]})
    for i in range(8):   # a crown of hooks, folded round the mouth
        a = i * math.pi / 4 + math.pi / 8
        cx, cy = math.cos(a) * 12, 13 + math.sin(a) * 11.6
        h = k.bone(f"hook{i}", [cx, cy, -17])
        h.cube((cx - 1.3, cy - 1.3, -23), (2.6, 2.6, 7), SAD)
        h.cube((cx - 0.8 - math.cos(a) * 1.4, cy - 0.8 - math.sin(a) * 1.4, -26.5), (1.6, 1.6, 4.5), CLAW)
    for s, _ in SIDES:
        k.cube((xo(s, 12.6, 1), 11, -14), (1, 4, 4), HOLE, decals={f: [eye(0.5, 0.5, 0.4, (255, 150, 60))] for f in ("east", "west")})
    pts = [(0, 12, -6), (0, 12, 14), (0, 12, 36), (0, 12, 58), (0, 11, 80), (0, 9.6, 102), (0, 8, 122), (0, 6.6, 138)]
    ch = chain(body, "seg", pts, [(25, 24), (26, 25), (26, 24), (24, 22), (20, 19), (15, 14), (9, 9)], [RING, SAD.variant(base=(172, 128, 118))])
    for i, c in enumerate(ch[:6]):
        z = pts[i][2] + 6
        w = (25, 26, 26, 24, 20, 15)[i]
        top = pts[i][1] + (24, 25, 24, 22, 19, 14)[i] / 2
        c.cube((-w * 0.28, top - 0.4, z), (w * 0.56, 1.8, 9), SAD)
        for s, _ in SIDES:   # breathing pores and stubby bristles
            c.cube((xo(s, w / 2 - 0.2, 0.6), pts[i][1] - 2, z + 2), (0.6, 4, 4), HOLE)
            c.cube((xo(s, w / 2 - 0.4, 3), pts[i][1] - 8, z + 1), (3, 1, 1), CLAW, rot=[0, 0, -20 * s])
    for nme, ln, cyc in (("idle", 2.4, 1), ("walk", 1.2, 1)):
        a = m.anim(nme, ln)
        for i in range(7):
            a.wave(f"seg{i}", amp=(0, 3 + i, 0), phase=-i * 0.13, cycles=cyc)
            a.wave(f"seg{i}", "scale", amp=(0.05, 0.05, -0.03), offset=(1, 1, 1), phase=-i * 0.16, cycles=cyc)
        a.wave("skull", amp=(3, 5, 0), cycles=cyc)
        for i in range(8):
            t = i * math.pi / 4 + math.pi / 8
            a.wave(f"hook{i}", amp=(10 * math.sin(t), -10 * math.cos(t), 0), cycles=2, phase=i * 0.05)
    def hooks(a, fr):
        for i in range(8):
            t = i * math.pi / 4 + math.pi / 8
            a.rot(f"hook{i}", {q: [v * math.sin(t), -v * math.cos(t), 0] for q, v in fr.items()})
    a = m.anim("attack", 0.6, loop=False)
    a.rot("skull", {0: [0, 0, 0], 0.2: [22, 0, 0], 0.36: [-10, 0, 0], 0.6: [0, 0, 0]})
    hooks(a, {0: 0, 0.2: 46, 0.36: -14, 0.6: 0})
    b = m.anim("burrow", 0.8, loop="hold")
    b.pos("body", {0: [0, 0, 0], 0.3: [0, 5, 0], 0.8: [0, -34, -8]})
    b.rot("body", {0: [0, 0, 0], 0.3: [14, 0, 0], 0.8: [-26, 0, 0]})
    e = m.anim("emerge", 0.9, loop=False)
    e.pos("body", {0: [0, -30, 0], 0.22: [0, 10, 0], 0.6: [0, 0, 0], 0.9: [0, 0, 0]})
    e.rot("body", {0: [60, 0, 0], 0.22: [48, 0, 0], 0.6: [0, 0, 0], 0.9: [0, 0, 0]})
    hooks(e, {0: 50, 0.3: 50, 0.6: 0, 0.9: 0})
    s_ = m.anim("swallow", 1.4, loop=False)
    s_.rot("skull", {0: [0, 0, 0], 0.6: [30, 0, 0], 0.75: [-16, 0, 0], 1.4: [0, 0, 0]})
    hooks(s_, {0: 0, 0.55: 60, 0.72: -20, 1.4: 0})
    for i in range(7):
        s_.scale(f"seg{i}", {0: [1, 1, 1], 0.7 + i * 0.07: [1, 1, 1], 0.8 + i * 0.07: [1.22, 1.2, 1], 0.95 + i * 0.06: [1, 1, 1], 1.4: [1, 1, 1]})
    return m


def sky_ray():
    m = Model("sky_ray", 707)
    m.yoff = 3
    TOP = M((52, 80, 108), (30, 48, 72), MOT, ("spots", {"density": 0.02, "color": (196, 178, 120), "r": (0.7, 1.6)}), SPK)
    UND = M((214, 206, 180), (178, 166, 142), MOT)
    EDGE = M((86, 128, 148), (52, 84, 106), FIB, hem(1))
    body = m.bone("body", None, [0, 6, 0])
    t = body.bone("torso", [0, 6, 0])
    t.cube((-6, 4.4, -10), (12, 5, 22), TOP)
    t.cube((-5, 3.4, -9), (10, 1.2, 19), UND, decals={"down": [("mouth", 0.5, 0.2, 0.5, 0.1, {"tooth": 2}), eye(0.3, 0.42, 0.09, (255, 190, 70)), eye(0.7, 0.42, 0.09, (255, 190, 70)), eye(0.5, 0.56, 0.12, (255, 190, 70))]})
    t.cube((-3.6, 9.2, -7), (7, 1.8, 15), TOP)
    for i in range(5):
        t.cube((-0.6, 10.6, -5 + i * 3), (1.2, 1.8 - i * 0.2, 1.6), BONE, rot=[-20, 0, 0])
    head = t.bone("head", [0, 6.5, -10])
    k = head.bone("skull", [0, 6.5, -10])
    k.cube((-4.6, 4.8, -14), (9.2, 4, 5), TOP, decals={"north": [eye(0.1, 0.4, 0.2, (255, 190, 70)), eye(0.9, 0.4, 0.2, (255, 190, 70)), ("mouth", 0.5, 0.72, 0.6, 0.34, {"tooth": 3})]})
    for s, n in SIDES:
        k.cube((xo(s, 3.4, 1.6), 5, -19), (1.6, 1.6, 6), EDGE.variant(patterns=[FIB]), rot=[0, -10 * s, 0])
        w = t.bone("wing_" + n, [6 * s, 7, 0])
        w.cube((xo(s, 5.6, 9), 5.4, -10), (9, 2.6, 20), TOP)
        w.cube((xo(s, 5.6, 9), 5, -9), (9, 0.5, 18), UND)
        w2 = w.bone("wing2_" + n, [14.4 * s, 6.8, 0])
        w2.cube((xo(s, 14.2, 8), 5.8, -7.4), (8, 1.7, 14), TOP)
        w3 = w2.bone("wing3_" + n, [22 * s, 6.6, 0])
        w3.cube((xo(s, 21.8, 7), 6.1, -4), (7, 1, 7), EDGE)
    pts = [(0, 7, 11), (0, 7, 20), (0, 7, 29), (0, 7, 38), (0, 7, 46)]
    ch = chain(t, "tail", pts, [(2.6, 2.4), (2, 1.8), (1.5, 1.4), (1.1, 1)], TOP)
    ch[2].cube((-0.5, 7.4, 31), (1, 5, 1.2), BONE, rot=[-50, 0, 0])
    ch[3].cube((-0.4, 7.2, 40), (0.8, 7, 1), BONE, rot=[-60, 0, 0])
    sway(m, "tail", 4, 2.0, 12)
    for nme in ("idle", "walk"):
        a = m.anims[nme]
        for s, n in SIDES:
            for q, amp in (("wing_", 14), ("wing2_", 18), ("wing3_", 22)):
                a.wave(q + n, amp=(0, 0, amp * s), phase={"wing_": 0, "wing2_": -0.12, "wing3_": -0.24}[q])
        a.wave("body", "position", amp=(0, 1.1, 0), phase=0.5)
    at = m.anim("attack", 0.6, loop=False)
    at.rot("tail0", {0: [0, 0, 0], 0.2: [-30, 0, 0], 0.36: [70, 0, 0], 0.6: [0, 0, 0]})
    at.rot("tail1", {0: [0, 0, 0], 0.2: [-20, 0, 0], 0.36: [50, 0, 0], 0.6: [0, 0, 0]})
    d = m.anim("dive", 1.4, loop=False)
    for s, n in SIDES:
        d.rot("wing_" + n, {0: [0, 0, 0], 0.5: [0, 0, 40 * s], 0.75: [0, 26 * s, -20 * s], 1.4: [0, 0, 0]})
        d.rot("wing2_" + n, {0: [0, 0, 0], 0.5: [0, 0, 24 * s], 0.75: [0, 22 * s, -14 * s], 1.4: [0, 0, 0]})
    d.rot("body", {0: [0, 0, 0], 0.5: [22, 0, 0], 0.75: [-24, 0, 0], 1.4: [0, 0, 0]})
    return m


def roc():
    m = Model("roc_winged_curse", 708)
    FEA = M((78, 58, 50), (46, 34, 34), ("scales", {"size": 5, "dark": 0.68}), MOT)
    FEA2 = M((116, 82, 58), (74, 50, 40), ("fibers", {"amount": 0.35}), hem(3))
    BARE = M((172, 96, 86), (120, 56, 62), MOT, ("veins", {"count": 2, "color": (96, 40, 56)}))
    BEAK = M((206, 160, 72), (140, 98, 40), MOT, SPK)
    POUCH = M((214, 142, 74), (240, 190, 110), ("veins", {"count": 2, "color": (150, 60, 40)}), ("spots", {"density": 0.02, "glowing": True, "color": (255, 196, 96), "r": (0.8, 2)}))
    body = m.bone("body", None, [0, 16, 0])
    t = body.bone("torso", [0, 16, 0], rot=[-12, 0, 0])
    t.cube((-8, 8, -9), (16, 15, 20), FEA)
    t.cube((-6.4, 22.4, -7), (12.8, 3, 15), FEA)
    t.cube((-6, 5.6, -7), (12, 3, 15), FEA2.variant(patterns=[FIB]))
    for i in range(5):
        tb = t.bone(f"tf{i}", [(i - 2) * 2.4, 16, 10], rot=[8, (i - 2) * 9, 0])
        tb.cube(((i - 2) * 2.4 - 1.6, 15, 9), (3.2, 1, 17), FEA2)
    nk = t.bone("neck", [0, 20, -8], rot=[34, 0, 0])
    for j in range(3):
        nk.cube((-3 + j * 0.3, 19 + j * 4, -11), (6 - j * 0.6, 4.6, 6 - j * 0.6), BARE)
    nk.cube((-6, 17, -12.6), (12, 4, 8), FEA2.variant(base=(214, 200, 178), patterns=[("fibers", {"amount": 0.3}), hem(2)]))   # a dirty ruff
    head = nk.bone("head", [0, 31, -8.6], rot=[-22, 0, 0])
    k = head.bone("skull", [0, 31, -8.6])
    k.cube((-4, 29.6, -14), (8, 7.4, 8.6), BARE, decals={"west": [eye(0.35, 0.36, 0.2, (255, 206, 70)), eye(0.72, 0.6, 0.12, (255, 206, 70))], "east": [eye(0.65, 0.36, 0.2, (255, 206, 70)), eye(0.28, 0.6, 0.12, (255, 206, 70))],
                                                          "north": [eye(0.14, 0.3, 0.13, (255, 206, 70)), eye(0.86, 0.3, 0.13, (255, 206, 70))]})
    k.cube((-2.4, 32, -23), (4.8, 3.2, 9.4), BEAK)
    k.cube((-1.6, 29.8, -24.4), (3.2, 4.4, 2.4), BEAK)
    k.cube((-2.2, 31, -22), (4.4, 1.2, 8), TEETH)
    for j in range(4):
        k.cube((-0.5, 36.4, -12.6 + j * 2), (1, 4 + (j % 2) * 2, 1), FEA2.variant(patterns=[FIB]), rot=[-26 - j * 10, 0, 0])
    jaw = k.bone("jaw", [0, 31, -13.4], rot=[-14, 0, 0])
    jaw.cube((-2, 29.4, -22), (4, 1.6, 9), BEAK)
    jaw.cube((-2.6, 23.8, -20), (5.2, 6, 9), POUCH)   # a lit throat-pouch
    jaw.cube((-1.8, 31, -21.4), (3.6, 1, 7.6), TEETH_UP)
    for s, n in SIDES:
        l = t.bone("leg_" + n, [4.6 * s, 9, 2], rot=[12, 0, 0])
        l.cube((4.6 * s - 2, 2.4, 0), (4, 7.6, 4), FEA)
        l.cube((4.6 * s - 0.9, -4, 1), (1.8, 7, 1.8), BEAK)
        for q in range(3):
            l.cube((4.6 * s - 2.2 + q * 1.7, -5, -3.6), (1.1, 1.3, 5.6), BEAK, rot=[0, (1 - q) * 14, 0])
            l.cube((4.6 * s - 2.1 + q * 1.7 + (q - 1) * 0.7, -6.6, -4.6), (0.9, 2.6, 1.2), CLAW)
        l.cube((4.6 * s - 0.6, -5, 2), (1.2, 1.2, 4), BEAK)
        w = t.bone("wing_" + n, [8 * s, 21, -2], rot=[0, 0, 8 * s])
        w.cube((xo(s, 7.6, 16), 19.6, -5), (16, 3, 4.4), FEA)
        w.cube((xo(s, 7.6, 16), 20.2, -1), (16, 1, 15), FEA2)
        w2 = w.bone("wing2_" + n, [23.2 * s, 21, -3], rot=[0, -10 * s, -6 * s])
        w2.cube((xo(s, 23, 15), 20, -5), (15, 2.4, 3.6), FEA)
        w2.cube((xo(s, 23, 15), 20.5, -1.6), (15, 0.8, 14), FEA2)
        w3 = w2.bone("wing3_" + n, [37.6 * s, 21, -3], rot=[0, -14 * s, -5 * s])
        for q in range(5):
            w3.cube((xo(s, 37, 15 - q * 1.6), 20.6, -4.4 + q * 2.6), (15 - q * 1.6, 0.7, 2.2), FEA2.variant(patterns=[("fibers", {"amount": 0.35, "horizontal": True})]), rot=[0, -9 * q * s, 0], pivot=[37 * s, 20.6, -3 + q * 2.2])
    m.yoff = 6.6
    for nme, ln in (("idle", 1.4), ("walk", 1.0)):
        a = m.anim(nme, ln)
        for s, n in SIDES:
            for q, amp, ph in (("wing_", 26, 0), ("wing2_", 22, -0.13), ("wing3_", 20, -0.24)):
                a.wave(q + n, amp=(0, 0, amp * s), phase=ph)
            a.wave("leg_" + n, amp=(7, 0, 0), phase=0.2 * s)
        a.wave("body", "position", amp=(0, 2.4, 0), phase=0.5)
        a.wave("neck", amp=(5, 0, 0), phase=0.25)
        a.wave("jaw", amp=(5, 0, 0), cycles=2)
        for i in range(5):
            a.wave(f"tf{i}", amp=(6, 0, 0), phase=0.1 * i)
    at = m.anim("attack", 0.6, loop=False)
    at.rot("neck", {0: [0, 0, 0], 0.2: [26, 0, 0], 0.36: [-50, 0, 0], 0.6: [0, 0, 0]})
    at.rot("jaw", {0: [0, 0, 0], 0.2: [-30, 0, 0], 0.36: [10, 0, 0], 0.6: [0, 0, 0]})
    sn = m.anim("snatch", 1.6, loop=False)
    for s, n in SIDES:
        sn.rot("wing_" + n, {0: [0, 0, 0], 0.6: [0, 0, 58 * s], 0.95: [0, 0, -30 * s], 1.6: [0, 0, 0]})
        sn.rot("leg_" + n, {0: [0, 0, 0], 0.6: [66, 0, 10 * s], 0.95: [20, 0, -8 * s], 1.6: [0, 0, 0]})
    g = m.anim("gust", 1.0, loop=False)
    for s, n in SIDES:
        g.rot("wing_" + n, {0: [0, 0, 0], 0.5: [0, -40 * s, 34 * s], 0.66: [0, 50 * s, -14 * s], 1.0: [0, 0, 0]})
    g.rot("body", {0: [0, 0, 0], 0.5: [26, 0, 0], 0.66: [-6, 0, 0], 1.0: [0, 0, 0]})
    return m


def rainbow_serpent():
    m = Model("rainbow_serpent", 709)
    PEARL = M((206, 198, 226), (128, 176, 196), ("mottle", {"cell": 7, "amount": 0.8}), ("scales", {"size": 5, "dark": 0.66}), noise=0.08)
    UNDER = M((120, 128, 148), (90, 96, 118), ("bands", {"period": 4, "dark": 0.75}))
    HUES = [(206, 92, 108), (224, 146, 84), (222, 202, 104), (104, 190, 128), (84, 172, 190), (106, 124, 206), (164, 108, 194)]
    def plate(i, **kw):
        c = HUES[i % 7]
        return M(c, tuple(min(255, v + 40) for v in c), MOT, SPK, noise=0.1, **kw)
    body = m.bone("body", None, [0, 10, 0])
    t = body.bone("torso", [0, 10, 0])
    t.cube((-9, 2.4, -8), (18, 14, 18), PEARL)
    t.cube((-8, 1, -7), (16, 1.8, 16), UNDER)
    head = t.bone("head", [0, 10, -8])
    k = head.bone("skull", [0, 10, -8])
    k.cube((-7.4, 5, -21), (14.8, 9.4, 13.4), PEARL, decals={"north": [("line", [(0.5, 0), (0.5, 0.5)], (120, 120, 150), 1)],
                                                        "west": [eye(0.36, 0.34, 0.2, (90, 240, 226), pupil="slit")], "east": [eye(0.64, 0.34, 0.2, (90, 240, 226), pupil="slit")]})
    k.cube((-5.4, 6, -27), (10.8, 6, 6.4), PEARL)
    k.cube((-5, 5, -26.6), (10, 1.2, 12), TEETH)
    for i in range(3):
        k.cube((-4.6 + i * 0.5, 14 + i * 0.8, -18 + i * 3.4), (9.2 - i, 1.4, 3.6), plate(i))
    for s, n in SIDES:   # a frill of coloured blades instead of horns
        for q in range(4):
            fb = k.bone(f"frill{q}_{n}", [6.6 * s, 11 - q * 2, -9], rot=[0, 40 * s, (24 - q * 18) * s])
            fb.cube((xo(s, 6.4, 9 - q), 10.4 - q * 2, -9.6), (9 - q, 1.8, 1), plate(q + 1))
    jaw = k.bone("jaw", [0, 5.4, -10], rot=[-8, 0, 0])
    jaw.cube((-6, 1.8, -25), (12, 3, 15), UNDER)
    jaw.cube((-5, 4.6, -24.4), (10, 1.2, 10), TEETH_UP)
    pts = [(0, 10, 9), (0, 10, 26), (0, 10, 43), (0, 10, 60), (0, 10, 77), (0, 9.6, 93), (0, 9.2, 108)]
    dims = [(18, 14), (19, 14.6), (18, 14), (16, 12.6), (12, 10), (7, 6.6)]
    ch = chain(t, "seg", pts, dims, PEARL)
    for i, c in enumerate(ch):
        w, h = dims[i]
        for q in range(2):
            z = pts[i][2] + 1.6 + q * 7.6
            c.cube((-w * 0.36, 10 + h / 2 - 0.4, z), (w * 0.72, 1.6, 6.4), plate(i * 2 + q))
            c.cube((-0.7, 10 + h / 2 + 1, z + 1), (1.4, 4.6 - i * 0.4, 4), plate(i * 2 + q + 3), rot=[-24, 0, 0])
    ch[-1].cube((-0.6, 3, 104), (1.2, 13, 15), plate(5, edge=0.1))
    sway(m, "seg", 6, 2.6, 9, ph=0.14)
    for a in (m.anims["idle"], m.anims["walk"]):
        a.wave("skull", amp=(4, 6, 0), phase=0.2)
        a.wave("jaw", amp=(4, 0, 0), cycles=2)
        a.wave("body", "position", amp=(0, 1.4, 0))
        for s, n in SIDES:
            for q in range(4):
                a.wave(f"frill{q}_{n}", amp=(0, 9 * s, 0), phase=q * 0.1, cycles=2)
    at = m.anim("attack", 0.6, loop=False)
    at.rot("skull", {0: [0, 0, 0], 0.2: [24, 0, 0], 0.34: [-12, 0, 0], 0.6: [0, 0, 0]})
    at.rot("jaw", {0: [0, 0, 0], 0.2: [-40, 0, 0], 0.34: [6, 0, 0], 0.6: [0, 0, 0]})
    c = m.anim("coil", 2.0, loop=False)
    for i in range(6):
        c.rot(f"seg{i}", {0: [0, 0, 0], 0.9: [0, 44, 0], 1.6: [0, 44, 0], 2.0: [0, 0, 0]})
    return m


def cloth_wraith():
    m = Model("cloth_wraith", 710)
    m.yoff = 3
    LIN = M((224, 214, 190), (178, 162, 132), ("fibers", {"amount": 0.12}), ("fibers", {"amount": 0.1, "horizontal": True}), ("mottle", {"amount": 0.35}))
    INKC = M((112, 34, 46), (70, 18, 30), FIB, MOT)
    body = m.bone("body", None, [0, 20, 0])
    t = body.bone("torso", [0, 20, 0])
    head = t.bone("head", [0, 20, 0])
    k = head.bone("skull", [0, 20, 0])
    k.cube((-5.4, 18, -1), (10.8, 9, 1.6), LIN, decals={"north": [
        ("line", [(0.12, 0.42), (0.4, 0.5)], (30, 10, 14), 3), ("line", [(0.6, 0.5), (0.88, 0.42)], (30, 10, 14), 3),
        ("glowspot", 0.27, 0.46, 0.06, (255, 80, 70)), ("glowspot", 0.73, 0.46, 0.06, (255, 80, 70)),
        ("line", [(0.5, 0.0), (0.5, 0.3)], (120, 36, 48), 2), ("line", [(0.3, 0.76), (0.45, 0.7), (0.55, 0.78), (0.7, 0.72)], (30, 10, 14), 1)]})
    k.cube((-6, 26.4, -1.2), (12, 2, 2), INKC)
    prev = t
    for i in range(6):   # one long strip, thinner than paper
        y = 18 - i * 3.6
        prev = prev.bone(f"strip{i}", [0, y, 0])
        w = 10.4 - i * 0.7
        prev.cube((-w / 2, y - 3.8, -0.5), (w, 4, 0.8), (LIN if i % 3 else INKC.variant(patterns=[FIB])) if i < 5 else LIN.variant(patterns=LIN.patterns + [hem(5)]))
    for s, n in SIDES:
        a = t.bone(f"arm_{n}", [5 * s, 24, 0], rot=[0, 0, 40 * s])
        a.cube((5 * s - 1.8, 13, -0.4), (3.6, 11, 0.7), LIN)
        b = a.bone(f"hand_{n}", [5 * s, 13.2, 0], rot=[20, 0, -14 * s])
        b.cube((5 * s - 1.6, 2, -0.4), (3.2, 11.4, 0.6), LIN.variant(patterns=LIN.patterns + [hem(5)]))
    sway(m, "strip", 6, 1.8, 11, axis=0, ph=0.16)
    for a in (m.anims["idle"], m.anims["walk"]):
        a.wave("body", "position", amp=(0, 1.4, 0))
        for s, n in SIDES:
            a.wave("arm_" + n, amp=(20, 0, 14 * s), phase=0.25 * s)
            a.wave("hand_" + n, amp=(26, 0, 0), phase=0.25 * s - 0.15)
    m.anims["walk"].rot("torso", {0: [-34, 0, 0], 1.8: [-34, 0, 0]})
    at = m.anim("attack", 0.5, loop=False)
    for s, n in SIDES:
        at.rot("arm_" + n, {0: [0, 0, 0], 0.16: [-50, 0, 30 * s], 0.3: [110, 0, -40 * s], 0.5: [0, 0, 0]})
    w = m.anim("wrap", 1.4, loop=False)
    for s, n in SIDES:
        w.rot("arm_" + n, {0: [0, 0, 0], 0.5: [20, 0, 70 * s], 0.75: [90, 0, -50 * s], 1.4: [0, 0, 0]})
    for i in range(6):
        w.rot(f"strip{i}", {0: [0, 0, 0], 0.75: [34, 0, 0], 1.1: [34, 0, 0], 1.4: [0, 0, 0]})
    return m


def pack_ox():
    m = Model("pack_ox", 711)
    FUR = M((66, 50, 42), (38, 28, 26), ("fibers", {"amount": 0.35}), MOT)
    SHAG = FUR.variant(patterns=[("fibers", {"amount": 0.4}), hem(5)])
    MOSSY = M((98, 116, 62), (62, 80, 42), SPK, MOT)
    HORN = M((190, 176, 140), (126, 108, 82), ("bands", {"period": 4, "dark": 0.75}))
    STRAP = M((136, 96, 54), (94, 62, 36), ("bands", {"period": 5, "dark": 0.75}))
    body = m.bone("body", None, [0, 17, 0])
    t = body.bone("torso", [0, 17, 0])
    t.cube((-8.6, 11, -10), (17.2, 14, 25), FUR)
    t.cube((-6.6, 24.6, -10), (13.2, 4, 11), FUR)
    for s, _ in SIDES:
        t.cube((xo(s, 8.4, 0.8), 5, -9), (0.8, 17, 23), SHAG)
    t.cube((-5.4, 27.6, -8), (10.8, 1.4, 8), MOSSY)
    t.cube((-9.2, 25, 2.5), (18.4, 1.2, 9), STRAP)   # a rotted pack saddle, with room for two
    t.cube((-9.4, 9, 6), (18.8, 16.6, 1.8), STRAP)
    for z in (1.6, 11):
        t.cube((-5, 26, z), (10, 2.4, 1.2), STRAP.variant(base=(98, 68, 44)))
    head = t.bone("head", [0, 20, -10])
    k = head.bone("skull", [0, 20, -10])
    k.cube((-5, 12, -18), (10, 11, 9), FUR, decals={"west": [("rect", 0.24, 0.3, 0.56, 0.54, (16, 10, 12)), ("glowspot", 0.4, 0.42, 0.07, (190, 230, 90))],
                                                "east": [("rect", 0.44, 0.3, 0.76, 0.54, (16, 10, 12)), ("glowspot", 0.6, 0.42, 0.07, (190, 230, 90))]})
    k.cube((-4, 11, -22), (8, 6.4, 5), BONE, decals={"north": [("rect", 0.14, 0.3, 0.36, 0.56, (30, 20, 20)), ("rect", 0.64, 0.3, 0.86, 0.56, (30, 20, 20)), ("line", [(0.1, 0.8), (0.9, 0.8)], (60, 40, 36), 1)]})
    k.cube((-5.4, 21.6, -18.6), (10.8, 3, 8), SHAG)
    k.cube((-4.4, 16, -18.5), (8.8, 7, 0.6), SHAG)
    for s, n in SIDES:
        k.cube((xo(s, 4.6, 7), 20, -15.6), (7, 2.8, 2.8), HORN)
        k.cube((xo(s, 10.6, 2.4), 20.4, -18.6), (2.4, 2.4, 5), HORN)
        k.cube((xo(s, 10.8, 1.8), 20.8, -23.4), (1.8, 1.8, 5.2), HORN.variant(base=(150, 132, 102)))
        k.cube((xo(s, 5, 4), 17, -12.6), (4, 1.2, 2.6), FUR, rot=[0, 0, -24 * s])
        for z, nme in ((-6, "f"), (10.6, "b")):
            l = body.bone(f"leg{nme}_{n}", [5.4 * s, 13, z])
            l.cube((5.4 * s - 2.4, 3, z - 2.4), (4.8, 11, 4.8), FUR)
            l.cube((5.4 * s - 2.7, 0, z - 2.8), (5.4, 3.2, 5.4), CLAW)
    tl = t.bone("tail", [0, 23, 15])
    tl.cube((-0.8, 10, 14.6), (1.6, 13, 1.6), FUR)
    tl.cube((-1.6, 6, 14), (3.2, 5, 3), SHAG)
    idle, walk = m.anim("idle", 2.6), m.anim("walk", 1.0)
    idle.wave("skull", amp=(4, 5, 0))
    for a in (idle, walk):
        a.wave("tail", amp=(6, 0, 14))
    for s, n in SIDES:
        walk.wave("legf_" + n, amp=(26, 0, 0), phase=0 if s > 0 else 0.5)
        walk.wave("legb_" + n, amp=(26, 0, 0), phase=0.5 if s > 0 else 0)
    walk.wave("body", "position", amp=(0, 0.6, 0), cycles=2)
    walk.wave("skull", amp=(5, 0, 0), cycles=2)
    at = m.anim("attack", 0.5, loop=False)
    at.rot("skull", {0: [0, 0, 0], 0.16: [-40, 0, 0], 0.3: [30, 0, 0], 0.5: [0, 0, 0]})
    c = m.anim("charge", 1.8, loop=False)
    c.rot("skull", {0: [0, 0, 0], 0.5: [-44, 0, 0], 1.6: [-38, 0, 0], 1.8: [0, 0, 0]})
    c.rot("legf_r", {0: [0, 0, 0], 0.25: [40, 0, 0], 0.45: [-26, 0, 0], 0.65: [40, 0, 0], 0.85: [-26, 0, 0], 1.0: [0, 0, 0]})
    return m


# ================================================================== yokai

def hasshaku():
    m = Model("hasshaku_sama", 712)
    ROBE = M((186, 194, 208), (142, 152, 176), ("fibers", {"amount": 0.12}), ("mottle", {"amount": 0.3}))
    ROBEH = ROBE.variant(patterns=ROBE.patterns + [hem(6)])
    INDIGO = M((44, 54, 92), (28, 34, 62), FIB)
    REED = M((188, 160, 104), (142, 112, 66), ("fibers", {"amount": 0.35}), ("bands", {"period": 4, "dark": 0.8}))
    GREY = M((188, 190, 188), (146, 146, 156), MOT)
    body = m.bone("body", None, [0, 24, 0])
    for w, d, y, h, mt in ((11, 9, 0, 12, ROBEH), (9, 7.4, 11.5, 8, ROBE), (7.6, 6, 19, 7, ROBE)):
        body.cube((-w / 2, y, -d / 2), (w, h, d), mt)
    body.cube((-1, 1, -4.8), (2, 24, 0.6), INDIGO)
    torso = body.bone("torso", [0, 25, 0], rot=[-5, 0, 0])
    torso.cube((-3.6, 24.6, -2.7), (7.2, 5, 5.4), INDIGO)
    torso.cube((-3.8, 29, -2.6), (7.6, 9, 5.2), ROBE, decals={"north": [("line", [(0.1, 0), (0.55, 1)], (44, 54, 92), 2), ("line", [(0.9, 0), (0.45, 1)], (44, 54, 92), 2)]})
    torso.cube((-5.6, 36, -2.4), (11.2, 2.2, 4.8), ROBE)
    head = torso.bone("head", [0, 38, 0], rot=[5, 0, 0])
    k = head.bone("skull", [0, 38, 0])
    k.cube((-1.2, 37.4, -1.2), (2.4, 3, 2.4), GREY)
    k.cube((-2.8, 39.6, -3), (5.6, 7, 6), GREY, decals={"north": [("mouth", 0.5, 0.8, 0.6, 0.14, {"tooth": 2})]})
    k.cube((-1.9, 40.8, -3.5), (3.8, 6, 0.4), M((232, 226, 208), (200, 188, 160), FIB), decals={"north": [eye(0.5, 0.4, 0.3, (130, 190, 255), sclera=(20, 24, 40), pupil="slit"), ("line", [(0.5, 0.66), (0.5, 0.95)], (44, 54, 92), 1)]})
    k.cube((-3.2, 26, 1.6), (6.4, 20, 2), HAIR_RAG)
    for s, _ in SIDES:
        k.cube((xo(s, 2.6, 1), 28, -2.6), (1, 18, 4.6), HAIR_RAG)
    k.cube((-10, 45.6, -10), (20, 1.2, 20), REED)
    k.cube((-6.6, 46.6, -6.6), (13.2, 1.8, 13.2), REED)
    k.cube((-3.4, 48.2, -3.4), (6.8, 2, 6.8), REED)
    for s, n in SIDES:
        k.cube((xo(s, 5.4, 0.4), 36, -9.4), (0.4, 10, 0.4), M((190, 60, 70), (130, 30, 40)))
        a = torso.bone("arm_" + n, [5 * s, 37, 0], rot=[4, 0, 5 * s])
        a.cube((5 * s - 1.7, 23, -1.9), (3.4, 14.6, 3.8), ROBE)
        e = a.bone("fore_" + n, [5 * s, 23.4, 0], rot=[8, 0, 0])
        e.cube((5 * s - 0.9, 7, -0.9), (1.8, 17, 1.8), GREY)
        e.cube((5 * s - 2, 17, -2.2), (4, 7, 4.4), ROBEH)
        for q in range(4):
            e.cube((5 * s - 1.3 + q * 0.7, 0.8, -0.8 + (q % 2) * 0.4), (0.5, 6.6, 0.5), GREY)
    idle, walk = biped(m, 1.8, legs=False, stride=10, bob=0.4)
    idle.rot("head", {0: [0, 0, 0], 1.2: [0, 0, 16], 2.0: [0, 0, 16], 2.4: [0, 0, 0]})
    walk.wave("body", amp=(0, 0, 3))
    swing(m, "arm_r")
    r = m.anim("reach", 1.2, loop=False)
    r.rot("arm_r", {0: [0, 0, 0], 0.7: [40, 0, 0], 0.82: [92, 0, 0], 1.2: [0, 0, 0]})
    r.scale("fore_r", {0: [1, 1, 1], 0.7: [1, 1, 1], 0.82: [1, 2.6, 1], 1.2: [1, 1, 1]})
    r.rot("torso", {0: [0, 0, 0], 0.7: [6, -20, 0], 0.82: [-26, 16, 0], 1.2: [0, 0, 0]})
    return m


def tenome():
    m = Model("tenome", 713)
    SK = M((176, 148, 118), (132, 104, 84), MOT, ("veins", {"count": 1, "color": (120, 86, 84)}))
    ROB = M((116, 100, 76), (78, 64, 50), FIB, MOT)
    ROBH = ROB.variant(patterns=[FIB, MOT, hem(4)])
    SASH = M((66, 74, 62), (44, 50, 42), FIB)
    body = m.bone("body", None, [0, 11, 0])
    legs(body, 2, 11, 2.6, SK, SHOE)
    body.cube((-4.6, 4.6, -3.2), (9.2, 8, 6.4), ROBH)
    torso = body.bone("torso", [0, 12, 0], rot=[-26, 0, 0])
    torso.cube((-4.2, 11, -2.8), (8.4, 3, 5.6), SASH)
    torso.cube((-4.6, 13.6, -3), (9.2, 9, 6), ROB, decals={"north": [("line", [(0.2, 0), (0.55, 1)], (70, 56, 44), 2)]})
    torso.cube((-3.6, 20, 1.6), (7.2, 4, 3), ROB)   # the hump
    head = torso.bone("head", [0, 22.6, -1.4], rot=[26, 0, 0])
    k = head.bone("skull", [0, 22.6, -1.4])
    k.cube((-3.4, 22, -5.4), (6.8, 7.4, 6.8), SK, decals={"north": [  # smooth skin where the eyes should be
        ("line", [(0.12, 0.42), (0.38, 0.46)], (128, 98, 82), 1), ("line", [(0.62, 0.46), (0.88, 0.42)], (128, 98, 82), 1),
        ("mouth", 0.5, 0.78, 0.74, 0.2, {"tooth": 3})]})
    k.cube((-0.9, 24, -6.6), (1.8, 2.4, 1.4), SK)
    k.cube((-1.8, 18.6, -5.2), (3.6, 4, 1), M((210, 204, 190), (170, 164, 152), ("fibers", {"amount": 0.3}), hem(4)))
    for s, n in SIDES:
        k.cube((xo(s, 3.2, 1.6), 23.6, -3), (1.6, 4, 2), SK)
        a = torso.bone("arm_" + n, [5.4 * s, 21.6, 0], rot=[66, 0, 10 * s])
        a.cube((5.4 * s - 1.8, 13.4, -1.9), (3.6, 9, 3.8), ROBH)
        a.cube((5.4 * s - 1.1, 7.6, -1.1), (2.2, 7, 2.2), SK)
        h = a.bone("hand_" + n, [5.4 * s, 7.8, 0], rot=[56, 0, 0])   # palms held up and out to see with
        h.cube((5.4 * s - 2.6, 2.4, -0.9), (5.2, 5.6, 1.8), SK, decals={"south": [eye(0.5, 0.5, 0.4, (255, 214, 70), sclera=(240, 232, 208))], "north": [eye(0.5, 0.5, 0.4, (255, 214, 70), sclera=(240, 232, 208))]})
        for q in range(4):
            h.cube((5.4 * s - 2.5 + q * 1.35, -1.6, -0.6), (1, 4.2, 1.2), SK)
        h.cube((5.4 * s - (3.4 if s > 0 else -2.4), 3.6, -0.6), (1, 3.4, 1.2), SK, rot=[0, 0, 24 * s])
    idle, walk = biped(m, 1.3, stride=18)
    for s, n in SIDES:
        idle.wave("hand_" + n, amp=(10, 22 * s, 0), phase=0.3 * s)
        walk.wave("hand_" + n, amp=(10, 22 * s, 0), phase=0.3 * s)
    a = m.anim("attack", 0.5, loop=False)
    a.rot("arm_r", {0: [0, 0, 0], 0.16: [60, 0, -40], 0.3: [-10, 0, 30], 0.5: [0, 0, 0]})
    p = m.anim("palm", 0.8, loop=False)
    for s, n in SIDES:
        p.rot("arm_" + n, {0: [0, 0, 0], 0.4: [40, 0, 44 * s], 0.54: [16, 0, -28 * s], 0.8: [0, 0, 0]})
    p.rot("torso", {0: [0, 0, 0], 0.4: [18, 0, 0], 0.54: [-14, 0, 0], 0.8: [0, 0, 0]})
    return m


def kunekune():
    m = Model("kunekune", 714)
    WHT = M((236, 238, 232), (196, 210, 206), ("fibers", {"amount": 0.05}), ("mottle", {"amount": 0.4, "cell": 7}), noise=0.03, edge=0.1)
    VOID = M((210, 220, 216), (170, 190, 186), MOT, noise=0.05)
    body = m.bone("body", None, [0, 0, 0])
    prev = body
    for i in range(9):   # a spine with no bones in it
        y, w = i * 3.6, 5.4 - abs(i - 5) * 0.5
        prev = prev.bone(f"sp{i}", [0, y, 0])
        prev.cube((-w / 2, y - 0.3, -w * 0.4), (w, 4.2, w * 0.8), WHT if i % 2 else VOID)
        if i in (5, 7):
            for s, n in SIDES:
                p = prev
                for q in range(4):
                    x = 2 + q * 4.4
                    p = p.bone(f"ar{i}_{q}_{n}", [x * s, y + 2, 0], rot=[0, 0, (-16 if q else -30) * s])
                    p.cube((xo(s, x - 0.3, 4.9), y + 1.3 - 0.1 * q, -0.7), (4.9, 1.8 - q * 0.3, 1.5 - q * 0.25), WHT)
    head = prev.bone("head", [0, 32.4, 0])
    k = head.bone("skull", [0, 32.4, 0])
    k.cube((-2.6, 32, -2.4), (5.2, 8.4, 4.8), WHT, decals={"north": [  # nothing there but a smear that is almost a face
        ("line", [(0.3, 0.3), (0.42, 0.5), (0.32, 0.7)], (132, 156, 154), 1), ("line", [(0.7, 0.26), (0.58, 0.46), (0.68, 0.72)], (132, 156, 154), 1),
        ("glowspot", 0.5, 0.56, 0.08, (206, 244, 236))]})
    k.cube((-1.8, 40, -1.6), (3.6, 2, 3.2), VOID)
    for nme, ln, cyc in (("idle", 1.6, 1), ("walk", 1.1, 1)):
        a = m.anim(nme, ln)
        for i in range(9):
            a.wave(f"sp{i}", amp=(5, 0, 13), phase=-i * 0.17, cycles=cyc)
        a.wave("skull", amp=(14, 0, 24), phase=0.3)
        for i in (5, 7):
            for s, n in SIDES:
                for q in range(4):
                    a.wave(f"ar{i}_{q}_{n}", amp=(0, 14, 30), phase=-q * 0.16 + i * 0.1 + (0.5 if s > 0 else 0), cycles=cyc)
    for nme, t in (("attack", 0.5), ("whip", 0.9)):
        a = m.anim(nme, t, loop=False)
        for i in (5, 7):
            for s, n in SIDES:
                for q in range(4):
                    a.rot(f"ar{i}_{q}_{n}", {0: [0, 0, 0], t * 0.5: [0, -26 * s, -24 * s], t * 0.68: [0, 34 * s, 16 * s], t: [0, 0, 0]})
        a.rot("sp1", {0: [0, 0, 0], t * 0.5: [20, 0, 0], t * 0.68: [-30, 0, 0], t: [0, 0, 0]})
    return m


def okiku():
    m = Model("okiku", 715)
    WET = M((104, 134, 150), (66, 90, 110), FIB, MOT)
    WETH = WET.variant(patterns=[FIB, MOT, hem(7)])
    DROWN = M((188, 204, 204), (142, 164, 172), MOT, ("veins", {"count": 1, "color": (110, 130, 150)}))
    PLATE = M((234, 240, 244), (70, 110, 180), ("spots", {"density": 0.03, "color": (70, 110, 180), "r": (0.6, 1.2)}), noise=0.03, edge=0.14)
    APR = M((206, 206, 190), (160, 158, 146), FIB, hem(4))
    body = m.bone("body", None, [0, 10, 0])
    m.yoff = 2
    prev = body
    for i, (w, h) in enumerate(((7.4, 6), (6, 4.4), (4.4, 4), (2.6, 4))):   # no feet: she drips away
        y = 11 - sum((6, 4.4, 4, 4)[:i])
        prev = prev.bone(f"drip{i}", [0, y, 0])
        prev.cube((-w / 2, y - h, -w * 0.4), (w, h + 0.4, w * 0.8), WET if i < 3 else WETH)
    body.cube((-3, 3, -3.4), (6, 9, 0.4), APR)
    torso = body.bone("torso", [0, 11, 0])
    torso.cube((-3.6, 10.6, -2.4), (7.2, 3, 4.8), APR.variant(patterns=[FIB]))
    torso.cube((-3.6, 13.4, -2.3), (7.2, 7, 4.6), WET, decals={"north": [("line", [(0.15, 0), (0.55, 1)], (60, 82, 104), 2)]})
    head = torso.bone("head", [0, 20, 0])
    k = head.bone("skull", [0, 20, 0])
    k.cube((-3, 20, -3), (6, 6.6, 6), DROWN, decals={"north": [eye(0.28, 0.48, 0.15, (150, 240, 255), sclera=(16, 24, 34)), eye(0.72, 0.48, 0.15, (150, 240, 255), sclera=(16, 24, 34)), ("mouth", 0.5, 0.82, 0.3, 0.22, {"teeth": None})]})
    k.cube((-3.4, 25.6, -3.3), (6.8, 1.8, 6.8), HAIR)
    k.cube((-3.4, 9, 2.6), (6.8, 17, 1.2), HAIR_RAG)
    for s, _ in SIDES:
        k.cube((xo(s, 2.9, 0.7), 12, -3.2), (0.7, 14.4, 6.2), HAIR_RAG)
        k.cube((xo(s, 0.9, 2.2), 19, -3.5), (2.2, 7, 0.4), HAIR_RAG)
    for s, n in SIDES:
        a = torso.bone("arm_" + n, [4.4 * s, 19.6, 0], rot=[52, 0, -10 * s])
        a.cube((4.4 * s - 1.7, 13.6, -1.8), (3.4, 6.6, 3.6), WETH)
        a.cube((4.4 * s - 0.9, 8, -0.9), (1.8, 7, 1.8), DROWN)
    for i in range(3):   # a short stack in her hands, the rest circling. There are never ten
        torso.cube((-3.4, 11.6 + i * 0.9, -10.6), (6.8, 0.7, 5), PLATE)
    orb = body.bone("orbit", [0, 16, 0])
    for i in range(6):
        an = i * math.pi / 3
        x, z = math.cos(an) * 10, math.sin(an) * 10
        p = orb.bone(f"plate{i}", [x, 15 + (i % 3) * 2.4, z], rot=[20, -math.degrees(an), 14])
        p.cube((x - 2.2, 14.7 + (i % 3) * 2.4, z - 2.2), (4.4, 0.7, 4.4), PLATE)
        p.cube((x - 1.3, 14.3 + (i % 3) * 2.4, z - 1.3), (2.6, 0.5, 2.6), PLATE)
    for nme, ln in (("idle", 3.0), ("walk", 2.0)):
        a = m.anim(nme, ln)
        a.rot("orbit", {0: [0, 0, 0], ln / 2: [0, 180, 0], ln: [0, 360, 0]})
        a.wave("body", "position", amp=(0, 0.8, 0))
        a.wave("skull", amp=(4, 0, 5))
        for i in range(4):
            a.wave(f"drip{i}", amp=(7, 0, 5), phase=-i * 0.15)
        for i in range(6):
            a.wave(f"plate{i}", "position", amp=(0, 1.2, 0), phase=i * 0.17)
    swing(m, "arm_r")
    h = m.anim("shriek", 1.2, loop=False)
    h.rot("skull", {0: [0, 0, 0], 0.1: [40, 0, 0], 0.9: [34, 0, 0], 1.2: [0, 0, 0]})
    h.scale("orbit", {0: [1, 1, 1], 0.12: [2.6, 1, 2.6], 0.9: [2.8, 1, 2.8], 1.2: [1, 1, 1]})
    for s, n in SIDES:
        h.rot("arm_" + n, {0: [0, 0, 0], 0.12: [40, 0, 70 * s], 0.9: [40, 0, 70 * s], 1.2: [0, 0, 0]})
    return m


def paper_lantern():
    m = Model("paper_lantern", 716)
    m.yoff = 4
    PAP = M((236, 186, 104), (206, 134, 66), ("bands", {"period": 4, "dark": 0.78}), ("mottle", {"amount": 0.35}), ("spots", {"density": 0.004, "color": (110, 60, 30), "r": (0.6, 1.2)}), grad=-0.1)
    WOODD = M((70, 40, 34), (44, 24, 22), FIB)
    TONG = M((186, 52, 62), (130, 28, 44), MOT)
    body = m.bone("body", None, [0, 6, 0])
    head = body.bone("head", [0, 6, 0])
    k = head.bone("skull", [0, 6, 0])
    lit = lambda x, y, r: ("glowspot", x, y, r, (255, 214, 120))
    k.cube((-4.6, 6.6, -4.6), (9.2, 5.6, 9.2), PAP, decals={"north": [eye(0.5, 0.54, 0.4, (255, 90, 40), sclera=(255, 240, 200))], "south": [lit(0.5, 0.5, 0.24)], "east": [lit(0.5, 0.5, 0.24)], "west": [lit(0.5, 0.5, 0.24)]})
    k.cube((-3.6, 12, -3.6), (7.2, 1.6, 7.2), PAP)
    k.cube((-2.6, 13.4, -2.6), (5.2, 1.2, 5.2), WOODD)
    k.cube((-0.3, 14.4, -0.3), (0.6, 3, 0.6), WOODD)
    k.cube((-4, 5.6, -4.2), (8, 1.2, 0.6), TEETH)
    jaw = k.bone("jaw", [0, 5.6, 4], rot=[-16, 0, 0])
    jaw.cube((-4.4, 1.6, -4.4), (8.8, 3.6, 8.8), PAP)
    jaw.cube((-3.8, 5, -3.8), (7.6, 0.5, 7.6), M((255, 170, 70), (255, 230, 140), ("spots", {"density": 0.2, "glowing": True, "color": (255, 220, 120)})))
    jaw.cube((-2.4, 0.4, -2.4), (4.8, 1.4, 4.8), WOODD)
    t0 = jaw.bone("tongue0", [0, 5, -3.6], rot=[20, 0, 0])
    t0.cube((-1.5, 4.8, -8.4), (3, 0.9, 5.2), TONG)
    t1 = t0.bone("tongue1", [0, 5, -8.2], rot=[-60, 0, 0])
    t1.cube((-1.3, 4.7, -12.6), (2.6, 0.7, 4.6), TONG)
    for nme, ln in (("idle", 2.0), ("walk", 1.4)):
        a = m.anim(nme, ln)
        a.wave("body", "position", amp=(0, 1, 0))
        a.wave("skull", amp=(5, 0, 8), phase=0.2)
        a.wave("jaw", amp=(8, 0, 0), cycles=2)
        a.wave("tongue0", amp=(8, 14, 0))
        a.wave("tongue1", amp=(18, 14, 0), phase=-0.2)
    at = m.anim("attack", 0.5, loop=False)
    at.rot("jaw", {0: [0, 0, 0], 0.16: [-40, 0, 0], 0.3: [16, 0, 0], 0.5: [0, 0, 0]})
    s = m.anim("spit", 0.9, loop=False)
    s.rot("jaw", {0: [0, 0, 0], 0.5: [6, 0, 0], 0.6: [-46, 0, 0], 0.9: [0, 0, 0]})
    s.scale("skull", {0: [1, 1, 1], 0.5: [1.2, 1.15, 1.2], 0.62: [0.9, 0.95, 0.9], 0.9: [1, 1, 1]})
    return m


def gaki():
    m = Model("gaki", 717)
    ASHY = M((130, 92, 78), (86, 56, 52), MOT, ("veins", {"count": 2, "color": (62, 34, 38)}))
    BEL = M((166, 112, 82), (206, 96, 50), MOT, ("cracks", {"count": 2, "color": (240, 110, 40), "core": (255, 190, 90)}))
    RAGG = M((74, 44, 40), (46, 26, 28), FIB, hem(4))
    body = m.bone("body", None, [0, 8, 0])
    for s, n in SIDES:
        l = body.bone("leg_" + n, [2 * s, 8.4, 0], rot=[10, 0, 4 * s])
        l.cube((2 * s - 0.8, 4, -0.9), (1.6, 5, 1.8), ASHY)
        l.cube((2 * s - 0.6, 0.6, -0.4), (1.2, 4, 1.2), ASHY, rot=[-14, 0, 0], pivot=[0, 4, 0])
        l.cube((2 * s - 1.2, 0, -3), (2.4, 1, 3.8), ASHY)
    body.cube((-3, 5, -2.2), (6, 4, 4.4), RAGG)
    torso = body.bone("torso", [0, 9, 0], rot=[-16, 0, 0])
    belly = torso.bone("belly", [0, 11, -1])
    belly.cube((-4.4, 8, -5.2), (8.8, 6.6, 8.4), BEL)
    belly.cube((-3.4, 7, -4.2), (6.8, 1.4, 6.4), ASHY)
    torso.cube((-2.8, 14, -1.8), (5.6, 5, 3.8), ASHY.variant(patterns=[MOT, ("bands", {"period": 3, "dark": 0.55})]))
    torso.cube((-3.8, 18, -1.4), (7.6, 1.4, 3), ASHY)
    head = torso.bone("head", [0, 19.4, -0.6], rot=[16, 0, 0])
    k = head.bone("skull", [0, 21, -0.6])
    k.cube((-0.5, 18.8, -1.2), (1, 3.4, 1), ASHY)   # a throat no wider than a needle
    k.cube((-3.4, 21.6, -4.4), (6.8, 5.2, 6.4), ASHY, decals={"north": [eye(0.24, 0.36, 0.2, (255, 170, 50), sclera=(36, 12, 10)), eye(0.76, 0.36, 0.2, (255, 170, 50), sclera=(36, 12, 10))]})
    k.cube((-3, 20.8, -4.5), (6, 1.2, 1), TEETH)
    for q in range(5):
        k.cube((-2.6 + q * 1.2, 26.4, -1.6 + (q % 2)), (0.4, 2.2, 0.4), HAIR, rot=[0, 0, (q - 2) * -14])
    jaw = k.bone("jaw", [0, 21.4, 0.6], rot=[-10, 0, 0])
    jaw.cube((-3, 18.8, -4.6), (6, 1.6, 5.6), ASHY)
    jaw.cube((-2.6, 20.2, -4.6), (5.2, 1, 0.5), TEETH_UP)
    for s, n in SIDES:
        a = torso.bone("arm_" + n, [4 * s, 18.4, 0], rot=[46, 0, 10 * s])
        a.cube((4 * s - 0.6, 12, -0.6), (1.2, 6.8, 1.2), ASHY)
        e = a.bone("fore_" + n, [4 * s, 12.2, 0], rot=[34, 0, 0])
        e.cube((4 * s - 0.5, 5.4, -0.5), (1, 7, 1), ASHY)
        for q in range(3):
            e.cube((4 * s - 1.1 + q * 0.8, 2.4, -0.4), (0.5, 3.4, 0.5), CLAW)
    idle, walk = biped(m, 0.8, stride=34, bob=0.9)
    for a in (idle, walk):
        a.wave("belly", "scale", amp=(0.06, 0.05, 0.06), offset=(1, 1, 1), cycles=2)
        a.wave("jaw", amp=(9, 0, 0), cycles=3)
    swing(m, "arm_r", "arm_l", 0.45)
    l = m.anim("lunge", 0.8, loop=False)
    l.rot("body", {0: [0, 0, 0], 0.36: [14, 0, 0], 0.5: [-34, 0, 0], 0.8: [0, 0, 0]})
    l.rot("jaw", {0: [0, 0, 0], 0.36: [-20, 0, 0], 0.55: [-46, 0, 0], 0.65: [18, 0, 0], 0.8: [0, 0, 0]})
    return m


def nure_onna():
    m = Model("nure_onna", 718)
    SCL = M((42, 76, 66), (24, 48, 46), ("scales", {"size": 4, "dark": 0.68}), MOT)
    BELL = M((186, 200, 166), (140, 158, 128), ("bands", {"period": 4, "dark": 0.78}))
    SK = M((190, 206, 186), (146, 166, 154), MOT, ("veins", {"count": 1, "color": (96, 126, 122)}))
    LIT = (190, 255, 120)
    FIN2 = M((92, 150, 120), (54, 100, 88), ("wingveins", {"color": (30, 62, 56)}), ("hem", {"depth": 3, "edge": "top"}), edge=0, grad=0)
    body = m.bone("body", None, [0, 5, 0])
    # the snake: an S on the ground, rising into her at the front
    pts = [(0, 4.5, 3), (0, 4.4, 14), (0, 4.2, 25), (0, 3.8, 36), (0, 3.2, 46), (0, 2.6, 55)]
    ch = chain(body, "seg", pts, [(9, 8), (9.4, 8), (8.4, 7.4), (6.4, 5.8), (4, 3.8)], SCL)
    for i, c in enumerate(ch[:4]):
        c.cube((-0.3, 7.4, pts[i][2] + 2), (0.6, 3.6, 8), FIN2)
        w = (9, 9.4, 8.4, 6.4)[i]
        c.cube((-w * 0.36, 0.1, pts[i][2]), (w * 0.72, 0.6, 11), BELL)
    ch[4].cube((-0.3, 0.6, 50), (0.6, 6, 9), FIN2)
    body.cube((-4.4, 0.6, -3.4), (8.8, 8, 8), SCL)
    rise = body.bone("torso", [0, 7, 0], rot=[-8, 0, 0])
    rise.cube((-3.8, 7, -3.2), (7.6, 8, 6.6), SCL)
    rise.cube((-2.8, 6, -3.7), (5.6, 9.4, 0.8), BELL)
    rise.cube((-3.4, 14.6, -2.4), (6.8, 5, 4.8), SCL.variant(base=(66, 104, 88)))
    rise.cube((-3.6, 19, -2.4), (7.2, 7, 4.8), M((86, 96, 92), (54, 64, 64), FIB, hem(1)))
    rise.cube((-4.6, 25, -2), (9.2, 1.6, 4), SK)
    head = rise.bone("head", [0, 26.6, 0], rot=[8, 0, 0])
    k = head.bone("skull", [0, 26.6, 0])
    k.cube((-1.2, 26, -1.2), (2.4, 2, 2.4), SK)
    k.cube((-3.2, 27.6, -3.4), (6.4, 7, 6.4), SK, decals={"north": [eye(0.27, 0.44, 0.15, LIT, sclera=(16, 30, 28), pupil="slit"), eye(0.73, 0.44, 0.15, LIT, sclera=(16, 30, 28), pupil="slit"), ("mouth", 0.5, 0.78, 0.7, 0.16, {"tooth": 3})]})
    k.cube((-3.6, 33.6, -3.7), (7.2, 1.8, 7.2), HAIR)
    k.cube((-3.8, 14, 2.6), (7.6, 20, 1.4), HAIR_RAG)
    for s, n in SIDES:
        k.cube((xo(s, 3, 0.8), 18, -3.4), (0.8, 16.4, 6.6), HAIR_RAG)
        k.cube((xo(s, 3.2, 4.4), 29.6, -0.6), (4.4, 4, 0.5), FIN2, rot=[0, 26 * s, 0], pivot=[3.2 * s, 30, 0])
        a = rise.bone("arm_" + n, [4.6 * s, 25.4, 0], rot=[26, 0, 14 * s])
        a.cube((4.6 * s - 1, 16.6, -1), (2, 9.4, 2), SK)
        e = a.bone("fore_" + n, [4.6 * s, 16.8, 0], rot=[36, 0, 0])
        e.cube((4.6 * s - 0.9, 8.6, -0.9), (1.8, 8.6, 1.8), SCL)
        for q in range(3):
            e.cube((4.6 * s - 1.2 + q * 0.9, 5.4, -0.5), (0.6, 3.6, 0.6), CLAW)
    idle, walk = biped(m, 1.4, legs=False, stride=12, bob=0.3)
    for a in (idle, walk):
        for i in range(5):
            a.wave(f"seg{i}", amp=(0, 14 + i * 3, 0), phase=-i * 0.2)
    swing(m, "arm_r", "arm_l", 0.5)
    c = m.anim("coil", 1.8, loop=False)
    for i in range(5):
        c.rot(f"seg{i}", {0: [0, 0, 0], 0.8: [0, 62, 0], 1.4: [0, 62, 0], 1.8: [0, 0, 0]})
    c.rot("torso", {0: [0, 0, 0], 0.7: [-10, 0, 0], 0.9: [-34, 0, 0], 1.8: [0, 0, 0]})
    for s, n in SIDES:
        c.rot("arm_" + n, {0: [0, 0, 0], 0.6: [40, 0, 60 * s], 0.85: [50, 0, -20 * s], 1.8: [0, 0, 0]})
    return m


def salaryman():
    m = Model("overtime_salaryman", 719)
    SUIT = M((46, 52, 64), (32, 36, 46), ("fibers", {"amount": 0.12}), ("mottle", {"amount": 0.25}))
    SHIRT = M((214, 212, 200), (180, 176, 160), FIB)
    SK = M((222, 200, 178), (190, 162, 146), ("mottle", {"amount": 0.3}), noise=0.04)
    TIE = M((132, 40, 44), (90, 24, 30), ("bands", {"period": 4, "dark": 0.7}))
    CASE = M((98, 66, 44), (66, 42, 30), MOT, SPK)
    MEMO = M((240, 238, 226), (200, 196, 180), ("bands", {"period": 3, "dark": 0.7}), noise=0.03)
    body = m.bone("body", None, [0, 12, 0])
    legs(body, 2, 12, 3.4, SUIT, SHOE, 5)
    torso = body.bone("torso", [0, 12, 0], rot=[-9, 0, 0])
    torso.cube((-4.2, 11.6, -2.4), (8.4, 12, 4.8), SUIT, decals={"north": [("rect", 0.36, 0, 0.64, 0.62, (214, 212, 200)), ("line", [(0.3, 0), (0.5, 0.66)], (28, 32, 40), 1), ("line", [(0.7, 0), (0.5, 0.66)], (28, 32, 40), 1)]})
    torso.cube((-0.9, 14.6, -2.9), (1.8, 8.4, 0.5), TIE)
    torso.cube((1.8, 18.6, -2.8), (1.8, 2.2, 0.4), MEMO, decals={"north": [("glowspot", 0.5, 0.4, 0.2, (120, 255, 190))]})   # his badge still lights up
    head = torso.bone("head", [0, 23.6, 0], rot=[9, 0, 0])
    k = head.bone("skull", [0, 23.6, 0])
    k.cube((-3.6, 23.6, -3.6), (7.2, 7.8, 7.2), SK, decals={"north": [("line", [(0.2, 0.34), (0.42, 0.36)], (196, 168, 150), 1), ("line", [(0.58, 0.36), (0.8, 0.34)], (196, 168, 150), 1), ("line", [(0.34, 0.76), (0.66, 0.76)], (196, 168, 150), 1)]})
    k.cube((-3.9, 30, -3.9), (7.8, 2, 7.8), HAIR)
    k.cube((-3.9, 25.6, 2.2), (7.8, 5, 1.7), HAIR)
    k.cube((-3.9, 29, -4), (4.6, 1.4, 0.8), HAIR, rot=[0, 0, 8])
    k.cube((-1.6, 27.4, -4.1), (3.2, 3, 0.4), MEMO, rot=[0, 0, 7], decals={"north": [("rect", 0.2, 0.62, 0.8, 0.74, (170, 40, 40))]})   # a note stuck where a face goes
    for s, n in SIDES:
        a = torso.bone("arm_" + n, [5.7 * s, 22.6, 0], rot=[6, 0, 4 * s])
        a.cube((5.7 * s - 1.6, 12, -1.8), (3.2, 11.6, 3.6), SUIT)
        a.cube((5.7 * s - 1.5, 11.2, -1.7), (3, 1, 3.4), SHIRT)
        a.cube((5.7 * s - 1.2, 9, -1.3), (2.4, 2.6, 2.6), SK)
        if s < 0:
            a.cube((-6.6, 8, -1), (1.8, 1.4, 2), CLAW)
            a.cube((-7.4, 0.4, -6), (3.4, 8, 12), CASE)
            for z in (-3.4, 2.4):
                a.cube((-7.7, 5.6, z), (4, 1.6, 1.2), GOLD)
    st = torso.bone("stack", [0, 14, 3], rot=[0, 0, 0])
    for i in range(5):   # everything still in his in-tray, following him home
        an = i * math.pi * 2 / 5
        x, z = math.cos(an) * 8, math.sin(an) * 8
        p = st.bone(f"memo{i}", [x, 24 + i * 1.6, z], rot=[24, math.degrees(-an), 16])
        p.cube((x - 1.7, 24 + i * 1.6, z - 2.2), (3.4, 0.3, 4.4), MEMO)
    idle, walk = biped(m, 1.1, stride=24)
    for a, ln in ((idle, 2.4), (walk, 1.1)):
        a.rot("stack", {0: [0, 0, 0], ln / 2: [0, 60, 0], ln: [0, 72, 0]})
        for i in range(5):
            a.wave(f"memo{i}", amp=(16, 0, 14), phase=i * 0.2)
    idle.rot("head", {0: [0, 0, 0], 1.3: [0, 0, 0], 1.4: [26, 0, 12], 1.9: [26, 0, 12], 2.0: [0, 0, 0], 2.4: [0, 0, 0]})   # nodding off
    swing(m, "arm_r")
    mm = m.anim("memo", 0.8, loop=False)
    mm.rot("arm_l", {0: [0, 0, 0], 0.4: [40, 0, 60], 0.52: [96, 0, -10], 0.8: [0, 0, 0]})
    mm.scale("stack", {0: [1, 1, 1], 0.4: [0.7, 1, 0.7], 0.55: [1.7, 1, 1.7], 0.8: [1, 1, 1]})
    return m


# ================================================================== 0.61: two more Special Grades (original designs)

def framebound_heir():
    """Something hatched out of a cocoon in a hurry: pale, wet, four-armed, wings of dead film, half still in the husk."""
    m = Model("framebound_heir", 741)
    PALE = M((222, 212, 200), (188, 164, 168), MOT, ("veins", {"count": 3, "color": (120, 60, 92)}))
    WET = M((190, 160, 160), (140, 92, 112), MOT, FIB)
    HUSK = M((186, 166, 122), (120, 94, 62), ("bands", {"period": 5, "dark": 0.68}), SPK)
    HUSKD = HUSK.variant(base=(142, 116, 76), alt=(84, 60, 44))
    FILM = M((44, 26, 38), (74, 34, 58), ("bands", {"period": 6, "dark": 0.45, "vertical": True}), SPK)
    PANE = M((206, 92, 128), (120, 34, 74), ("mottle", {"cell": 6}), noise=0.16)
    PORC = M((240, 236, 226), (214, 206, 200), noise=0.03, edge=0.14)
    CLAW = M((70, 26, 48), (34, 12, 26), FIB)
    LIT = M((255, 120, 170), (255, 190, 214), ("spots", {"density": 0.08, "glowing": True, "color": (255, 150, 190)}))
    body = m.bone("body", None, [0, 18, 0])
    # the husk he never got all the way out of: a banded abdomen curling forward under him, then dragging behind
    seg = [([0, 19, 1], (11, 8, 10)), ([0, 12.5, 3], (12.4, 8, 11.6)), ([0, 6.6, 6], (11, 7.4, 10)), ([0, 3.6, 12], (8.6, 6, 8)), ([0, 2.4, 18], (6, 4.4, 7)), ([0, 1.7, 23.5], (3.6, 3, 6))]
    p = body
    for i, (c, sz) in enumerate(seg):
        p = p.bone(f"husk{i}", c)
        p.box(c, sz, HUSK if i % 2 == 0 else HUSKD)
        if i < 4:
            p.box([0, c[1], c[2] - sz[2] / 2 + 0.2], (sz[0] * 0.55, sz[1] * 0.8, 1), WET)
        for s, n in SIDES:   # little useless legs
            if 0 < i < 5:
                p.cube((xo(s, sz[0] / 2 - 0.6, 2.8), c[1] - sz[1] / 2 + 0.4, c[2] - 0.6), (2.8, 1, 1.2), CLAW, rot=[0, 0, -28 * s], pivot=[sz[0] / 2 * s, c[1], c[2]])
    for a in range(5):       # the torn rim of the husk at his waist
        x = -5 + a * 2.5
        body.cube((x - 1, 21.4, -4.6 + abs(a - 2) * 0.7), (2, 3 + (a % 2) * 1.6, 0.8), HUSK, rot=[14, 0, (a - 2) * -8], pivot=[x, 21, -4])
    torso = body.bone("torso", [0, 22, 0], rot=[-8, 0, 0])
    torso.cube((-3.6, 21.6, -2.6), (7.2, 7, 5.2), WET)
    torso.cube((-5, 28, -3.2), (10, 8, 6.4), PALE, decals={"north": [("line", [(0.5, 0.08), (0.5, 0.95)], (120, 60, 92), 1), ("line", [(0.16, 0.42), (0.46, 0.5)], (150, 100, 116), 1), ("line", [(0.54, 0.5), (0.84, 0.42)], (150, 100, 116), 1)]})
    for k in range(3):
        torso.cube((-3.9, 22.6 + k * 2, -2.9), (7.8, 0.9, 5.8), PALE)
    torso.cube((-6.6, 34.6, -3), (13.2, 2.6, 6), PALE)
    for s, n in SIDES:       # two pairs of arms, too long, the lower pair folded like a mantis
        a = torso.bone("arm_" + n, [6.6 * s, 35.4, 0], rot=[10, 0, 12 * s])
        a.cube((xo(s, 5.6, 2.6), 25, -1.4), (2.6, 11, 2.8), PALE)
        f = a.bone("fore_" + n, [6.9 * s, 25.4, 0], rot=[26, 0, -4 * s])
        f.cube((xo(s, 5.8, 2.2), 14.4, -1.2), (2.2, 11.4, 2.4), PALE)
        for k in range(4):
            f.cube((xo(s, 5.6 + k * 0.65, 0.5), 9.6 + (k % 3) * 0.7, -1.1 + k * 0.3), (0.5, 5.2, 0.6), CLAW)
        b = torso.bone("low_" + n, [5 * s, 30, -1], rot=[52, 0, 20 * s])
        b.cube((xo(s, 4.2, 1.8), 22, -1.8), (1.8, 8.4, 1.8), WET)
        g = b.bone("lowf_" + n, [5.1 * s, 22.2, -1], rot=[72, 0, -14 * s])
        g.cube((xo(s, 4.3, 1.5), 14, -1.7), (1.5, 8.4, 1.5), WET)
        g.cube((xo(s, 4.7, 0.6), 9.6, -1.5), (0.6, 4.8, 1.2), CLAW)
    # wings: strips of film, each with its frames still in it. They light up when he counts
    for s, n in SIDES:
        for i, (rz, ln) in enumerate(((58, 21), (88, 24), (118, 18))):
            w = torso.bone(f"wing{i}_{n}", [3.4 * s, 34 - i * 2, 3.2], rot=[0, -22 * s, -rz * s])
            y0 = 34 - i * 2
            w.cube((3.4 * s - 2.6, y0, 3), (5.2, ln, 0.5), FILM)
            for k in range(int(ln // 5)):
                w.cube((3.4 * s - 1.6, y0 + 2.4 + k * 4.8, 2.7), (3.2, 3.4, 1.1), PANE if (k + i) % 3 else LIT)
    head = torso.bone("head", [0, 37, 0])
    k = head.bone("skull", [0, 37, 0], rot=[8, 0, 0])
    k.cube((-1.6, 35.8, -1.4), (3.2, 2.6, 2.8), WET)
    k.cube((-3.6, 37.6, -3.6), (7.2, 8, 7.2), PALE)
    k.cube((-4, 38, -4.5), (8, 7.4, 1.2), PORC, decals={"north": [            # a mask with one long slit, and a hatch-crack across it
        ("line", [(0.12, 0.44), (0.88, 0.40)], (40, 8, 24), 3), ("line", [(0.2, 0.44), (0.8, 0.41)], (255, 96, 150), 1, {"glowing": True}),
        ("line", [(0.7, 0.0), (0.58, 0.22), (0.66, 0.38)], (110, 70, 84), 1), ("line", [(0.36, 0.55), (0.3, 0.8), (0.4, 1.0)], (110, 70, 84), 1)]})
    k.cube((-1.2, 36.6, -4.3), (2.4, 1.6, 1), PORC)
    for s, n in SIDES:       # feathered antennae, laid back
        an = k.bone("ant_" + n, [2.4 * s, 45, -2.6], rot=[-34, 0, -26 * s])
        an.cube((xo(s, 2.1, 0.7), 45, -3), (0.7, 9, 0.7), HUSKD)
        for j in range(4):
            an.cube((xo(s, 1.4, 2.2), 47 + j * 1.9, -2.9), (2.2 - j * 0.35, 0.5, 0.5), HUSK)
    k.cube((-3.8, 44.8, -2), (7.6, 1.6, 6), HUSKD)
    k.cube((-3, 37, 3.2), (6, 8, 1.6), HUSK.variant(patterns=HUSK.patterns + [hem(2)]))
    idle, walk = biped(m, 0.9, legs=False, stride=10, bob=0.9)
    sway(m, "husk", 6, 0.9, 7, start=1)
    for a in (idle, walk):
        for s, n in SIDES:
            for i in range(3):
                a.wave(f"wing{i}_{n}", amp=(0, 9 * s, 3 * s), phase=i * 0.14)
            a.wave("low_" + n, amp=(8, 0, 4 * s), phase=0.3)
            a.wave("ant_" + n, amp=(7, 0, 3 * s), phase=0.1)
    walk.rot("body", {0: [-10, 0, 0], 0.9: [-10, 0, 0]})
    swing(m, "arm_r", "arm_l", 0.45)
    f = m.anim("frame", 1.3, loop=False)      # the wings snap up into a shutter round him, hold, open
    for s, n in SIDES:
        for i in range(3):
            f.rot(f"wing{i}_{n}", {0: [0, 0, 0], 0.35: [0, 46 * s, (26 - i * 16) * s], 1.0: [0, 46 * s, (26 - i * 16) * s], 1.12: [0, -30 * s, -14 * s], 1.3: [0, 0, 0]})
        f.rot("arm_" + n, {0: [0, 0, 0], 0.4: [96, 0, 26 * s], 1.0: [96, 0, 26 * s], 1.1: [80, 0, -22 * s], 1.3: [0, 0, 0]})
        f.rot("fore_" + n, {0: [0, 0, 0], 0.4: [50, 0, 0], 1.0: [50, 0, 0], 1.3: [0, 0, 0]})
    f.rot("skull", {0: [0, 0, 0], 0.4: [-10, 0, 0], 1.0: [-10, 0, 16], 1.3: [0, 0, 0]})
    d = m.anim("dash", 0.9, loop=False)       # three stills, not a movement
    d.rot("body", {0: [0, 0, 0], 0.3: [16, 0, 0], 0.31: [-46, 0, 0], 0.7: [-46, 0, 0], 0.9: [0, 0, 0]})
    for s, n in SIDES:
        d.rot("arm_" + n, {0: [0, 0, 0], 0.3: [-50, 0, 20 * s], 0.31: [120, 0, 8 * s], 0.7: [120, 0, 8 * s], 0.9: [0, 0, 0]})
    d.pos("body", {0: [0, 0, 0], 0.3: [0, -3, 3], 0.31: [0, 0, -4], 0.9: [0, 0, 0]})
    q = m.anim("flurry", 1.2, loop=False)
    for j, (b, off) in enumerate((("arm_r", 0.3), ("low_l", 0.45), ("arm_l", 0.6), ("low_r", 0.75))):
        q.rot(b, {0: [0, 0, 0], off: [-30, 0, 0], off + 0.1: [118, 0, 0], off + 0.25: [20, 0, 0], 1.2: [0, 0, 0]})
    q.rot("torso", {0: [0, 0, 0], 0.4: [-10, 18, 0], 0.6: [-12, -18, 0], 0.8: [-12, 18, 0], 1.2: [0, 0, 0]})
    return m


def quicksilver_alchemist():
    """Layered robes, a blank mirror for a face, a ring of quicksilver over her head. shell_*: the insect armour, hidden until she wears it."""
    m = Model("quicksilver_alchemist", 742)
    ROBE = M((58, 48, 96), (34, 28, 62), FIB, ("spots", {"density": 0.01, "r": (0.6, 1.2), "color": (150, 160, 190)}))
    L1 = M((150, 162, 190), (112, 122, 156), FIB)
    L2 = M((210, 204, 216), (176, 168, 190), FIB)
    L3 = M((112, 58, 98), (74, 34, 68), FIB)
    HG = M((198, 208, 218), (120, 132, 148), ("bands", {"period": 7, "dark": 0.78}), noise=0.2, edge=0.3)
    HGL = HG.variant(base=(226, 234, 242), alt=(150, 164, 184), patterns=[("spots", {"density": 0.05, "glowing": True, "color": (236, 246, 255)})])
    HAIR = M((26, 24, 38), (46, 44, 66), ("fibers", {"amount": 0.3}))
    SKIN = M((226, 212, 208), (204, 184, 184), noise=0.03)
    SHELL = M((150, 164, 176), (88, 100, 118), ("scales", {"size": 4, "dark": 0.74}), noise=0.18, edge=0.34)
    WING = M((206, 224, 236), (160, 186, 210), ("wingveins", {"color": (96, 112, 140)}))
    body = m.bone("body", None, [0, 15, 0])
    for w, y, h, mt in ((14, 0, 3, L2), (13.2, 2.4, 3, L1), (12.4, 4.8, 3, L3), (11.6, 7.2, 8, ROBE)):   # five robes, one hem showing under the next
        body.cube((-w / 2, y, -w / 2 + 0.4), (w, h, w), mt.variant(patterns=mt.patterns + [hem(2)]) if y == 0 else mt)
    body.cube((-1.8, 0.4, -6.9), (3.6, 14.4, 0.7), L2)
    body.cube((-5, 0, 6), (10, 2.6, 9), ROBE.variant(patterns=ROBE.patterns + [hem(2)]))
    body.cube((-4.4, 2.2, 6), (8.8, 1.2, 6), L3)
    torso = body.bone("torso", [0, 15, 0])
    torso.cube((-4.2, 14.6, -3), (8.4, 4, 6), HG)
    torso.cube((-4, 18.2, -2.7), (8, 7.4, 5.4), ROBE)
    for i, mt in enumerate((L1, L2, L3)):
        for s, n in SIDES:
            torso.cube((xo(s, 0.6 + i * 0.7, 0.9), 18.6, -3.1 - (2 - i) * 0.12), (0.9, 7.4, 0.6), mt, rot=[0, 0, 13 * s], pivot=[1.6 * s, 18.6, -3])
    torso.cube((-5, 24.4, -2.9), (10, 1.6, 5.8), L1)
    for s, n in SIDES:
        a = torso.bone("arm_" + n, [4.8 * s, 24.8, 0], rot=[20, 0, 12 * s])
        a.cube((xo(s, 4, 3), 16.6, -1.8), (3, 8.8, 3.6), ROBE)
        f = a.bone("fore_" + n, [5.5 * s, 17, 0], rot=[46, 0, -6 * s])
        f.cube((xo(s, 3.2, 4.6), 6.6, -3.4), (4.6, 11, 7), ROBE.variant(patterns=ROBE.patterns + [hem(2)]))
        f.cube((xo(s, 3.6, 3.8), 6, -2.8), (3.8, 1, 5.8), L2)
        f.cube((xo(s, 3.9, 3.2), 5.4, -2.2), (3.2, 1, 4.6), L3)
        f.cube((xo(s, 4.7, 1.7), 3.2, -1), (1.7, 3.4, 1.6), SKIN)
        for k in range(3):
            f.cube((xo(s, 4.6 + k * 0.65, 0.45), 1.2, -0.9 + k * 0.4), (0.45, 2.4, 0.45), HG)
        sh = torso.bone("shell_arm_" + n, [4.8 * s, 24.8, 0], rot=[20, 0, 12 * s])      # her armour, piece by piece
        sh.cube((xo(s, 3.4, 5.2), 21.6, -3.2), (5.2, 4.6, 6.4), SHELL)
        sh.cube((xo(s, 5.2, 4.4), 25, -2.4), (4.4, 1.8, 4.8), SHELL, rot=[0, 0, 24 * s], pivot=[6 * s, 25, 0])
        sh.cube((xo(s, 8.6, 1), 26.4, -0.6), (1, 4.6, 1.2), HG, rot=[0, 0, -30 * s], pivot=[8.6 * s, 26.4, 0])
    st = torso.bone("shell_torso", [0, 15, 0])
    st.cube((-5, 18, -3.9), (10, 7.8, 7.8), SHELL, decals={"north": [("line", [(0.5, 0.0), (0.5, 1.0)], (54, 62, 78), 1), ("glowspot", 0.5, 0.3, 0.12, (150, 220, 255))]})
    st.cube((-4.6, 13.4, -4), (9.2, 4.8, 8), SHELL)
    for i, (w, y) in enumerate(((13, 10.4), (14.4, 7), (15.6, 3.4))):
        st.cube((-w / 2, y, -w / 2 + 0.4), (w, 3.2, w), SHELL)
    sw = torso.bone("shell_wings", [0, 23, 3.6])
    for s, n in SIDES:
        for (rz, rx, ln) in ((38, -14, 17), (74, -8, 14)):
            sw.cube((1.6 * s - 2.4, 23, 3.6), (4.8, ln, 0.4), WING, rot=[rx, 0, -rz * s], pivot=[1.6 * s, 23, 3.6])
        sw.cube((xo(s, 0.6, 4.2), 13, 3.4), (4.2, 11, 1.8), SHELL, rot=[-12, 0, -14 * s], pivot=[1.6 * s, 24, 3.6])
    head = torso.bone("head", [0, 26, 0])
    k = head.bone("skull", [0, 26, 0])
    k.cube((-1.3, 25, -1.2), (2.6, 2, 2.4), SKIN)
    k.cube((-3.4, 26.4, -3.3), (6.8, 7, 6.6), HAIR)
    k.cube((-3.1, 26.4, -4), (6.2, 6.8, 0.9), HGL, decals={"north": [("line", [(0.18, 0.12), (0.5, 0.02), (0.82, 0.12)], (110, 122, 140), 1), ("glowspot", 0.3, 0.28, 0.12, (255, 255, 255)), ("line", [(0.7, 0.55), (0.6, 0.9)], (150, 162, 180), 1)]})   # nothing on it but you
    k.cube((-4, 32.4, -3.6), (8, 2, 7.6), HAIR)
    for s, n in SIDES:
        k.cube((xo(s, 3.2, 1.6), 20, -3), (1.6, 13, 2), HAIR)
        k.cube((xo(s, 3.1, 1.9), 22.4, -3.2), (1.9, 1, 2.4), HG)
    k.cube((-3, 11, 2.8), (6, 22, 1.4), HAIR)
    k.cube((-1.8, 14, 2.5), (3.6, 1.2, 2), HG)
    for a in range(4):       # a flat comb of poured metal
        k.cube((-3 + a * 1.7, 34, 0.4), (0.9, 2.2 + (a in (1, 2)) * 1.4, 0.9), HG)
    halo = k.bone("halo", [0, 33, 3.6])
    for i in range(16):
        a = i * math.tau / 16
        halo.cube((math.cos(a) * 7.4 - 1.5, 33 + math.sin(a) * 7.4 - 0.6, 3.4), (3, 1.2, 1), HGL if i % 4 == 0 else HG, rot=[0, 0, math.degrees(a) + 90], pivot=[math.cos(a) * 7.4, 33 + math.sin(a) * 7.4, 3.9])
    for i in range(3):
        a = math.pi / 2 + i * math.tau / 3
        halo.cube((math.cos(a) * 9.6 - 0.8, 33 + math.sin(a) * 9.6 - 0.8, 3.1), (1.6, 1.6, 1.6), HGL)
    hs = head.bone("shell_head", [0, 26, 0])
    hs.cube((-3.9, 29.8, -4.6), (7.8, 5, 8.4), SHELL, decals={"north": [("line", [(0.1, 0.8), (0.42, 0.62)], (120, 220, 255), 2, {"glowing": True}), ("line", [(0.58, 0.62), (0.9, 0.8)], (120, 220, 255), 2, {"glowing": True})]})
    hs.cube((-0.8, 34, -5.2), (1.6, 6, 1.8), HG, rot=[-24, 0, 0], pivot=[0, 34, -4])       # a beetle's horn
    for s, n in SIDES:
        hs.cube((xo(s, 0.6, 0.8), 38.6, -7), (0.8, 3, 0.9), HG, rot=[-24, 0, -34 * s], pivot=[0, 38.6, -6])
        hs.cube((xo(s, 2.6, 1.6), 26.6, -4.8), (1.6, 3.6, 2), SHELL)
    idle, walk = biped(m, 1.4, legs=False, stride=6, bob=0.3)
    for a, ln in ((idle, 2.4), (walk, 1.4)):
        a.rot("halo", {0: [0, 0, 0], ln / 2: [0, 0, 60], ln: [0, 0, 120]})   # (three beads: a third of a turn looks like none)
        a.wave("shell_wings", amp=(5, 0, 0), cycles=3)
        for s, n in SIDES:
            a.wave("shell_arm_" + n, amp=(3 if a is idle else 4, 0, 3 * s), phase=0.2 if s > 0 else 0.6)
    swing(m, "arm_r", None, 0.5)
    b = m.anim("blades", 0.9, loop=False)
    for s, n in SIDES:
        b.rot("arm_" + n, {0: [0, 0, 0], 0.4: [60, 0, 70 * s], 0.6: [104, 0, -8 * s], 0.9: [0, 0, 0]})
        b.rot("fore_" + n, {0: [0, 0, 0], 0.4: [-30, 0, 0], 0.6: [-20, 0, 0], 0.9: [0, 0, 0]})
    b.scale("halo", {0: [1, 1, 1], 0.4: [1.5, 1.5, 1], 0.6: [0.8, 0.8, 1], 0.9: [1, 1, 1]})
    k2 = m.anim("spikes", 0.8, loop=False)
    k2.rot("arm_r", {0: [0, 0, 0], 0.4: [150, 0, 0], 0.55: [24, 0, 0], 0.8: [0, 0, 0]})
    k2.rot("torso", {0: [0, 0, 0], 0.4: [10, 0, 0], 0.55: [-34, 0, 0], 0.8: [0, 0, 0]})
    h = m.anim("horn", 1.0, loop=False)
    h.rot("body", {0: [0, 0, 0], 0.4: [18, 0, 0], 0.55: [-40, 0, 0], 0.85: [-40, 0, 0], 1.0: [0, 0, 0]})
    h.rot("shell_wings", {0: [0, 0, 0], 0.4: [-30, 0, 0], 0.55: [20, 0, 0], 1.0: [0, 0, 0]})
    o = m.anim("sphere", 2.4, loop=False)     # both hands up, and the halo opens as wide as the thing it's making
    for s, n in SIDES:
        o.rot("arm_" + n, {0: [0, 0, 0], 0.6: [140, 0, 30 * s], 2.0: [146, 0, 22 * s], 2.2: [84, 0, 6 * s], 2.4: [0, 0, 0]})
        o.rot("fore_" + n, {0: [0, 0, 0], 0.6: [-34, 0, 0], 2.0: [-34, 0, 0], 2.4: [0, 0, 0]})
    o.scale("halo", {0: [1, 1, 1], 0.8: [1.7, 1.7, 1], 2.0: [2.1, 2.1, 1], 2.2: [0.5, 0.5, 1], 2.4: [1, 1, 1]})
    o.rot("halo", {0: [0, 0, 0], 2.4: [0, 0, 360]})
    return m


def stormwake_leviathan():
    """A sea-serpent for the sky, our own design: slate scales, copper sails, a line of sea-green lights down each flank.
    The head is carried low and the sails start behind the riders, so whoever sits on its neck sees over it."""
    m = Model("stormwake_leviathan", 751)
    HIDE = M((54, 78, 96), (30, 46, 62), ("mottle", {"cell": 8, "amount": 0.8}), ("scales", {"size": 5, "dark": 0.68}), noise=0.09)
    BELLY = M((206, 196, 166), (168, 154, 124), ("bands", {"period": 5, "dark": 0.78}))
    SAIL = M((214, 124, 62), (150, 70, 44), ("bands", {"period": 4, "dark": 0.7, "vertical": True}), MOT, edge=0.1)
    HORN = M((226, 214, 188), (150, 132, 108), ("bands", {"period": 6, "dark": 0.82}))
    SEA = (96, 240, 190)

    def lights(n):
        d = [("glowspot", (i + 0.5) / n, 0.46, 0.07, SEA) for i in range(n)]
        return {"west": d, "east": d}

    body = m.bone("body", None, [0, 10, 0])
    t = body.bone("torso", [0, 10, 0])
    t.cube((-10, 3, -10), (20, 14, 22), HIDE, decals=lights(3))
    t.cube((-8.6, 1.4, -9), (17.2, 1.8, 20), BELLY)
    for s, n in SIDES:   # the big swimming fins: three spars and the web between them
        f = t.bone(f"fin_{n}", [9.6 * s, 7, -4], rot=[0, -18 * s, -14 * s])
        for q in range(3):
            f.cube((xo(s, 9, 20 - q * 4), 6.6, -5 + q * 5), (20 - q * 4, 1.4, 1.6), HORN)
        f.cube((xo(s, 9, 17), 7, -4), (17, 0.6, 12), SAIL)
    head = t.bone("head", [0, 9, -10])
    k = head.bone("skull", [0, 9, -10])
    k.cube((-7, 4.4, -24), (14, 9, 15), HIDE, decals={"west": [eye(0.34, 0.34, 0.17, SEA, pupil="slit")], "east": [eye(0.66, 0.34, 0.17, SEA, pupil="slit")]})
    k.cube((-5, 5, -34), (10, 6, 11), HIDE)
    k.cube((-3.6, 5.4, -40), (7.2, 4, 7), HIDE)
    k.cube((-4.6, 4, -37), (9.2, 1.4, 20), TEETH)
    for s, n in SIDES:
        k.cube((4.6 * s - 1.4, 12.6, -23), (2.8, 1.8, 11), HORN)   # brows
        h = k.bone(f"horn_{n}", [5 * s, 12, -12], rot=[-8, 16 * s, 0])   # swept straight back
        h.cube((5 * s - 1.3, 11, -13), (2.6, 2.6, 13), HORN)
        g = k.bone(f"gill_{n}", [7 * s, 8, -11], rot=[0, -34 * s, 0])
        g.cube((xo(s, 6.6, 10), 3.6, -11), (10, 8, 0.8), SAIL)
        b = k.bone(f"barbel_{n}", [3 * s, 5, -37], rot=[20, 24 * s, 0])
        b.cube((3 * s - 0.5, 4.4, -36), (1, 1, 17), SAIL)
    jaw = k.bone("jaw", [0, 5, -12], rot=[-7, 0, 0])
    jaw.cube((-5.6, 1.2, -36), (11.2, 3, 24), BELLY)
    jaw.cube((-4.4, 4, -35.4), (8.8, 1.2, 18), TEETH_UP)
    pts = [(0, 10, 11), (0, 10, 30), (0, 10, 49), (0, 10, 68), (0, 10, 87), (0, 10, 105), (0, 10, 122), (0, 10, 138), (0, 10, 152)]
    dims = [(20, 14), (19, 13.6), (18, 13), (16, 12), (13.6, 10.6), (11, 9), (8, 7.4), (5.4, 5.4)]
    ch = chain(t, "seg", pts, dims, HIDE)
    for i, c in enumerate(ch):
        w, h = dims[i]
        z, ln = pts[i][2], pts[i + 1][2] - pts[i][2]
        c.cubes[0].decals = lights(3)
        c.cube((-w * 0.43, 10 - h / 2 - 1.4, z), (w * 0.86, 1.6, ln), BELLY)
        if i >= 2:   # (the riders sit on the first two)
            up = [0, 0, 7, 11, 12, 10, 8, 5][i]
            c.cube((-0.5, 10 + h / 2 - 0.4, z + 1), (1, up, ln - 3), SAIL, rot=[-10, 0, 0])
            c.cube((-0.9, 10 + h / 2 - 0.4, z), (1.8, up + 2, 1.8), HORN, rot=[-22, 0, 0])
        if i in (3, 5):
            for s, n in SIDES:
                f = c.bone(f"fin{i}_{n}", [w / 2 * s, 8, z + 4], rot=[0, -34 * s, -16 * s])
                f.cube((xo(s, w / 2 - 0.6, 11), 7.6, z + 1), (11, 0.7, 8), SAIL)
    for c, bend in zip(ch, (0, -7, -9, 8, 16, 6, -14, -16)):   # at rest it already lies in a wave
        c.rot = [bend, 0, 0]
    for sgn, n in ((1, "top"), (-1, "low")):   # a sickle fluke
        f = ch[-1].bone(f"fluke_{n}", [0, 10, 149], rot=[34 * sgn, 0, 0])
        f.cube((-0.5, 8, 148), (1, 4, 24), HORN)
        f.cube((-0.3, 10 if sgn > 0 else 1, 151), (0.6, 9, 17), SAIL)
    sway(m, "seg", 8, 3.0, 8, ph=0.13)
    sway(m, "seg", 8, 3.0, 3, start=2, ph=0.13, axis=0)
    for a in (m.anims["idle"], m.anims["walk"]):
        a.wave("skull", amp=(2, 4, 0), phase=0.2)
        a.wave("jaw", amp=(3, 0, 0), cycles=2)
        for s, n in SIDES:
            a.wave("fin_" + n, amp=(0, 0, 16 * s), cycles=1)
            a.wave("gill_" + n, amp=(0, 8 * s, 0), cycles=2)
            a.wave("barbel_" + n, amp=(10, 6, 0), cycles=1, phase=0.2 * s)
    at = m.anim("attack", 0.6, loop=False)
    at.rot("skull", {0: [0, 0, 0], 0.2: [20, 0, 0], 0.34: [-12, 0, 0], 0.6: [0, 0, 0]})
    at.rot("jaw", {0: [0, 0, 0], 0.2: [-42, 0, 0], 0.34: [6, 0, 0], 0.6: [0, 0, 0]})
    r = m.anim("ram", 1.5, loop=False)   # it draws back, folds its fins and goes
    r.pos("body", {0: [0, 0, 0], 0.6: [0, 0, 9], 0.8: [0, 0, -4], 1.5: [0, 0, 0]})
    for s, n in SIDES:
        r.rot("fin_" + n, {0: [0, 0, 0], 0.7: [0, -58 * s, 0], 1.3: [0, -58 * s, 0], 1.5: [0, 0, 0]})
    b = m.anim("beam", 3.5, loop=False)
    b.rot("jaw", {0: [0, 0, 0], 0.5: [-26, 0, 0], 2.8: [-34, 0, 0], 3.0: [-48, 0, 0], 3.5: [0, 0, 0]})
    b.rot("skull", {0: [0, 0, 0], 2.8: [8, 0, 0], 3.02: [-10, 0, 0], 3.5: [0, 0, 0]})
    for s, n in SIDES:
        b.rot("gill_" + n, {0: [0, 0, 0], 0.6: [0, 30 * s, 0], 3.0: [0, 34 * s, 0], 3.5: [0, 0, 0]})
    return m


ALL = [courtesan, pox_mother, gashadokuro, quake_catfish, falling_daruma, hollow_worm, sky_ray, roc, rainbow_serpent, cloth_wraith,
       pack_ox, hasshaku, tenome, kunekune, okiku, paper_lantern, gaki, nure_onna, salaryman, framebound_heir, quicksilver_alchemist, stormwake_leviathan]
ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/assets/jjk")

if __name__ == "__main__":
    for fn in ALL:
        m = reactions(fn())
        if sys.argv[1:] and m.name not in sys.argv[1:]:
            continue
        for a in ("idle", "walk", "attack", "hurt", "death"):
            assert a in m.anims, (m.name, a)
        names = {b.name for b in m.bones}
        assert "head" in names and len(names) == len(m.bones), m.name
        for a in m.anims.values():
            assert all(b in names for b, _ in a.ch), (m.name, a.name, [b for b, _ in a.ch if b not in names])
        m.write(ASSETS)
        extra = [a for n, a in m.anims.items() if n not in ("idle", "walk", "attack", "hurt", "death")]
        frames = [m.render(size=420), m.render(size=420, yaw=180, pitch=6), m.render(size=420, yaw=325)]
        if extra:
            frames.append(m.render(extra[0], extra[0].length * 0.5, size=420))
        row = Image.new("RGBA", (420 * len(frames), 440), (24, 22, 30, 255))
        for i, f in enumerate(frames):
            row.paste(f, (420 * i, 20))
        ImageDraw.Draw(row).text((6, 4), f"{m.name}  {m.atlas}  {', '.join(m.anims)}", fill=(230, 230, 230))
        row.save(f"/tmp/prev_{m.name}.png")
        print(m.name, m.atlas, len(m.bones), "bones", sum(len(b.cubes) for b in m.bones), "cubes")
