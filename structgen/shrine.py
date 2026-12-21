"""
The Cursed Shrine: a great shrine complex gone bad. A towering outer torii opens on a tunnel of red gates through a
bamboo grove, stairs climb to a walled terrace with a stream, a withered sacred tree hung with charms, and a five-tier
pagoda you can see from far away; more stairs climb to the main hall, two roofs high, where the seal sits in front of a
chained inner sanctum and the curse seeps out across the floor and down the terraces.
Ground layer at template y=2 (two foundation layers below).
Uses Macaw's Roofs / Windows / Fences / Paths / Bridges, Handcrafted and Chipped.
"""
import math
from sg import *

G = 2
SX, SY, SZ = 61, 46, 81
CX = 30
T1 = G + 4            # first terrace (courtyard) surface
T2 = G + 7            # second terrace (the hall's plinth) surface
FL = T2 + 1           # the hall's floor
RED, RED_P = 'chipped:red_terracotta_bricks', 'chipped:red_terracotta_pillar'
STONE = [('stone_bricks', 5), ('mossy_stone_bricks', 3), ('cracked_stone_bricks', 2), ('chipped:offset_stone_bricks', 1),
         ('chipped:massive_stone_bricks', 1)]
CORRUPT = MIASMA + [('chipped:spider_crying_obsidian_carving', 0)]


def torii(S, cx, y, z, half, h, broken=False, axis='x'):
    """A torii at ground height y: carved red pillars, the tie beam through them, the plaque, the black upswept top."""
    def at(u, yy, s):
        S.set(cx + u, yy, z, s) if axis == 'x' else S.set(z, yy, cx + u, s)
    for u in (-half, half):
        at(u, y + 1, 'polished_andesite')
        for yy in range(y + 2, y + h + 1):
            at(u, yy, RED_P)
    if broken:   # the top has come down; one pillar snapped
        at(half, y + h, 'air')
        at(half, y + h - 1, 'air')
        for u in range(-half - 1, half + 2, 2):
            S.set(cx + u + 1, y + 1, z + 1, S.pick((slab('blackstone'), 2), ('blackstone', 1), (RED, 1)))
        return
    for u in range(-half - 1, half + 2):
        at(u, y + h - 2, RED if abs(u) != half else RED_P)
    at(0, y + h - 1, 'chipped:inscribed_red_terracotta')
    for u in range(-half - 1, half + 2):
        at(u, y + h, RED)
    for u in range(-half - 2, half + 3):
        at(u, y + h + 1, 'blackstone')
    if axis == 'x':
        S.set(cx - half - 3, y + h + 1, z, stairs('blackstone', 'east', 'top'))
        S.set(cx + half + 3, y + h + 1, z, stairs('blackstone', 'west', 'top'))
    for u in (-half - 3, half + 3):
        at(u, y + h + 2, slab('blackstone'))


def great_torii(S, cx, y, z, half, h):
    """The outer gate: doubled pillars, a black-capped double lintel, charms hanging off the beam."""
    for u in (-half, half):
        for du in (0, 1 if u > 0 else -1):
            S.set(cx + u + du, y + 1, z, 'polished_andesite')
            S.set(cx + u + du, y + 1, z + 1, 'polished_andesite')
            for yy in range(y + 2, y + h + 1):
                S.set(cx + u + du, yy, z, RED_P)
                S.set(cx + u + du, yy, z + 1, RED_P)
    for u in range(-half - 2, half + 3):
        for dz in (0, 1):
            S.set(cx + u, y + h - 3, z + dz, RED)
            S.set(cx + u, y + h, z + dz, RED)
    for dz in (-1, 0, 1, 2):
        for u in range(-half - 4, half + 5):
            S.set(cx + u, y + h + 1, z + dz, 'blackstone' if dz in (0, 1) else slab('blackstone', 'top'))
    for dz in (0, 1):
        S.set(cx - half - 5, y + h + 1, z + dz, stairs('blackstone', 'east', 'top'))
        S.set(cx + half + 5, y + h + 1, z + dz, stairs('blackstone', 'west', 'top'))
        S.set(cx - half - 5, y + h + 2, z + dz, slab('blackstone'))
        S.set(cx + half + 5, y + h + 2, z + dz, slab('blackstone'))
    for yy in (y + h - 2, y + h - 1):
        S.set(cx, yy, z, 'chipped:inscribed_red_terracotta')
    for u in range(-half + 2, half - 1, 2):   # the rope and its paper charms
        S.set(cx + u, y + h - 4, z - 1, st('white_wall_banner', facing='north'))


def toro(S, x, y, z, light='soul_lantern'):
    lantern_toro(S, x, y, z, light=light)


def pagoda(S, cx, y, cz):
    """Five tiers, each a little narrower, slate eaves on every one, a bronze spire on top. The landmark."""
    widths = [4, 4, 3, 3, 2]
    for k, w in enumerate(widths):
        y0 = y + k * 6
        for x in range(cx - w, cx + w + 1):
            for z in range(cz - w, cz + w + 1):
                S.set(x, y0, z, 'dark_oak_planks' if k else S.pick(*STONE))
                edge = abs(x - cx) == w or abs(z - cz) == w
                corner = abs(x - cx) == w and abs(z - cz) == w
                for yy in range(y0 + 1, y0 + 5):
                    if not edge:
                        S.air(x, yy, z)
                        continue
                    mid = (x == cx or z == cz)
                    if corner or (abs(x - cx) == w and abs(z - cz) == w - 2) or (abs(z - cz) == w and abs(x - cx) == w - 2):
                        S.set(x, yy, z, RED_P)
                    elif yy == y0 + 4:
                        S.set(x, yy, z, 'dark_oak_planks')
                    elif k == 0 and z == cz - w and abs(x - cx) <= 1 and yy <= y0 + 3:
                        S.air(x, yy, z)   # the door
                    elif mid or yy == y0 + 1:
                        f = 'south' if z == cz - w else 'north' if z == cz + w else 'east' if x == cx - w else 'west'
                        S.set(x, yy, z, st('mcwwindows:dark_oak_plank_four_window', facing=f, windowstate='closed') if yy > y0 + 1 else 'dark_oak_planks')
                    else:
                        S.set(x, yy, z, 'white_terracotta' if S.chance(0.9) else 'chipped:crying_blackstone')
        # the eaves: two rings of slate sloping in to the tier above
        for i, ring in enumerate((w + 2, w + 1)):
            yy = y0 + 4 + i
            for x in range(cx - ring, cx + ring + 1):
                for z in range(cz - ring, cz + ring + 1):
                    if max(abs(x - cx), abs(z - cz)) != ring:
                        continue
                    f = 'south' if z == cz - ring else 'north' if z == cz + ring else 'east' if x == cx - ring else 'west'
                    S.set(x, yy, z, mroof('deepslate', f))
        for x, z in ((cx - w - 2, cz - w - 2), (cx + w + 2, cz - w - 2), (cx - w - 2, cz + w + 2), (cx + w + 2, cz + w + 2)):
            S.set(x, y0 + 3, z, st('chain'))   # wind bells (lanterns) off every corner
            S.set(x, y0 + 2, z, st('chipped:red_paper_lantern' if k % 2 else 'chipped:white_paper_lantern', hanging='true'))
    top = y + 5 * 6
    hip(S, cx - 4, cx + 4, cz - 4, cz + 4, top - 1, 'deepslate')
    for x in range(cx - 1, cx + 2):
        for z in range(cz - 1, cz + 2):
            S.set(x, top, z, 'dark_oak_planks')
    for i in range(8):   # the sorin: rings on a pole
        S.set(cx, top + 3 + i, cz, 'iron_bars' if i % 2 else 'chiseled_copper' if i < 6 else 'iron_bars')
    S.set(cx, top + 11, cz, 'lightning_rod')
    # inside: a stair up through the tiers, a cache on the ground floor, a hanging bell high up
    for k in range(4):
        y0 = y + k * 6
        for i in range(6):
            S.set(cx + 2 - (i % 4), y0 + 1 + i, cz + 2 if (i // 4) % 2 == 0 else cz - 2, stairs('dark_oak', 'west'))
        S.air(cx - 1, y0 + 6, cz + 2)
        S.air(cx - 2, y0 + 6, cz + 2)
    S.chest(cx - 3, y + 1, cz - 3, 'south', 'shrine_cache')
    S.set(cx + 3, y + 1, cz - 3, st('chipped:big_soul_lantern', facing='north'))


def dead_tree(S, x, y, z, h=14):
    """The sacred tree, withered black: a thick dead trunk, bare twisted branches, the rope still around it."""
    for i in range(h):
        for dx, dz in ((0, 0), (1, 0), (0, 1), (1, 1)):
            if i < h - 3 or (dx, dz) == (0, 0):
                S.set(x + dx, y + i, z + dz, log('stripped_dark_oak_log' if S.chance(0.3) else 'dark_oak_log'))
    r = S.r
    for k in range(7):
        a = k * math.tau / 7 + r.uniform(-0.3, 0.3)
        by = y + h - 6 + r.randint(0, 5)
        L = r.randint(4, 7)
        px, pz, py = x + 0.5, z + 0.5, by
        for t in range(L):
            px += math.cos(a)
            pz += math.sin(a)
            py += r.choice((0, 0, 1))
            S.set(px, py, pz, log('dark_oak_log', 'x' if abs(math.cos(a)) > abs(math.sin(a)) else 'z'))
            a += r.uniform(-0.4, 0.4)
        if r.random() < 0.7:   # a charm or a noose of rope hanging from the branch end
            S.set(px, py - 1, pz, st('chain'))
            S.set(px, py - 2, pz, st('chipped:white_paper_lantern', hanging='true') if r.random() < 0.5 else st('chain'))
    for dx, dz in ((-1, 0), (-1, 1), (2, 0), (2, 1), (0, -1), (1, -1), (0, 2), (1, 2)):   # the shimenawa
        S.set(x + dx, y + 3, z + dz, 'white_wool' if (dx + dz) % 2 else 'yellow_wool')
        if (dx + dz) % 3 == 0:
            S.set(x + dx, y + 2, z + dz, st('white_wall_banner', facing='north' if dz < 0 else 'south' if dz > 1 else 'west' if dx < 0 else 'east'))


def stairs_up(S, x0, x1, z0, y_from, rise, mat='stone_brick'):
    """A flight going up towards +z: rise steps starting at z0, filled underneath."""
    for i in range(rise):
        for x in range(x0, x1 + 1):
            S.set(x, y_from + 1 + i, z0 + i, stairs(mat, 'south'))
            for yy in range(y_from, y_from + 1 + i):
                S.set(x, yy, z0 + i, S.pick(*STONE))
    for x in (x0 - 1, x1 + 1):   # balustrades
        for i in range(rise):
            for yy in range(y_from, y_from + 1 + i):
                S.set(x, yy, z0 + i, S.pick(*STONE))
            S.set(x, y_from + 2 + i, z0 + i, 'stone_brick_wall')


def build(seed=7):
    S = Structure(SX, SY, SZ, seed)
    r = S.r

    # ------------------------------------------------------------ ground: everything, with a ragged edge
    def mine(x, z):
        edge = min(x - 1, SX - 2 - x, z, SZ - 1 - z)
        return edge >= 0 and (edge > 1 or (x * 13 + z * 7) % 5 != 0)
    for x in range(SX):
        for z in range(SZ):
            if not mine(x, z):
                continue
            S.clear(x, G + 1, z, x, SY - 1, z)
            S.set(x, 0, z, 'dirt')
            S.set(x, 1, z, 'dirt')
            S.set(x, G, z, S.pick(('grass_block', 10), ('coarse_dirt', 2), ('podzol', 2)))

    # ------------------------------------------------------------ the approach: the great torii, then the tunnel of gates through bamboo
    for z in range(0, 30):
        for x in range(CX - 3, CX + 4):
            edge = abs(x - CX) == 3
            S.set(x, G, z, S.pick(('mossy_cobblestone', 1), ('mcwpaths:andesite_strewn_rocky_path', 2)) if edge else
                  S.pick(('mcwpaths:andesite_flagstone', 6), ('mcwpaths:andesite_square_paving', 2), ('polished_andesite', 1)))
    great_torii(S, CX, G, 2, 5, 13)
    for x in (CX - 9, CX + 9):
        toro(S, x, G + 1, 5, 'lantern')
    for k, z in enumerate(range(9, 28, 2)):   # the tunnel: a gate every two blocks
        torii(S, CX, G, z, 3, 7, broken=(k in (3, 7)))
        if k % 3 == 1:
            for x in (CX - 2, CX + 2):
                S.set(x, G + 4, z + 1, st('chain'))
                S.set(x, G + 3, z + 1, st('chipped:red_paper_lantern', hanging='true'))
    for _ in range(14):   # charms nailed to the gates
        z = r.choice(range(9, 28, 2))
        x = r.choice((CX - 3, CX + 3))
        talisman(S, x + (1 if x > CX else -1) * 0, G + r.randint(2, 5), z - 1, 'north')
    # bamboo either side, close and dark
    for x in range(2, SX - 2):
        for z in range(1, 31):
            if abs(x - CX) <= 5 or not mine(x, z) or not S.chance(0.32):
                continue
            if abs(x - CX) <= 9 and z < 7:
                continue
            S.set(x, G, z, 'podzol' if S.chance(0.5) else 'grass_block')
            h = r.randint(7, 13)
            for i in range(h):
                lv = 'large' if i >= h - 2 else 'small' if i >= h - 4 else 'none'
                S.set(x, G + 1 + i, z, f'bamboo[age=1,leaves={lv},stage=0]')

    # ------------------------------------------------------------ the first terrace: retaining walls, stairs, the courtyard
    TX0, TX1, TZ0, TZ1 = 4, SX - 5, 33, SZ - 2
    for x in range(TX0, TX1 + 1):
        for z in range(TZ0, TZ1 + 1):
            for y in range(G, T1):
                S.set(x, y, z, S.pick(*STONE) if (x in (TX0, TX1) or z in (TZ0, TZ1)) else 'dirt')
            S.set(x, T1, z, S.pick(('gravel', 8), ('coarse_dirt', 1)) if not (x in (TX0, TX1) or z in (TZ0, TZ1)) else 'chiseled_stone_bricks' if (x + z) % 6 == 0 else S.pick(*STONE))
            if x in (TX0, TX1) or z in (TZ0, TZ1):
                if not (z == TZ0 and abs(x - CX) <= 4) and S.chance(0.8):
                    S.set(x, T1 + 1, z, S.pick(('stone_brick_wall', 3), ('mossy_stone_brick_wall', 2)))
    stairs_up(S, CX - 3, CX + 3, TZ0 - 4, G, 4)
    for z in range(TZ0, TZ0 + 1):
        for x in range(CX - 3, CX + 4):
            S.set(x, T1, z, 'mcwpaths:andesite_flagstone')
    for x in (CX - 4, CX + 4):   # guardians at the top of the stairs
        S.set(x, T1 + 1, TZ0 + 1, 'stone_bricks')
        S.set(x, T1 + 2, TZ0 + 1, 'chiseled_stone_bricks')
        S.set(x, T1 + 3, TZ0 + 1, stairs('andesite', 'south'))
        S.set(x, T1 + 4, TZ0 + 1, 'andesite_wall')
        S.set(x, T1 + 5, TZ0 + 1, stairs('stone_brick', 'north'))
    torii(S, CX, T1, TZ0 + 2, 4, 9)
    # the courtyard path, a stream across it and a bridge
    for z in range(TZ0 + 1, 55):
        for x in range(CX - 2, CX + 3):
            S.set(x, T1, z, S.pick(('mcwpaths:andesite_flagstone', 5), ('mcwpaths:andesite_square_paving', 2)))
    for x in range(TX0 + 1, TX1):
        wob = 1 if (x * 7) % 5 == 0 else 0
        for z in (41 + wob, 42 + wob):
            S.set(x, T1 - 1, z, S.pick(('gravel', 2), ('clay', 1)))
            S.set(x, T1, z, 'water')
        for z in (40 + wob, 43 + wob):
            if abs(x - CX) > 2:
                S.set(x, T1, z, S.pick(('mossy_cobblestone', 2), ('moss_block', 1)))
                if S.chance(0.2):
                    S.set(x, T1 + 1, z, S.pick(('fern', 2), ('dead_bush', 1)))
    for x in range(CX - 1, CX + 2):
        for z in range(39, 45):
            S.set(x, T1 + 1, z, st('mcwbridges:asian_red_bridge', connection='base'))
    for z in (37, 47, 52):
        for x in (CX - 5, CX + 5):
            toro(S, x, T1 + 1, z)
    # the purification fountain, dry and stained
    fx0, fx1, fz0, fz1 = 40, 47, 46, 51
    for x, z in [(fx0, fz0), (fx1, fz0), (fx0, fz1), (fx1, fz1)]:
        for y in range(T1 + 1, T1 + 5):
            S.set(x, y, z, log('dark_oak_log'))
    for x in range(fx0 + 1, fx1):
        for z in range(fz0 + 1, fz1):
            edge = x in (fx0 + 1, fx1 - 1) or z in (fz0 + 1, fz1 - 1)
            S.set(x, T1 + 1, z, 'stone_bricks' if edge else S.pick(('mud', 2), ('chipped:crying_blackstone', 1)))
    gable(S, fx0 - 1, fx1 + 1, fz0 - 1, fz1 + 1, T1 + 5, 'dark_oak')
    S.set(fx0 + 3, T1 + 5, (fz0 + fz1) // 2, st('chipped:white_paper_lantern', hanging='true'))
    # the withered sacred tree, and the pagoda
    dead_tree(S, 44, T1 + 1, 37)
    pagoda(S, 14, T1, 46)
    # bamboo along the back corners of the courtyard
    for x in range(TX0 + 1, TX1):
        for z in range(TZ0 + 1, 55):
            if (x < 8 or x > SX - 9) and S.chance(0.3) and not S.is_solid(x, T1 + 1, z):
                h = r.randint(6, 11)
                S.set(x, T1, z, 'podzol')
                for i in range(h):
                    S.set(x, T1 + 1 + i, z, f'bamboo[age=1,leaves={"large" if i >= h - 2 else "none"},stage=0]')

    # ------------------------------------------------------------ the second terrace and the main hall
    PX0, PX1, PZ0, PZ1 = 10, SX - 11, 55, SZ - 3
    for x in range(PX0, PX1 + 1):
        for z in range(PZ0, PZ1 + 1):
            for y in range(T1, T2 + 1):
                S.set(x, y, z, S.pick(*STONE))
            S.set(x, T2, z, S.pick(('polished_andesite', 3), ('mcwpaths:andesite_square_paving', 2), ('cracked_stone_bricks', 1)))
    stairs_up(S, CX - 4, CX + 4, PZ0 - 3, T1, 3)
    HX0, HX1, HZ0, HZ1 = 14, SX - 15, 58, SZ - 6       # the veranda
    WX0, WX1, WZ0, WZ1 = 16, SX - 17, 60, SZ - 8       # the walls
    for x in range(HX0, HX1 + 1):
        for z in range(HZ0, HZ1 + 1):
            S.set(x, FL, z, 'dark_oak_planks' if not (WX0 < x < WX1 and WZ0 < z < WZ1) else S.pick(('spruce_planks', 6), ('stripped_spruce_wood', 1)))
            if x in (HX0, HX1) or z in (HZ0, HZ1):
                if not (z == HZ0 and abs(x - CX) <= 3):
                    S.set(x, FL + 1, z, 'mcwfences:dark_oak_horse_fence')
    for x in range(CX - 3, CX + 4):
        S.set(x, FL, HZ0 - 1, stairs('dark_oak', 'south'))
    # the lower roof: a broad band of slate from the eaves up to the upper hall
    OX0, OX1, OZ0, OZ1 = HX0 - 2, HX1 + 2, HZ0 - 2, HZ1 + 2
    BAND = 7
    def band_y(x, z):
        return FL + 6 + min(x - OX0, OX1 - x, z - OZ0, OZ1 - z)
    for i in range(BAND):
        a0, a1, b0, b1 = OX0 + i, OX1 - i, OZ0 + i, OZ1 - i
        for x in range(a0, a1 + 1):
            for z in range(b0, b1 + 1):
                if x not in (a0, a1) and z not in (b0, b1):
                    continue
                f = 'south' if z == b0 else 'north' if z == b1 else 'east' if x == a0 else 'west'
                S.set(x, FL + 6 + i, z, mroof('deepslate', f))
    # walls: red posts, lattice screens, closed up under the band
    for x in range(WX0, WX1 + 1):
        for z in range(WZ0, WZ1 + 1):
            if x not in (WX0, WX1) and z not in (WZ0, WZ1):
                continue
            post = (x - WX0) % 4 == 0 if z in (WZ0, WZ1) else (z - WZ0) % 4 == 0
            post = post or (x in (WX0, WX1) and z in (WZ0, WZ1))
            for y in range(FL + 1, band_y(x, z)):
                if z == WZ0 and abs(x - CX) <= 2 and y <= FL + 4:
                    S.air(x, y, z)   # the great doorway
                    continue
                if post:
                    S.set(x, y, z, RED_P)
                elif y == FL + 1 or y >= FL + 6:
                    S.set(x, y, z, 'dark_oak_planks')
                else:
                    f = 'south' if z == WZ0 else 'north' if z == WZ1 else 'east' if x == WX0 else 'west'
                    S.set(x, y, z, 'air' if S.chance(0.08) else st('mcwwindows:spruce_plank_four_window', facing=f, windowstate='closed'))
    # the upper hall above the band, and its own hipped roof
    UX0, UX1, UZ0, UZ1 = OX0 + BAND, OX1 - BAND, OZ0 + BAND, OZ1 - BAND
    for x in range(UX0, UX1 + 1):
        for z in range(UZ0, UZ1 + 1):
            if x not in (UX0, UX1) and z not in (UZ0, UZ1):
                continue
            corner = x in (UX0, UX1) and z in (UZ0, UZ1)
            for y in range(FL + 6 + BAND - 1, FL + 6 + BAND + 3):
                f = 'south' if z == UZ0 else 'north' if z == UZ1 else 'east' if x == UX0 else 'west'
                S.set(x, y, z, RED_P if corner or (x - UX0) % 4 == 0 and z in (UZ0, UZ1) else
                      ('dark_oak_planks' if y == FL + 6 + BAND - 1 else st('mcwwindows:dark_oak_plank_four_window', facing=f, windowstate='closed')))
    UTOP = FL + 6 + BAND + 3
    hip(S, UX0 - 2, UX1 + 2, UZ0 - 2, UZ1 + 2, UTOP, 'deepslate')
    for x in range(UX0 - 1, UX1 + 2, 4):   # gold finials along the upper ridge line
        pass
    # paper lanterns hanging along the eaves
    for x in list(range(HX0, HX1 + 1, 4)):
        for z in (HZ0, HZ1):
            S.set(x, FL + 5, z, st('chain'))
            S.set(x, FL + 4, z, st('chipped:red_paper_lantern' if S.chance(0.7) else 'chipped:white_paper_lantern', hanging='true'))
    # ------------------------------------------------------------ inside the hall
    for x in range(WX0 + 4, WX1 - 3, 4):   # rows of red pillars holding up the upper hall, every one plastered with charms
        for z in (WZ0 + 4, WZ1 - 4):
            for y in range(FL + 1, band_y(x, z)):
                S.set(x, y, z, RED_P)
            for f, dx, dz in (('south', 0, -1), ('north', 0, 1), ('west', -1, 0), ('east', 1, 0)):
                if S.chance(0.6):
                    talisman(S, x + dx, FL + r.randint(2, 4), z + dz, f)
    for z in range(WZ0 + 1, WZ1 - 4):   # the red runner up the middle
        for x in (CX - 1, CX, CX + 1):
            S.set(x, FL + 1, z, 'red_carpet' if S.chance(0.85) else 'air')
    for z in range(WZ0 + 3, WZ1 - 6, 2):   # cushions in rows, some scattered
        for x in list(range(CX - 8, CX - 2, 2)) + list(range(CX + 3, CX + 9, 2)):
            if S.chance(0.75):
                S.set(x + (1 if S.chance(0.1) else 0), FL + 1, z, 'handcrafted:red_cushion' if S.chance(0.8) else 'handcrafted:black_cushion')
    # the altar dais, the seal, and the chained inner sanctum behind it
    AZ = WZ1 - 4
    for x in range(CX - 6, CX + 7):
        S.set(x, FL + 1, AZ - 1, stairs('dark_oak', 'north'))
        for z in range(AZ, WZ1):
            S.set(x, FL + 1, z, 'dark_oak_planks')
    for x in range(CX - 2, CX + 3):
        S.set(x, FL + 2, AZ, stairs('dark_oak', 'north', 'top') if abs(x - CX) == 2 else 'dark_oak_planks')
    S.set(CX, FL + 3, AZ, 'chiseled_stone_bricks')
    S.seal(CX, FL + 4, AZ, 'shrine')
    for x, n in ((CX - 1, 3), (CX + 1, 2), (CX - 2, 1), (CX + 2, 4)):
        S.set(x, FL + 3, AZ, st('candle', candles=n, lit='true'))
    for x in range(CX - 3, CX + 4):   # the inner sanctum's doors, chained shut and papered over
        for y in range(FL + 2, FL + 6):
            if abs(x - CX) == 3:
                S.set(x, y, WZ1 - 1, RED_P)
            elif y == FL + 5:
                S.set(x, y, WZ1 - 1, 'blackstone')
            else:
                S.set(x, y, WZ1 - 1, 'chipped:crying_blackstone' if S.chance(0.4) else 'polished_blackstone')
                if S.chance(0.5):
                    talisman(S, x, y, WZ1 - 2, 'north')
    for x in (CX - 2, CX + 2):
        S.set(x, FL + 4, AZ - 1, 'air')
    for y in range(FL + 6, FL + 10):
        for x in (CX - 4, CX + 4):
            S.set(x, y, AZ - 2, st('chain'))
        S.set(CX, y + 1, AZ - 6, st('chain'))
    S.set(CX - 4, FL + 5, AZ - 2, st('chipped:white_paper_lantern', hanging='true'))
    S.set(CX + 4, FL + 5, AZ - 2, st('chipped:white_paper_lantern', hanging='true'))
    S.set(CX, FL + 6, AZ - 6, st('bell', attachment='ceiling', facing='south'))
    S.chest(WX1 - 1, FL + 1, WZ1 - 1, 'west', 'shrine_cache')
    for x in (WX0 + 1, WX1 - 1):
        S.set(x, FL + 1, WZ0 + 1, st('chipped:big_soul_lantern', facing='south'))
    # a crack in the floor before the altar, soul fire burning in it
    px, pz = CX - 5, AZ - 3
    for i in range(11):
        px += 1
        pz += r.choice((-1, 0, 0, 1)) * 0.5
        S.set(px, FL, pz, 'soul_soil')
        S.set(px, FL + 1, pz, 'soul_fire' if i % 2 else 'air')
        S.set(px, FL - 1, pz, 'soul_soil')
    for _ in range(18):
        S.set(r.randint(WX0 + 1, WX1 - 1), r.randint(FL + 5, FL + 8), r.randint(WZ0 + 1, WZ1 - 1), 'cobweb')

    # ------------------------------------------------------------ the curse spreading out from the hall
    corrupt(S, WX0 - 3, FL - 2, AZ - 8, WX1 + 3, FL + 8, SZ - 1, 26, 30, CORRUPT)
    ground_veins(S, CX, AZ, 34, 22, MIASMA + [('soul_soil', 2), ('coarse_dirt', 2)], length=(16, 40), glow='chipped:crying_blackstone', glow_p=0.1)
    # dead plants over all the soil
    for x in range(1, SX - 1):
        for z in range(SZ):
            y = top(S, x, z)
            if y is None or S.get(x, y + 1, z) not in (None, 'air'):
                continue
            g = S.get(x, y, z)
            if g in ('grass_block', 'podzol', 'coarse_dirt') and S.chance(0.18):
                S.set(x, y + 1, z, S.pick(('short_grass', 4), ('fern', 2), ('dead_bush', 2), ('wither_rose', 1)))
    return S


if __name__ == '__main__':
    import sys
    S = build()
    n, p = S.save(sys.argv[1] if len(sys.argv) > 1 else 'shrine.nbt')
    print('shrine', n, 'blocks', p, 'states')
