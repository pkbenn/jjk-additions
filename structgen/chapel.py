"""
The Ruined Cathedral: where a promise was made, and where Rika waits. A great stone church gone to ruin: a tall nave
with arcades and side aisles, flying buttresses, a bell tower with a slate spire you can see for miles. The nave roof
has fallen in over the front half; something tore three great gashes through the east wall and furrowed the ground
outside. At the far end a round apse: the altar with the seal, red curtains, a great ring of gold. Pink and violet
crystal creeps out from it over the stone. A graveyard behind wrought iron, with a mausoleum.
Ground layer at template y=2 (two foundation layers below). Uses Macaw's Roofs / Fences / Paths / Windows,
Handcrafted and Chipped.
"""
import math
from sg import *

G = 2
SX, SY, SZ = 59, 60, 79
CX = 30
NX0, NX1 = 22, 38            # the nave's walls (arcades below, clerestory above)
AX0, AX1 = 15, 45            # the aisles' outer walls
Z0, Z1 = 18, 62              # front wall, start of the apse
AR = 8                       # apse radius (centre CX, Z1)
AISLE_TOP = G + 8
TOP = G + 21                 # top of the nave walls
FALLEN = range(Z0 + 1, Z0 + 20)
RIKA = [('crying_obsidian', 3), ('chipped:crying_obsidian_bricks', 2), ('amethyst_block', 2), ('purple_terracotta', 1),
        ('magenta_terracotta', 1)]


def stone(S):
    return S.pick(('stone_bricks', 6), ('chipped:offset_stone_bricks', 2), ('chipped:massive_stone_bricks', 1),
                  ('chipped:rounded_stone_bricks', 1), ('mossy_stone_bricks', 3), ('cracked_stone_bricks', 2))


def trim(S):
    return S.pick(('chipped:pillar_stone_bricks', 3), ('chiseled_stone_bricks', 1))


def lancet(S, x, z, y0, h, colour, axis='z'):
    """A tall arched window of leaded glass; some panes broken out. axis: the direction the wall runs."""
    for y in range(y0, y0 + h):
        S.set(x, y, z, 'air' if S.chance(0.18) else f'chipped:arched_{colour}_stained_glass_pillar')
    S.set(x, y0 - 1, z, 'chipped:pillar_stone_bricks')
    S.set(x, y0 + h, z, 'chiseled_stone_bricks')


def rose(S, cx, cy, z, r, glass):
    for x in range(cx - r - 1, cx + r + 2):
        for y in range(cy - r - 1, cy + r + 2):
            d = math.hypot(x - cx, y - cy)
            if d <= r + 0.5:
                spoke = (x == cx or y == cy or abs(x - cx) == abs(y - cy)) and d > 0.5
                S.set(x, y, z, 'chipped:pillar_stone_bricks' if spoke and d < r - 0.5 else ('air' if S.chance(0.1) else glass(d)))
            elif d <= r + 1.3:
                S.set(x, y, z, 'chiseled_stone_bricks')


def square_spire(S, cx, cz, y0, hw, h, mat='deepslate_tiles'):
    """A slender four-sided spire: shrinking rings of slate, stairs on the edges, a cross of iron on top."""
    for i in range(h):
        w = hw * (1 - i / h)
        iw = int(round(w))
        for x in range(cx - iw, cx + iw + 1):
            for z in range(cz - iw, cz + iw + 1):
                if max(abs(x - cx), abs(z - cz)) == iw:
                    S.set(x, y0 + i, z, mat)
        if iw >= 1:
            for x in range(cx - iw, cx + iw + 1):
                S.set(x, y0 + i, cz - iw - 1, stairs('deepslate_tile', 'south')) if (i % 3 == 0) else None
                S.set(x, y0 + i, cz + iw + 1, stairs('deepslate_tile', 'north')) if (i % 3 == 0) else None
            for z in range(cz - iw, cz + iw + 1):
                S.set(cx - iw - 1, y0 + i, z, stairs('deepslate_tile', 'east')) if (i % 3 == 0) else None
                S.set(cx + iw + 1, y0 + i, z, stairs('deepslate_tile', 'west')) if (i % 3 == 0) else None
    S.set(cx, y0 + h, cz, 'iron_bars')
    S.set(cx, y0 + h + 1, cz, 'iron_bars')
    S.set(cx, y0 + h + 2, cz, 'iron_bars')
    S.set(cx - 1, y0 + h + 1, cz, 'iron_bars')
    S.set(cx + 1, y0 + h + 1, cz, 'iron_bars')
    S.set(cx, y0 + h + 3, cz, 'lightning_rod')


def build(seed=31):
    S = Structure(SX, SY, SZ, seed)
    r = S.r

    # ------------------------------------------------------------ the ground
    for x in range(1, SX - 1):
        for z in range(0, SZ - 1):
            if z < 8 and abs(x - CX) > 9:
                continue
            S.clear(x, G + 1, z, x, SY - 1, z)
            S.set(x, 0, z, 'dirt')
            S.set(x, 1, z, 'dirt')
            S.set(x, G, z, S.pick(('grass_block', 14), ('coarse_dirt', 1)))
    for z in range(0, Z0 + 1):   # the approach
        for x in range(CX - 3, CX + 4):
            S.set(x, G, z, S.pick(('mcwpaths:andesite_flagstone', 5), ('mcwpaths:andesite_strewn_rocky_path', 2), ('mossy_cobblestone', 1)))
    for x in (CX - 5, CX + 5):   # gate pillars, the gates hanging open
        for y in range(G + 1, G + 5):
            S.set(x, y, 4, stone(S) if y < G + 4 else 'chipped:pillar_stone_bricks')
        S.set(x, G + 5, 4, 'chiseled_stone_bricks')
        S.set(x, G + 6, 4, st('chipped:checkered_iron_lantern', hanging='false'))
    for x in (CX - 4, CX - 3, CX + 3):
        S.set(x, G + 1, 4, st('mcwfences:majestic_metal_fence_gate', facing='north', fencepart='bottom', hinge='left', open='false'))
        S.set(x, G + 2, 4, st('mcwfences:majestic_metal_fence_gate', facing='north', fencepart='top', hinge='left', open='false'))

    # ------------------------------------------------------------ floors
    def in_apse(x, z):
        return z > Z1 and math.hypot(x - CX, z - Z1) <= AR + 0.5
    for x in range(AX0, AX1 + 1):
        for z in range(Z0, Z1 + AR + 2):
            if z <= Z1 or in_apse(x, z) and NX0 <= x <= NX1:
                S.set(x, G - 1, z, 'stone')
                S.set(x, G, z, S.pick(('mcwpaths:andesite_square_paving', 4), ('polished_andesite', 2), ('cracked_stone_bricks', 1)))

    # ------------------------------------------------------------ the aisles' outer walls, with buttress piers
    for z in range(Z0, Z1 + 1):
        for x in (AX0, AX1):
            for y in range(G + 1, AISLE_TOP + 1):
                S.set(x, y, z, trim(S) if (z - Z0) % 5 == 0 else stone(S))
    for x in range(AX0, AX1 + 1):
        for z in (Z0, Z1):
            if NX0 < x < NX1:
                continue
            for y in range(G + 1, AISLE_TOP + 1):
                S.set(x, y, z, stone(S))
    for k, z in enumerate(range(Z0 + 2, Z1 - 1, 5)):   # aisle windows
        for x in (AX0, AX1):
            lancet(S, x, z + 1, G + 3, 4, 'white' if k % 2 else 'pink')
    # ------------------------------------------------------------ the nave: arcades below, clerestory above
    for z in range(Z0, Z1 + 1):
        for x in (NX0, NX1):
            for y in range(G + 1, TOP + 1):
                pier = (z - Z0) % 5 == 0
                arch = not pier and y <= G + 9 - (1 if (z - Z0) % 5 in (1, 4) else 0)
                S.set(x, y, z, 'air' if arch else (trim(S) if pier else stone(S)))
    for k, z in enumerate(range(Z0 + 2, Z1 - 1, 5)):   # clerestory windows
        for x in (NX0, NX1):
            lancet(S, x, z + 1, G + 15, 5, 'pink' if k % 2 else 'white')
    # the front: nave gable with a rose window and a portal
    for x in range(NX0, NX1 + 1):
        h = TOP + 9 - abs(x - CX)
        for y in range(G + 1, h + 1):
            S.set(x, y, Z0, trim(S) if abs(x - CX) == 8 else stone(S))
    for y in range(G + 1, G + 8):   # the portal: a tall pointed doorway, columns either side
        for x in range(CX - 2, CX + 3):
            if y <= G + 5 or (y == G + 6 and abs(x - CX) <= 1) or (y == G + 7 and x == CX):
                S.air(x, y, Z0)
        for x in (CX - 3, CX + 3):
            S.set(x, y, Z0 - 1, 'chipped:pillar_stone_bricks')
    S.set(CX, G + 8, Z0 - 1, 'chiseled_stone_bricks')
    rose(S, CX, G + 18, Z0, 5, lambda d: 'chipped:ornate_white_stained_glass' if d > 3.5 else 'chipped:ornate_pink_stained_glass' if d > 1.5 else 'chipped:ornate_magenta_stained_glass')
    lancet(S, CX - 4, Z0, G + 9, 5, 'white')
    lancet(S, CX + 4, Z0, G + 9, 5, 'white')

    # ------------------------------------------------------------ the apse: round end, tall windows, a half-cone roof
    for x in range(CX - AR - 1, CX + AR + 2):
        for z in range(Z1, Z1 + AR + 2):
            d = math.hypot(x - CX, z - Z1)
            if AR - 0.5 < d <= AR + 0.6 and z > Z1:
                for y in range(G + 1, TOP + 1):
                    S.set(x, y, z, stone(S))
    for k in range(7):   # lancets round the apse
        a = math.pi * (k + 0.5) / 7
        x, z = round(CX + math.cos(a) * AR), round(Z1 + math.sin(a) * AR)
        lancet(S, x, z, G + 6, 8, 'magenta' if k == 3 else 'pink' if k % 2 else 'white')
    for i in range(AR + 2):
        rad = AR + 1 - i
        for x in range(CX - rad - 1, CX + rad + 2):
            for z in range(Z1, Z1 + rad + 2):
                d = math.hypot(x - CX, z - Z1)
                if rad - 0.5 < d <= rad + 0.5:
                    a = math.atan2(z - Z1, x - CX)
                    f = 'north' if a > math.pi * 0.75 or a < math.pi * 0.25 and False else None
                    ca, sa = math.cos(a), math.sin(a)
                    f = ('west' if ca > 0 else 'east') if abs(ca) > abs(sa) else 'north'
                    S.set(x, TOP + 1 + i, z, mroof('deepslate', f))

    # ------------------------------------------------------------ roofs: aisles lean against the nave; the nave roof fell in at the front
    def nave_hole(x, z):
        if z in FALLEN:
            row = min(x - (NX0 - 1), (NX1 + 1) - x)
            return row > (5 if z >= FALLEN[-1] - 2 else 2) or S.chance(0.35)
        return S.chance(0.03)
    for z in range(Z0 - 1, Z1 + 1):
        for i, x in enumerate(range(AX0 - 1, NX0)):
            if not (z in FALLEN and S.chance(0.35)):
                S.set(x, AISLE_TOP + 1 + i, z, mroof('deepslate', 'east'))
        for i, x in enumerate(range(AX1 + 1, NX1, -1)):
            if not (z in FALLEN and S.chance(0.35)):
                S.set(x, AISLE_TOP + 1 + i, z, mroof('deepslate', 'west'))
    gable_z(S, NX0 - 1, NX1 + 1, Z0 - 1, Z1, TOP + 1, 'deepslate', skip=nave_hole)
    for z in range(Z0 + 2, Z0 + 20, 4):   # bare rafters where it fell
        for x in range(NX0, NX1 + 1):
            if S.chance(0.85):
                S.set(x, TOP + 1, z, log('dark_oak_log', 'x'))
    for _ in range(110):   # fallen slates and rubble
        x, z = r.randint(AX0 + 1, AX1 - 1), r.randint(Z0 + 1, Z0 + 21)
        if abs(x - CX) <= 1 and S.chance(0.7):
            continue
        S.set(x, G + 1, z, S.pick(('cobblestone', 2), ('gravel', 2), (slab('deepslate_tile'), 3), ('cobblestone_slab', 2),
                                  (mroof('deepslate', r.choice(['north', 'south', 'east', 'west'])), 2)))
    # flying buttresses: piers outside the aisles, arms leaping up to the clerestory
    for z in range(Z0 + 5, Z1, 5):
        for side in (-1, 1):
            px = AX0 - 3 if side < 0 else AX1 + 3
            for y in range(G + 1, G + 13):
                for dx in (0, side * -1):
                    S.set(px + dx, y, z, trim(S) if y in (G + 1, G + 12) else stone(S))
            S.set(px, G + 13, z, 'chiseled_stone_bricks')
            S.set(px, G + 14, z, st('chipped:checkered_iron_lantern', hanging='false') if z % 10 == 0 else stairs('stone_brick', 'east' if side < 0 else 'west'))
            wall_x = NX0 - 1 if side < 0 else NX1 + 1
            line(S, (px - side, G + 12, z), (wall_x, TOP - 2, z), lambda: S.pick(('stone_bricks', 3), ('mossy_stone_bricks', 1)))
            line(S, (px - side, G + 11, z), (wall_x, TOP - 3, z), lambda: stairs('stone_brick', 'east' if side < 0 else 'west', 'top'))

    # ------------------------------------------------------------ the bell tower, front left, with its spire
    TX0, TX1, TZ0, TZ1 = 4, 13, 9, 18
    TH = G + 36
    for x in range(TX0, TX1 + 1):
        for z in range(TZ0, TZ1 + 1):
            S.set(x, G, z, 'stone_bricks')
            edge = x in (TX0, TX1) or z in (TZ0, TZ1)
            corner = x in (TX0, TX1) and z in (TZ0, TZ1)
            for y in range(G + 1, TH + 1):
                if not edge:
                    S.air(x, y, z)
                    continue
                mid = x == (TX0 + TX1) // 2 or x == (TX0 + TX1) // 2 + 1 or z == (TZ0 + TZ1) // 2 or z == (TZ0 + TZ1) // 2 + 1
                belfry = TH - 7 <= y <= TH - 3 and not corner and mid
                door = z == TZ0 and mid and y <= G + 4
                slit = not corner and mid and (y - G) % 8 in (5, 6)
                S.set(x, y, z, 'air' if (belfry or door) else 'chipped:arched_white_stained_glass_pillar' if slit else
                      (trim(S) if corner or y in (TH, TH - 8) else stone(S)))
    for x in range(TX0 + 1, TX1):
        for z in range(TZ0 + 1, TZ1):
            S.set(x, TH - 8, z, 'spruce_planks')
    for k in range(4):   # a stair winding up inside
        for i in range(7):
            y = G + 1 + k * 7 + i
            x, z = [(TX0 + 1 + i, TZ0 + 1), (TX1 - 1, TZ0 + 1 + i), (TX1 - 1 - i, TZ1 - 1), (TX0 + 1, TZ1 - 1 - i)][k][0:2] if i < 8 else (0, 0)
            if y < TH - 8:
                S.set(x, y, z, 'spruce_planks')
    bx, bz = (TX0 + TX1) // 2, (TZ0 + TZ1) // 2
    S.set(bx, TH - 1, bz, 'dark_oak_planks')
    S.set(bx, TH - 2, bz, st('chain'))
    S.set(bx, TH - 3, bz, st('bell', attachment='ceiling', facing='south'))
    for x in range(TX0, TX1 + 1):   # a parapet with corner pinnacles
        for z in range(TZ0, TZ1 + 1):
            if x in (TX0, TX1) or z in (TZ0, TZ1):
                S.set(x, TH + 1, z, 'stone_brick_wall' if not (x in (TX0, TX1) and z in (TZ0, TZ1)) else 'chiseled_stone_bricks')
    for x, z in ((TX0, TZ0), (TX1, TZ0), (TX0, TZ1), (TX1, TZ1)):
        spike(S, x, TH + 2, z, 5, [('deepslate_tiles', 1)], base=0.4)
    square_spire(S, bx, bz, TH + 1, 4.2, 18)
    S.chest(TX0 + 1, G + 1, TZ1 - 1, 'east', 'chapel_cache')
    S.set(TX1 - 1, G + 1, TZ0 + 1, st('chipped:big_soul_lantern', facing='north'))

    # ------------------------------------------------------------ inside: aisle, pews, tombs, chandeliers
    for z in range(Z0 + 1, Z1 - 3):
        for x in (CX - 1, CX, CX + 1):
            if not S.is_solid(x, G + 1, z) and S.chance(0.85):
                S.set(x, G + 1, z, 'red_carpet' if S.chance(0.85) else 'pink_carpet')
    for z in range(Z0 + 4, Z1 - 6, 3):
        for side in (-1, 1):
            for k in range(2, 8):
                x = CX + side * k
                if S.is_solid(x, G + 1, z):
                    continue
                S.set(x, G + 1, z, slab('dark_oak') if S.chance(0.12) else
                      st('handcrafted:dark_oak_bench', facing='north', color='none', shape='middle', waterlogged='false'))
    for z in range(Z0 + 7, Z1 - 3, 10):   # tombs in the aisles, stone effigies on their lids
        for x0 in (AX0 + 2, AX1 - 4):
            for x in range(x0, x0 + 3):
                for dz in (0, 1):
                    S.set(x, G + 1, z + dz, 'polished_andesite' if dz == 0 else 'chiseled_stone_bricks')
                    S.set(x, G + 2, z + dz, slab('smooth_stone'))
            S.set(x0 + 1, G + 3, z, 'skeleton_skull')
            S.set(x0 + 1, G + 2, z - 1, st('candle', candles=r.randint(1, 3), lit='true'))
    for z in range(Z0 + 24, Z1 - 1, 7):   # iron chandeliers under the standing roof
        for y in range(G + 13, TOP + 4):
            S.set(CX, y, z, st('chain'))
        S.set(CX, G + 12, z, st('chipped:checkered_iron_soul_lantern', hanging='true'))
        for dx, dz in ((-2, 0), (2, 0), (0, -2), (0, 2)):
            for y in range(G + 12, G + 14):
                S.set(CX + dx, y, z + dz, st('chain'))
            S.set(CX + dx, G + 11, z + dz, st('chipped:checkered_iron_lantern', hanging='true'))
        for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            S.set(CX + dx, G + 14, z + dz, 'iron_bars')
    for _ in range(220):   # petals: the only colour left
        x, z = r.randint(AX0 + 1, AX1 - 1), r.randint(Z0 + 1, Z1 + AR - 1)
        if S.get(x, G + 1, z) in (None, 'air') and S.is_solid(x, G, z):
            S.set(x, G + 1, z, st('pink_petals', flower_amount=r.randint(1, 4), facing=r.choice(['north', 'south', 'east', 'west'])))
    for _ in range(30):
        S.set(r.randint(NX0 + 1, NX1 - 1), TOP - r.randint(0, 3), r.randint(Z0 + 20, Z1 - 1), 'cobweb')

    # ------------------------------------------------------------ the apse: dais, altar, seal, curtains and the ring
    for x in range(CX - AR, CX + AR + 1):
        for z in range(Z1 - 4, Z1 + AR + 1):
            if z <= Z1 or math.hypot(x - CX, z - Z1) < AR - 0.5:
                if abs(x - CX) <= 7:
                    S.set(x, G + 1, z, 'calcite' if z > Z1 - 4 else slab('smooth_quartz'))
    for x in range(CX - 2, CX + 3):
        S.set(x, G + 2, Z1, 'quartz_pillar' if abs(x - CX) == 2 else 'chiseled_quartz_block')
    S.seal(CX, G + 3, Z1, 'chapel')
    for x, n in ((CX - 2, 3), (CX - 1, 1), (CX + 1, 2), (CX + 2, 4)):
        S.set(x, G + 3, Z1, st('candle', candles=n, lit='true'))
    RY, RR, RZ = G + 10.5, 6.0, Z1 + 4
    for x in range(CX - 8, CX + 9):
        for y in range(G + 2, G + 19):
            d = math.hypot(x - CX, y - RY)
            if RR - 0.6 <= d <= RR + 0.6:
                S.set(x, y, RZ, 'gold_block' if S.chance(0.85) else 'raw_gold_block')
    S.set(CX, int(RY + RR) + 1, RZ, 'amethyst_cluster')
    for x in (CX - 5, CX + 5):
        for y in range(int(RY) + 2, TOP + 4):
            if not S.is_solid(x, y, RZ):
                S.set(x, y, RZ, st('chain'))
    for x in (CX - 7, CX - 6, CX + 6, CX + 7):
        for y in range(G + 2, G + 12):
            S.set(x, y, Z1 + 1, st('mcwwindows:red_curtain', facing='north', tied='none'))
    for x in (CX - 5, CX - 3, CX + 3, CX + 5):
        S.set(x, G + 2, Z1 - 2, st('pink_candle', candles=r.randint(2, 4), lit='true'))
    for k in range(10):   # chains hanging in the apse, swaying with nothing on them
        a = math.pi * (k + 0.5) / 10
        x, z = CX + math.cos(a) * (AR - 2), Z1 + math.sin(a) * (AR - 2)
        dangle(S, x, TOP + 3, z, r.randint(6, 14))

    # ------------------------------------------------------------ the claw: three gashes through the east wall, furrows outside
    for k in range(3):
        z0 = Z0 + 24 + k * 4
        for t in range(40):
            f = t / 39
            y = G + 3 + f * 16
            z = z0 + f * 12
            for x in range(AX1 - 1, AX1 + 1):
                for dy in (0, 1):
                    S.air(x, y + dy, z)
            for x in range(NX1, NX1 + 1):
                if y > G + 9:
                    for dy in (0, 1):
                        S.air(x, y + dy + 3, z)
            for dy in (-1, 2):   # crystal growing along the wound's edges
                if S.chance(0.6):
                    S.set(AX1, y + dy, z, S.pick(*RIKA))
        for t in range(16):   # furrows across the ground outside
            x = AX1 + 2 + t
            z = Z0 + 25 + k * 4 + t * 0.5
            if x >= SX - 1:
                break
            S.air(x, G, z)
            S.set(x, G - 1, z, S.pick(('coarse_dirt', 3), ('crying_obsidian', 1)))
            if S.chance(0.4):
                S.set(x, G + 1, z + 1, S.pick(('cobblestone', 1), ('dirt', 2)))
    # the crystal spreads out from the altar over everything
    corrupt(S, NX0 - 4, G, Z1 - 20, NX1 + 4, TOP + 6, SZ - 1, 30, 34, RIKA)
    corrupt(S, AX0, G, Z0, AX1 + 2, TOP, Z1, 18, 24, RIKA)
    ground_veins(S, CX, Z1, 40, 18, RIKA + [('coarse_dirt', 3)], length=(14, 34), y_hi=G + 1, glow='amethyst_block', glow_p=0.08)
    for _ in range(14):   # crystal clusters budding from the floor and walls
        x, z = r.randint(NX0 + 1, NX1 - 1), r.randint(Z1 - 14, Z1 + AR - 2)
        if S.get(x, G + 1, z) in (None, 'air', 'pink_petals'):
            S.set(x, G + 1, z, st('amethyst_cluster', facing='up'))

    # ------------------------------------------------------------ the graveyard, on the west side, and a mausoleum
    for z in range(Z0 + 2, SZ - 6, 3):
        for x in (3, 6, 9):
            if S.chance(0.22) or (TZ0 <= z <= TZ1 + 1):
                continue
            S.set(x, G + 1, z, S.pick(('chipped:pillar_stone_bricks', 2), ('mossy_stone_brick_wall', 2), ('cobblestone_wall', 1)))
            if S.chance(0.6):
                S.set(x, G + 2, z, S.pick((slab('stone_brick'), 2), ('mossy_cobblestone_wall', 1), (st('chipped:checkered_iron_lantern', hanging='false'), 1)))
            S.set(x, G, z + 1, 'coarse_dirt')
            if S.chance(0.15):
                S.air(x, G, z + 1)   # an empty grave
                S.air(x, G - 1, z + 1)
    for z in range(TZ1 + 2, SZ - 2):
        if S.chance(0.88):
            S.set(1, G + 1, z, 'mcwfences:gothic_metal_fence')
    for x in range(1, AX0 - 3):
        if S.chance(0.88):
            S.set(x, G + 1, SZ - 2, 'mcwfences:gothic_metal_fence')
    MX0, MX1, MZ0, MZ1 = 2, 9, SZ - 13, SZ - 5
    for x in range(MX0, MX1 + 1):
        for z in range(MZ0, MZ1 + 1):
            S.set(x, G, z, 'polished_andesite')
            edge = x in (MX0, MX1) or z in (MZ0, MZ1)
            for y in range(G + 1, G + 6):
                if edge and not (x == MX1 and abs(z - (MZ0 + MZ1) // 2) <= 1 and y <= G + 3):
                    S.set(x, y, z, trim(S) if (x in (MX0, MX1) and z in (MZ0, MZ1)) else stone(S))
                elif not edge:
                    S.air(x, y, z)
    hip(S, MX0 - 1, MX1 + 1, MZ0 - 1, MZ1 + 1, G + 6, 'deepslate')
    S.chest(MX0 + 1, G + 1, (MZ0 + MZ1) // 2, 'east', 'chapel_cache')
    for z in (MZ0 + 1, MZ1 - 1):
        for x in range(MX0 + 2, MX1 - 1):
            S.set(x, G + 1, z, 'polished_andesite')
            S.set(x, G + 2, z, slab('smooth_stone'))
    S.set(MX1 - 2, G + 4, (MZ0 + MZ1) // 2, st('chain'))
    S.set(MX1 - 2, G + 3, (MZ0 + MZ1) // 2, st('chipped:checkered_iron_soul_lantern', hanging='true'))
    for (x, z, h) in [(5, 30, 9), (8, 48, 7), (52, 12, 8), (54, 70, 10)]:   # dead trees
        for i in range(h):
            S.set(x, G + 1 + i, z, log('dark_oak_log'))
        for k in range(4):
            a = k * 1.7 + x
            for t in range(1, 4):
                S.set(x + round(math.cos(a) * t), G + h - 3 + k + t // 2, z + round(math.sin(a) * t), log('dark_oak_log', 'x'))

    # ------------------------------------------------------------ overgrowth
    for x in range(1, SX - 1):
        for z in range(0, SZ - 1):
            if S.get(x, G, z) in ('grass_block', 'coarse_dirt') and S.get(x, G + 1, z) in (None, 'air') and S.chance(0.2):
                S.set(x, G + 1, z, S.pick(('short_grass', 8), ('fern', 2), ('white_tulip', 1), ('lily_of_the_valley', 2),
                                          ('pink_petals[flower_amount=3,facing=north]', 2), ('wither_rose', 1)))
    for _ in range(30):   # roses climbing the walls
        side = r.choice((AX0 - 1, AX1 + 1))
        z = r.randint(Z0 + 1, Z1 - 1)
        if S.get(side, G + 1, z) in (None, 'air') and S.get(side, G, z) == 'grass_block':
            S.set(side, G + 1, z, st('rose_bush', half='lower'))
            S.set(side, G + 2, z, st('rose_bush', half='upper'))
    return S


if __name__ == '__main__':
    import sys
    S = build()
    n, p = S.save(sys.argv[1] if len(sys.argv) > 1 else 'chapel.nbt')
    print('chapel', n, 'blocks', p, 'states')
