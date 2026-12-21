"""
The Abandoned School: a four-storey concrete school with a clock tower stopped at the hour it all went wrong, a gym
behind it where the seal waits on the stage, and an outdoor pool gone black. Something has grown in the building:
flesh pushes out of the windows and spreads down the walls, the east end of the top floors has fallen in, and a great
swollen mass sits half sunk in the pool. Ground layer at y=2.
Uses Macaw's Roofs / Windows / Fences / Paths, Handcrafted and Chipped.
"""
import math
from sg import *

G = 2
SX, SY, SZ = 71, 40, 63
CX = 35
BX0, BX1, BZ0, BZ1 = 6, 64, 24, 36      # the main building's outer walls
INNER = BZ0 + 4                          # the corridor's inner wall
FLOORS = [G + 1, G + 5, G + 9, G + 13]
ROOF = G + 17
DIVIDERS = [15, 24, 33, 37, 46, 55]
ROOMS = [(7, 14), (16, 23), (25, 32), (38, 45), (47, 54), (56, 63)]
STAIR_X = (34, 35)                       # the central stair hall is x 34..36
CONC, BAND, COL = 'light_gray_concrete', 'chipped:smooth_white_concrete', 'chipped:white_concrete_pillar'
FLESHY = FLESH + [('chipped:scabbed_nether_wart_block', 1)]


def worn(S, base=CONC):
    if base == CONC:
        return S.pick((CONC, 10), ('chipped:light_gray_concrete_panel', 3), ('chipped:rusted_light_gray_concrete', 2),
                      ('andesite', 1), ('cracked_stone_bricks', 1))
    return base


def collapsed(x, y):
    """The east end of the top two floors and the roof has fallen in, in a ragged line."""
    edge = 54 + (y - FLOORS[2]) * 1.2 - ((x * 7 + y * 3) % 3)
    return y >= FLOORS[2] + 2 and x >= edge


def mesh(S, x, z, y=G + 2):
    if S.chance(0.85):
        S.set(x, y, z, st('mcwfences:mesh_metal_fence', fencepart='bottom'))
        S.set(x, y + 1, z, st('mcwfences:mesh_metal_fence', fencepart='top'))


def classroom(S, a, b, f, k, r):
    """A classroom between dividers on the floor at f: board, teacher's desk, desks and chairs, lockers."""
    rng = S.r
    for z in range(INNER + 2, BZ1 - 1):
        S.set(a, f + 2, z, 'green_terracotta')
        S.set(a, f + 3, z, 'green_terracotta')
    S.set(a + 2, f + 1, INNER + 4, st('handcrafted:spruce_desk', facing='east', color='none', waterlogged='false'))
    S.set(a + 2, f + 1, INNER + 5, st('handcrafted:spruce_desk', facing='east', color='none', waterlogged='false'))
    for dx in range(a + 4, b - 1, 2):
        for z in range(INNER + 2, BZ1 - 1, 2):
            if S.chance(0.12):
                continue
            if S.chance(0.12):   # knocked over
                S.set(dx, f + 1, z, stairs('birch', rng.choice(['north', 'south', 'west']), 'top'))
                continue
            S.set(dx, f + 1, z, st('handcrafted:birch_desk', facing='west', color='none', waterlogged='false'))
            S.set(dx + 1, f + 1, z, st('handcrafted:oak_chair', facing='west' if S.chance(0.85) else rng.choice(['north', 'south', 'east']),
                                       color='none', waterlogged='false'))
    for z in range(INNER + 2, BZ1 - 1):
        S.set(b, f + 1, z, S.pick((st('handcrafted:birch_cupboard', facing='west', type='1'), 3),
                                  (st('handcrafted:birch_drawer', facing='west', shape='single', type='1'), 2), ('barrel[facing=up]', 1)))
    for _ in range(5):
        S.setif(rng.randint(a + 3, b - 1), f + 1, rng.randint(INNER + 1, BZ1 - 1), 'white_carpet')
    for _ in range(3):
        S.set(rng.randint(a + 1, b - 1), f + 3, rng.randint(INNER + 1, BZ1 - 1), 'cobweb')
    for x in (a + 3, b - 2):
        S.set(x, f + 3, INNER + 4, st('chain'))
        S.set(x, f + 2, INNER + 4, st('lantern', hanging='true') if S.chance(0.3) else st('chain'))
    S.sign(a + 2, f + 3, INNER - 1, 'north', ['', f'{k + 1}-{"ABCDEF"[r]}'], wood='birch')


def rubble_room(S, a, b, f):
    for x in range(a, b + 1):
        for z in range(INNER + 1, BZ1):
            h = S.r.randint(0, 2)
            for y in range(f + 1, f + 1 + h):
                S.set(x, y, z, S.pick(('cobblestone', 3), ('gravel', 2), (CONC, 2), ('andesite', 1)))
            if S.chance(0.2):
                S.set(x, f + 1 + h, z, S.pick((slab('smooth_stone'), 2), ('moss_carpet', 2), ('short_grass', 1)))


def build(seed=11):
    S = Structure(SX, SY, SZ, seed)
    r = S.r
    # ------------------------------------------------------------------ ground, clearing
    for x in range(SX):
        for z in range(SZ):
            S.clear(x, G + 1, z, x, SY - 1, z)
            S.set(x, 0, z, 'dirt')
            S.set(x, 1, z, 'dirt')
            S.set(x, G, z, S.pick(('grass_block', 5), ('coarse_dirt', 2), ('dirt', 1)))
    # the schoolyard: packed dirt, a running track marked out, rusted goals
    for x in range(3, SX - 3):
        for z in range(3, BZ0 - 6):
            S.set(x, G, z, S.pick(('coarse_dirt', 6), ('dirt', 2), ('gravel', 1), ('grass_block', 1)))
    for k in range(120):
        a = k * math.tau / 120
        S.set(CX + math.cos(a) * 26, G, 10 + math.sin(a) * 6, 'white_concrete_powder' if k % 3 else 'coarse_dirt')
    for gx in (7, SX - 8):
        for dz in (-2, 2):
            for y in range(G + 1, G + 4):
                S.set(gx, y, 10 + dz, 'iron_bars')
        for dz in range(-2, 3):
            S.set(gx, G + 4, 10 + dz, 'iron_bars')
    for z in range(0, BZ0 - 4):
        for x in range(CX - 2, CX + 3):
            S.set(x, G, z, S.pick(('mcwpaths:andesite_running_bond', 5), ('mcwpaths:andesite_square_paving', 2), ('cracked_stone_bricks', 1)))
    # ------------------------------------------------------------------ the perimeter
    for x in range(1, SX - 1):
        if abs(x - CX) <= 3:
            continue
        S.set(x, G + 1, 1, worn(S))
        mesh(S, x, 1)
        S.set(x, G + 1, SZ - 2, worn(S))
        mesh(S, x, SZ - 2)
    for z in range(1, SZ - 1):
        for x in (1, SX - 2):
            S.set(x, G + 1, z, worn(S))
            mesh(S, x, z)
    for x in (CX - 4, CX + 4):
        for y in range(G + 1, G + 5):
            S.set(x, y, 1, COL)
        S.set(x, G + 5, 1, slab('smooth_stone'))
    S.sign(CX - 4, G + 3, 0, 'north', ['Kisaragi', 'Municipal', 'Middle School'], wood='dark_oak')
    for x in range(CX - 3, CX - 1):
        S.set(x, G + 1, 1, st('mcwfences:panelled_metal_fence_gate', facing='north', fencepart='bottom', hinge='left', open='true'))
        S.set(x, G + 2, 1, st('mcwfences:panelled_metal_fence_gate', facing='north', fencepart='top', hinge='left', open='true'))
    for (x, z, dead) in [(4, 5, False), (SX - 5, 6, True), (4, 17, True), (SX - 5, 17, False)]:
        if dead:   # a cherry tree that died: bare black branches
            for i in range(6):
                S.set(x, G + 1 + i, z, log('cherry_log'))
            for a in range(4):
                for t in range(1, 4):
                    S.set(x + round(math.cos(a * 1.57 + 0.4) * t), G + 5 + t // 2, z + round(math.sin(a * 1.57 + 0.4) * t), log('cherry_log', 'x'))
        else:
            oak_tree(S, x, G + 1, z, h=5, crown=3, log_name='cherry_log', leaf='cherry_leaves')
    # ------------------------------------------------------------------ the main building's shell
    for k, f in enumerate(FLOORS + [ROOF]):
        for x in range(BX0, BX1 + 1):
            for z in range(BZ0, BZ1 + 1):
                if k >= 3 and collapsed(x, f + 2):
                    continue
                S.set(x, f, z, BAND if (x in (BX0, BX1) or z in (BZ0, BZ1)) else worn(S))
    for f in FLOORS:
        for x in range(BX0, BX1 + 1):
            for z in range(BZ0, BZ1 + 1):
                for y in range(f + 1, f + 4):
                    if collapsed(x, y):
                        continue
                    if x in (BX0, BX1) or z in (BZ0, BZ1):
                        S.set(x, y, z, worn(S))
                    elif z == INNER and not (34 <= x <= 36):
                        S.set(x, y, z, 'white_terracotta')
                    elif x in DIVIDERS and z > INNER:
                        S.set(x, y, z, worn(S))
                    else:
                        S.air(x, y, z)
    for f in FLOORS:   # wood in the classrooms, stone in the corridor and the stair hall
        for x in range(BX0 + 1, BX1):
            for z in range(BZ0 + 1, BZ1):
                if collapsed(x, f + 2) and f >= FLOORS[2]:
                    continue
                if z > INNER and x not in DIVIDERS and not (34 <= x <= 36):
                    S.set(x, f, z, S.pick(('spruce_planks', 8), ('stripped_spruce_wood', 1), ('dark_oak_planks', 1)))
                elif z < INNER or (34 <= x <= 36):
                    S.set(x, f, z, S.pick(('polished_andesite', 4), ('smooth_stone', 2), ('andesite', 1)))
    for x in range(BX0, BX1 + 1, 4):   # facade columns
        for y in range(G + 1, ROOF + 1):
            if not collapsed(x, y):
                S.set(x, y, BZ0 - 1, COL)
                S.set(x, y, BZ1 + 1, COL)
    for f in FLOORS:
        for x in range(BX0, BX1 + 1):
            for z in (BZ0, BZ1):
                if x % 4 == BX0 % 4:
                    continue
                for y in (f + 2, f + 3):
                    if not collapsed(x, y):
                        S.set(x, y, z, 'air' if S.chance(0.3) else st('mcwwindows:metal_window', facing='north', part='base'))
        for z in range(BZ0 + 2, BZ1 - 1, 3):
            for x in (BX0, BX1):
                if not collapsed(x, f + 2):
                    S.set(x, f + 2, z, 'air' if S.chance(0.3) else st('mcwwindows:metal_pane_window', facing='east', windowstate='closed', part='base'))
    for f in FLOORS:   # classroom doors and the high window strip
        for (a, b) in ROOMS:
            for dx in (a + 1, b - 1):
                if collapsed(dx, f + 1):
                    continue
                S.air(dx, f + 1, INNER)
                S.air(dx, f + 2, INNER)
                if S.chance(0.5):
                    S.set(dx, f + 1, INNER, st('spruce_door', facing='north', half='lower', hinge='left', open='true'))
                    S.set(dx, f + 2, INNER, st('spruce_door', facing='north', half='upper', hinge='left', open='true'))
            for x in range(a + 2, b - 1):
                if not collapsed(x, f + 3):
                    S.set(x, f + 3, INNER, S.pick(('glass_pane', 3), ('air', 1)))
    for f in FLOORS:   # the central stair hall
        for i in range(4):
            for x in STAIR_X:
                S.set(x, f + 1 + i, 30 + i, stairs('polished_andesite', 'south'))
                for y in range(f + 1, f + 1 + i):
                    S.set(x, y, 30 + i, 'polished_andesite')
        for z in range(30, 34):
            for x in STAIR_X:
                S.air(x, f + 4, z)
            S.set(36, f + 5, z, 'iron_bars')
    # ------------------------------------------------------------------ the entrance block and the clock tower over it
    TX0, TX1, TZ0, TZ1 = 31, 39, BZ0 - 4, BZ0 + 3
    for x in range(TX0, TX1 + 1):
        for z in range(TZ0, TZ1 + 1):
            edge = x in (TX0, TX1) or z in (TZ0, TZ1)
            for y in range(G + 1, ROOF + 12):
                if y <= G + 4 and abs(x - CX) <= 1 and z in (TZ0, BZ0):
                    S.air(x, y, z)   # doors through the front and into the corridor
                elif y > ROOF and ROOF + 8 <= y <= ROOF + 10 and edge and (x - TX0) % 2 == 1 and (z - TZ0) % 2 == 1:
                    S.air(x, y, z)   # the belfry's arches
                elif edge and (y > ROOF or z == TZ0 or x in (TX0, TX1)):
                    S.set(x, y, z, COL if (x in (TX0, TX1) and z in (TZ0, TZ1)) else worn(S))
                elif not edge and (y in FLOORS or y == ROOF):
                    S.set(x, y, z, 'polished_andesite')
                elif not edge or y <= ROOF:
                    if z > TZ0 and z < BZ0 or (y > ROOF):
                        S.air(x, y, z)
    cy, cz = ROOF + 4, TZ0 - 1   # the clock, stopped
    for x in range(CX - 3, CX + 4):
        for y in range(cy - 3, cy + 4):
            d = math.hypot(x - CX, y - cy)
            if d <= 3.4:
                S.set(x, y, cz, 'chipped:smooth_white_concrete' if d < 2.6 else 'polished_blackstone')
    for (dx, dy) in [(0, 0), (0, 1), (0, 2), (-1, -1), (-2, -2)]:
        S.set(CX + dx, cy + dy, cz, 'black_concrete')
    hip(S, TX0 - 1, TX1 + 1, TZ0 - 1, TZ1 + 1, ROOF + 12, 'gray_concrete')
    S.set(CX, ROOF + 11, (TZ0 + TZ1) // 2, 'polished_andesite')
    S.set(CX, ROOF + 10, (TZ0 + TZ1) // 2, st('bell', attachment='ceiling', facing='south'))
    for x in range(CX - 4, CX + 5):   # the canopy
        for z in range(TZ0 - 4, TZ0):
            S.set(x, G + 5, z, 'smooth_stone_slab')
            S.set(x, G, z, 'polished_andesite')
    for x in (CX - 4, CX + 4):
        for y in range(G + 1, G + 5):
            S.set(x, y, TZ0 - 4, COL)
    for x in range(TX0 + 1, TX1):   # shoe lockers in the lobby
        for y in (G + 2, G + 3):
            if abs(x - CX) > 1:
                S.set(x, y, TZ0 + 1, st('iron_trapdoor', facing='south', half='bottom', open='true') if S.chance(0.7) else 'air')
    # ------------------------------------------------------------------ the roof: parapet, mesh fence, a water tank
    for x in range(BX0, BX1 + 1):
        for z in range(BZ0, BZ1 + 1):
            if not (x in (BX0, BX1) or z in (BZ0, BZ1)) or collapsed(x, ROOF + 1) or (TX0 <= x <= TX1 and z <= TZ1):
                continue
            S.set(x, ROOF + 1, z, BAND)
            mesh(S, x, z, ROOF + 2)
    S.cyl(14.5, 31.5, 1.6, ROOF + 3, ROOF + 5, 'light_gray_concrete')
    S.cyl(14.5, 31.5, 1.6, ROOF + 6, ROOF + 6, 'smooth_stone_slab')
    for (x, z) in [(13, 30), (16, 30), (13, 33), (16, 33)]:
        S.set(x, ROOF + 1, z, 'iron_bars')
        S.set(x, ROOF + 2, z, 'iron_bars')
    # ------------------------------------------------------------------ classrooms
    for k, f in enumerate(FLOORS):
        for rr, (a, b) in enumerate(ROOMS):
            if collapsed(a + 2, f + 2) or collapsed(b - 2, f + 2):
                rubble_room(S, a, b, f)
                continue
            classroom(S, a, b, f, k, rr)
            if (k, rr) == (2, 1):
                S.chest(b, f + 2, INNER + 3, 'west', 'school_cache')
    for f in FLOORS:
        for x in range(BX0 + 1, BX1):
            if x % 4 != BX0 % 4 and x not in DIVIDERS and not collapsed(x, f + 3) and S.chance(0.3):
                for y in (f + 2, f + 3):
                    S.set(x, y, BZ1 - 1, st('mcwwindows:white_curtain', facing='north', tied='none'))
    # ------------------------------------------------------------------ the covered walkway to the gym
    for z in range(BZ1 + 1, 41):
        for x in range(18, 23):
            S.set(x, G, z, 'polished_andesite')
            if x in (18, 22) and z % 3 == 0:
                for y in range(G + 1, G + 4):
                    S.set(x, y, z, 'iron_bars')
            S.set(x, G + 4, z, slab('cut_copper' if S.chance(0.5) else 'weathered_cut_copper'))
    for x in range(19, 22):
        for y in (G + 1, G + 2):
            S.air(x, y, BZ1)
    # ------------------------------------------------------------------ the gym, with the seal on its stage
    GX0, GX1, GZ0, GZ1 = 8, 33, 41, SZ - 4
    GH = G + 11
    for x in range(GX0, GX1 + 1):
        for z in range(GZ0, GZ1 + 1):
            S.set(x, G, z, 'stone')
            edge = x in (GX0, GX1) or z in (GZ0, GZ1)
            S.set(x, G + 1, z, worn(S) if edge else S.pick(('oak_planks', 6), ('stripped_oak_wood', 1)))
            for y in range(G + 2, GH + 1):
                if not edge:
                    S.air(x, y, z)
                elif ((x - GX0) % 5 == 0 and z in (GZ0, GZ1)) or ((z - GZ0) % 5 == 0 and x in (GX0, GX1)):
                    S.set(x, y, z, COL)
                elif G + 7 <= y <= G + 9:
                    S.set(x, y, z, 'air' if S.chance(0.35) else st('mcwwindows:metal_window', facing='north' if z in (GZ0, GZ1) else 'east', part='base'))
                else:
                    S.set(x, y, z, worn(S))
    for x in range(19, 22):
        for y in (G + 2, G + 3):
            S.air(x, y, GZ0)
    for z in range(GZ0 + 2, GZ1 - 1):   # court lines
        S.set(GX0 + 2, G + 1, z, 'white_concrete' if z % 2 else 'oak_planks')
        S.set(GX1 - 2, G + 1, z, 'white_concrete' if z % 2 else 'oak_planks')
    for x in range(GX0 + 2, GX1 - 1):
        S.set(x, G + 1, (GZ0 + GZ1) // 2, 'red_concrete' if x % 2 else 'oak_planks')
    zc = (GZ0 + GZ1) // 2
    for x, out in ((GX0 + 1, 1), (GX1 - 1, -1)):   # hoops
        for dz in (-1, 0, 1):
            for y in (G + 7, G + 8):
                S.set(x, y, zc + dz, 'white_concrete')
        S.set(x + out, G + 6, zc, 'iron_bars')
    def holed(x, z):   # torn open over the middle where the thing burst out
        return math.hypot(x - 20, z - 50) < 5.5 + ((x * 3 + z) % 3)
    gable_z(S, GX0 - 1, GX1 + 1, GZ0 - 1, GZ1 + 1, GH + 1, 'gray_concrete', skip=holed)
    for x in range(GX0 + 1, GX1):   # the stage
        for z in range(GZ1 - 5, GZ1):
            S.set(x, G + 2, z, worn(S))
            S.set(x, G + 3, z, 'dark_oak_planks')
        S.set(x, G + 2, GZ1 - 6, worn(S) if abs(x - 20) > 2 else stairs('dark_oak', 'north'))
        S.set(x, G + 3, GZ1 - 6, 'dark_oak_planks' if abs(x - 20) > 2 else 'air')
        S.set(x, G + 2, GZ1 - 7, stairs('dark_oak', 'north') if abs(x - 20) <= 2 else 'air')
    for x in list(range(GX0 + 1, GX0 + 6)) + list(range(GX1 - 5, GX1)):
        for y in range(G + 4, GH):
            S.set(x, y, GZ1 - 5, st('mcwwindows:red_curtain', facing='north', tied='none'))
    for x in range(GX0 + 1, GX1):
        S.set(x, GH, GZ1 - 5, st('mcwwindows:red_curtain', facing='north', tied='none'))
    S.set(20, G + 4, GZ1 - 2, 'chiseled_stone_bricks')
    S.seal(20, G + 5, GZ1 - 2, 'school')
    for x in (18, 22):
        S.set(x, G + 4, GZ1 - 2, st('candle', candles=3, lit='true'))
    for z in range(GZ0 + 3, GZ1 - 9, 2):   # chairs set out for an assembly that never ended
        for x in range(GX0 + 4, GX1 - 3):
            if abs(x - 20) > 1 and S.chance(0.6):
                S.set(x, G + 2, z, st('handcrafted:oak_chair', facing='south' if S.chance(0.8) else r.choice(['east', 'west', 'north']),
                                      color='none', waterlogged='false'))
    # the thing in the gym: flesh welling up through the floor and out of the hole in the roof
    sphere(S, 20, G + 2, 50, 4.5, lambda: S.pick(*FLESHY), ry=3)
    for k in range(6):
        a = k * math.tau / 6 + r.uniform(-0.3, 0.3)
        x, z, y = 20.0, 50.0, G + 3.0
        for t in range(16):
            x += math.cos(a) * 0.45
            z += math.sin(a) * 0.45
            y += 0.8
            a += r.uniform(-0.25, 0.25)
            S.set(x, y, z, S.pick(*FLESHY))
            if t < 6:
                S.set(x + 1, y, z, S.pick(*FLESHY))
        S.set(x, y + 1, z, 'chipped:eyed_nether_wart_block')
    corrupt(S, GX0, G + 1, GZ0, GX1, GH, GZ1, 14, 26, FLESHY, bias=(0, 0.1, 0))
    # ------------------------------------------------------------------ the pool, gone black, with something in it
    PX0, PX1, PZ0, PZ1 = 40, 65, 43, SZ - 5
    for x in range(PX0, PX1 + 1):
        for z in range(PZ0, PZ1 + 1):
            S.set(x, G, z, S.pick(('chipped:white_concrete_tiles', 4), ('chipped:light_gray_concrete_tiles', 1)))
            if PX0 + 2 <= x <= PX1 - 2 and PZ0 + 2 <= z <= PZ1 - 2:
                S.set(x, G - 2, z, S.pick(('black_concrete', 3), ('mud', 2), ('chipped:crying_blackstone', 1)))
                S.set(x, G - 1, z, 'water')
                S.set(x, G, z, 'water')
                if S.chance(0.06):
                    S.set(x, G + 1, z, st('lily_pad'))
            if x in (PX0, PX1) or z in (PZ0, PZ1):
                mesh(S, x, z, G + 1)
    for k, x in enumerate(range(PX0 + 4, PX1 - 3, 3)):
        S.set(x, G + 1, PZ0 + 1, 'quartz_block' if k % 2 else 'smooth_quartz')
    sphere(S, 54, G, 51, 5, lambda: S.pick(*FLESHY), ry=4)
    for _ in range(9):
        a, d = r.uniform(0, math.tau), r.uniform(0, 4)
        S.set(54 + math.cos(a) * d, G + r.randint(1, 3), 51 + math.sin(a) * d, 'chipped:eyed_nether_wart_block')
    # ------------------------------------------------------------------ flesh pushing out of the classroom windows
    for _ in range(28):
        f = r.choice(FLOORS)
        x = r.randint(BX0 + 1, BX1 - 1)
        if x % 4 == BX0 % 4 or collapsed(x, f + 2) or TX0 <= x <= TX1:
            continue
        z = r.choice((BZ0, BZ1))
        inward = 1 if z == BZ0 else -1
        for y in (f + 2, f + 3):
            S.set(x, y, z, S.pick(*FLESHY))
            S.set(x, y, z + inward, S.pick(*FLESHY))
        creep(S, x, f + 1, z, r.randint(10, 24), FLESHY)
        if S.chance(0.6):
            n = r.randint(2, 6)
            for i in range(n):
                S.setif(x, f + 1 - i, z - inward, st('weeping_vines_plant') if i < n - 1 else st('weeping_vines'))
    corrupt(S, BX0, G + 1, BZ0, BX1, ROOF, BZ1, 18, 30, FLESHY)
    # ------------------------------------------------------------------ decay
    for _ in range(90):
        x, z = r.randint(50, BX1 + 4), r.randint(BZ0 - 5, BZ1 + 4)
        y = G + 1
        while S.is_solid(x, y, z) and y < ROOF:
            y += 1
        if not (BX0 <= x <= BX1 and BZ0 <= z <= BZ1) or y > FLOORS[2]:
            S.set(x, y, z, S.pick(('cobblestone', 2), ('gravel', 2), ('andesite', 1), (slab('smooth_stone'), 2),
                                  (stairs('cobblestone', r.choice(['north', 'south', 'east', 'west'])), 1)))
    for x in range(BX0, BX1 + 1):
        if S.chance(0.3) and not TX0 <= x <= TX1:
            topy = ROOF - r.randint(0, 3)
            for y in range(topy, topy - r.randint(3, 12), -1):
                zz = BZ0 - 2 if x % 4 == BX0 % 4 else BZ0 - 1
                if y > G and not S.is_solid(x, y, zz):
                    S.set(x, y, zz, st('vine', south='true'))
    for _ in range(60):
        S.setif(r.randint(BX0 + 1, BX1 - 1), ROOF + 1, r.randint(BZ0 + 1, BZ1 - 1), S.pick(('moss_carpet', 3), ('short_grass', 1)))
    ground_veins(S, 20, 50, 30, 14, FLESHY + [('crimson_nylium', 3)], length=(12, 30), y_hi=G)
    scatter_ground(S, 0, SX - 1, 0, SZ - 1, G, [('short_grass', 10), ('fern', 2), ('dead_bush', 2), ('crimson_roots', 1)], 0.14)
    return S


if __name__ == '__main__':
    import sys
    S = build()
    n, p = S.save(sys.argv[1] if len(sys.argv) > 1 else 'school.nbt')
    print('school', n, 'blocks', p, 'states')
