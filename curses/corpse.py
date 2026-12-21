"""Yaga's cursed corpse, the body the Cursed Corpse item wakes: a stuffed, stitched beast of mismatched cloth with button
eyes, a sewn-shut grin and stubby paws, a cursed core glowing through one torn seam. Original design. Faces -Z.
Same clip names as the battle puppet (idle, walk, attack, shoot, summon) so the puppet entity can wear it.
    python3 curses/corpse.py   -> assets + /tmp/prev_cursed_corpse_ally.png"""
import os
from curselib import *

ASSETS = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk")
FELT = Mat((196, 184, 160), (150, 138, 116), noise=0.07, patterns=[("fibers", {"amount": 0.35}), ("mottle", {"amount": 0.25})], edge=0.22)
FELT_DARK = FELT.variant(base=(150, 138, 116), alt=(112, 100, 84))
PATCH_PURPLE = Mat((112, 92, 128), (78, 62, 92), noise=0.07, patterns=[("fibers", {"amount": 0.3}), ("lattice", {"period": 4, "bar": 1})], edge=0.25)
PATCH_GREY = Mat((120, 124, 130), (86, 90, 96), noise=0.07, patterns=[("fibers", {"amount": 0.3})], edge=0.25)
STITCH = Mat((44, 28, 34), (24, 14, 20), noise=0.02, edge=0.0, grad=0)
BUTTON = Mat((24, 20, 26), (70, 64, 76), noise=0.02, edge=0.35, grad=0.3)
CORE = Mat((70, 140, 255), (170, 225, 255), noise=0.1, patterns=[("cracks", {"count": 3, "color": (150, 215, 255), "core": (235, 250, 255)})], edge=0, grad=0)
PAD = Mat((120, 96, 86), (88, 66, 60), noise=0.05, edge=0.2)


def stitches_v(b, x, y0, y1, z, n):
    for i in range(n):
        y = y0 + (y1 - y0) * (i + 0.5) / n
        b.cube((x - 0.6, y, z - 0.15), (1.2, 0.3, 0.3), STITCH)


def corpse_ally():
    m = Model("cursed_corpse_ally", 81)
    body = m.bone("body", None, [0, 8, 0])
    for s, n in ((1, "l"), (-1, "r")):   # short, stuffed legs with round pads
        lg = body.bone("leg_" + n, [2.6 * s, 7, 0])
        lg.cube((2.6 * s - 2, 0.6, -2), (4, 6.8, 4), FELT if s > 0 else PATCH_GREY)
        lg.cube((2.6 * s - 2.2, 0, -2.6), (4.4, 1.4, 4.6), FELT_DARK)
        lg.cube((2.6 * s - 1.2, 0.2, -2.7), (2.4, 1.0, 0.2), PAD)
    torso = body.bone("torso", [0, 7, 0])
    torso.cube((-5, 7, -3.4), (10, 10, 6.8), FELT, decals={"south": [("line", [(0.5, 0.05), (0.5, 0.95)], (44, 28, 34), 1)]})   # round belly
    torso.cube((-5.6, 9, -3.0), (11.2, 6, 6.0), FELT)
    torso.cube((1.2, 10, -3.5), (3.2, 4, 0.2), PATCH_PURPLE)              # a patch sewn over the chest
    torso.cube((-3.4, 11.5, -3.6), (2.2, 2.2, 0.3), CORE)                  # the core showing through a torn seam
    stitches_v(torso, -2.3, 9.5, 15.5, -3.55, 5)
    for s, n in ((1, "l"), (-1, "r")):
        ar = torso.bone("arm_" + n, [5.6 * s, 15.5, 0])
        x0 = 5.4 if s > 0 else -8.6
        ar.cube((x0, 9, -1.6), (3.2, 7, 3.2), FELT if s < 0 else PATCH_PURPLE)
        fo = ar.bone("fore_" + n, [7 * s, 9.5, 0])
        fo.cube((x0 - 0.2, 6.2, -1.9), (3.6, 3.4, 3.8), FELT_DARK)         # a stubby paw
        for k in range(3):
            fo.cube((x0 + 0.2 + k * 1.1, 5.8, -2.0), (0.6, 0.6, 0.6), PAD)
    head = torso.bone("head", [0, 17, 0])
    head.cube((-4.6, 17, -4.2), (9.2, 8, 8.4), FELT, decals={"north": [
        ("line", [(0.25, 0.72), (0.75, 0.72)], (44, 28, 34), 1),       # the sewn-shut grin
        ("line", [(0.3, 0.66), (0.3, 0.78)], (44, 28, 34), 1), ("line", [(0.42, 0.66), (0.42, 0.78)], (44, 28, 34), 1),
        ("line", [(0.58, 0.66), (0.58, 0.78)], (44, 28, 34), 1), ("line", [(0.7, 0.66), (0.7, 0.78)], (44, 28, 34), 1)]})
    head.cube((-4.0, 17.4, -4.6), (8.0, 2.6, 0.4), FELT_DARK)               # a muzzle
    head.cube((-3.4, 21, -4.5), (2.0, 2.0, 0.3), BUTTON)                    # button eyes, one bigger than the other
    head.cube((1.0, 20.6, -4.5), (2.6, 2.6, 0.3), BUTTON)
    head.cube((-3.0, 21.4, -4.6), (0.6, 0.6, 0.1), STITCH)
    head.cube((1.6, 21.2, -4.6), (0.6, 0.6, 0.1), STITCH)
    head.cube((-4.4, 25, -2), (3, 3, 2.4), FELT_DARK, rot=[0, 0, 12], pivot=[-3, 25, 0])   # ears, one torn short
    head.cube((1.8, 25, -2), (2.6, 1.8, 2.4), PATCH_GREY, rot=[0, 0, -18], pivot=[3, 25, 0])
    stitches_v(head, 0, 17.5, 24.5, -4.35, 4)

    idle = m.anim("idle", 2.6)
    idle.wave("torso", "scale", amp=(0.03, 0.025, 0.03), offset=(1, 1, 1))
    idle.wave("head", amp=(4, 10, 8), phase=0.2)
    idle.wave("arm_l", amp=(6, 0, 4))
    idle.wave("arm_r", amp=(6, 0, -4), phase=0.5)
    walk = m.anim("walk", 0.9)   # a waddle: the whole body rolls side to side
    walk.wave("leg_l", amp=(32, 0, 0))
    walk.wave("leg_r", amp=(32, 0, 0), phase=0.5)
    walk.wave("torso", amp=(4, 0, 9))
    walk.wave("head", amp=(0, 0, -8), phase=0.1)
    walk.wave("arm_l", amp=(26, 0, 0), phase=0.5)
    walk.wave("arm_r", amp=(26, 0, 0))
    walk.wave("body", "position", amp=(0, 0.7, 0), cycles=2, shape="abs")
    a = m.anim("attack", 0.55, loop=False)   # a big two-pawed haymaker
    a.rot("arm_r", {0: [0, 0, 0], 0.18: [-150, -10, -30], 0.32: [-40, 30, 10], 0.55: [0, 0, 0]})
    a.rot("arm_l", {0: [0, 0, 0], 0.18: [-60, 0, 20], 0.32: [-110, -20, 0], 0.55: [0, 0, 0]})
    a.rot("torso", {0: [0, 0, 0], 0.18: [-8, -25, 0], 0.32: [14, 30, 0], 0.55: [0, 0, 0]})
    a.scale("torso", {0: [1, 1, 1], 0.3: [1.08, 0.92, 1.08], 0.55: [1, 1, 1]})
    s = m.anim("shoot", 0.6, loop=False)   # a belly-flop shove
    s.rot("torso", {0: [0, 0, 0], 0.2: [-15, 0, 0], 0.35: [30, 0, 0], 0.6: [0, 0, 0]})
    s.rot("arm_l", {0: [0, 0, 0], 0.35: [-80, 0, 0], 0.6: [0, 0, 0]})
    s.rot("arm_r", {0: [0, 0, 0], 0.35: [-80, 0, 0], 0.6: [0, 0, 0]})
    up = m.anim("summon", 1.0, loop=False)   # it sits up like a doll pulled on a string, then stands
    up.pos("body", {0: [0, -7, 0], 0.55: [0, -2, 0], 1.0: [0, 0, 0]})
    up.rot("torso", {0: [-60, 0, 0], 0.3: [-60, 0, 0], 0.55: [10, 0, 0], 1.0: [0, 0, 0]})
    up.rot("head", {0: [50, 0, 20], 0.55: [30, 0, 20], 0.7: [-10, 0, -10], 1.0: [0, 0, 0]})
    up.rot("arm_l", {0: [0, 0, 80], 0.55: [0, 0, 30], 1.0: [0, 0, 0]})
    up.rot("arm_r", {0: [0, 0, -80], 0.55: [0, 0, -30], 1.0: [0, 0, 0]})
    return m


if __name__ == "__main__":
    from PIL import Image
    m = corpse_ally()
    m.write(ASSETS)
    shots = [m.render(size=320), m.render(m.anims["walk"], 0.2, size=320, yaw=200), m.render(m.anims["attack"], 0.2, size=320), m.render(m.anims["summon"], 0.4, size=320)]
    s = Image.new("RGBA", (1280, 320), (30, 28, 38, 255))
    for i, x in enumerate(shots):
        s.paste(x, (320 * i, 0), x)
    s.save("/tmp/prev_cursed_corpse_ally.png")
    print("ok")
