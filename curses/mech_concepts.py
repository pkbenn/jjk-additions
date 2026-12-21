"""Three concept designs for the redesigned mech (half size, drawn 2x in game; the pilot sits at about y=41).
Run: python3 mech_concepts.py  -> /tmp/mech_concepts.png. Faces -Z."""
import math
from curselib import *
from puppets import LACQUER, LACQUER_DARK, IRON, BRASS, JOINT, CORE, glow_strip
from PIL import Image, ImageDraw

GLOW = (110, 190, 255)
# --- extra palette
RED_LACQUER = Mat((120, 28, 30), (70, 14, 18), noise=0.06, patterns=[("bands", {"period": 5, "dark": 0.82})], edge=0.2)
BLACK_LACQUER = Mat((30, 28, 34), (14, 12, 16), noise=0.05, patterns=[("bands", {"period": 4, "dark": 0.8})], edge=0.25)
CORD = Mat((170, 30, 36), (110, 16, 22), noise=0.06, patterns=[("lattice", {"period": 3, "bar": 1})], edge=0.1)
GOLD = Mat((226, 184, 72), (164, 122, 40), noise=0.06, edge=0.2)
STRING = Mat((150, 210, 255), (230, 250, 255), noise=0.05, edge=0, grad=0)
WHITE_PANEL = Mat((214, 218, 224), (170, 176, 186), noise=0.04, patterns=[("bands", {"period": 8, "dark": 0.88})], edge=0.3)
NAVY = Mat((36, 44, 66), (20, 24, 38), noise=0.05, patterns=[("bands", {"period": 3, "dark": 0.8})], edge=0.2)
STRIPE = Mat((190, 40, 44), (140, 24, 28), noise=0.04, edge=0.1)
DARK_FRAME = Mat((30, 32, 38), (18, 18, 22), noise=0.05, patterns=[("bands", {"period": 2, "dark": 0.75})], edge=0.12)


def seg(bone, P, Q, w, d, mat):
    """A cube running from point P down to point Q (in the y-z plane): angled limb segments."""
    dy, dz = Q[1] - P[1], Q[2] - P[2]
    L = math.hypot(dy, dz)
    ang = -math.degrees(math.atan2(dz, -dy))
    bone.cube((P[0] - w / 2, P[1] - L, P[2] - d / 2), (w, L, d), mat, rot=[ang, 0, 0], pivot=list(P))


def strip(face="north"):
    return glow_strip(face, 0, 0, 1, 1)


# ===================================================================== A: puppet colossus
def puppet_colossus():
    m = Model("concept_puppet", 211)
    root = m.bone("root", None, [0, 0, 0])
    hips = root.bone("hips", [0, 22, 0])
    hips.box((0, 20, 0.5), (12, 5, 8), JOINT)
    for k, x in enumerate((-4.5, -1.5, 1.5, 4.5)):   # a skirt of hanging lacquer plates
        hips.cube((x - 1.4, 14, -4.2), (2.8, 7, 0.8), RED_LACQUER if k % 2 else LACQUER, rot=[10, 0, 0], pivot=[x, 21, -4])
        hips.cube((x - 1.4, 14, 4.2), (2.8, 7, 0.8), LACQUER_DARK, rot=[-10, 0, 0], pivot=[x, 21, 4])
    for side in (-1, 1):
        hips.cube((side * 6.5 - 0.4, 14, -3), (0.8, 7, 6), LACQUER, rot=[0, 0, side * 10], pivot=[side * 6.5, 21, 0])
        # legs: ball-jointed, lacquered thighs, iron shins, broad flat feet
        th = hips.bone(f"thigh_{'l' if side > 0 else 'r'}", [side * 4, 20, 0.5])
        th.box((side * 4, 19, 0.5), (4, 3, 4), IRON)   # hip ball
        th.box((side * 4, 11.5, 0.5), (4.2, 8, 4.6), LACQUER)
        th.box((side * 4, 14, -1.9), (3.4, 4, 0.6), BRASS)
        sh = th.bone(f"shin_{'l' if side > 0 else 'r'}", [side * 4, 11, 0.5])
        sh.box((side * 4, 9.5, 0.5), (4.6, 3.2, 4.6), IRON)   # knee ball
        sh.box((side * 4, 3, 0.5), (4.4, 7, 5.0), LACQUER_DARK)
        sh.box((side * 4, 4, -2.2), (3.6, 5, 0.8), RED_LACQUER)
        sh.box((side * 4, 0, -0.5), (6, 3, 9), LACQUER)   # foot
        sh.box((side * 4, 2.6, -0.5), (5, 0.6, 8), BRASS)
    torso = hips.bone("torso", [0, 25, 1])
    torso.box((0, 24.5, 1), (7, 3, 6), JOINT)   # the waist joint
    chest = torso.bone("chest", [0, 27, 1])
    chest.box((0, 27, 1.5), (19, 14, 12), LACQUER, decals={"north": [("line", [(0.06, 0.92), (0.94, 0.92)], (200, 160, 76), 1)]})
    for k in range(3):   # brass hoops around the barrel chest
        chest.box((0, 29 + k * 4, 1.5), (19.6, 0.8, 12.6), BRASS)
    chest.box((0, 30, -4.9), (8, 8, 0.8), CORE, decals=strip())   # the round-ish core window, crossed by bars
    chest.box((0, 33.6, -5.6), (9, 0.8, 0.8), BRASS)
    chest.box((0, 30, -5.6), (0.8, 8, 0.8), BRASS)
    for side in (-1, 1):
        chest.box((side * 4.6, 30.5, -5.2), (1.2, 7, 1.0), LACQUER_DARK)
    # the cockpit: a lacquered palanquin seat with rails, a curved hood behind like a puppet's crest
    chest.box((0, 41, 6.4), (12, 6, 1.4), RED_LACQUER)
    for side in (-1, 1):
        chest.box((side * 6.2, 41, 1.5), (1.2, 2.6, 10), LACQUER_DARK)
    chest.box((0, 41, -3.6), (12, 1.6, 1.2), BRASS)
    hood = chest.bone("hood", [0, 47, 6.5])
    for k in range(5):
        hood.box((0, 46.5 + k * 1.2, 6.8 - k * 0.6), (12 - k * 1.6, 1.2, 1.2), LACQUER if k % 2 else RED_LACQUER)
    hood.box((0, 52.5, 4.4), (2, 3, 1), CORE, decals=strip())   # the crest lens
    # arms: long marionette arms with ball joints; a wooden fist with brass knuckles; an iron barrel
    for side, n in ((1, "l"), (-1, "r")):
        arm = chest.bone(f"arm_{n}", [side * 10.5, 38, 1.5])
        arm.box((side * 11.5, 35, 1.5), (5, 5, 5), IRON)   # shoulder ball
        arm.box((side * 12, 38.5, 1.5), (7, 3, 8), RED_LACQUER)   # shoulder plate
        arm.box((side * 12, 27, 1.5), (3.6, 8, 3.6), LACQUER)
        arm.box((side * 12, 24.5, 1.5), (4.4, 3, 4.4), IRON)   # elbow ball
        if n == "r":
            arm.box((side * 12, 15, 1.5), (4.6, 9.5, 4.6), LACQUER_DARK)
            arm.box((side * 12, 8, 1), (7.5, 7, 7.5), LACQUER)
            for k in range(4):
                arm.box((side * 12 + (k - 1.5) * 1.7, 8.5, -3.1), (1.4, 4.5, 0.8), BRASS)
        else:
            arm.box((side * 12, 15, 1.5), (5, 9.5, 5), IRON)
            arm.box((side * 12, 3.5, 1.5), (3.6, 11.5, 3.6), JOINT)
            for k in range(3):
                arm.box((side * 12, 5 + k * 3.4, 1.5), (4.4, 0.9, 4.4), BRASS)
            arm.box((side * 12, 2.8, 1.5), (2.4, 0.8, 2.4), CORE, decals=strip("down"))
        # the strings: threads of cursed energy rising from shoulder and wrist
        for (y0, z) in ((40, 1.5), (16, 1.5)):
            arm.cube((side * 12 - 0.15, y0, z - 0.15), (0.3, 62 - y0, 0.3), STRING, decals={f: [("rect", 0, 0, 1, 1, GLOW, {"glowing": True})] for f in ("north", "south", "east", "west")})
    return m


# ===================================================================== B: sleek war mech
def war_mech():
    m = Model("concept_war", 223)
    root = m.bone("root", None, [0, 0, 0])
    hips = root.bone("hips", [0, 24, 1])
    hips.box((0, 22, 1), (12, 4, 7), DARK_FRAME)
    for side in (-1, 1):
        n = 'l' if side > 0 else 'r'
        # reverse-jointed legs: thigh forward and down to the knee, shin back and down to the ankle, a long foot
        x = side * 5.5
        th = hips.bone(f"thigh_{n}", [x, 23, 1])
        th.box((x, 21, 1), (4.4, 4, 5), DARK_FRAME)
        seg(th, (x, 22, 1), (x, 13, -4), 4.4, 5.2, WHITE_PANEL)
        sh = th.bone(f"shin_{n}", [x, 13, -4])
        sh.box((x, 11.5, -4), (4.6, 3, 4.6), DARK_FRAME)   # knee
        seg(sh, (x, 13, -4), (x, 4, 4), 3.4, 3.8, DARK_FRAME)
        seg(sh, (x, 12, -2.4), (x, 6, 3), 2.0, 1.2, STRIPE)
        ft = sh.bone(f"ankle_{n}", [x, 4, 4])
        ft.box((x, 2.5, 4), (3.4, 3, 3.4), WHITE_PANEL)
        seg(ft, (x, 4, 4), (x, 0.5, 1), 2.6, 2.6, DARK_FRAME)
        for k in (-1, 1):
            ft.cube((x + k * 1.3 - 0.8, 0, -6), (1.6, 1.6, 8), WHITE_PANEL)
        ft.cube((x - 0.8, 0, 3), (1.6, 1.4, 4), DARK_FRAME)
    torso = hips.bone("torso", [0, 26, 1], rot=[8, 0, 0])
    torso.box((0, 25.5, 1), (8, 3, 6), NAVY)
    chest = torso.bone("chest", [0, 28, 1])
    # an angular wedge chest: wide at the shoulders, tapering down, panels stepped like armour
    chest.box((0, 28, 1.5), (12, 4, 10), NAVY)
    chest.box((0, 32, 1.5), (17, 5, 12), WHITE_PANEL, decals={"north": [("rect", 0.0, 0.45, 1.0, 0.6, (190, 40, 44))]})
    chest.box((0, 37, 1.5), (20, 4, 13), WHITE_PANEL)
    chest.cube((-9, 30.5, -5.5), (18, 6, 1.5), WHITE_PANEL, rot=[-24, 0, 0], pivot=[0, 33, -5])
    for side in (-1, 1):   # twin intake lights
        chest.box((side * 3.4, 33.5, -6.4), (3.6, 1.0, 0.8), CORE, decals=strip())
    chest.box((0, 29, -4.4), (5, 3, 0.8), CORE, decals=strip())
    # cockpit: a low armoured tub with an angled windscreen frame
    chest.box((0, 41, 6.8), (12, 4.5, 1.2), NAVY)
    for side in (-1, 1):
        chest.box((side * 6.3, 41, 1.5), (1, 2.4, 10.5), NAVY)
        chest.cube((side * 4.6 - 0.4, 41, -4.4), (0.8, 5.5, 0.8), DARK_FRAME, rot=[-40, 0, side * -12], pivot=[side * 4.6, 41, -4])
    chest.box((0, 41, -4.6), (11, 1.4, 1.2), STRIPE)
    # back: two big thrusters, shoulder fins
    back = chest.bone("back", [0, 34, 8])
    for side in (-1, 1):
        back.box((side * 4.5, 27, 9.8), (4.6, 12, 4.6), DARK_FRAME)
        back.box((side * 4.5, 25.8, 9.8), (3.4, 1.2, 3.4), CORE, decals=strip("down"))
        back.cube((side * 7.5 - 0.5, 38, 4), (1, 7, 6), WHITE_PANEL, rot=[-25, 0, side * 15], pivot=[side * 7.5, 38, 7])
    for side, n in ((1, "l"), (-1, "r")):
        arm = chest.bone(f"arm_{n}", [side * 11, 38, 1.5])
        arm.box((side * 12.5, 35, 1.5), (6, 6.5, 7.5), WHITE_PANEL, decals={"north": [("rect", 0.1, 0.7, 0.9, 0.85, (190, 40, 44))]})
        arm.cube((side * 12.5 - 3, 40.5, -2), (6, 1.4, 7), DARK_FRAME, rot=[0, 0, side * -14], pivot=[side * 12.5, 40.5, 1.5])
        arm.box((side * 12.5, 26, 1.5), (3.4, 9, 3.4), DARK_FRAME)
        if n == "r":   # an armoured gauntlet
            arm.box((side * 12.5, 16, 1.5), (5.2, 10, 5.4), WHITE_PANEL)
            arm.box((side * 12.5, 10, 1.2), (6.4, 6, 6.4), NAVY)
            arm.box((side * 12.5, 11, -2.1), (5.6, 4, 0.8), STRIPE)
        else:   # a long rail cannon
            arm.box((side * 12.5, 17, 1.5), (5, 9, 5.4), WHITE_PANEL)
            for dx in (-1.1, 1.1):
                arm.box((side * 12.5 + dx, 2, 1.5), (1.4, 15, 1.4), DARK_FRAME)
            arm.box((side * 12.5, 2, 1.5), (0.8, 15, 0.8), CORE, decals={f: [("rect", 0, 0, 1, 1, GLOW, {"glowing": True})] for f in ("east", "west", "north", "south")})
    return m


# ===================================================================== C: samurai armour
def samurai():
    m = Model("concept_samurai", 239)
    root = m.bone("root", None, [0, 0, 0])
    hips = root.bone("hips", [0, 22, 0.5])
    hips.box((0, 20, 0.5), (13, 5, 9), DARK_FRAME)
    # the skirt (kusazuri): rows of lacquered lames laced with red cord, front, back and sides
    for k, (x, z, w, rx, rz) in enumerate([(-3.5, -4.8, 6.5, 12, 0), (3.5, -4.8, 6.5, 12, 0), (-3.5, 5.6, 6.5, -12, 0), (3.5, 5.6, 6.5, -12, 0),
                                           (-7.2, 0.5, 9, 0, -14), (7.2, 0.5, 9, 0, 14)]):
        size = (w, 8, 0.9) if abs(z) > 1 else (0.9, 8, w)
        for row in range(3):
            y = 13.5 + row * 2.6
            c = (x - size[0] / 2, y, z - size[2] / 2)
            hips.cube(c, (size[0], 2.4, size[2]), BLACK_LACQUER if row % 2 == 0 else BLACK_LACQUER, rot=[rx, 0, rz], pivot=[x, 21, z])
            hips.cube((c[0] - 0.05, y + 2.2, c[2] - 0.05), (size[0] + 0.1, 0.4, size[2] + 0.1), CORD, rot=[rx, 0, rz], pivot=[x, 21, z])
    for side in (-1, 1):
        n = 'l' if side > 0 else 'r'
        th = hips.bone(f"thigh_{n}", [side * 4.2, 20, 0.5])
        th.box((side * 4.2, 11, 0.5), (4.6, 9, 5), DARK_FRAME)
        th.box((side * 4.2, 11.5, -2.2), (5, 6, 0.8), BLACK_LACQUER)   # haidate
        sh = th.bone(f"shin_{n}", [side * 4.2, 11, 0.5])
        sh.box((side * 4.2, 3, 0.5), (4.6, 8.5, 5.2), BLACK_LACQUER, decals={"north": [("line", [(0.5, 0.05), (0.5, 0.95)], (200, 160, 70), 1)]})
        sh.box((side * 4.2, 9.5, -2.0), (4, 2.4, 1.2), GOLD)   # knee cap
        sh.box((side * 4.2, 0, -0.6), (5.6, 3, 8.5), DARK_FRAME)
        sh.box((side * 4.2, 3.0, -0.6), (5.8, 0.6, 8.7), CORD)
    torso = hips.bone("torso", [0, 25, 1])
    torso.box((0, 24.5, 1), (10, 3, 7), CORD)
    chest = torso.bone("chest", [0, 27, 1])
    # the do: a cuirass of horizontal lames, each laced with red cord, the core glowing through a gap
    for k in range(6):
        chest.box((0, 27 + k * 2.2, 1.5), (18 + k * 0.4, 2.0, 12 + k * 0.2), BLACK_LACQUER)
        chest.box((0, 27 + k * 2.2 + 1.8, 1.5), (18.2 + k * 0.4, 0.4, 12.2 + k * 0.2), CORD)
    chest.box((0, 30, -5.0), (4, 6, 0.8), CORE, decals=strip())
    chest.box((0, 36.5, -5.3), (12, 2.4, 0.8), GOLD)   # a gold mon plate
    chest.box((0, 37, -5.8), (2.4, 1.6, 0.6), RED_LACQUER)
    # cockpit, and behind the pilot a tall back-plate carrying the crested helmet's horns
    for side in (-1, 1):
        chest.box((side * 6.2, 40.4, 1.5), (1.2, 3, 10), BLACK_LACQUER)
    chest.box((0, 40.4, -3.8), (12.4, 2, 1.2), GOLD)
    crest = chest.bone("crest", [0, 44, 7])
    crest.box((0, 40, 7.2), (11, 9, 1.4), BLACK_LACQUER)
    crest.box((0, 49, 7.2), (7, 3, 1.4), BLACK_LACQUER)
    crest.box((0, 50, 6.2), (2.4, 2.4, 1), CORE, decals=strip())   # the crest jewel
    for side in (-1, 1):   # kuwagata: the two long gold horns sweeping up and out
        crest.cube((side * 2 - 0.6, 51, 6.6), (1.2, 12, 0.8), GOLD, rot=[0, 0, side * -28], pivot=[side * 1.5, 51, 7])
        crest.cube((side * 2 - 0.4, 60, 6.6), (0.8, 6, 0.8), GOLD, rot=[0, 0, side * -48], pivot=[side * 6.5, 61.5, 7])
    # shoulders: the great sode, stacked lames hanging from each shoulder; armoured sleeves
    for side, n in ((1, "l"), (-1, "r")):
        arm = chest.bone(f"arm_{n}", [side * 10, 38, 1.5])
        for k in range(4):
            arm.box((side * 13.2, 30 + k * 2.4, 1.5), (2.2, 2.2, 10 - k * 0.3), BLACK_LACQUER, decals={"east" if side > 0 else "west": [("line", [(0.02, 0.9), (0.98, 0.9)], (170, 30, 36), 1)]})
        arm.box((side * 12.6, 39.6, 1.5), (4, 1.2, 9), GOLD)
        arm.box((side * 11, 27, 1.5), (3.8, 9, 3.8), DARK_FRAME)
        if n == "r":   # the kote: an armoured gauntlet, plated knuckles
            arm.box((side * 11, 16, 1.5), (5, 10, 5.2), BLACK_LACQUER)
            arm.box((side * 11, 18, 1.5), (5.4, 0.6, 5.6), CORD)
            arm.box((side * 11, 9.5, 1.2), (6.4, 6.4, 6.4), DARK_FRAME)
            arm.box((side * 11, 10.5, -2.2), (5.4, 4, 0.8), GOLD)
        else:   # a long hand-cannon barrel, bound with cord
            arm.box((side * 11, 17, 1.5), (5, 9, 5.2), BLACK_LACQUER)
            arm.box((side * 11, 3, 1.5), (3.4, 14, 3.4), DARK_FRAME)
            for k in range(4):
                arm.box((side * 11, 5 + k * 3, 1.5), (3.8, 0.8, 3.8), CORD)
            arm.box((side * 11, 2.2, 1.5), (2.4, 0.8, 2.4), CORE, decals=strip("down"))
    return m


if __name__ == "__main__":
    concepts = [("A  Puppet colossus", puppet_colossus), ("B  Sleek war mech", war_mech), ("C  Samurai armour", samurai)]
    W, H = 360, 380
    sheet = Image.new("RGBA", (W * 3, (H + 30) * len(concepts)), (24, 22, 30, 255))
    d = ImageDraw.Draw(sheet)
    for i, (label, fn) in enumerate(concepts):
        m = fn()
        m.bake()
        for j, yaw in enumerate((145, 205, 325)):
            img = m.render(size=W, yaw=yaw, pitch=14)
            sheet.paste(img, (W * j, (H + 30) * i + 30))
        d.text((8, (H + 30) * i + 8), label, fill=(240, 240, 240))
    sheet.save("/tmp/mech_concepts.png")
    print("ok")
