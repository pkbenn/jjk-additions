"""
The Cursed Womb: a crater ringed with bone teeth like a mouth, a spiral shaft down into a great fleshy chamber held up
by ribs, a helix of flesh descending around the open middle to the altar at the bottom. Big and dramatic.
Ground layer at y=46; everything below is carved into the rock.
"""
import math
from sg import *

G = 46
SX, SY, SZ = 67, 80, 67
C = 33                    # centre x/z
CY, RH, RY = 20, 25, 15   # chamber centre height, horizontal and vertical radii
FLOOR = 7
SHAFT_R = 6


def flesh(S):
    return S.pick(('nether_wart_block', 5), ('chipped:spongy_nether_wart_block', 1), ('chipped:bubbling_nether_wart_block', 1),
                  ('chipped:scabbed_nether_wart_block', 1), ('chipped:eyed_nether_wart_block', 1 if S.chance(0.4) else 0),
                  ('crimson_hyphae', 2), ('red_terracotta', 1), ('crimson_nylium', 1), ('netherrack', 1))


def bone(S, axis='y'):
    return S.pick(('bone_block', 5), (f'chipped:cracked_bone_block[axis={axis}]', 2), (f'chipped:fractured_bone_block[axis={axis}]', 1),
                  (f'chipped:dark_bone_block[axis={axis}]', 1))


def ell(x, y, z):
    return math.sqrt(((x - C) / RH) ** 2 + ((y - CY) / RY) ** 2 + ((z - C) / RH) ** 2)


def build(seed=23):
    S = Structure(SX, SY, SZ, seed)
    r = S.r
    for x in range(SX):   # clear the land above ground around the crater, so the rib cage stands free, and lay
        for z in range(SZ):   # blighted ground under it all (nothing a tree will root in), so nothing stands on air
            d = math.hypot(x - C, z - C)
            edge = 30.5 + 1.8 * math.sin(math.atan2(z - C, x - C) * 5 + 1.3) + r.random()
            if d < 32.5:
                S.clear(x, G + 1, z, x, SY - 1, z)
            if d < edge:
                S.set(x, G - 2, z, 'netherrack')
                S.set(x, G - 1, z, 'netherrack')
                S.set(x, G, z, S.pick(('crimson_nylium', 4), ('netherrack', 3), ('soul_soil', 2), ('coarse_dirt', 1) if d > 27 else ('soul_soil', 1)))
    # ------------------------------------------------------------------ the chamber: carve, line it with flesh
    for x in range(SX):
        for y in range(1, G - 6):
            for z in range(SZ):
                d = ell(x, y, z)
                wob = 0.06 * math.sin(x * 0.7 + z * 0.4) + 0.05 * math.cos(y * 0.9 + x * 0.3)
                if y <= FLOOR and d < 1.0:
                    S.set(x, y, z, 'crimson_nylium' if y == FLOOR else flesh(S))
                elif d < 1.0 + wob:
                    S.air(x, y, z)
                elif d < 1.0 + wob + 2.5 / RH:
                    S.set(x, y, z, flesh(S))
    # an uneven floor: low mounds, pits of boiling blood (lava) with magma lips
    for _ in range(16):
        a, rad = r.random() * math.tau, 11 + r.random() * 11
        px, pz = C + math.cos(a) * rad, C + math.sin(a) * rad
        if r.random() < 0.55:
            for x in range(int(px) - 2, int(px) + 3):
                for z in range(int(pz) - 2, int(pz) + 3):
                    dd = math.hypot(x - px, z - pz)
                    if dd < 1.4 and ell(x, FLOOR, z) < 0.92:
                        S.set(x, FLOOR, z, 'lava')
                        S.set(x, FLOOR - 1, z, 'magma_block')
                    elif dd < 2.4 and S.get(x, FLOOR, z) == 'crimson_nylium':
                        S.set(x, FLOOR, z, 'magma_block')
        else:
            for x in range(int(px) - 3, int(px) + 4):
                for z in range(int(pz) - 3, int(pz) + 4):
                    h = int(2.2 - math.hypot(x - px, z - pz) * 0.8)
                    for y in range(FLOOR + 1, FLOOR + 1 + h):
                        if ell(x, y, z) < 0.95:
                            S.set(x, y, z, flesh(S))
    # ------------------------------------------------------------------ ribs arching overhead, a spine along the top
    for rx in range(C - RH + 4, C + RH - 3, 4):
        fx = rx - C
        rr = RH * math.sqrt(max(0.0, 1 - (fx / RH) ** 2)) * 0.93
        ry = RY * math.sqrt(max(0.0, 1 - (fx / RH) ** 2)) * 0.93
        for i in range(90):
            phi = math.pi * i / 89
            z = C + rr * math.cos(phi)
            y = CY + ry * math.sin(phi)
            if y > FLOOR:
                S.set(rx, y, z, bone(S, 'z' if abs(math.cos(phi)) < 0.6 else 'y'))
    for x in range(C - RH + 3, C + RH - 2):
        fx = x - C
        y = CY + RY * math.sqrt(max(0.0, 1 - (fx / RH) ** 2)) * 0.93
        if abs(fx) > SHAFT_R + 1:
            S.set(x, y, C, bone(S, 'x'))
    # ------------------------------------------------------------------ hanging growths: vines and swollen sacs
    for _ in range(140):
        x, z = r.randint(2, SX - 3), r.randint(2, SZ - 3)
        if math.hypot(x - C, z - C) < SHAFT_R + 2:
            continue
        top = None
        for y in range(G - 7, FLOOR, -1):
            if S.get(x, y, z) == 'air' and S.is_solid(x, y + 1, z):
                top = y
                break
        if top is None:
            continue
        n = r.randint(2, 7)
        for i in range(n):
            y = top - i
            if S.get(x, y, z) != 'air':
                break
            S.set(x, y, z, 'weeping_vines' if i == n - 1 else 'weeping_vines_plant')
    for _ in range(16):
        a, rad = r.random() * math.tau, 9 + r.random() * 11
        x, z = int(C + math.cos(a) * rad), int(C + math.sin(a) * rad)
        top = None
        for y in range(G - 7, FLOOR, -1):
            if S.get(x, y, z) == 'air' and S.is_solid(x, y + 1, z):
                top = y
                break
        if top is None:
            continue
        stalk = r.randint(1, 3)
        for i in range(stalk):
            S.set(x, top - i, z, 'weeping_vines_plant' if False else st('crimson_stem', axis='y'))
        cy = top - stalk - 1
        for dx in range(-2, 3):
            for dy in range(-2, 3):
                for dz in range(-2, 3):
                    d = math.sqrt(dx * dx + (dy * 1.2) ** 2 + dz * dz)
                    if d <= 1.9:
                        S.set(x + dx, cy + dy, z + dz, 'shroomlight' if d < 1.0 or (dy == -2 and r.random() < 0.5) else
                              S.pick(('nether_wart_block', 3), ('crimson_hyphae', 1)))
    # ------------------------------------------------------------------ the altar at the bottom, ringed by bone spikes
    for tier, (rad, mat) in enumerate([(5.5, 'polished_blackstone_bricks'), (4.0, 'polished_blackstone'), (2.5, 'chiseled_polished_blackstone')]):
        for x in range(C - 6, C + 7):
            for z in range(C - 6, C + 7):
                if math.hypot(x - C, z - C) <= rad:
                    S.set(x, FLOOR + 1 + tier, z, mat)
    for i in range(8):  # steps up the tiers on four sides
        pass
    for (dx, dz, f) in [(0, -1, 'south'), (0, 1, 'north'), (-1, 0, 'east'), (1, 0, 'west')]:
        for t in range(3):
            rad = [5.5, 4.0, 2.5][t]
            x, z = C + round(dx * (rad + 1)), C + round(dz * (rad + 1))
            S.set(x, FLOOR + 1 + t, z, stairs('polished_blackstone_brick', f))
    S.seal(C, FLOOR + 4, C, 'womb')
    for k in range(6):
        a = k * math.tau / 6 + 0.3
        bx, bz = C + math.cos(a) * 8.5, C + math.sin(a) * 8.5
        h = 8 + (k % 3) * 2
        for i in range(h):
            lean = i * i * 0.035
            x, z = bx - math.cos(a) * lean, bz - math.sin(a) * lean
            S.set(x, FLOOR + 1 + i, z, bone(S))
            if i < h * 0.4:
                S.set(x + math.cos(a), FLOOR + 1 + i, z + math.sin(a) * 0.0, bone(S))
        S.set(bx - math.cos(a) * (h * h * 0.035), FLOOR + 1 + h, bz - math.sin(a) * (h * h * 0.035), st('pointed_dripstone', vertical_direction='up', thickness='tip'))
    for (x, z) in [(C - 3, C), (C + 3, C), (C, C - 3), (C, C + 3)]:
        S.set(x, FLOOR + 3, z, st('candle', candles=3, lit='true') if False else st('red_candle', candles=3, lit='true'))
    # ------------------------------------------------------------------ alcoves in the walls: caches and cocoons
    for k in range(5):
        a = k * math.tau / 5 + 0.6
        for depth in range(-12, 6):   # from well inside: at floor height the chamber is much narrower than RH, and the alcoves were sealed in rock
            x, z = C + math.cos(a) * (RH - 2 + depth), C + math.sin(a) * (RH - 2 + depth)
            open_above = S.get(round(x), FLOOR + 4, round(z)) == 'air'
            for y in range(FLOOR + 1, FLOOR + 4):
                S.air(x, y, z)
            if S.get(round(x), FLOOR, round(z)) in (None, 'air') or depth >= 0: S.set(x, FLOOR, z, 'soul_soil')
            if not open_above: S.set(x, FLOOR + 4, z, flesh(S))
        x, z = round(C + math.cos(a) * (RH + 3)), round(C + math.sin(a) * (RH + 3))
        facing = max([('east', math.cos(a + math.pi)), ('west', -math.cos(a + math.pi)), ('south', math.sin(a + math.pi)), ('north', -math.sin(a + math.pi))], key=lambda t: t[1])[0]
        if k in (0, 3):
            S.chest(x, FLOOR + 1, z, facing, 'womb_cache')
        else:
            S.set(x, FLOOR + 1, z, 'cobweb')
            S.set(x, FLOOR + 2, z, 'cobweb')
            S.set(x, FLOOR + 1, z + 0, 'skeleton_skull' if k == 1 else 'cobweb')
        S.set(round(C + math.cos(a) * (RH + 1)), FLOOR + 3, round(C + math.sin(a) * (RH + 1)), 'cobweb')
    # ------------------------------------------------------------------ the shaft from the surface, with a spiral ledge
    shaft_bottom = CY + RY - 1
    for y in range(shaft_bottom - 2, G + 1):
        for x in range(C - SHAFT_R - 9, C + SHAFT_R + 10):
            for z in range(C - SHAFT_R - 9, C + SHAFT_R + 10):
                d = math.hypot(x - C, z - C)
                widen = max(0, y - (G - 5)) * 1.3  # the crater flares out at the top
                if d <= SHAFT_R + widen:
                    if y > shaft_bottom or d <= SHAFT_R:
                        S.air(x, y, z)
                elif d <= SHAFT_R + widen + 1.6 and y < G:
                    S.set(x, y, z, flesh(S) if y < G - 5 else S.pick(('netherrack', 3), ('soul_soil', 2), ('coarse_dirt', 2), ('blackstone', 1)))
    # the ledge: down the shaft wall, then a free-standing helix of flesh down to the chamber floor
    def helix(rad, y_top, y_bot, theta0, width):
        s, th, y = 0.0, theta0, y_top
        while y >= y_bot:
            th = theta0 + s / rad
            y = y_top - int(s / 2.2)
            for w in range(width):
                rr = rad - width / 2 + 0.5 + w
                x, z = C + math.cos(th) * rr, C + math.sin(th) * rr
                S.set(x, y, z, flesh(S) if rad > SHAFT_R else S.pick(('blackstone', 2), ('netherrack', 1)))
                for k in (1, 2, 3):
                    if S.get(round(x), y + k, round(z)) not in (None, 'air') and rad > SHAFT_R:
                        pass
                    elif rad <= SHAFT_R:
                        S.air(x, y + k, z)
            s += 0.35
        return th
    th = helix(SHAFT_R - 0.5, G - 1, shaft_bottom, 0.0, 2)
    # step out from the shaft onto the chamber helix
    for t in range(SHAFT_R - 1, 16):
        S.set(C + math.cos(th) * t, shaft_bottom - 1, C + math.sin(th) * t, flesh(S))
    helix(15.5, shaft_bottom - 1, FLOOR + 1, th, 3)
    # ------------------------------------------------------------------ the crater at the surface: a ring of bone teeth
    for k in range(18):
        a = k * math.tau / 18
        rad = SHAFT_R + 6.8
        bx, bz = C + math.cos(a) * rad, C + math.sin(a) * rad
        h = 4 + (k * 7 % 4)
        for i in range(h):
            lean = i * i * 0.07
            px, pz = bx - math.cos(a) * lean, bz - math.sin(a) * lean
            S.set(px, G - 1 + i, pz, bone(S))
            if i < h // 2:  # a broad root, narrowing to a fang
                S.set(px + math.cos(a), G - 1 + i, pz + math.sin(a), bone(S))
                S.set(px - math.sin(a), G - 1 + i, pz + math.cos(a), bone(S))
        lean = h * h * 0.07
        S.set(bx - math.cos(a) * lean, G - 1 + h, bz - math.sin(a) * lean, st('pointed_dripstone', vertical_direction='up', thickness='tip'))
    # scorched ground around the rim, dead trees, the odd skull
    for x in range(SX):
        for z in range(SZ):
            d = math.hypot(x - C, z - C)
            if SHAFT_R + 7.5 < d < 31.5 and r.random() < (1.0 - (d - 14) / 18):
                S.set(x, G, z, S.pick(('netherrack', 3), ('soul_soil', 2), ('crimson_nylium', 2), ('magma_block', 1)))
                if r.random() < 0.06:
                    S.set(x, G + 1, z, S.pick(('dead_bush', 4), ('wither_rose', 1), ('crimson_roots', 2)))
    for (x, z, h) in [(round(C + math.cos(a) * 26), round(C + math.sin(a) * 26), h) for a, h in ((0.7, 9), (2.0, 7), (3.3, 10), (4.4, 6), (5.6, 8))]:
        for i in range(h):
            S.set(x, G + 1 + i, z, log('dark_oak_log'))
        for k in range(3):
            a = k * 2.1 + x
            for t in range(1, 4):
                S.set(x + round(math.cos(a) * t), G + h - 2 + k + t // 2, z + round(math.sin(a) * t), log('dark_oak_log', 'x'))
    # ------------------------------------------------------------------ the heart: a great sac hung over the altar, beating light
    HY = CY + 3
    sphere(S, C, HY, C, 5.5, lambda: 'shroomlight' if S.chance(0.25) else flesh(S), ry=6.5)
    sphere(S, C, HY, C, 3.5, 'shroomlight', ry=4.5)
    for k in range(7):   # cords from the heart: up into the roof and down to the altar
        a = k * math.tau / 7
        line(S, (C + math.cos(a) * 3, HY + 5, C + math.sin(a) * 3), (C + math.cos(a) * 9, CY + RY + 2, C + math.sin(a) * 9),
             lambda: S.pick(('crimson_hyphae', 2), ('nether_wart_block', 1)))
    for k in range(4):
        a = k * math.tau / 4 + 0.4
        for y in range(FLOOR + 5, HY - 5):
            S.set(C + math.cos(a) * 2.5, y, C + math.sin(a) * 2.5, st('weeping_vines_plant') if y > FLOOR + 5 else st('weeping_vines'))
    for _ in range(14):
        a, b = r.uniform(0, math.tau), r.uniform(-1.2, 1.2)
        S.set(C + math.cos(a) * math.cos(b) * 5.6, HY + math.sin(b) * 6.6, C + math.sin(a) * math.cos(b) * 5.6, 'chipped:eyed_nether_wart_block')
    corrupt(S, 0, FLOOR, 0, SX - 1, G - 8, SZ - 1, 30, 30, [('chipped:eyed_nether_wart_block', 1), ('chipped:bubbling_nether_wart_block', 2), ('shroomlight', 1)])
    # ------------------------------------------------------------------ the rib cage over the crater: the landmark
    RIB_R, RIB_H = 24, 30
    for k, rx in enumerate(range(C - 20, C + 21, 5)):
        fx = (rx - C) / 23.0
        taper = math.sqrt(max(0.0, 1 - fx * fx))
        rr, hh = RIB_R * (0.55 + 0.45 * taper), RIB_H * (0.5 + 0.5 * taper)
        broken = {(1, 1), (5, -1), (7, 1)}
        for side in (-1, 1):
            n = 70
            for i in range(n):
                phi = math.pi / 2 * i / (n - 1)   # from the ground up to the spine
                if (k, side) in broken and i > n * 0.55:
                    break
                z = C + side * rr * (math.cos(phi) + 0.55 * math.sin(phi) * math.cos(phi))   # bowed out like a real rib
                y = G - 1 + hh * math.sin(phi)
                thick = 1.0 if i < n * 0.5 else 0.0
                if thick:
                    for dx in (0, 1):
                        for dy in (0, 1):
                            S.set(rx + dx, y + dy, z, bone(S, 'y' if i < n * 0.4 else 'z'))
                else:
                    S.set(rx, y, z, bone(S, 'z'))
            S.set(rx, G - 1 + hh * 0.08, C + side * rr, bone(S))
        # flesh still clinging to some ribs
        if k % 2 == 0:
            for _ in range(10):
                phi = r.uniform(0.2, 1.3)
                side = r.choice((-1, 1))
                S.set(rx + r.choice((-1, 0, 1, 2)), G - 1 + hh * math.sin(phi) - 1, C + side * rr * math.cos(phi), flesh(S))
    spine_y = lambda x: G - 1 + RIB_H * (0.5 + 0.5 * math.sqrt(max(0.0, 1 - ((x - C) / 23.0) ** 2)))
    for x in range(C - 24, C + 25):   # the spine, with a spur off every vertebra
        y = spine_y(x)
        for dz in (-1, 0, 1):
            S.set(x, y, C + dz, bone(S, 'x'))
        S.set(x, y + 1, C, bone(S, 'x'))
        if x % 5 == C % 5:
            spike(S, x, int(y) + 2, C, 4, [('bone_block', 3), ('chipped:cracked_bone_block[axis=y]', 1)], base=0.9, lean=(-0.3, 0))
    for x in (C - 25, C - 26, C - 27):   # the tail end, sunk into the ground
        S.set(x, spine_y(C - 24) - (C - 24 - x) * 3, C, bone(S, 'x'))
    # ------------------------------------------------------------------ flesh welling out across the land around the crater
    ground_veins(S, C, C, 32, 26, [('nether_wart_block', 3), ('crimson_nylium', 4), ('chipped:bubbling_nether_wart_block', 2),
                                    ('chipped:eyed_nether_wart_block', 1)], length=(14, 32), y_hi=G, glow='shroomlight', glow_p=0.05)
    for _ in range(10):   # swollen pustules on the ground
        a, d = r.uniform(0, math.tau), r.uniform(15, 27)
        x, z = C + math.cos(a) * d, C + math.sin(a) * d
        sphere(S, x, G, z, r.uniform(1.6, 2.6), lambda: flesh(S), ry=1.8)
        S.set(x, G + 1, z, 'chipped:eyed_nether_wart_block' if S.chance(0.5) else 'shroomlight')
    return S


if __name__ == '__main__':
    import sys
    S = build()
    n, p = S.save(sys.argv[1] if len(sys.argv) > 1 else 'womb.nbt')
    print('womb', n, 'blocks', p, 'states')
