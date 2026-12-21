"""Puppet Manipulation: the battle puppet and the giant cursed mech. Original designs, same kit as the curses.
Run: python3 puppets.py  (writes assets and /tmp/prev_<name>.png sheets). Both face -Z."""
import os, math
from curselib import *
from PIL import ImageDraw

ASSETS = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk")

# ------------------------------------------------------------------ palette: lacquered wood, black iron, brass, cursed-energy blue
LACQUER = Mat((62, 36, 34), (34, 18, 20), noise=0.06, patterns=[("fibers", {"amount": 0.18}), ("bands", {"period": 7, "dark": 0.8})], edge=0.2)
LACQUER_DARK = LACQUER.variant(base=(40, 24, 24), alt=(22, 12, 14))
IRON = Mat((70, 72, 80), (40, 42, 50), noise=0.07, patterns=[("speckle", {"amount": 0.15}), ("mottle", {"amount": 0.2})], edge=0.25)
BRASS = Mat((190, 150, 70), (130, 96, 40), noise=0.08, patterns=[("bands", {"period": 3, "dark": 0.8})], edge=0.2)
JOINT = Mat((30, 30, 36), (16, 16, 20), noise=0.05, edge=0.1)
CORE = Mat((70, 140, 255), (160, 220, 255), noise=0.1, patterns=[("cracks", {"count": 3, "color": (140, 210, 255), "core": (230, 250, 255)})], edge=0, grad=0)
BLADE_STEEL = Mat((200, 206, 214), (140, 148, 160), noise=0.04, edge=0.15)
CLOTH = Mat((40, 44, 66), (24, 26, 40), noise=0.08, patterns=[("fibers", {"amount": 0.2}), ("hem", {"depth": 2})])
# the mech: gunmetal armour with panel lines, dark frame, brass trim
PLATE = Mat((92, 98, 108), (60, 64, 74), noise=0.05, patterns=[("bands", {"period": 6, "dark": 0.82}), ("speckle", {"amount": 0.08})], edge=0.28)
PLATE_DARK = PLATE.variant(base=(62, 66, 76), alt=(40, 42, 50))
PLATE_SCAR = PLATE.variant(patterns=[("bands", {"period": 6, "dark": 0.82}), ("cracks", {"count": 2, "color": (40, 40, 46), "core": (20, 20, 24)})])
FRAME = Mat((34, 34, 40), (20, 20, 26), noise=0.06, patterns=[("bands", {"period": 2, "dark": 0.75})], edge=0.12)
HOSE = Mat((28, 30, 44), (50, 54, 80), noise=0.06, patterns=[("bands", {"period": 2, "dark": 0.6})], edge=0.1)
GLOW = (110, 190, 255)


def lit(color=GLOW):
    return {"glowing": True}


def glow_strip(face, x0, y0, x1, y1, color=GLOW):
    return {face: [("rect", x0, y0, x1, y1, color, {"glowing": True})]}


# ================================================================== the battle puppet (about 1.6 blocks)
def battle_puppet():
    m = Model("battle_puppet", 131)
    body = m.bone("body", None, [0, 13, 0])
    # hips and a skirt of hanging plates
    body.box((0, 11, 0), (6, 3, 4), IRON)
    for k, x in enumerate((-2.6, 0, 2.6)):
        body.cube((x - 1.2, 8.5, -2.3), (2.4, 3, 0.6), LACQUER_DARK, rot=[8, 0, 0], pivot=[x, 11.5, -2.3])
        body.cube((x - 1.2, 8.5, 1.7), (2.4, 3, 0.6), LACQUER_DARK, rot=[-8, 0, 0], pivot=[x, 11.5, 2.3])
    torso = body.bone("torso", [0, 14, 0])
    torso.box((0, 14, 0), (5, 2, 3.4), JOINT)   # the waist joint
    chest = torso.bone("chest", [0, 16, 0])
    chest.box((0, 16, 0.3), (8, 7, 5), LACQUER, decals={"north": [("rect", 0.38, 0.25, 0.62, 0.75, (60, 30, 30)), ("line", [(0.1, 0.15), (0.9, 0.15)], (190, 150, 70), 1)]})
    chest.box((0, 18, -2.4), (3, 3, 0.6), CORE, decals=glow_strip("north", 0, 0, 1, 1))   # the core behind a grille
    for x in (-1, 0, 1):
        chest.cube((x - 0.15, 18, -2.8), (0.3, 3, 0.3), BRASS)
    chest.box((0, 22.6, 0.3), (9, 1, 5.4), BRASS)   # the collar ring
    chest.box((0, 16, 3.0), (5, 6, 1.2), IRON)   # a spine plate with the winding key
    chest.cube((-0.5, 18.5, 3.6), (1, 1, 2), BRASS)
    chest.cube((-2, 18.5, 5.2), (4, 1, 0.6), BRASS)
    # the head: a lacquered dome with one tall glowing lens and a brass crest
    neck = chest.bone("neck", [0, 23.5, 0])
    neck.box((0, 23.4, 0), (2, 1.4, 2), JOINT)
    head = neck.bone("head", [0, 24.5, 0])
    head.box((0, 24.6, 0), (5, 4.6, 4.6), LACQUER, decals={"north": [("rect", 0.4, 0.15, 0.6, 0.85, (20, 20, 26))]})
    head.box((0, 25.2, -2.4), (0.9, 3.2, 0.4), CORE, decals=glow_strip("north", 0, 0, 1, 1))
    head.box((0, 29.2, 0.5), (1, 1.6, 4), BRASS)
    for side in (-1, 1):
        head.cube((side * 2.5 - 0.3, 25, -1.6), (0.6, 2.6, 3.2), IRON)
    # arms: thin and jointed; the right ends in a blade, the left in a short barrel
    for side, n in ((1, "l"), (-1, "r")):
        sh = chest.bone(f"arm_{n}", [side * 4.6, 21.5, 0.3])
        sh.box((side * 5.0, 20.2, 0.3), (2.6, 2.6, 2.8), IRON)
        sh.box((side * 5.0, 16.0, 0.3), (1.4, 4.2, 1.4), LACQUER_DARK)
        fore = sh.bone(f"fore_{n}", [side * 5.0, 16.0, 0.3])
        fore.box((side * 5.0, 15.2, 0.3), (1.8, 1.0, 1.8), JOINT)
        fore.box((side * 5.0, 11.4, 0.3), (1.6, 4.0, 1.6), LACQUER)
        if n == "r":
            fore.cube((side * 5.0 - 0.25, 4.6, -0.6), (0.5, 7.0, 1.8), BLADE_STEEL)
            fore.box((side * 5.0, 11.0, 0.3), (2.4, 0.8, 2.4), BRASS)
        else:
            fore.box((side * 5.0, 8.6, 0.3), (2.0, 3.0, 2.0), IRON)
            fore.box((side * 5.0, 7.8, 0.3), (1.2, 0.8, 1.2), CORE, decals=glow_strip("down", 0, 0, 1, 1))
    # legs: jointed, iron shins, flat lacquered feet
    for side, n in ((1, "l"), (-1, "r")):
        leg = body.bone(f"leg_{n}", [side * 1.8, 11, 0])
        leg.box((side * 1.8, 6.2, 0), (1.6, 4.8, 1.6), LACQUER_DARK)
        shin = leg.bone(f"shin_{n}", [side * 1.8, 6.2, 0])
        shin.box((side * 1.8, 5.4, 0), (2.0, 1.2, 2.0), JOINT)
        shin.box((side * 1.8, 1.2, 0), (1.8, 4.4, 1.8), IRON)
        shin.box((side * 1.8, 0, -0.5), (2.4, 1.2, 3.6), LACQUER)

    idle = m.anim("idle", 2.4)
    idle.wave("torso", amp=(2, 0, 0), cycles=1)
    idle.wave("head", amp=(0, 14, 3), cycles=1, phase=0.3)
    idle.wave("arm_l", amp=(4, 0, 2), cycles=1)
    idle.wave("arm_r", amp=(4, 0, -2), cycles=1, phase=0.5)
    walk = m.anim("walk", 0.8)
    walk.wave("leg_l", amp=(30, 0, 0))
    walk.wave("leg_r", amp=(30, 0, 0), phase=0.5)
    walk.wave("shin_l", amp=(18, 0, 0), phase=0.25, offset=(18, 0, 0))
    walk.wave("shin_r", amp=(18, 0, 0), phase=0.75, offset=(18, 0, 0))
    walk.wave("arm_l", amp=(24, 0, 0), phase=0.5)
    walk.wave("arm_r", amp=(24, 0, 0))
    walk.wave("body", "position", amp=(0, 0.6, 0), cycles=2)
    walk.rot("torso", {0: [8, 0, 0], 0.8: [8, 0, 0]})
    a = m.anim("attack", 0.5, loop=False)   # a blade cut from the right
    a.rot("arm_r", {0: [0, 0, 0], 0.15: [-140, 20, -20], 0.3: [-30, -40, 20], 0.5: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.15: [0, -25, 0], 0.3: [10, 30, 0], 0.5: [0, 0, 0]})
    s = m.anim("shoot", 0.6, loop=False)   # level the barrel, fire, recoil
    s.rot("arm_l", {0: [0, 0, 0], 0.15: [-90, 0, 0], 0.3: [-80, 0, 0], 0.35: [-100, 0, 0], 0.6: [0, 0, 0]})
    s.rot("fore_l", {0: [0, 0, 0], 0.3: [0, 0, 0], 0.35: [-12, 0, 0], 0.6: [0, 0, 0]})
    up = m.anim("summon", 0.9, loop=False)   # it unfolds from a crouch
    up.pos("body", {0: [0, -6, 0], 0.5: [0, -1, 0], 0.9: [0, 0, 0]})
    up.rot("torso", {0: [70, 0, 0], 0.5: [20, 0, 0], 0.9: [0, 0, 0]})
    up.rot("head", {0: [40, 0, 0], 0.6: [40, 0, 0], 0.75: [-10, 0, 0], 0.9: [0, 0, 0]})
    up.rot("arm_l", {0: [30, 0, 60], 0.6: [0, 0, 10], 0.9: [0, 0, 0]})
    up.rot("arm_r", {0: [30, 0, -60], 0.6: [0, 0, -10], 0.9: [0, 0, 0]})
    return m


# ================================================================== the cursed mech: a sleek war mech (modelled at half size; drawn 2x: about 7 blocks)
WHITE_PANEL = Mat((214, 218, 224), (170, 176, 186), noise=0.04, patterns=[("bands", {"period": 8, "dark": 0.88})], edge=0.3)
WHITE_SCUFF = WHITE_PANEL.variant(patterns=[("bands", {"period": 8, "dark": 0.88}), ("speckle", {"amount": 0.12, "density": 0.12})])
NAVY = Mat((36, 44, 66), (20, 24, 38), noise=0.05, patterns=[("bands", {"period": 3, "dark": 0.8})], edge=0.2)
STRIPE = Mat((190, 40, 44), (140, 24, 28), noise=0.04, edge=0.1)
DARK = Mat((30, 32, 38), (18, 18, 22), noise=0.05, patterns=[("bands", {"period": 2, "dark": 0.75})], edge=0.12)
RAIL = Mat((150, 210, 255), (230, 250, 255), noise=0.05, edge=0, grad=0)
ALL_FACES = ("north", "south", "east", "west")


def seg(bone, P, Q, w, d, mat, **kw):
    """A cube running from point P down to point Q (in the y-z plane): angled limb segments."""
    dy, dz = Q[1] - P[1], Q[2] - P[2]
    L = math.hypot(dy, dz)
    ang = -math.degrees(math.atan2(dz, -dy))
    return bone.cube((P[0] - w / 2, P[1] - L, P[2] - d / 2), (w, L, d), mat, rot=[ang, 0, 0], pivot=list(P), **kw)


def cursed_mech():
    m = Model("cursed_mech", 223)
    root = m.bone("root", None, [0, 0, 0])
    hips = root.bone("hips", [0, 24, 1])
    hips.box((0, 21.5, 1), (12, 4.5, 7), DARK)
    hips.box((0, 22, -2.8), (6, 3.5, 0.8), NAVY)
    for side in (-1, 1):   # hip armour flaring out over the thighs
        hips.cube((side * 6.8 - 1, 17.5, -2.5), (2, 6, 7), WHITE_PANEL, rot=[0, 0, side * 14], pivot=[side * 6.8, 23.5, 1],
                  decals={"east" if side > 0 else "west": [("rect", 0.1, 0.12, 0.9, 0.22, (190, 40, 44))]})
    # legs: reverse-jointed. Thigh forward and down to the knee, shin back and down to the ankle, a long clawed foot
    for side in (-1, 1):
        n = "l" if side > 0 else "r"
        x = side * 5.5
        th = hips.bone(f"thigh_{n}", [x, 22.5, 1])
        th.box((x, 20.5, 1), (4.6, 4, 5), DARK)
        seg(th, (x, 22, 1), (x, 13, -4), 4.6, 5.4, WHITE_PANEL)
        seg(th, (x + side * 2.4, 20.5, -0.2), (x + side * 2.4, 14.5, -3.4), 0.6, 3.2, STRIPE)
        sh = th.bone(f"shin_{n}", [x, 13, -4])
        sh.box((x, 11.4, -4.2), (4.8, 3.2, 4.8), DARK, decals=glow_strip("north", 0.3, 0.4, 0.7, 0.6))   # the knee
        seg(sh, (x, 13, -4), (x, 4, 4), 3.6, 4.0, DARK)
        seg(sh, (x, 12, -2.6), (x, 6, 3.2), 2.6, 1.4, WHITE_SCUFF)   # shin guard
        seg(sh, (x, 11.6, 0.6), (x, 6.6, 5.4), 1.0, 1.0, RAIL, decals={f: [("rect", 0, 0, 1, 1, GLOW, {"glowing": True})] for f in ALL_FACES})   # a hydraulic line
        an = sh.bone(f"ankle_{n}", [x, 4, 4])
        an.box((x, 2.5, 4), (3.6, 3, 3.6), WHITE_PANEL)
        seg(an, (x, 4, 4), (x, 0.6, 1), 2.8, 2.8, DARK)
        for k in (-1, 1):   # two forward toes and a heel spur
            an.cube((x + k * 1.35 - 0.8, 0, -6.5), (1.6, 1.8, 8), WHITE_PANEL)
            an.cube((x + k * 1.35 - 0.6, 0, -7.4), (1.2, 1.2, 1), DARK)
        an.cube((x - 0.8, 0, 3), (1.6, 1.4, 4.2), DARK)
    # torso: a narrow navy waist with pistons, the chest a stepped wedge of white armour
    torso = hips.bone("torso", [0, 26, 1], rot=[8, 0, 0])
    torso.box((0, 24.8, 1), (8, 3.6, 6), NAVY)
    for side in (-1, 1):
        torso.box((side * 3, 25, -2.2), (0.8, 3.4, 0.8), RAIL, decals={f: [("rect", 0, 0, 1, 1, GLOW, {"glowing": True})] for f in ALL_FACES})
    chest = torso.bone("chest", [0, 28, 1])
    chest.box((0, 28, 1.5), (12, 4, 10), NAVY)
    chest.box((0, 32, 1.5), (17, 5, 12), WHITE_PANEL, decals={"north": [("rect", 0.0, 0.42, 1.0, 0.58, (190, 40, 44))]})
    chest.box((0, 37, 1.5), (20, 3.6, 13), WHITE_SCUFF)
    for side in (-1, 1):   # the armoured prow: two angled plates meeting in a ridge
        chest.cube((side * 3.5 - 3.5, 30, -6.2), (7, 7, 1.4), WHITE_PANEL, rot=[-22, side * -18, 0], pivot=[side * 0.5, 33, -5.2])
        chest.box((side * 3.6, 33.6, -7.0), (3.2, 0.9, 0.6), CORE, decals=glow_strip("north", 0, 0, 1, 1))   # intake lights
    chest.box((0, 29, -4.6), (5, 2.6, 0.8), CORE, decals=glow_strip("north", 0, 0, 1, 1))   # the core vent
    for side in (-1, 1):   # the visor under the cockpit lip: a V of light
        chest.cube((side * 2.6 - 2.4, 38.2, -5.3), (4.8, 1.0, 0.6), CORE, rot=[0, 0, side * 14], pivot=[0, 38.4, -5.0],
                   decals=glow_strip("north", 0, 0, 1, 1))
    # the cockpit: a low armoured tub, a windscreen frame of struts, the seat back
    chest.box((0, 40.6, 6.8), (12, 5, 1.2), NAVY)
    chest.box((0, 45.6, 6.8), (8, 1, 1.2), STRIPE)
    for side in (-1, 1):
        chest.box((side * 6.3, 40.6, 1.5), (1, 2.6, 10.5), NAVY)
        chest.cube((side * 4.8 - 0.4, 40.6, -4.4), (0.8, 6.0, 0.8), DARK, rot=[-38, 0, side * -14], pivot=[side * 4.8, 40.6, -4])
    chest.box((0, 40.6, -4.6), (11, 1.6, 1.2), STRIPE)
    chest.box((0, 40.6, 1.5), (10, 0.6, 9), DARK)   # the seat well
    # back: two big thrusters with glowing nozzles, swept fins, an antenna
    back = chest.bone("back", [0, 34, 8])
    for side in (-1, 1):
        back.box((side * 4.5, 27.5, 9.8), (4.6, 11.5, 4.6), DARK)
        back.box((side * 4.5, 35, 9.8), (5.2, 1.2, 5.2), WHITE_PANEL)
        back.cube((side * 7.8 - 0.5, 37, 3.5), (1, 8, 6.5), WHITE_PANEL, rot=[-26, 0, side * 16], pivot=[side * 7.8, 37, 7])
    thr = back.bone("thrusters", [0, 27, 9.8])
    for side in (-1, 1):
        thr.box((side * 4.5, 26.2, 9.8), (3.6, 1.3, 3.6), CORE, decals=glow_strip("down", 0, 0, 1, 1))
    back.cube((-6.3, 41, 7.4), (0.6, 9, 0.6), DARK, rot=[-12, 0, 0], pivot=[-6, 41, 7.6])
    back.box((-6.6, 49.4, 5.6), (1.2, 1.2, 1.2), STRIPE)
    # arms. Right: an armoured gauntlet with a piston fist. Left: a rail cannon
    for side, n in ((1, "l"), (-1, "r")):
        arm = chest.bone(f"arm_{n}", [side * 11, 38, 1.5])
        arm.box((side * 12.6, 34.5, 1.5), (6.2, 6.8, 7.8), WHITE_PANEL, decals={"north": [("rect", 0.08, 0.72, 0.92, 0.86, (190, 40, 44))]})
        arm.cube((side * 12.6 - 3.2, 41.0, -2.4), (6.4, 1.4, 7.8), DARK, rot=[0, 0, side * -14], pivot=[side * 12.6, 41, 1.5])
        arm.cube((side * 15.4 - 0.5, 36, -1), (1, 6, 5), WHITE_PANEL, rot=[0, 0, side * -22], pivot=[side * 15.4, 36, 1.5])   # a fin
        up = arm.bone(f"upper_{n}", [side * 12.6, 34.5, 1.5])
        up.box((side * 12.6, 27, 1.5), (3.6, 7.8, 3.6), DARK)
        up.box((side * 12.6, 29, 3.6), (1.2, 5, 1.2), RAIL, decals={f: [("rect", 0, 0, 1, 1, GLOW, {"glowing": True})] for f in ALL_FACES})
        fore = up.bone(f"fore_{n}", [side * 12.6, 27, 1.5])
        fore.box((side * 12.6, 24.6, 1.5), (4.4, 2.8, 4.4), NAVY)   # the elbow
        if n == "r":
            fore.box((side * 12.6, 15.5, 1.5), (5.4, 9.5, 5.6), WHITE_SCUFF, decals={"north": [("rect", 0.15, 0.12, 0.85, 0.22, (190, 40, 44))]})
            fore.box((side * 12.6, 17, 4.8), (1.6, 7, 1.2), DARK)   # the piston
            fist = fore.bone("fist_r", [side * 12.6, 15.5, 1.5])
            fist.box((side * 12.6, 9.4, 1.3), (6.6, 6.2, 6.6), NAVY)
            for k in range(3):   # knuckle plates
                fist.box((side * 12.6 + (k - 1) * 2.1, 10, -2.4), (1.8, 5, 1.0), WHITE_PANEL)
            fist.box((side * 12.6, 13.2, -2.2), (6, 0.8, 0.8), CORE, decals=glow_strip("north", 0, 0, 1, 1))
        else:
            fore.box((side * 12.6, 17, 1.5), (5.2, 7.6, 5.6), WHITE_PANEL)
            cannon = fore.bone("cannon", [side * 12.6, 17, 1.5])
            for dx in (-1.2, 1.2):
                cannon.box((side * 12.6 + dx, 2, 1.5), (1.4, 15.5, 1.6), DARK)
            cannon.box((side * 12.6, 2.4, 1.5), (0.8, 15, 0.8), RAIL, decals={f: [("rect", 0, 0, 1, 1, GLOW, {"glowing": True})] for f in ALL_FACES})
            for k in range(3):   # brackets holding the rails
                cannon.box((side * 12.6, 5 + k * 4, 1.5), (4.0, 1.0, 2.6), WHITE_PANEL)
            cannon.box((side * 12.6, 1.0, 1.5), (3.8, 1.2, 2.8), DARK)
            cannon.box((side * 12.6, 0.6, 1.5), (2.0, 0.6, 1.4), CORE, decals=glow_strip("down", 0, 0, 1, 1))

    idle = m.anim("idle", 3.0)
    idle.wave("torso", amp=(1.5, 0, 0), cycles=1, offset=(8, 0, 0))
    idle.wave("arm_l", amp=(2, 0, 1), cycles=1)
    idle.wave("arm_r", amp=(2, 0, -1), cycles=1, phase=0.5)
    idle.wave("hips", "position", amp=(0, 0.4, 0), cycles=1)
    idle.scale("thrusters", {0: [1, 1, 1], 0.75: [1.05, 1.2, 1.05], 1.5: [1, 1, 1], 2.25: [1.05, 1.2, 1.05], 3.0: [1, 1, 1]})
    walk = m.anim("walk", 1.1)
    walk.wave("thigh_l", amp=(22, 0, 0))
    walk.wave("thigh_r", amp=(22, 0, 0), phase=0.5)
    walk.wave("shin_l", amp=(16, 0, 0), phase=0.2)
    walk.wave("shin_r", amp=(16, 0, 0), phase=0.7)
    walk.wave("ankle_l", amp=(14, 0, 0), phase=0.45)
    walk.wave("ankle_r", amp=(14, 0, 0), phase=0.95)
    walk.wave("hips", "position", amp=(0, 1.0, 0), cycles=2)
    walk.wave("torso", amp=(2, 5, 2), cycles=1, offset=(10, 0, 0))
    walk.wave("arm_l", amp=(12, 0, 0), phase=0.5)
    walk.wave("arm_r", amp=(12, 0, 0))
    walk.scale("thrusters", {0: [1, 1.1, 1], 0.55: [1.08, 1.35, 1.08], 1.1: [1, 1.1, 1]})
    p = m.anim("punch", 0.9, loop=False)   # wind back, drive the fist forward on its piston, recover
    p.rot("arm_r", {0: [0, 0, 0], 0.3: [40, -20, 0], 0.45: [-85, 10, 0], 0.65: [-85, 10, 0], 0.9: [0, 0, 0]})
    p.rot("fore_r", {0: [0, 0, 0], 0.3: [-60, 0, 0], 0.45: [0, 0, 0], 0.9: [0, 0, 0]})
    p.pos("fist_r", {0: [0, 0, 0], 0.45: [0, 0, 0], 0.5: [0, -5, 0], 0.65: [0, -5, 0], 0.8: [0, 0, 0]})
    p.rot("torso", {0: [8, 0, 0], 0.3: [6, 25, 0], 0.45: [16, -20, 0], 0.65: [16, -20, 0], 0.9: [8, 0, 0]})
    c = m.anim("cannon", 1.8, loop=False)   # raise the rail cannon, charge, fire, recoil
    c.rot("arm_l", {0: [0, 0, 0], 0.4: [-88, 0, 0], 1.35: [-88, 0, 0], 1.45: [-105, 0, 0], 1.8: [0, 0, 0]})
    c.scale("cannon", {0: [1, 1, 1], 0.5: [1, 1, 1], 1.3: [1.15, 1, 1.15], 1.4: [0.9, 1.1, 0.9], 1.6: [1, 1, 1]})
    c.rot("torso", {0: [8, 0, 0], 0.4: [8, 10, 0], 1.35: [8, 10, 0], 1.45: [0, 14, 0], 1.8: [8, 0, 0]})
    c.scale("thrusters", {0: [1, 1, 1], 1.35: [1, 1, 1], 1.45: [1.2, 1.8, 1.2], 1.8: [1, 1, 1]})
    st = m.anim("stomp", 1.0, loop=False)   # rise on the thrusters, come down hard on both feet
    st.pos("hips", {0: [0, 0, 0], 0.4: [0, 4, 0], 0.55: [0, -1.5, 0], 0.7: [0, -1.5, 0], 1.0: [0, 0, 0]})
    st.rot("thigh_l", {0: [0, 0, 0], 0.4: [-25, 0, 0], 0.55: [10, 0, 0], 1.0: [0, 0, 0]})
    st.rot("thigh_r", {0: [0, 0, 0], 0.4: [-25, 0, 0], 0.55: [10, 0, 0], 1.0: [0, 0, 0]})
    st.rot("shin_l", {0: [0, 0, 0], 0.4: [30, 0, 0], 0.55: [-6, 0, 0], 1.0: [0, 0, 0]})
    st.rot("shin_r", {0: [0, 0, 0], 0.4: [30, 0, 0], 0.55: [-6, 0, 0], 1.0: [0, 0, 0]})
    st.rot("torso", {0: [8, 0, 0], 0.4: [0, 0, 0], 0.55: [18, 0, 0], 1.0: [8, 0, 0]})
    st.rot("arm_l", {0: [0, 0, 0], 0.4: [0, 0, 25], 0.55: [10, 0, -5], 1.0: [0, 0, 0]})
    st.rot("arm_r", {0: [0, 0, 0], 0.4: [0, 0, -25], 0.55: [10, 0, 5], 1.0: [0, 0, 0]})
    st.scale("thrusters", {0: [1, 1, 1], 0.1: [1.3, 2.2, 1.3], 0.4: [1.3, 2.2, 1.3], 0.5: [1, 1, 1]})
    up = m.anim("assemble", 2.0, loop=False)   # it unfolds from a crouch, plates settling, the lights coming on
    up.pos("hips", {0: [0, -10, 0], 1.2: [0, -3, 0], 1.6: [0, 0.5, 0], 2.0: [0, 0, 0]})
    up.rot("thigh_l", {0: [-60, 0, 0], 1.2: [-25, 0, 0], 2.0: [0, 0, 0]})
    up.rot("thigh_r", {0: [-60, 0, 0], 1.2: [-25, 0, 0], 2.0: [0, 0, 0]})
    up.rot("shin_l", {0: [70, 0, 0], 1.2: [35, 0, 0], 2.0: [0, 0, 0]})
    up.rot("shin_r", {0: [70, 0, 0], 1.2: [35, 0, 0], 2.0: [0, 0, 0]})
    up.rot("torso", {0: [50, 0, 0], 1.2: [30, 0, 0], 1.7: [0, 0, 0], 2.0: [8, 0, 0]})
    up.rot("arm_l", {0: [20, 0, 50], 1.3: [10, 0, 20], 2.0: [0, 0, 0]})
    up.rot("arm_r", {0: [20, 0, -50], 1.3: [10, 0, -20], 2.0: [0, 0, 0]})
    up.scale("thrusters", {0: [0, 0, 0], 1.4: [0, 0, 0], 1.6: [1.4, 2.0, 1.4], 2.0: [1, 1, 1]})
    dn = m.anim("shutdown", 1.5, loop=False)   # out of power: it folds down onto its knees
    dn.pos("hips", {0: [0, 0, 0], 1.0: [0, -7, 0], 1.5: [0, -7, 0]})
    dn.rot("thigh_l", {0: [0, 0, 0], 1.0: [-45, 0, 0], 1.5: [-45, 0, 0]})
    dn.rot("thigh_r", {0: [0, 0, 0], 1.0: [-45, 0, 0], 1.5: [-45, 0, 0]})
    dn.rot("shin_l", {0: [0, 0, 0], 1.0: [55, 0, 0], 1.5: [55, 0, 0]})
    dn.rot("shin_r", {0: [0, 0, 0], 1.0: [55, 0, 0], 1.5: [55, 0, 0]})
    dn.rot("torso", {0: [8, 0, 0], 1.0: [32, 0, 0], 1.5: [32, 0, 0]})
    dn.rot("arm_l", {0: [0, 0, 0], 1.0: [20, 0, 10], 1.5: [20, 0, 10]})
    dn.rot("arm_r", {0: [0, 0, 0], 1.0: [20, 0, -10], 1.5: [20, 0, -10]})
    dn.scale("thrusters", {0: [1, 1, 1], 0.5: [0, 0, 0], 1.5: [0, 0, 0]})
    return m


ALL = [battle_puppet, cursed_mech]

if __name__ == "__main__":
    for fn in ALL:
        m = fn()
        m.write(ASSETS)
        frames = [m.render(size=300)]
        names = ["rest"]
        for nm in ("walk", "attack", "shoot", "punch", "cannon", "stomp", "assemble", "shutdown", "summon"):
            a = m.anims.get(nm)
            if a:
                frames.append(m.render(a, a.length * 0.45, size=300))
                names.append(nm)
        frames.append(m.render(size=300, yaw=215))
        names.append("back")
        row = Image.new("RGBA", (300 * len(frames), 320), (24, 22, 30, 255))
        for i, f in enumerate(frames):
            row.paste(f, (300 * i, 20))
            ImageDraw.Draw(row).text((300 * i + 6, 300), names[i], fill=(200, 200, 210))
        ImageDraw.Draw(row).text((6, 4), f"{m.name}  atlas {m.atlas[0]}x{m.atlas[1]}", fill=(230, 230, 230))
        row.save(f"/tmp/prev_{m.name}.png")
        print(m.name, m.atlas, len(m.bones), "bones")
