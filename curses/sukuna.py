"""Ryomen Sukuna's own body: an original design for the mod. Tall, four-armed, an open black robe over pale hakama,
red-black markings across the skin, two pairs of red eyes, a bone half-mask, and a grin.
python3 curses/sukuna.py  -> writes the model, texture and animations, and /tmp/prev_sukuna.png"""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from curselib import *
from PIL import ImageDraw
import reactions

SKIN = Mat((214, 188, 172), (184, 150, 136), noise=0.05, patterns=[("mottle", {"cell": 6, "amount": 0.25})])
SKIN_BANDED = SKIN.variant(alt=(40, 14, 18), patterns=[("bands", {"period": 5, "width": 1, "dark": 0.35})])
HAKAMA = Mat((228, 224, 212), (192, 186, 172), noise=0.05, patterns=[("fibers", {"amount": 0.12}), ("hem", {"depth": 2})])
ROBE = Mat((30, 24, 30), (58, 34, 44), noise=0.08, patterns=[("fibers", {"amount": 0.15}), ("mottle", {"amount": 0.25})])
ROBE_HEM = ROBE.variant(patterns=[("fibers", {"amount": 0.15}), ("hem", {"depth": 3})])
OBI = Mat((18, 14, 18), (60, 14, 20), noise=0.05, patterns=[("bands", {"period": 4, "dark": 0.6})])
TIE = Mat((178, 20, 34), (110, 10, 20), noise=0.06, patterns=[("fibers", {"amount": 0.1})])
HAIR = Mat((86, 26, 30), (34, 10, 14), noise=0.1, patterns=[("fibers", {"amount": 0.3})], edge=0.1)
BONE_M = Mat((220, 210, 184), (178, 162, 130), noise=0.06, patterns=[("mottle", {"amount": 0.3})], edge=0.12)
SANDAL = Mat((28, 22, 22), (12, 10, 10), noise=0.05)
NAIL = Mat((30, 12, 16), (12, 4, 6), noise=0.05, edge=0.1)

INK = (34, 10, 14)
RED = (190, 24, 36)


def markings_chest():
    # original pattern: two chevron bands across the chest, a broken line down the middle, a band at the waist
    return [("line", [(0.08, 0.25), (0.5, 0.42), (0.92, 0.25)], INK, 2),
            ("line", [(0.12, 0.33), (0.5, 0.5), (0.88, 0.33)], RED, 1, {"glowing": True}),
            ("line", [(0.5, 0.58), (0.5, 0.7)], INK, 1),
            ("line", [(0.5, 0.76), (0.5, 0.86)], INK, 1),
            ("line", [(0.15, 0.92), (0.85, 0.92)], INK, 2)]


def face():
    return [("eye", 0.3, 0.42, 0.1, {"iris": (255, 30, 40), "sclera": (40, 12, 16), "pupil": "slit"}),
            ("eye", 0.7, 0.42, 0.1, {"iris": (255, 30, 40), "sclera": (40, 12, 16), "pupil": "slit"}),
            ("eye", 0.27, 0.27, 0.06, {"iris": (255, 60, 60), "sclera": None, "pupil": "dot"}),
            ("eye", 0.73, 0.27, 0.06, {"iris": (255, 60, 60), "sclera": None, "pupil": "dot"}),
            ("mouth", 0.5, 0.76, 0.56, 0.16, {"tooth": 2}),
            ("line", [(0.15, 0.55), (0.3, 0.6), (0.42, 0.56)], INK, 1),
            ("line", [(0.85, 0.55), (0.7, 0.6), (0.58, 0.56)], INK, 1),
            ("line", [(0.5, 0.12), (0.5, 0.2)], RED, 1, {"glowing": True})]


def sukuna():
    m = Model("sukuna", 1717)
    body = m.bone("body", None, [0, 22, 0])
    # ---- legs: loose hakama to the ankle, dark sandals
    for side, n in ((1, "l"), (-1, "r")):
        leg = body.bone(f"leg_{n}", [side * 3.4, 22, 0])
        leg.box((side * 3.4, 2, 0), (6, 20, 7), HAKAMA)
        leg.box((side * 3.4, 0, -0.6), (4, 2, 6), SANDAL)
    # ---- hips: the sash and its tie, and the robe's back skirt
    hips = body.bone("hips", [0, 22, 0])
    hips.box((0, 20.5, 0), (13.4, 3.4, 8.2), OBI)
    hips.box((4, 17, -4.3), (2.2, 6, 0.8), TIE)
    hips.box((5.4, 16, -4.3), (1.6, 6, 0.8), TIE)
    skirt = hips.bone("skirt", [0, 22, 3.6])
    skirt.cube((-6.8, 6, 3.4), (13.6, 16, 1.0), ROBE_HEM)
    # ---- torso: bare chest in the open robe
    torso = body.bone("torso", [0, 23, 0])
    torso.box((0, 23, 0), (11.4, 14, 6.4), SKIN, decals={"north": markings_chest()})
    torso.cube((-6.6, 23, 2.4), (13.2, 15, 1.2), ROBE)   # the robe across the back
    for side in (-1, 1):   # its sides, and the lapels falling open
        torso.cube((side * 6.3 - 0.7, 23, -3.4), (1.4, 15, 6.8), ROBE)
        torso.cube((side * 4.8 - 1.0, 23, -3.6), (2.0, 15, 0.6), ROBE_HEM)
    # ---- neck and head
    neck = torso.bone("neck", [0, 37, 0])
    neck.box((0, 37, 0), (4.4, 2.6, 4.4), SKIN)
    head = neck.bone("head", [0, 39.4, 0])
    head.box((0, 39.4, 0), (8.4, 9, 8), SKIN, decals={"north": face()})
    mask = head.bone("mask", [-2.6, 44, -4.2])   # bone over the left half of the face, a socket cut in it
    mask.cube((-4.6, 40.2, -4.6), (4.2, 8, 0.8), BONE_M,
              decals={"north": [("rect", 0.25, 0.3, 0.75, 0.5, (20, 6, 10)), ("glowspot", 0.5, 0.4, 0.12, (255, 40, 40)),
                                ("line", [(0.1, 0.75), (0.9, 0.7)], (120, 100, 80), 1)]})
    hair = head.bone("hair", [0, 48.4, 0])
    hair.box((0, 47.6, 0.4), (9, 2.2, 8.8), HAIR)
    import random
    rr = random.Random(5)
    for k in range(9):   # spikes swept back and up
        x = -3.6 + k * 0.9
        h = 3 + rr.random() * 2.5
        hair.cube((x - 0.7, 49, -1 + rr.random() * 3), (1.4, h, 1.4), HAIR, rot=[-25 - rr.random() * 20, 0, (x / 4) * 18], pivot=[x, 49, 1])
    # ---- four arms: the upper pair from the shoulders, a second, smaller pair below them
    for side, n in ((1, "l"), (-1, "r")):
        for tier, (sy, sx, w, ul, fl, hand) in (("u", (36, 7.6, 3.8, 12, 11, 3.8)), ("d", (30, 6.8, 3.2, 10, 9.5, 3.2))):
            name = f"arm_{tier}{n}"
            sh = torso.bone(name, [side * sx, sy, 0], rot=[0, 0, side * (6 if tier == "u" else 14)])
            sh.box((side * (sx + w / 2), sy - ul, 0), (w, ul, w), SKIN if tier == "u" else SKIN_BANDED)
            if tier == "u":
                sh.box((side * (sx + w / 2), sy - 7, 0), (w + 1.8, 7.5, w + 1.8), ROBE_HEM)   # the sleeve
            fore = sh.bone(f"fore_{tier}{n}", [side * (sx + w / 2), sy - ul, 0])
            fore.box((side * (sx + w / 2), sy - ul - fl, 0), (w * 0.9, fl, w * 0.9), SKIN_BANDED)
            hnd = fore.bone(f"hand_{tier}{n}", [side * (sx + w / 2), sy - ul - fl, 0])
            hx = side * (sx + w / 2)
            hnd.box((hx, sy - ul - fl - hand, -0.3), (hand, hand, hand * 0.8), SKIN)
            for f in range(4):   # black-nailed fingers
                fx = hx + (f - 1.5) * hand * 0.24
                hnd.cube((fx - 0.35, sy - ul - fl - hand - 2.6, -0.9), (0.7, 2.8, 0.7), NAIL)

    # ================================================================ animations
    idle = m.anim("idle", 3.0)
    idle.wave("body", "position", amp=(0, 0.6, 0), cycles=1)
    idle.wave("torso", amp=(2, 3, 0), cycles=1, phase=0.3)
    idle.rot("arm_dl", {0: [-45, -45, -45], 3: [-45, -45, -45]})   # the lower pair folded across the waist
    idle.rot("arm_dr", {0: [-45, 45, 45], 3: [-45, 45, 45]})
    idle.rot("fore_dl", {0: [90, -45, 0], 3: [90, -45, 0]})
    idle.rot("fore_dr", {0: [90, 45, 0], 3: [90, 45, 0]})
    idle.wave("arm_ul", amp=(4, 0, 3), cycles=1)
    idle.wave("arm_ur", amp=(4, 0, -3), cycles=1, phase=0.5)
    idle.rot("head", {0: [0, 0, 0], 1.2: [4, -10, 4], 2.2: [4, -10, 4], 3: [0, 0, 0]})
    idle.wave("skirt", amp=(3, 0, 0), cycles=1, offset=(4, 0, 0))

    walk = m.anim("walk", 1.2)
    walk.wave("body", "position", amp=(0, 0.6, 0), cycles=2)
    walk.wave("leg_l", amp=(28, 0, 0), cycles=1)
    walk.wave("leg_r", amp=(28, 0, 0), cycles=1, phase=0.5)
    walk.wave("arm_ul", amp=(22, 0, 0), cycles=1, phase=0.5, offset=(0, 0, 6))
    walk.wave("arm_ur", amp=(22, 0, 0), cycles=1, offset=(0, 0, -6))
    walk.rot("arm_dl", {0: [-45, -45, -45], 1.2: [-45, -45, -45]})
    walk.rot("arm_dr", {0: [-45, 45, 45], 1.2: [-45, 45, 45]})
    walk.rot("fore_dl", {0: [90, -45, 0], 1.2: [90, -45, 0]})
    walk.rot("fore_dr", {0: [90, 45, 0], 1.2: [90, 45, 0]})
    walk.wave("torso", amp=(0, 6, 0), cycles=1, offset=(6, 0, 0))
    walk.wave("skirt", amp=(10, 0, 0), cycles=2, offset=(12, 0, 0))

    a = m.anim("attack", 0.6, loop=False)   # a raking claw with the upper right hand
    a.rot("arm_ur", {0: [0, 0, 0], 0.18: [-150, -10, -40], 0.32: [-40, 30, 20], 0.6: [0, 0, 0]})
    a.rot("fore_ur", {0: [0, 0, 0], 0.18: [-30, 0, 0], 0.32: [0, 0, 0], 0.6: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.18: [-6, -25, 0], 0.32: [10, 30, 0], 0.6: [0, 0, 0]})

    d = m.anim("dismantle", 0.6, loop=False)   # two fingers flicked out: the cut flies
    d.rot("arm_ur", {0: [0, 0, 0], 0.15: [-100, -20, -10], 0.24: [-92, 25, 0], 0.6: [0, 0, 0]})
    d.rot("fore_ur", {0: [0, 0, 0], 0.15: [-20, 0, 0], 0.24: [0, 0, 0], 0.6: [0, 0, 0]})
    d.rot("hand_ur", {0: [0, 0, 0], 0.15: [30, 0, 40], 0.24: [-10, 0, -50], 0.6: [0, 0, 0]})
    d.rot("torso", {0: [0, 0, 0], 0.15: [0, -14, 0], 0.24: [0, 16, 0], 0.6: [0, 0, 0]})
    d.rot("head", {0: [0, 0, 0], 0.2: [-6, 10, 0], 0.6: [0, 0, 0]})

    c = m.anim("cleave", 0.7, loop=False)   # both upper hands slash across, one after the other
    c.rot("arm_ur", {0: [0, 0, 0], 0.15: [-160, 0, -30], 0.3: [-30, 40, 30], 0.7: [0, 0, 0]})
    c.rot("arm_ul", {0: [0, 0, 0], 0.22: [-160, 0, 30], 0.38: [-30, -40, -30], 0.7: [0, 0, 0]})
    c.rot("torso", {0: [0, 0, 0], 0.15: [-8, -20, 0], 0.3: [12, 20, 0], 0.38: [12, -15, 0], 0.7: [0, 0, 0]})
    for n in ("dl", "dr"):
        s = 1 if n == "dl" else -1
        c.rot(f"arm_{n}", {0: [-45, -45 * s, -45 * s], 0.7: [-45, -45 * s, -45 * s]})
        c.rot(f"fore_{n}", {0: [90, -45 * s, 0], 0.7: [90, -45 * s, 0]})

    f = m.anim("fuga", 1.6, loop=False)   # the flame bow: drawn with the upper pair, the lower pair feeding it fire
    f.rot("arm_ul", {0: [0, 0, 0], 0.4: [-90, -10, 0], 1.5: [-90, -10, 0], 1.6: [-90, 0, 0]})
    f.rot("arm_ur", {0: [0, 0, 0], 0.4: [-90, 30, 0], 1.45: [-88, 55, 0], 1.52: [-80, -10, 0], 1.6: [-40, 0, 0]})
    f.rot("fore_ur", {0: [0, 0, 0], 0.4: [-60, 0, 0], 1.45: [-110, 0, 0], 1.52: [0, 0, 0], 1.6: [0, 0, 0]})
    f.rot("arm_dl", {0: [-45, -45, -45], 0.4: [-70, 0, -20], 1.5: [-70, 0, -20], 1.6: [-45, -45, -45]})
    f.rot("arm_dr", {0: [-45, 45, 45], 0.4: [-70, 0, 20], 1.5: [-70, 0, 20], 1.6: [-45, 45, 45]})
    f.rot("torso", {0: [0, 0, 0], 0.4: [0, 30, 0], 1.5: [-4, 38, 0], 1.6: [6, 0, 0]})
    f.rot("head", {0: [0, 0, 0], 0.4: [0, -28, 0], 1.5: [0, -34, 0], 1.6: [0, 0, 0]})

    sh = m.anim("shrine", 2.0, loop=False)   # all four hands brought together in the sign
    sh.rot("arm_ul", {0: [0, 0, 0], 0.4: [-70, -40, -20], 1.8: [-70, -40, -20], 2.0: [-20, 0, 60]})
    sh.rot("arm_ur", {0: [0, 0, 0], 0.4: [-70, 40, 20], 1.8: [-70, 40, 20], 2.0: [-20, 0, -60]})
    sh.rot("fore_ul", {0: [0, 0, 0], 0.4: [-50, 0, 0], 1.8: [-50, 0, 0], 2.0: [0, 0, 0]})
    sh.rot("fore_ur", {0: [0, 0, 0], 0.4: [-50, 0, 0], 1.8: [-50, 0, 0], 2.0: [0, 0, 0]})
    sh.rot("arm_dl", {0: [-45, -45, -45], 0.4: [-55, -30, -10], 1.8: [-55, -30, -10], 2.0: [-10, 0, 70]})
    sh.rot("arm_dr", {0: [-45, 45, 45], 0.4: [-55, 30, 10], 1.8: [-55, 30, 10], 2.0: [-10, 0, -70]})
    sh.rot("fore_dl", {0: [90, -45, 0], 0.4: [-40, 0, 0], 1.8: [-40, 0, 0], 2.0: [0, 0, 0]})
    sh.rot("fore_dr", {0: [90, 45, 0], 0.4: [-40, 0, 0], 1.8: [-40, 0, 0], 2.0: [0, 0, 0]})
    sh.rot("head", {0: [0, 0, 0], 0.4: [16, 0, 0], 1.8: [16, 0, 0], 2.0: [-24, 0, 0]})
    sh.rot("torso", {0: [0, 0, 0], 0.4: [8, 0, 0], 1.8: [8, 0, 0], 2.0: [-10, 0, 0]})

    e = m.anim("emerge", 3.0, loop=False)   # rising out of a crouch, then all four arms thrown wide, head back
    e.pos("body", {0: [0, -14, 0], 1.0: [0, -12, 0], 2.0: [0, 0, 0], 3.0: [0, 0, 0]})
    e.rot("torso", {0: [40, 0, 0], 1.0: [36, 0, 0], 2.0: [0, 0, 0], 2.4: [-16, 0, 0], 3.0: [0, 0, 0]})
    e.rot("head", {0: [30, 0, 0], 2.0: [0, 0, 0], 2.4: [-35, 0, 0], 3.0: [0, 0, 0]})
    for n, s in (("ul", 1), ("ur", -1), ("dl", 1), ("dr", -1)):
        e.rot(f"arm_{n}", {0: [-40, 0, -30 * s], 1.6: [-40, 0, -30 * s], 2.4: [-20, 0, (110 if n[0] == "u" else 80) * s], 3.0: [0, 0, 0] if n[0] == "u" else [-45, -45 * s, -45 * s]})
    e.rot("leg_l", {0: [-60, 0, 0], 2.0: [0, 0, 0]})
    e.rot("leg_r", {0: [-60, 0, 0], 2.0: [0, 0, 0]})
    # The clips above were written with "negative x swings a limb forward"; in this rig it's the other way round,
    # so flip every x rotation once here.
    for an in m.anims.values():
        for (bone, ch), frames in an.ch.items():
            if ch == "rotation":
                for t in frames:
                    frames[t] = [-frames[t][0], frames[t][1], frames[t][2]]
    return m


if __name__ == "__main__":
    ASSETS = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk")
    m = reactions.add(sukuna())
    m.write(ASSETS)
    frames = [m.render(size=320), m.render(m.anims["walk"], 0.3, size=320), m.render(m.anims["dismantle"], 0.24, size=320),
              m.render(m.anims["fuga"], 1.2, size=320), m.render(m.anims["shrine"], 1.0, size=320), m.render(m.anims["emerge"], 2.4, size=320),
              m.render(size=320, yaw=215)]
    row = Image.new("RGBA", (320 * len(frames), 340), (24, 22, 30, 255))
    for i, fr in enumerate(frames):
        row.paste(fr, (320 * i, 20))
    ImageDraw.Draw(row).text((6, 4), f"sukuna  atlas {m.atlas}  anims: {', '.join(m.anims)}", fill=(230, 230, 230))
    row.save("/tmp/prev_sukuna.png")
    print(m.atlas, len(m.bones), "bones", sum(len(b.cubes) for b in m.bones), "cubes")
