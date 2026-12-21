"""Batch four item models (canon cursed objects). Same pipeline as tools.py.
    python3 curses/tools4.py        -> models/item + textures/item for the ten, and /tmp/tools4_*.png flat previews"""
import os
from tools import ItemModel, weapon_display, Mat, STEEL, DARK_STEEL, WRAP, WRAP_RED, GOLD, CLOTH
from tools import HELD

BLACK_LACQ = Mat((26, 24, 30), (50, 46, 56), noise=0.04, edge=0.15, grad=0.12)
GRIP_DIAMOND = Mat((26, 24, 30), (220, 214, 200), noise=0.04, patterns=[("lattice", {"period": 3, "bar": 1})], edge=0.1)
GRIP_BROWN = Mat((92, 60, 40), (150, 120, 80), noise=0.05, patterns=[("lattice", {"period": 3, "bar": 1})], edge=0.1)
HEAVY_STEEL = Mat((122, 124, 132), (70, 72, 82), noise=0.06, patterns=[("bands", {"period": 9, "dark": 0.88})], edge=0.25, grad=0.18)
EDGE = Mat((214, 218, 226), (170, 174, 186), noise=0.03, edge=0.1, grad=0.1)
DARK_GOLD = Mat((176, 134, 52), (120, 84, 30), noise=0.06, edge=0.2)
SILVER = Mat((222, 224, 232), (170, 172, 186), noise=0.03, edge=0.2, grad=0.2)
GEM = Mat((255, 150, 200), (210, 60, 140), noise=0.04, edge=0.0, grad=0.3, glow_color=(255, 120, 190))
BOW_WOOD = Mat((70, 40, 32), (46, 24, 20), noise=0.08, patterns=[("fibers", {"amount": 0.3})], edge=0.18)
BLOOD = Mat((150, 16, 24), (96, 8, 14), noise=0.08, patterns=[("bands", {"period": 2, "dark": 0.7})], edge=0.12)
STRING = Mat((200, 190, 170), (160, 150, 130), noise=0.02, edge=0.0)
GUNMETAL = Mat((58, 60, 68), (36, 38, 44), noise=0.05, edge=0.25, grad=0.15)
GUN_WOOD = Mat((96, 58, 36), (66, 38, 22), noise=0.07, patterns=[("fibers", {"amount": 0.3})], edge=0.15)
SHEATH_BLUE = Mat((44, 64, 110), (28, 40, 74), noise=0.05, edge=0.15)
BOX_WOOD = Mat((176, 120, 70), (130, 84, 46), noise=0.06, patterns=[("fibers", {"amount": 0.35})], edge=0.2)
BALL_WOOD = Mat((150, 90, 50), (110, 62, 32), noise=0.06, edge=0.25, grad=0.2)
WIRE = Mat((190, 192, 200), (140, 142, 152), noise=0.03, edge=0.15)
GLASS = Mat((168, 196, 186), (120, 150, 140), noise=0.03, edge=0.3, grad=0.3)
CORK = Mat((168, 130, 90), (130, 96, 60), noise=0.08, patterns=[("speckle", {})], edge=0.15)
WOMB = Mat((112, 40, 64), (60, 16, 34), noise=0.12, patterns=[("veins", {"count": 3, "color": (170, 70, 100)}), ("mottle", {})], edge=0.2)
WOMB_EYE = Mat((230, 220, 200), (190, 170, 150), noise=0.02, edge=0.1)
PLUSH = Mat((196, 186, 166), (150, 140, 120), noise=0.06, patterns=[("fibers", {"amount": 0.35}), ("mottle", {"amount": 0.2})], edge=0.15)
PLUSH_PATCH = Mat((110, 96, 120), (80, 68, 90), noise=0.06, patterns=[("fibers", {"amount": 0.3})], edge=0.15)
BUTTON = Mat((20, 18, 22), (60, 56, 64), noise=0.02, edge=0.3, grad=0.3)
STITCH = Mat((40, 24, 30), (20, 10, 16), noise=0.02, edge=0.0)
ORB = Mat((28, 18, 36), (60, 30, 80), noise=0.08, patterns=[("veins", {"count": 3, "color": (170, 90, 230), "glowing": True})], edge=0.25, grad=0.25)
ORB_CORE = Mat((110, 50, 160), (200, 140, 255), noise=0.05, edge=0.0, glow_color=(190, 120, 255))


def executioner_sword():
    """Higuruma's sword: a long, broad executioner's blade with a squared tip, a plain bar guard and a round pommel."""
    m = ItemModel("executioner_sword", 71, atlas=128)
    m.box((7.2, -4, 7.2), (8.8, -2.6, 8.8), DARK_GOLD)                     # pommel
    m.box((7.4, -2.6, 7.4), (8.6, 6, 8.6), WRAP)                           # long two-handed grip
    m.box((4.6, 6, 7.1), (11.4, 7.4, 8.9), DARK_STEEL)                     # bar guard
    m.box((4.2, 6.2, 7.3), (4.6, 7.2, 8.7), DARK_GOLD)
    m.box((11.4, 6.2, 7.3), (11.8, 7.2, 8.7), DARK_GOLD)
    m.box((5.6, 7.4, 7.7), (10.4, 26, 8.3), HEAVY_STEEL)                   # the broad blade
    m.box((5.2, 7.4, 7.75), (5.6, 26, 8.25), EDGE)                         # edges
    m.box((10.4, 7.4, 7.75), (10.8, 26, 8.25), EDGE)
    m.box((7.7, 8.5, 7.65), (8.3, 22, 8.35), DARK_STEEL)                   # fuller
    m.box((5.2, 26, 7.75), (10.8, 27, 8.25), EDGE)                         # squared tip
    m.box((7.2, 26.4, 7.7), (8.8, 27.2, 8.3), DARK_STEEL)                  # the notch in it
    m.display = weapon_display(31)
    return m


def rika_ring():
    """Yuta's engagement ring: a plain silver band with one small stone. Stands upright so it reads as a ring."""
    m = ItemModel("rika_ring", 72)
    m.box((6, 5, 7.4), (10, 5.8, 8.6), SILVER)                             # bottom of the band
    m.box((6.4, 10.2, 7.4), (9.6, 11, 8.6), SILVER)                        # top
    m.box((5.2, 5.8, 7.4), (6, 10.2, 8.6), SILVER)                         # sides
    m.box((10, 5.8, 7.4), (10.8, 10.2, 8.6), SILVER)
    m.box((6, 5.5, 7.4), (6.4, 6.2, 8.6), SILVER)                          # rounded corners
    m.box((9.6, 5.5, 7.4), (10, 6.2, 8.6), SILVER)
    m.box((6, 9.8, 7.4), (6.4, 10.5, 8.6), SILVER)
    m.box((9.6, 9.8, 7.4), (10, 10.5, 8.6), SILVER)
    m.box((7.3, 11, 7.3), (8.7, 11.6, 8.7), SILVER)                        # setting
    m.box((7.5, 11.6, 7.5), (8.5, 12.6, 8.5), GEM)                         # the stone
    m.display = dict(HELD, gui={"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.3, 1.3, 1.3]},
                     ground={"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
                     fixed={"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.2, 1.2, 1.2]},
                     thirdperson_righthand={"rotation": [0, 0, 0], "translation": [0, 1, 1], "scale": [0.45, 0.45, 0.45]},
                     thirdperson_lefthand={"rotation": [0, 0, 0], "translation": [0, 1, 1], "scale": [0.45, 0.45, 0.45]})
    return m


def kamo_bow():
    """Kamo's longbow: dark wood limbs bound in blood-red cord, a pale string."""
    m = ItemModel("kamo_bow", 73, atlas=128)
    m.box((7.3, 6, 7.3), (8.7, 10, 8.7), BLOOD)                            # grip
    m.box((7.5, 10, 7.5), (8.5, 15, 8.5), BOW_WOOD)                        # upper limb
    m.box((7.6, 14.5, 7.55), (8.4, 19.5, 8.45), BOW_WOOD, rot=("z", -22.5, (8, 14.5, 8)))
    m.box((7.5, 1, 7.5), (8.5, 6, 8.5), BOW_WOOD)                          # lower limb
    m.box((7.6, -3.5, 7.55), (8.4, 1.5, 8.45), BOW_WOOD, rot=("z", 22.5, (8, 1.5, 8)))
    m.box((7.4, 12, 7.4), (8.6, 12.8, 8.6), BLOOD)                         # cord bindings
    m.box((7.4, 3.2, 7.4), (8.6, 4.0, 8.6), BLOOD)
    m.box((9.75, -1.8, 7.9), (10.0, 17.8, 8.1), STRING)                    # the string
    m.display = {
        "thirdperson_righthand": {"rotation": [-80, 260, -40], "translation": [-1, -2, 2.5], "scale": [0.8, 0.8, 0.8]},
        "thirdperson_lefthand": {"rotation": [-80, -280, 40], "translation": [-1, -2, 2.5], "scale": [0.8, 0.8, 0.8]},
        "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.6, 0.6, 0.6]},
        "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.6, 0.6, 0.6]},
        "gui": {"rotation": [0, 0, -45], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"rotation": [0, 0, -45], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
    }
    return m


def mai_revolver():
    """Mai's revolver, its profile in the X-Y plane like the blades: barrel along +Y, the top of the gun toward +X,
    the grip angling down and back toward -X."""
    m = ItemModel("mai_revolver", 74)
    m.box((7.4, 7, 7.4), (8.6, 16, 8.6), GUNMETAL)                         # barrel
    m.box((8.6, 15.2, 7.6), (9.0, 15.9, 8.4), GUNMETAL)                    # front sight, on top
    m.box((6.6, 3.8, 6.9), (9.2, 7.2, 9.1), GUNMETAL, decals={"north": [("line", [(0.5, 0.1), (0.5, 0.9)], (30, 30, 36), 1)],
                                                              "south": [("line", [(0.5, 0.1), (0.5, 0.9)], (30, 30, 36), 1)]})   # cylinder
    m.box((7.0, 2.4, 7.2), (9.0, 3.8, 8.8), GUNMETAL)                      # frame
    m.box((8.8, 1.6, 7.6), (9.8, 2.8, 8.4), GUNMETAL)                      # hammer, top-back
    m.box((5.2, -2.4, 7.3), (7.0, 2.8, 8.7), GUN_WOOD, rot=("z", -22.5, (6.6, 2.8, 8)))   # grip, down and back
    m.box((5.6, 3.6, 7.6), (6.6, 5.4, 8.4), GUNMETAL)                      # trigger guard, underneath
    m.display = dict(weapon_display(19),
                     thirdperson_righthand={"rotation": [0, -90, 90], "translation": [0, 2.5, 1.5], "scale": [0.6, 0.6, 0.6]},
                     thirdperson_lefthand={"rotation": [0, 90, -90], "translation": [0, 2.5, 1.5], "scale": [0.6, 0.6, 0.6]},
                     firstperson_righthand={"rotation": [0, -90, 70], "translation": [1.13, 3.6, 1.13], "scale": [0.55, 0.55, 0.55]},
                     firstperson_lefthand={"rotation": [0, 90, -70], "translation": [1.13, 3.6, 1.13], "scale": [0.55, 0.55, 0.55]})
    return m


def miwa_katana():
    """Miwa's katana: black-and-white diamond-wrapped grip, a round guard, a plain bright blade."""
    m = ItemModel("miwa_katana", 75)
    m.box((7.35, -3, 7.35), (8.65, -2, 8.65), DARK_STEEL)
    m.box((7.4, -2, 7.4), (8.6, 6, 8.6), GRIP_DIAMOND)
    m.box((6.5, 6, 6.5), (9.5, 6.6, 9.5), DARK_STEEL)                      # round-ish guard
    m.box((6.8, 6, 6.2), (9.2, 6.6, 9.8), DARK_STEEL)
    m.box((7.45, 6.6, 7.8), (8.55, 7.4, 8.2), SILVER)                      # habaki
    m.box((7.5, 7.4, 7.85), (8.5, 22.5, 8.15), STEEL)
    m.box((7.6, 22.1, 7.88), (8.4, 25.2, 8.12), STEEL, rot=("z", -22.5, (8, 22.5, 8)))
    m.display = weapon_display(28)
    return m


def kusakabe_katana():
    """Kusakabe's katana: a brown-wrapped grip, a square dark-gold guard, a longer blade."""
    m = ItemModel("kusakabe_katana", 76)
    m.box((7.35, -4, 7.35), (8.65, -3, 8.65), DARK_GOLD)
    m.box((7.4, -3, 7.4), (8.6, 6, 8.6), GRIP_BROWN)
    m.box((6.4, 6, 6.4), (9.6, 6.7, 9.6), DARK_GOLD)                       # square guard
    m.box((7.45, 6.7, 7.8), (8.55, 7.5, 8.2), DARK_GOLD)
    m.box((7.5, 7.5, 7.85), (8.5, 24.5, 8.15), STEEL)
    m.box((7.85, 8, 7.8), (8.15, 23, 8.2), EDGE)                           # hamon line
    m.box((7.6, 24.1, 7.88), (8.4, 27.5, 8.12), STEEL, rot=("z", -22.5, (8, 24.5, 8)))
    m.display = weapon_display(31)
    return m


def vibraslap():
    """A vibraslap: a bent steel rod with a wooden ball at one end and a hollow wooden box at the other."""
    m = ItemModel("vibraslap", 77)
    m.box((6.0, 12, 6.5), (10.0, 16, 9.5), BOX_WOOD, decals={"north": [("rect", 0.3, 0.3, 0.4, 0.4, (40, 26, 18))]})   # the rattle box
    m.box((7.7, 4, 7.7), (8.3, 12, 8.3), WIRE)                             # rod
    m.box((7.7, 3.4, 7.7), (11.3, 4.0, 8.3), WIRE)                         # the bend
    m.box((10.7, 0.5, 7.7), (11.3, 3.4, 8.3), WIRE)
    m.box((9.8, -2, 6.8), (12.2, 0.6, 9.2), BALL_WOOD)                     # the ball
    m.box((7.5, 6, 7.5), (8.5, 9, 8.5), WRAP)                              # where it's held
    m.display = dict(HELD, gui={"rotation": [0, 0, -30], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]},
                     thirdperson_righthand={"rotation": [0, -90, 20], "translation": [0, 3, 1], "scale": [0.6, 0.6, 0.6]},
                     thirdperson_lefthand={"rotation": [0, 90, -20], "translation": [0, 3, 1], "scale": [0.6, 0.6, 0.6]},
                     fixed={"rotation": [0, 0, -30], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]})
    return m


def death_painting_womb():
    """A sealed specimen jar: glass posts and rims, a cork, and the dark, curled womb inside."""
    m = ItemModel("death_painting_womb", 78)
    m.box((5.5, 1, 5.5), (10.5, 2, 10.5), GLASS)                           # base
    for x, z in ((5.5, 5.5), (9.7, 5.5), (5.5, 9.7), (9.7, 9.7)):         # glass corners
        m.box((x, 2, z), (x + 0.8, 11, z + 0.8), GLASS)
    m.box((5.5, 11, 5.5), (10.5, 11.8, 10.5), GLASS)                       # shoulder
    m.box((6.6, 11.8, 6.6), (9.4, 13.6, 9.4), CORK)                        # stopper
    m.box((6.4, 2.6, 6.4), (9.6, 7.2, 9.6), WOMB)                          # curled mass
    m.box((6.8, 7.2, 6.8), (9.2, 9.6, 9.2), WOMB)
    m.box((7.6, 9.6, 6.6), (9.4, 10.6, 8.4), WOMB)
    m.box((7.0, 8.2, 6.7), (7.6, 8.8, 6.9), WOMB_EYE)                      # a closed eye
    m.box((5.95, 4, 5.95), (10.05, 6, 10.05), CLOTH, decals={"north": [("line", [(0.15, 0.5), (0.85, 0.5)], (120, 30, 40), 1)]})   # label band
    m.display = dict(HELD, gui={"rotation": [25, 225, 0], "translation": [0, -1, 0], "scale": [0.95, 0.95, 0.95]})
    return m


def cursed_corpse():
    """One of Yaga's cursed corpses: a stuffed, stitched beast with button eyes and a mismatched patch."""
    m = ItemModel("cursed_corpse", 79)
    m.box((5.5, 1, 6.0), (10.5, 7, 10.0), PLUSH)                           # body
    m.box((5.4, 3, 5.9), (7.2, 5.4, 6.0), PLUSH_PATCH)                     # patch
    m.box((5.8, 7, 6.2), (10.2, 11.4, 9.8), PLUSH, decals={"north": [("line", [(0.5, 0.55), (0.5, 0.85)], (40, 24, 30), 1)]})   # head
    m.box((6.6, 9.2, 6.0), (7.6, 10.2, 6.2), BUTTON)                       # button eyes
    m.box((8.4, 9.2, 6.0), (9.4, 10.2, 6.2), BUTTON)
    m.box((6.0, 11.4, 7.0), (7.4, 13.0, 8.2), PLUSH)                       # ears
    m.box((8.6, 11.4, 7.0), (10.0, 13.0, 8.2), PLUSH_PATCH)
    m.box((4.3, 2.5, 7.2), (5.5, 6.0, 8.6), PLUSH)                         # stubby arms
    m.box((10.5, 2.5, 7.2), (11.7, 6.0, 8.6), PLUSH)
    m.box((7.9, 1.2, 5.9), (8.1, 6.8, 6.0), STITCH)                        # seam down the front
    m.display = dict(HELD, gui={"rotation": [20, 200, 0], "translation": [0, -1.5, 0], "scale": [0.95, 0.95, 0.95]})
    return m


def cursed_spirit_orb():
    """A compressed curse: a black orb veined with violet light, a glow at its heart."""
    m = ItemModel("cursed_spirit_orb", 80)
    m.box((6, 5.2, 6), (10, 10.8, 10), ORB)
    m.box((5.2, 6, 6), (10.8, 10, 10), ORB)
    m.box((6, 6, 5.2), (10, 10, 10.8), ORB)
    m.box((7.2, 7.2, 5.1), (8.8, 8.8, 5.2), ORB_CORE)
    m.display = dict(HELD, gui={"rotation": [25, 225, 0], "translation": [0, -1, 0], "scale": [1.1, 1.1, 1.1]})
    return m


ALL4 = [executioner_sword, rika_ring, kamo_bow, mai_revolver, miwa_katana, kusakabe_katana, vibraslap, death_painting_womb, cursed_corpse, cursed_spirit_orb]

if __name__ == "__main__":
    for fn in ALL4:
        m = fn()
        m.write()
        print(m.name, len(m.els), "elements")
