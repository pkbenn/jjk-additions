"""
The Sealed Gate: Kenjaku's. A walled temple court gone quiet. A black torii in front of a broken gate in the wall, a
path of stone lanterns down into a sunken stone floor, and at the back a raised dais where a lectern stands by the
seal. Shelves of dried brain-coral "specimens" line the back wall. Nothing here looks cursed: that's the point.
Ground layer at template y=2 (two foundation layers below). Vanilla blocks only.
"""
import math
from sg import *

G = 2
SX, SY, SZ = 49, 24, 49
CX = 24
WX0, WX1, WZ0, WZ1 = 4, 44, 6, 44      # the court wall
SUNK = (13, 35, 15, 33)               # the sunken floor (x0, x1, z0, z1)
DAIS = (17, 31, 36, 41)
WALL = [('stone_bricks', 4), ('mossy_stone_bricks', 3), ('cracked_stone_bricks', 2), ('deepslate_bricks', 2),
        ('cracked_deepslate_bricks', 1)]


def build():
    S = Structure(SX, SY, SZ, seed=8128)
    r = S.r

    # foundation and the ground inside the walls
    for x in range(WX0, WX1 + 1):
        for z in range(WZ0, WZ1 + 1):
            S.set(x, 0, z, 'stone')
            S.set(x, 1, z, 'dirt')
            S.set(x, G, z, S.pick(('grass_block', 6), ('coarse_dirt', 2), ('moss_block', 1), ('podzol', 1)))
            for y in range(G + 1, G + 9):
                S.air(x, y, z)

    # the wall: broken in places, the gate gap in front
    for x in range(WX0, WX1 + 1):
        for z in range(WZ0, WZ1 + 1):
            if x not in (WX0, WX1) and z not in (WZ0, WZ1):
                continue
            if z == WZ0 and abs(x - CX) <= 3:
                continue
            h = 6 if r.random() > 0.12 else r.randint(1, 4)
            for y in range(G + 1, G + 1 + h):
                S.set(x, y, z, S.pick(*WALL))
            if h == 6 and S.chance(0.6):
                S.set(x, G + 7, z, slab('deepslate_brick'))
    for x in (CX - 4, CX + 4):   # gate posts
        for y in range(G + 1, G + 9):
            S.set(x, y, WZ0, 'polished_deepslate')
        S.set(x, G + 9, WZ0, 'chiseled_deepslate')

    # the black torii in front
    tz = 2
    for x in (CX - 4, CX + 4):
        S.set(x, G, tz, 'polished_blackstone')
        for y in range(G + 1, G + 9):
            S.set(x, y, tz, 'polished_blackstone_bricks' if y < G + 8 else 'chiseled_polished_blackstone')
    for x in range(CX - 6, CX + 7):
        S.set(x, G + 9, tz, 'blackstone')
        S.set(x, G + 7, tz, 'polished_blackstone_slab' if abs(x) else 'blackstone')
    S.set(CX - 6, G + 10, tz, stairs('blackstone', 'east'))
    S.set(CX + 6, G + 10, tz, stairs('blackstone', 'west'))
    S.set(CX, G + 8, tz, 'chiseled_polished_blackstone')
    for z in range(0, WZ0 + 1):   # the path in
        for x in range(CX - 2, CX + 3):
            S.set(x, G, z, S.pick(('dirt_path', 4), ('gravel', 1), ('cobblestone', 1)))
            S.set(x, 1, z, 'dirt')
            S.set(x, 0, z, 'stone')

    # the path to the dais, lit by stone lanterns
    for z in range(WZ0 + 1, DAIS[2]):
        for x in range(CX - 1, CX + 2):
            if SUNK[2] <= z <= SUNK[3]:
                continue
            S.set(x, G, z, S.pick(('stone_bricks', 3), ('cracked_stone_bricks', 1), ('mossy_stone_bricks', 1)))
    for z in (9, 12):
        for x in (CX - 3, CX + 3):
            lantern_toro(S, x, G + 1, z, light='soul_lantern')

    # the sunken floor: one step down, stairs all round
    x0, x1, z0, z1 = SUNK
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            edge = x in (x0, x1) or z in (z0, z1)
            if edge:
                f = 'south' if z == z0 else 'north' if z == z1 else 'east' if x == x0 else 'west'
                S.set(x, G, z, stairs('stone_brick', f) if not (x in (x0, x1) and z in (z0, z1)) else 'stone_bricks')
            else:
                S.set(x, G, z, 'air')
                S.set(x, G - 1, z, S.pick(('polished_andesite', 4), ('andesite', 2), ('tuff', 1), ('polished_tuff', 1)))
    # a ring of black stone round the middle, like an old seal circle worn into the floor
    for a in range(0, 360, 6):
        t = math.radians(a)
        S.set(CX + round(math.cos(t) * 6), G - 1, 24 + round(math.sin(t) * 6), 'polished_blackstone')
    for (x, z) in ((x0 + 2, z0 + 2), (x1 - 2, z0 + 2), (x0 + 2, z1 - 2), (x1 - 2, z1 - 2)):   # four broken pillars
        for y in range(G, G + r.randint(3, 6)):
            S.set(x, y, z, S.pick(('chiseled_stone_bricks', 1), ('stone_bricks', 3), ('cracked_stone_bricks', 2)))

    # the dais at the back: the seal, the lectern behind it
    dx0, dx1, dz0, dz1 = DAIS
    for x in range(dx0, dx1 + 1):
        for z in range(dz0, dz1 + 1):
            S.set(x, G + 1, z, stairs('polished_deepslate', 'south') if z == dz0 else 'polished_deepslate')
    S.seal(CX, G + 2, 38, 'gate', 0)
    S.set(CX, G + 2, 39, st('lectern', facing='north'))
    for x in (dx0 + 1, dx1 - 1):
        S.set(x, G + 2, dz1, 'polished_deepslate_wall')
        S.set(x, G + 3, dz1, st('soul_lantern', hanging='false'))
    for x in (dx0, dx1):
        for y in range(G + 2, G + 6):
            S.set(x, y, dz1, 'deepslate_tiles')

    # the specimens: shelves of dried brain coral along the back wall
    for x in range(WX0 + 2, WX1 - 1):
        if dx0 - 1 <= x <= dx1 + 1:
            continue
        for y in (G + 1, G + 3):
            S.set(x, y, WZ1 - 1, 'spruce_planks' if y == G + 1 else slab('spruce', 'top'))
        if S.chance(0.55):
            S.set(x, G + 2, WZ1 - 1, S.pick(('dead_brain_coral_block', 3), ('decorated_pot', 1)))
        if S.chance(0.4):
            S.set(x, G + 4, WZ1 - 1, 'dead_brain_coral_block')
    S.chest(WX0 + 2, G + 1, WZ1 - 3, 'east', 'gate_cache')

    # dead trees outside, and the overgrowth
    for (x, z, h) in [(1, 46, 7), (47, 40, 8), (46, 3, 6)]:
        for i in range(h):
            S.set(x, G + 1 + i, z, log('dark_oak_log'))
        S.set(x, G, z, 'dirt')
        for k in range(3):
            a = k * 2.1 + x
            for t in range(1, 3):
                S.set(x + round(math.cos(a) * t), G + h - 2 + k, z + round(math.sin(a) * t), log('dark_oak_log', 'x'))
    for x in range(WX0 + 1, WX1):
        for z in range(WZ0 + 1, WZ1):
            if S.get(x, G, z) == 'grass_block' and S.get(x, G + 1, z) in (None, 'air') and S.chance(0.18):
                S.set(x, G + 1, z, S.pick(('short_grass', 8), ('fern', 3), ('lily_of_the_valley', 1)))
    return S


if __name__ == '__main__':
    import sys
    S = build()
    n, p = S.save(sys.argv[1] if len(sys.argv) > 1 else 'gate.nbt')
    print('gate', n, 'blocks', p, 'states')
