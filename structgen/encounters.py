"""
JJK Additions 0.61: the six encounters (Nether and End) and the two new boss sites. Vanilla blocks only, plus the
Colony Barrier's own. Every template is (2 * half + 1) wide with its front to the north (z = 0); G is the layer that sits
at ground level. Sizes match world/SiteKind.java.

Marks the ward reads (world/Encounter.java): invisible light blocks of level n are where the curses of wave spot n
stand; a chest with jjk_lock opens once that many waves are down.

    python3 structgen/encounters.py [folder]
"""
import math
import os
import sys
from sg import *

FLESH_V = [('nether_wart_block', 5), ('crimson_hyphae', 2), ('red_nether_bricks', 1)]


def spot(S, x, y, z, n):
    S.set(x, y, z, st('light', level=n, waterlogged='false'))


def chest(S, x, y, z, facing, lock, finger=False):
    data = {'jjk_lock': lock}
    if finger:
        data['jjk_finger'] = True
    S.set(x, y, z, st('chest', facing=facing), {'id': 'minecraft:chest', 'NeoForgeData': data})


def torii(S, cx, z, y, half, h, post='crimson_stem', beam='red_nether_bricks', cap='blackstone'):
    for x in (cx - half, cx + half):
        S.set(x, y, z, 'polished_blackstone')
        for k in range(1, h):
            S.set(x, y + k, z, log(post))
    for x in range(cx - half - 1, cx + half + 2):
        S.set(x, y + h - 2, z, beam)
    for x in range(cx - half - 2, cx + half + 3):
        S.set(x, y + h, z, beam)
        S.set(x, y + h + 1, z, slab(cap))
    for x, f in ((cx - half - 3, 'west'), (cx + half + 3, 'east')):
        S.set(x, y + h, z, stairs(cap, OPP[f], 'top'))
        S.set(x, y + h + 1, z, slab(cap))
    S.set(cx, y + h - 1, z, 'chiseled_polished_blackstone')


# ================================================================= Nether

def pit():
    """The Disciplinary Pit: a 24-block shaft with one ladder, and the clan's armory hanging over its south edge."""
    G, C = 26, 16
    S = Structure(33, 39, 33, seed=611)
    WALL = [('blackstone', 4), ('polished_blackstone_bricks', 5), ('cracked_polished_blackstone_bricks', 3), ('basalt', 2)]
    S.cyl(C, C, 11, 0, G, lambda: S.pick(*WALL))
    S.cyl(C, C, 9, 2, G + 9, 'air')
    S.cyl(C, C, 9, 1, 1, lambda: S.pick(('smooth_basalt', 5), ('blackstone', 3), ('soul_soil', 2), ('gravel', 1)))
    for x in range(33):                                        # the paved rim
        for z in range(33):
            d = math.hypot(x - C, z - C)
            if 9.5 < d <= 15.5:
                S.set(x, G, z, S.pick(('polished_blackstone_bricks', 5), ('basalt', 3), ('blackstone', 3), ('cracked_polished_blackstone_bricks', 2)))
                for y in range(G + 1, G + 9):
                    S.air(x, y, z)
            if 9.5 < d <= 10.5 and abs(x - C) > 1:            # a kerb, so nobody walks in by accident; open at the ladder
                S.set(x, G + 1, z, S.pick(('polished_blackstone_brick_wall', 5), ('blackstone_wall', 1)))
    for a in range(0, 360, 30):                                # buttresses down the shaft, and rows of cell bars between them
        t = math.radians(a + 15)
        px, pz = C + round(math.cos(t) * 9), C + round(math.sin(t) * 9)
        for y in range(2, G):
            S.set(px, y, pz, 'polished_basalt' if y % 6 else 'chiseled_polished_blackstone')
        for y in (7, 8, 14, 15):
            t = math.radians(a)
            bx, bz = C + round(math.cos(t) * 10), C + round(math.sin(t) * 10)
            if abs(bx - C) > 1:
                S.set(bx, y, bz, 'iron_bars')
    for y in range(2, G + 1):                                  # the one way out
        S.set(C, y, 6, 'polished_blackstone_bricks')
        S.set(C, y, 7, st('ladder', facing='south'))
    for x in (C - 1, C + 1):
        S.set(x, G + 1, 6, 'polished_blackstone_brick_wall')
        S.set(x, G + 2, 6, st('soul_lantern', hanging='false'))
    for i in range(8):
        a = i * math.pi / 4 + 0.4
        spot(S, C + math.cos(a) * 5.5, 2, C + math.sin(a) * 5.5, 1)
    for a in (45, 135, 225, 315):                              # light at the bottom, and what's left of the last ones
        t = math.radians(a)
        S.set(C + round(math.cos(t) * 8), 2, C + round(math.sin(t) * 7), 'soul_campfire[lit=true]')
    for (x, z) in ((11, 13), (20, 19), (13, 21), (21, 12)):
        S.set(x, 2, z, S.pick(('bone_block', 2), ('skeleton_skull', 1), ('cobweb', 1)))
    S.seal(C, 2, C, 'pit')
    # the armory: a room across the south edge, its front hanging over the drop
    x0, x1, z0, z1, F = 7, 25, 22, 31, G
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            S.set(x, F, z, 'dark_oak_planks' if (x + z) % 5 else 'polished_blackstone')
            edge = x in (x0, x1) or z in (z0, z1)
            for y in range(F + 1, F + 6):
                if not edge:
                    S.air(x, y, z)
                elif y == F + 3 and z == z0 or y == F + 2 and z == z0:
                    S.set(x, y, z, 'iron_bars' if (x - x0) % 4 else log('dark_oak_log'))
                else:
                    S.set(x, y, z, 'deepslate_tiles' if y < F + 3 else 'dark_oak_planks')
            if (x in (x0, x1)) and (z in (z0, z1)) or x == C and z == z1:
                for y in range(F + 1, F + 6):
                    S.set(x, y, z, log('dark_oak_log'))
    for z in (24, 25):                                         # a door on each end
        for x in (x0, x1):
            for y in (F + 1, F + 2, F + 3):
                S.air(x, y, z)
    roof(S, x0 - 1, x1 + 1, z0 - 1, z1 + 1, F + 6, 'deepslate_tile', 'deepslate_tiles', gable='dark_oak_planks', wall_top=F + 6)
    for x in range(x0 + 1, x1):                                # racks along the back wall
        if x in (C - 4, C + 4):
            continue
        S.set(x, F + 1, z1 - 1, stairs('dark_oak', 'south', 'top'))
        S.set(x, F + 3, z1 - 1, S.pick(('tripwire_hook[facing=north]', 3), ('chain', 1), ('lightning_rod[facing=north]', 2), ('air', 1)))
    for x in (C - 4, C + 4):
        chest(S, x, F + 1, z1 - 1, 'north', 3)
        S.set(x, F + 5, z1 - 3, st('lantern', hanging='true'))
    S.set(C, F + 1, 27, 'grindstone[face=floor,facing=north]')
    S.set(C - 2, F + 1, 27, 'anvil[facing=north]')
    S.set(C + 2, F + 1, 27, 'smithing_table')
    S.sign(C, F + 3, z1 - 1, 'north', ['They come out', 'useful,', 'or they do', 'not come out.'], 'dark_oak')
    S.sign(C + 2, F + 2, z0 + 1, 'south', ['', 'DISCIPLINE', '', ''], 'dark_oak')
    return S


def detention():
    """The Detention Center: a gutted concrete block. Two halls of cells wrap a yard, and something hangs in the yard."""
    G, C = 2, 18
    S = Structure(37, 17, 37, seed=612)
    CON = [('light_gray_concrete', 6), ('gray_concrete', 2), ('andesite', 1), ('light_gray_concrete_powder', 1)]
    FL = [('smooth_stone', 5), ('stone', 2), ('gravel', 1), ('crimson_nylium', 1)]
    for x in range(3, 34):
        for z in range(3, 34):
            S.set(x, 0, z, 'netherrack')
            S.set(x, 1, z, 'gray_concrete')
            S.set(x, G, z, S.pick(*FL))
            for y in range(G + 1, G + 14):
                S.air(x, y, z)
    def wall(x, z, h):
        for y in range(G + 1, G + 1 + h):
            S.set(x, y, z, S.pick(*CON))
    for k in range(3, 34):                                     # outside wall, two storeys high where it still stands
        for (x, z) in ((k, 3), (k, 33), (3, k), (33, k)):
            h = 10 - max(0, round(5 * math.sin(k * 0.55 + (x + 2 * z) * 0.11))) - S.r.randint(0, 1)
            wall(x, z, max(4, h))
            if k % 4 == 1:
                for y in (G + 3, G + 7):
                    if S.is_solid(x, y, z):
                        S.set(x, y, z, 'iron_bars')
    for k in range(11, 26):                                    # the yard's wall
        for (x, z) in ((k, 11), (k, 25), (11, k), (25, k)):
            wall(x, z, 6)
            if k % 3 == 0:
                S.set(x, G + 3, z, 'iron_bars')
    for x in range(4, 33):                                     # the ceiling over the halls, fallen in here and there
        for z in range(4, 33):
            if (x < 11 or x > 25 or z < 11 or z > 25) and math.sin(x * 0.7) + math.cos(z * 0.6) < 1.15:
                S.set(x, G + 6, z, S.pick(('smooth_stone', 5), ('smooth_stone_slab[type=top]', 1)))
    for k in (8, 13, 18, 23, 28):                              # cells: stub walls off the east and west outer walls
        for (a, b) in ((4, 6), (30, 32)):
            for x in range(a, b + 1):
                if k != C:
                    wall(x, k, 5)
        for x in (7, 29):
            for z in range(k - 4, k):
                if 8 <= z <= 27 and z % 5 != 1:
                    for y in range(G + 1, G + 5):
                        S.set(x, y, z, 'iron_bars')
    for (x, z) in ((5, 10), (5, 25), (31, 11), (31, 26)):      # beds
        S.set(x, G + 1, z, slab('stone'))
        S.set(x, G + 1, z + 1, slab('stone'))
    for x in range(C - 2, C + 3):                              # way in: north. Way into the yard: south, all the way round
        for y in range(G + 1, G + 5):
            S.air(x, y, 3)
            if abs(x - C) < 2:
                S.air(x, y, 25)
    S.set(C - 1, G + 4, 25, stairs('stone_brick', 'west', 'top'))
    S.set(C + 1, G + 4, 25, stairs('stone_brick', 'east', 'top'))
    for (x, z) in ((7, 6), (29, 6), (7, 30), (29, 30), (C, 29), (10, C), (26, C)):
        S.set(x, G + 5, z, st('redstone_lamp', lit='true') if S.chance(0.6) else 'ochre_froglight')
    # the yard and its womb: a sac slung between the walls, roots down to the ground
    for x in range(12, 25):
        for z in range(12, 25):
            S.set(x, G, z, S.pick(('crimson_nylium', 5), ('gravel', 2), ('nether_wart_block', 1), ('soul_soil', 1)))
    sphere(S, C, G + 8, C, 3.2, lambda: S.pick(*FLESH_V), ry=3.8)
    S.set(C, G + 7, C - 3, 'shroomlight')
    S.set(C - 2, G + 9, C - 2, 'shroomlight')
    for (x, z) in ((11, 11), (25, 11), (11, 25), (25, 25)):
        line(S, (C, G + 9, C), (x, G + 6, z), lambda: S.pick(*FLESH_V))
    for (x, z) in ((C - 1, C + 1), (C + 2, C), (C, C - 2)):
        for y in range(G + 1, G + 6):
            S.setif(x, y, z, 'weeping_vines_plant')
    ground_veins(S, C, C, 6, 8, FLESH_V, (4, 7), y_hi=G)
    S.seal(C, G + 1, C, 'detention')
    for (x, z) in ((C + 1, C + 1), (C - 1, C - 1), (C + 1, C - 1)):   # (out of reach of anyone still in the halls)
        spot(S, x, G + 1, z, 2)
    for (x, z) in ((9, C - 3), (9, C + 4), (27, C - 3), (27, C + 4)):
        spot(S, x, G + 1, z, 1)
    chest(S, C, G + 1, 13, 'south', 2, finger=True)
    # the warden's office, in the far corner of the south hall
    for x in range(26, 33):
        if x != 28:
            wall(x, 28, 5)
    chest(S, 31, G + 1, 31, 'west', 2)
    S.set(29, G + 1, 31, stairs('dark_oak', 'south'))
    S.set(29, G + 1, 30, 'dark_oak_planks')
    S.set(30, G + 1, 30, 'dark_oak_planks')
    S.sign(C + 3, G + 3, 2, 'north', ['JUVENILE', 'DETENTION', 'CENTER', 'keep out'])
    S.set(C + 3, G + 3, 3, 'light_gray_concrete')
    corrupt(S, 4, G, 4, 32, G + 6, 32, 8, 22, FLESH_V)
    return S


def platform():
    """The Station Platform: a subway stop under the soul sand, stairs down from a street entrance, two cars on the track."""
    G, F = 16, 5                                               # F: the platform's floor layer (stand at F + 1)
    S = Structure(41, 27, 41, seed=613)
    TILE = [('white_concrete', 6), ('light_gray_concrete', 2), ('bone_block', 1), ('smooth_quartz', 2)]
    # the hall
    S.fill(2, 0, 6, 38, 13, 32, 'polished_blackstone_bricks')
    S.fill(3, 2, 7, 37, 12, 24, 'air')
    for x in range(2, 39):
        for z in (6, 25):
            for y in range(F + 1, 13):
                S.set(x, y, z, S.pick(*TILE) if y != F + 4 else 'green_concrete')
    for x in range(3, 38):                                     # track bed, then the platform with its yellow line
        for z in range(7, 14):
            S.set(x, 1, z, S.pick(('gravel', 5), ('coarse_dirt', 1), ('soul_soil', 1)))
            S.set(x, 2, z, 'air')
        for z in (8, 12):
            S.set(x, 2, z, 'rail[shape=east_west]')
        for z in range(14, 25):
            for y in range(2, F):
                S.set(x, y, z, 'stone_bricks')
            S.set(x, F, z, 'yellow_concrete' if z == 15 else S.pick(('smooth_stone', 6), ('polished_andesite', 3), ('cracked_stone_bricks', 1)))
    for x in (8, 14, 20, 26, 32):                              # columns, lamps and benches
        for y in range(F + 1, 13):
            S.set(x, y, 21, 'quartz_pillar')
        S.set(x, 12, 18, 'sea_lantern' if x != 14 else 'redstone_lamp[lit=false]')
        S.set(x, 12, 10, 'sea_lantern' if x in (8, 26) else 'smooth_stone')
        if x not in (20,):
            for k in (1, 2):
                S.set(x + k, F + 1, 23, stairs('quartz', 'south'))
    # the two cars, doors open on to the platform
    for (a, b) in ((4, 18), (22, 36)):
        for x in range(a, b + 1):
            for z in range(8, 14):
                S.set(x, 3, z, 'gray_concrete')
                S.set(x, F - 1, z, 'iron_block' if z in (8, 13) else 'gray_concrete')
                S.set(x, F, z, 'light_gray_concrete' if 8 < z < 13 else 'iron_block')
                S.set(x, F + 5, z, 'iron_block' if z in (8, 13) else 'white_concrete')
                for y in range(F + 1, F + 5):
                    edge = z in (8, 13) or x in (a, b)
                    if not edge:
                        S.air(x, y, z)
                    elif y in (F + 2, F + 3) and (x - a) % 4 and not (x in (a, b) and z in (8, 13)):
                        S.set(x, y, z, 'light_gray_stained_glass')
                    else:
                        S.set(x, y, z, 'green_concrete' if y == F + 1 else 'iron_block')
        for d in (a + 3, b - 3):                               # doors
            for x in (d, d + 1):
                for y in range(F + 1, F + 4):
                    S.air(x, y, 13)
        for x in range(a + 1, b):                              # seats, and a car gone wrong
            if (x - a) % 5 not in (0, 3, 4):
                S.set(x, F + 1, 9, stairs('dark_prismarine', 'north'))
        S.set((a + b) // 2, F + 5, 10, 'sea_lantern')
        chest(S, a + 1 if a == 4 else b - 1, F + 1, 11, 'east' if a == 4 else 'west', 2)
        spot(S, a + 4, F + 1, 11, 2)
        spot(S, b - 4, F + 1, 11, 2)
    # the ticket office behind the platform
    S.fill(26, F, 25, 37, F + 6, 31, 'white_concrete')
    S.fill(27, F + 1, 26, 36, F + 5, 30, 'air')
    S.fill(27, F, 26, 36, F, 30, 'polished_andesite')
    for x in range(29, 34):
        S.set(x, F + 2, 25, 'light_gray_stained_glass_pane')
        S.set(x, F + 3, 25, 'light_gray_stained_glass_pane')
        S.set(x, F + 1, 26, slab('dark_oak', 'top'))
    for y in range(F + 1, F + 4):
        S.air(36, y, 25)
    chest(S, 28, F + 1, 30, 'north', 2)
    S.set(31, F + 5, 28, 'sea_lantern')
    S.sign(31, F + 4, 24, 'north', ['', 'TICKETS', '', ''])
    # stairs up to the street: x 5..8, from (z 25, F) up to (z 36, G)
    for i in range(0, G - F + 1):
        z, y = 25 + i, F + i
        for x in range(4, 10):
            for yy in range(max(0, y - 2), min(26, y + 7)):
                if x in (4, 9) or yy < y or yy > y + 4:
                    if yy <= G:
                        S.set(x, yy, z, 'polished_blackstone_bricks' if x in (4, 9) else 'stone_bricks')
                else:
                    S.air(x, yy, z)
            if 4 < x < 9:
                S.set(x, y, z, stairs('polished_andesite', 'south'))
        if i % 4 == 2:
            S.set(9, y + 3, z, 'sea_lantern')
    for x in range(2, 12):                                     # the street entrance
        for z in range(26, 41):
            if S.get(x, G, z) is None:
                S.set(x, G, z, S.pick(('smooth_stone', 4), ('gravel', 1), ('soul_soil', 2)))
    for z in range(30, 37):
        for x in (4, 9):
            S.set(x, G + 1, z, 'green_concrete')
            S.set(x, G + 2, z, 'light_gray_stained_glass_pane')
    for (x, z) in ((4, 30), (9, 30), (4, 37), (9, 37)):
        for y in range(G + 1, G + 5):
            S.set(x, y, z, 'iron_block')
    for x in range(3, 11):
        for z in range(29, 39):
            S.set(x, G + 5, z, 'green_concrete' if x in (3, 10) or z in (29, 38) else 'light_gray_stained_glass')
    S.set(6, G + 5, 37, 'sea_lantern')
    S.sign(6, G + 5, 39, 'south', ['', 'SUBWAY', 'platform 1', ''])
    for x in (7, 11, 17, 23, 29, 35):
        spot(S, x, F + 1, 18, 1)
    for x in (17, 23):
        spot(S, x, F + 1, 23, 1)
    S.seal(20, F + 1, 19, 'platform')
    for (x, z) in ((20, 6), (10, 6), (30, 6)):
        S.sign(x, F + 5, z + 1, 'south', ['', 'the last train', 'has left', ''])
    corrupt(S, 3, 2, 7, 37, 12, 24, 5, 24, MIASMA_V)
    return S


MIASMA_V = [('sculk', 5), ('crying_obsidian', 1), ('blackstone', 1)]


# ================================================================= the End

def parade():
    """The Night Parade Shrine: a road of torii into a courtyard. Three drums, three waves, three chests."""
    G, C = 2, 20
    S = Structure(41, 19, 41, seed=614)
    PAVE = [('purpur_block', 3), ('end_stone_bricks', 5), ('polished_blackstone_bricks', 1)]
    for x in range(41):
        for z in range(41):
            court = abs(x - C) <= 15 and 11 <= z <= 38
            if court or abs(x - C) <= 3 and z < 11:
                S.set(x, 0, z, 'end_stone')
                S.set(x, 1, z, 'end_stone')
                S.set(x, G, z, S.pick(*PAVE))
                for y in range(G + 1, G + 9):
                    S.air(x, y, z)
    for z, half in ((1, 3), (5, 3), (9, 4)):
        torii(S, C, z, G, half, 7)
    for z in (3, 7):
        for x in (C - 3, C + 3):
            S.set(x, G + 1, z, 'polished_blackstone_wall')
            S.set(x, G + 2, z, st('soul_lantern', hanging='false'))
    for x in range(C - 15, C + 16):                            # a low wall with a tiled cap
        for z in range(11, 39):
            if (x in (C - 15, C + 15) or z in (11, 38)) and not (z == 11 and abs(x - C) <= 3):
                S.set(x, G + 1, z, 'end_stone_bricks')
                S.set(x, G + 2, z, 'end_stone_bricks')
                S.set(x, G + 3, z, slab('deepslate_tile'))
    for (x, z) in ((C - 11, 15), (C + 11, 15), (C - 11, 27), (C + 11, 27)):
        lantern_toro(S, x, G + 1, z, 'andesite', 'soul_lantern')
    for a in range(0, 360, 5):                                 # the parade's circle worn into the court
        t = math.radians(a)
        S.set(C + round(math.cos(t) * 8), G, 21 + round(math.sin(t) * 8), 'crying_obsidian' if a % 45 == 0 else 'polished_blackstone')
    # the shrine hall at the back, raised two steps
    x0, x1, z0, z1 = C - 7, C + 7, 30, 37
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            S.set(x, G + 1, z, stairs('polished_blackstone', 'south') if z == z0 else 'polished_blackstone')
            if z > z0:
                for y in range(G + 2, G + 7):
                    S.air(x, y, z)
            if z == z1 or x in (x0, x1) and z > z0 + 1:
                for y in range(G + 2, G + 6):
                    S.set(x, y, z, 'crimson_planks' if y < G + 5 else 'red_nether_bricks')
    for x in (x0, C - 3, C + 3, x1):
        for y in range(G + 2, G + 6):
            S.set(x, y, z0 + 2, log('crimson_stem'))
    roof(S, x0 - 2, x1 + 2, z0 - 0, z1 + 1, G + 6, 'deepslate_tile', 'deepslate_tiles', gable='crimson_planks', wall_top=G + 6)
    for x in range(C - 2, C + 3):                              # shimenawa: a rope with paper on it
        S.set(x, G + 5, z0 + 2, 'chain[axis=x]')
    for x in (C - 2, C + 2):
        S.set(x, G + 4, z0 + 2, st('soul_lantern', hanging='true'))
    for x in (C - 5, C + 5):
        talisman(S, x, G + 4, z1 - 1, 'north')
        S.set(x, G + 2, z1 - 1, 'decorated_pot')
    # three drums; three chests
    for (x, z, f) in ((C - 13, 21, 'east'), (C + 13, 21, 'west')):
        S.set(x, G + 1, z - 1, 'crimson_fence')
        S.set(x, G + 1, z + 1, 'crimson_fence')
        S.set(x, G + 2, z, 'barrel[facing=%s]' % f)
        S.set(x, G + 1, z, 'crimson_planks')
    chest(S, C - 13, G + 1, 24, 'east', 1)
    chest(S, C + 13, G + 1, 24, 'west', 2)
    chest(S, C, G + 2, z1 - 1, 'north', 3)
    S.sign(C - 14, G + 2, 23, 'east', ['', 'first drum', '', ''], 'crimson')
    S.sign(C + 14, G + 2, 23, 'west', ['', 'second drum', '', ''], 'crimson')
    S.seal(C, G + 1, 21, 'parade')
    for i in range(8):
        a = i * math.pi / 4
        spot(S, C + math.cos(a) * 7, G + 1, 21 + math.sin(a) * 6, 1)
    return S


def colony():
    """The Colony Barrier: a sealed dome with a slice of a dead city street inside it."""
    G, C, R = 2, 16, 14
    S = Structure(33, 19, 33, seed=615)
    B = 'jjk:colony_barrier[open=false]'
    for x in range(33):
        for z in range(33):
            d = math.hypot(x - C, z - C)
            if d <= R + 0.5:
                S.set(x, 0, z, B)                              # nobody digs out (or in)
                S.set(x, 1, z, 'end_stone')
                road = abs(x - C) <= 3
                S.set(x, G, z, ('white_concrete' if x == C and z % 4 < 2 else S.pick(('gray_concrete', 5), ('black_concrete', 2), ('gravel', 1))) if road
                      else S.pick(('smooth_stone', 5), ('andesite', 2), ('end_stone', 2)))
                for y in range(G + 1, G + R):
                    if math.sqrt(d * d + (y - G) ** 2) <= R - 0.5:
                        S.air(x, y, z)
    for x in range(33):
        for y in range(0, 19):
            for z in range(33):
                d = math.sqrt((x - C) ** 2 + (max(0, y - G)) ** 2 + (z - C) ** 2)
                if R - 0.5 < d <= R + 0.6:
                    door = z < C and abs(x - C) <= 1 and G < y <= G + 3
                    S.set(x, y, z, 'jjk:colony_barrier[open=true]' if door else B)
    for x in range(C - 1, C + 2):                              # a doorstep
        S.set(x, G, 1, 'polished_blackstone')
        S.set(x, G, 0, 'polished_blackstone')
        S.set(x, 1, 1, 'end_stone')
        S.set(x, 0, 1, 'end_stone')
    def tower(x0, z0, w, d, h):                                # what's left of the buildings: cover to fight round
        for x in range(x0, x0 + w):
            for z in range(z0, z0 + d):
                if math.hypot(x - C, z - C) > R - 2:
                    continue
                top_ = h - round(1.6 * math.sin(x * 1.3 + z))
                for y in range(G + 1, G + 1 + top_):
                    if math.sqrt((x - C) ** 2 + (z - C) ** 2 + (y - G) ** 2) < R - 2:
                        S.set(x, y, z, 'light_gray_stained_glass' if y % 3 == 0 and x in (x0, x0 + w - 1) else S.pick(('light_gray_concrete', 4), ('stone', 1), ('cracked_stone_bricks', 1)))
    tower(5, 7, 4, 3, 6)
    tower(23, 9, 4, 4, 7)
    tower(6, 20, 3, 4, 5)
    tower(22, 22, 4, 3, 5)
    for (x, z) in ((C - 5, 8), (C + 5, 24)):                   # street lamps
        for y in range(G + 1, G + 5):
            S.set(x, y, z, 'polished_blackstone_wall')
        S.set(x, G + 5, z, 'sea_lantern')
    for x in range(C - 2, C + 3):                              # the plinth in the middle
        for z in range(C - 2, C + 3):
            S.set(x, G + 1, z, slab('polished_blackstone') if max(abs(x - C), abs(z - C)) == 2 else 'polished_blackstone')
    S.seal(C, G + 2, C, 'colony')
    chest(S, C - 1, G + 2, C, 'west', 1)
    chest(S, C + 1, G + 2, C, 'east', 1)
    for (x, z) in ((C, C + 8), (C - 7, C - 2), (C + 7, C + 3), (C - 5, C + 6)):
        spot(S, x, G + 1, z, 1)
    return S


def warehouse():
    """The Cursed Warehouse: an entry hall with a night watch, then a vault of shelves wrapped in talismans."""
    G, C = 2, 18
    S = Structure(37, 15, 37, seed=616)
    WALL = [('deepslate_bricks', 5), ('deepslate_tiles', 2), ('cracked_deepslate_bricks', 1)]
    x0, x1, z0, z1, H = 3, 33, 3, 34, 8
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            S.set(x, 0, z, 'end_stone')
            S.set(x, 1, z, 'deepslate')
            S.set(x, G, z, 'polished_deepslate' if (x + z) % 2 else 'polished_blackstone')
            edge = x in (x0, x1) or z in (z0, z1)
            for y in range(G + 1, G + H):
                S.set(x, y, z, S.pick(*WALL)) if edge else S.air(x, y, z)
            S.set(x, G + H, z, 'deepslate_tiles')
            if edge:
                S.set(x, G + H + 1, z, 'deepslate_tile_wall' if (x + z) % 2 else 'deepslate_tiles')
    for x in range(x0, x1 + 1, 6):                             # pilasters outside
        for y in range(G, G + H + 3):
            S.set(x, y, z0 - 1, 'polished_blackstone_bricks')
    for x in range(C - 1, C + 2):                              # the way in
        for y in range(G + 1, G + 5):
            S.air(x, y, z0)
        for z in (0, 1, 2):
            S.set(x, G, z, 'polished_blackstone')
            S.set(x, 1, z, 'end_stone')
            S.set(x, 0, z, 'end_stone')
    S.sign(C + 2, G + 3, z0 - 1, 'north', ['', 'CURSED OBJECTS', 'no removal', ''], 'dark_oak')
    talisman(S, C - 2, G + 4, z0 - 1, 'north')
    # the hall: crates and a front desk
    for (x, z, h) in ((6, 6, 2), (7, 6, 1), (6, 7, 1), (30, 6, 2), (29, 6, 1), (30, 12, 1), (6, 12, 2), (11, 13, 1), (25, 13, 2)):
        for y in range(h):
            S.set(x, G + 1 + y, z, S.pick(('barrel[facing=up]', 1), ('dark_oak_planks', 2), ('stripped_dark_oak_log', 1)))
    for x in range(C + 4, C + 8):
        S.set(x, G + 1, 7, 'dark_oak_planks')
    S.set(C + 5, G + 2, 7, 'lectern[facing=north]')
    for (x, z) in ((10, 8), (26, 8), (10, 13), (26, 13)):
        S.set(x, G + H - 1, z, st('soul_lantern', hanging='true'))
    # the vault wall and its door: iron and paper
    for x in range(x0 + 1, x1):
        for y in range(G + 1, G + H):
            door = abs(x - C) <= 1 and y <= G + 4
            if not door:
                S.set(x, y, 16, 'polished_blackstone_bricks' if abs(x - C) > 3 else 'iron_block')
    for x in (C - 3, C - 2, C + 2, C + 3):
        for y in (G + 5, G + 3):
            talisman(S, x, y, 15, 'north')
            talisman(S, x, y, 17, 'south')
    # rows of shelves with paper hung on them
    for z in (20, 24, 28):
        for (a, b) in ((6, 13), (23, 30)):
            for x in range(a, b + 1):
                S.set(x, G + 1, z, 'dark_oak_planks')
                S.set(x, G + 2, z, S.pick(('decorated_pot', 3), ('chiseled_bookshelf[facing=north]', 2), ('skeleton_skull', 1), ('candle[candles=3,lit=false]', 1), ('air', 1)))
                S.set(x, G + 3, z, slab('dark_oak', 'top'))
                if S.chance(0.45):
                    S.set(x, G + 4, z, S.pick(('decorated_pot', 1), ('barrel[facing=up]', 1), ('amethyst_block', 1)))
                if x % 2 == 0:
                    talisman(S, x, G + 1, z - 1, 'north')
                    talisman(S, x, G + 1, z + 1, 'south')
    for z in (22, 26, 30):
        for x in (9, C, 27):
            S.set(x, G + H - 1, z, st('soul_lantern', hanging='true'))
    for z in range(17, 33):                                    # an aisle of dark glass to the back
        S.set(C - 2, G, z, 'purple_stained_glass' if z % 3 else 'crying_obsidian')
        S.set(C + 2, G, z, 'purple_stained_glass' if z % 3 else 'crying_obsidian')
    for x in range(C - 3, C + 4):
        S.set(x, G + 1, 32, 'polished_blackstone')
        S.set(x, G + 1, 31, stairs('polished_blackstone', 'south'))
        talisman(S, x, G + 6, 33, 'north')
    for (x, f) in ((C - 2, 'north'), (C, 'north'), (C + 2, 'north')):
        chest(S, x, G + 2, 32, f, 2)
    S.seal(C, G + 1, 18, 'warehouse')
    for (x, z) in ((9, 9), (27, 9), (C - 5, 12), (C + 5, 12)):
        spot(S, x, G + 1, z, 1)
    for (x, z) in ((C - 4, 27), (C + 4, 27), (C, 28)):
        spot(S, x, G + 1, z, 2)
    return S


# ================================================================= boss sites

def cocoon():
    """The Hatching Cocoon: a clearing in the crimson forest under a ribcage of roots, with something slung in the middle."""
    G, C = 3, 20
    S = Structure(41, 30, 41, seed=617)
    GROUND = [('crimson_nylium', 8), ('nether_wart_block', 2), ('soul_soil', 1), ('netherrack', 2)]
    for x in range(41):
        for z in range(41):
            d = math.hypot(x - C, z - C)
            if d <= 19:
                for y in range(0, G):
                    S.set(x, y, z, 'netherrack')
                S.set(x, G, z, S.pick(*GROUND))
                for y in range(G + 1, G + 22):
                    if math.hypot(d, (y - G) * 0.75) < 18.5:
                        S.air(x, y, z)
    for i in range(8):                                         # ribs: roots curling in overhead to hold it up
        a = i * math.pi / 4 + 0.2
        pts = []
        for k in range(13):
            t = k / 12
            rad = 18 * math.cos(t * math.pi / 2) ** 0.7 + 1.5
            pts.append((C + math.cos(a + t * 0.35) * rad, G + 1 + 23 * math.sin(t * math.pi / 2), C + math.sin(a + t * 0.35) * rad))
        for p, q in zip(pts, pts[1:]):
            line(S, p, q, lambda: S.pick(('crimson_hyphae', 4), ('nether_wart_block', 2), ('bone_block', 1)), thick=1.0 if p[1] < G + 9 else 0)
        S.set(C + math.cos(a) * 15, G + 1, C + math.sin(a) * 15, 'shroomlight')
        dangle(S, round(C + math.cos(a + 0.2) * 9), G + 17, round(C + math.sin(a + 0.2) * 9), S.r.randint(3, 7), 'shroomlight' if i % 2 else 'weeping_vines', 'weeping_vines_plant')
    # the cocoon: a banded husk, split down the north face
    for y in range(G + 8, G + 21):
        t = (y - (G + 14)) / 6.5
        rad = 3.6 * math.sqrt(max(0.05, 1 - t * t)) * (1.0 if t < 0 else 0.85)
        for x in range(C - 5, C + 6):
            for z in range(C - 5, C + 6):
                d = math.hypot(x - C, z - C)
                if d <= rad + 0.3:
                    split = z < C and abs(x - C) <= 1 and G + 10 < y < G + 18
                    S.set(x, y, z, ('black_concrete' if d > rad - 1.6 else 'air') if split and d > rad - 1.6
                          else S.pick(('bone_block', 3), ('white_terracotta', 3), ('stripped_birch_wood', 2)) if y % 3 else 'crimson_hyphae')
    line(S, (C, G + 20, C), (C, G + 25, C), 'crimson_hyphae', 1.0)
    for i in range(5):                                         # threads
        a = i * math.tau / 5
        line(S, (C + math.cos(a) * 3, G + 15, C + math.sin(a) * 3), (C + math.cos(a) * 11, G + 19, C + math.sin(a) * 11), 'cobweb')
    ground_veins(S, C, C, 16, 10, [('nether_wart_block', 3), ('crimson_hyphae', 1)], (8, 16), y_hi=G)
    for (x, z) in ((9, 14), (30, 13), (12, 30), (31, 28), (20, 6), (21, 34)):   # stumps to break his line
        for y in range(G + 1, G + 1 + S.r.randint(2, 4)):
            S.set(x, y, z, 'crimson_hyphae')
            S.set(x + 1, y, z, 'crimson_hyphae')
    for x in range(3, 38):
        for z in range(3, 38):
            if S.get(x, G, z) == 'crimson_nylium' and S.get(x, G + 1, z) == 'air' and math.hypot(x - C, z - C) > 5 and S.chance(0.1):
                S.set(x, G + 1, z, S.pick(('crimson_roots', 6), ('crimson_fungus', 2)))
    S.seal(C, G + 1, C, 'cocoon')
    return S


def pavilion():
    """The Floating Pavilion: a Heian garden on an island in the air. A curl of stones climbs to it from the ground."""
    G, C, F = 2, 22, 18                                        # F: the island's floor layer
    S = Structure(45, 43, 45, seed=618)
    R = 15
    for y in range(F - 11, F + 1):                             # the island: flat on top, tapering below
        t = (F - y) / 11
        rad = R * (1 - t) ** 0.6 + 0.4
        for x in range(45):
            for z in range(45):
                d = math.hypot(x - C, z - C)
                if d <= rad + math.sin(x * 1.1 + y) * 0.5 * (y < F):
                    S.set(x, y, z, S.pick(('end_stone', 6), ('end_stone_bricks', 1), ('calcite', 1)) if y < F
                          else S.pick(('moss_block', 14), ('end_stone', 1), ('calcite', 1)))
    a0 = -math.pi / 2 - 1.73                                   # the way up: half a block a step, four wide
    for x in range(45):
        for z in range(45):
            d, i = math.hypot(x - C, z - C), int(((math.atan2(z - C, x - C) - a0) % math.tau) * 18.5)
            if 16.5 <= d < 20.5 and i < 32:
                S.set(x, G + 1 + i // 2, z, slab('end_stone_brick', 'top' if i % 2 else 'bottom'))
                if i % 8 == 4 and d >= 19.8:
                    S.set(x, G + 2 + i // 2, z, 'end_rod[facing=up]')
    for z in range(C - 21, C - 12):                            # and across on to the island
        for x in range(C - 1, C + 3):
            S.set(x, F, z, 'end_stone_bricks')
    torii(S, C, C - 12, F, 3, 7)
    for z in range(C - 14, C + 5):                             # a white gravel path
        for x in range(C - 1, C + 2):
            S.set(x, F, z, S.pick(('white_concrete_powder', 4), ('calcite', 2)))
    # the hall at the back: open on three sides, red posts, a heavy tiled roof
    x0, x1, z0, z1 = C - 7, C + 7, C + 4, C + 11
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if math.hypot(x - C, z - C) <= R + 1:
                S.set(x, F + 1, z, 'cherry_planks' if z > z0 else stairs('cherry', 'south'))
                S.set(x, F, z, 'end_stone')
    for x in (x0, C - 2, C + 2, x1):
        for z in (z0 + 1, z1 - 1):
            for y in range(F + 1, F + 7):
                S.set(x, y, z, log('stripped_mangrove_log'))
    for x in range(x0 + 1, x1):
        for y in range(F + 2, F + 6):
            if x not in (C - 2, C + 2):
                S.set(x, y, z1 - 1, 'white_stained_glass_pane' if (x + y) % 3 else 'cherry_trapdoor[facing=north,half=bottom,open=true]')
    roof(S, x0 - 3, x1 + 3, z0 - 2, z1 + 2, F + 7, 'deepslate_tile', 'deepslate_tiles', gable='white_terracotta', wall_top=F + 7)
    for x in (C - 5, C + 5):
        S.set(x, F + 6, z0 + 3, st('lantern', hanging='true'))
    # the basin of quicksilver in the court, and streams running from it
    for x in range(C - 4, C + 5):
        for z in range(C - 6, C + 3):
            d = math.hypot(x - C, z - (C - 2))
            if d <= 2.4:
                S.set(x, F, z, 'iron_block')
            elif d <= 3.4:
                S.set(x, F, z, 'polished_diorite')
    for (dx, dz) in ((-1, -0.4), (1, -0.3), (-0.8, 0.7), (0.9, 0.6)):
        for k in range(4, 11):
            x, z = C + dx * k, C - 2 + dz * k + math.sin(k)
            if math.hypot(x - C, z - C) < R - 1 and S.get(round(x), F, round(z)) is not None and 'cherry' not in str(S.get(round(x), F + 1, round(z))):
                S.set(x, F, z, 'iron_block' if k % 3 else 'light_gray_concrete')
    for (x, z) in ((C - 10, C - 5), (C + 10, C - 4)):          # two cherry trees at the edge
        oak_tree(S, x, F + 1, z, 5, 3, 'cherry_log', 'cherry_leaves')
    for (x, z) in ((C - 4, C - 9), (C + 4, C - 9), (C - 11, C + 3), (C + 11, C + 3)):
        lantern_toro(S, x, F + 1, z)
    for x in range(C - R, C + R + 1):
        for z in range(C - R, C + R + 1):
            if S.get(x, F, z) == 'moss_block' and S.get(x, F + 1, z) is None:
                S.set(x, F + 1, z, S.pick(('air', 24), ('pink_petals[flower_amount=3]', 2), ('moss_carpet', 1), ('azalea', 1)))
    S.seal(C, F + 1, C - 2, 'pavilion')
    return S


ALL = [pit, detention, platform, parade, colony, warehouse, cocoon, pavilion]

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '../src/main/resources/data/jjk/structure')
    for f in ALL:
        S = f()
        print(f.__name__, *S.save(os.path.join(out, f.__name__ + '.nbt')))
