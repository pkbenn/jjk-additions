"""
The Disaster Sanctum: a tiered circular arena behind a monumental gate, ringed by a colonnade of arches (parts of it
fallen), braziers on the terraces, and a crown of great spires leaning in over the altar. Four themes, one per
Disaster: cinder (0), grove (1), tide (2), flesh (3). Ground layer at y=3.
"""
import math
from sg import *

G = 3
SX, SY, SZ = 75, 52, 75
C = 37

THEMES = {
    0: dict(name='cinder', floor=[('polished_blackstone_bricks', 5), ('cracked_polished_blackstone_bricks', 2), ('chipped:tiled_blackstone', 2),
                                  ('chipped:massive_basalt_bricks', 1), ('chipped:blackstone_scales', 1)],
            trim='polished_blackstone', trim_stairs='polished_blackstone_brick', col='chipped:pillar_basalt_bricks', accent='chipped:spiral_gilded_blackstone',
            spire=[('obsidian', 6), ('chipped:inscribed_obsidian', 2), ('chipped:crying_obsidian_bricks', 1), ('crying_obsidian', 1)], fire='campfire',
            ground=[('blackstone', 3), ('basalt', 2), ('magma_block', 1), ('coarse_dirt', 2)]),
    1: dict(name='grove', floor=[('mossy_stone_bricks', 4), ('stone_bricks', 2), ('chipped:tiled_mossy_stone_bricks', 2), ('chipped:trodden_mossy_stone_bricks', 1),
                                 ('cracked_stone_bricks', 1), ('moss_block', 2)],
            trim='stone_brick', trim_stairs='mossy_stone_brick', col='chipped:pillar_mossy_stone_bricks_bricks', accent='chipped:engraved_mossy_stone_bricks',
            spire=[('mossy_stone_bricks', 3), ('chipped:crying_mossy_stone_bricks', 1), ('mossy_cobblestone', 2)], fire='campfire',
            ground=[('moss_block', 4), ('grass_block', 3), ('rooted_dirt', 1)]),
    2: dict(name='tide', floor=[('prismarine_bricks', 4), ('prismarine', 2), ('chipped:rounded_prismarine_bricks', 2), ('chipped:small_prismarine_bricks', 1),
                                ('dark_prismarine', 1)],
            trim='dark_prismarine', trim_stairs='dark_prismarine', col='chipped:fine_prismarine_pillar', accent='chipped:fancy_sea_lantern', glow=True,
            spire=[('dark_prismarine', 3), ('chipped:engraved_dark_prismarine', 1), ('prismarine', 1)], fire='soul_campfire',
            ground=[('sand', 3), ('gravel', 2), ('clay', 1)]),
    3: dict(name='flesh', floor=[('red_nether_bricks', 4), ('nether_bricks', 2), ('chipped:cobbled_red_nether_bricks', 1), ('nether_wart_block', 1),
                                 ('chipped:eyed_nether_wart_block', 1), ('chipped:bubbling_nether_wart_block', 1)],
            trim='red_nether_brick', trim_stairs='red_nether_brick', col='chipped:fine_red_nether_bricks_pillar', accent='chipped:ornate_shroomlight_lantern', glow=True,
            spire=[('bone_block', 3), ('chipped:cracked_bone_block[axis=y]', 1), ('chipped:fractured_bone_block[axis=y]', 1), ('chipped:spongy_nether_wart_block', 1)],
            fire='soul_campfire', ground=[('crimson_nylium', 3), ('netherrack', 2), ('soul_soil', 1)]),
}


def build(variant):
    T = THEMES[variant]
    S = Structure(SX, SY, SZ, 31 + variant)
    r = S.r
    fl = lambda: S.pick(*T['floor'])
    trim, tst = T['trim'], T['trim_stairs']
    slab_mat = trim if trim != 'polished_blackstone' else 'polished_blackstone'
    # ------------------------------------------------------------------ clear a disc, lay ground and foundations
    for x in range(SX):
        for z in range(SZ):
            d = math.hypot(x - C, z - C)
            front = (abs(x - C) <= 9 and z < C)
            if d > 36.6:
                continue
            S.clear(x, G + 1, z, x, SY - 1, z)
            for y in range(0, G):
                S.set(x, y, z, 'stone' if variant != 3 else 'netherrack')
            S.set(x, G, z, S.pick(*T['ground']))
    # ------------------------------------------------------------------ three tiers rising to the arena
    tiers = [(23.5, 1), (18.5, 2), (12.5, 3)]
    for x in range(SX):
        for z in range(SZ):
            d = math.hypot(x - C, z - C)
            for rad, h in tiers:
                if d <= rad:
                    for y in range(G + 1, G + h + 1):
                        S.set(x, y, z, fl() if y == G + h else trim if trim in ('dark_prismarine',) else S.pick(*T['floor']))
            # a ring of trim at each tier's edge
            for rad, h in tiers:
                if rad - 1 < d <= rad:
                    S.set(x, G + h, z, trim if not trim.endswith('brick') else trim + 's')
    # stairs up the tiers on the axis from the gate, and on the other three sides
    for (dx, dz, f) in [(0, -1, 'south'), (0, 1, 'north'), (-1, 0, 'east'), (1, 0, 'west')]:
        for rad, h in tiers:
            for w in range(-2, 3):
                x = C + dx * (rad + 0.6) + (w if dx == 0 else 0)
                z = C + dz * (rad + 0.6) + (w if dz == 0 else 0)
                S.set(x, G + h, z, stairs(tst, f))
    # the arena floor: a radial pattern inlaid in the accent
    for x in range(SX):
        for z in range(SZ):
            d = math.hypot(x - C, z - C)
            a = math.atan2(z - C, x - C)
            if d <= 12.5 and (abs(d - 8) < 0.5 or (d > 3 and abs(math.sin(a * 4)) < 0.08)):
                S.set(x, G + 3, z, T['accent'] if not T.get('glow') or d > 7.5 else trim if not trim.endswith('brick') else trim + 's')
    # ------------------------------------------------------------------ the colonnade: 16 columns with arches, some fallen
    ncol, crad, ch = 16, 21.0, 8
    tops = []
    fallen = {3, 4, 11}
    for k in range(ncol):
        a = k * math.tau / ncol + math.pi / ncol
        x, z = C + math.cos(a) * crad, C + math.sin(a) * crad
        if abs(math.cos(a)) < 0.25 and math.sin(a) < 0:
            continue  # leave the gate side open
        h = ch if k not in fallen else r.randint(2, 4)
        S.set(x, G + 2, z, st(T['col'], axis='y') if False else T['col'])
        for y in range(G - 3, G + 2 + h):
            S.set(x, y, z, st(T['col'], axis='y') if False else T['col'])
        S.set(x, G + 1 + 1, z, T['accent'] if not T.get('glow') else trim + ('s' if trim.endswith('brick') else ''))
        if k in fallen:
            # the drum it shed lies across the terrace
            for t in range(1, 6):
                S.set(x + math.cos(a + 1.9) * t, G + 2, z + math.sin(a + 1.9) * t, st(T['col'], axis='x') if False else T['col'])
        else:
            S.set(x, G + 2 + h, z, T['accent'] if T['name'] != 'tide' else 'dark_prismarine')
            tops.append((a, k))
    # arches between standing neighbours: a curved band, keystone at the top
    standing = {k for _, k in tops}
    for a, k in tops:
        if (k + 1) % ncol not in standing:
            continue
        a2 = a + math.tau / ncol
        for i in range(25):
            t = i / 24
            aa = a + (a2 - a) * t
            lift = math.sin(t * math.pi) * 2.2
            x, z = C + math.cos(aa) * crad, C + math.sin(aa) * crad
            y = G + 2 + ch - 2 + lift
            S.set(x, y, z, T['col'] if True else st('polished_basalt', axis='y'))
            S.set(x, y + 1, z, trim + ('s' if trim.endswith('brick') else ''))
            S.set(x, G + 2 + ch + 2, z, slab(slab_mat if not trim.endswith('brick') else trim))
    # ------------------------------------------------------------------ braziers on the second tier
    for k in range(8):
        a = k * math.tau / 8 + math.pi / 8
        x, z = C + math.cos(a) * 15.5, C + math.sin(a) * 15.5
        S.set(x, G + 3, z, trim + ('s' if trim.endswith('brick') else ''))
        S.set(x, G + 4, z, st(T['fire'], lit='true'))
    # ------------------------------------------------------------------ the crown of spires and the altar
    for k in range(5):
        a = k * math.tau / 5 - math.pi / 2
        bx, bz = C + math.cos(a) * 9.5, C + math.sin(a) * 9.5   # a crown of claws: they lean in but never touch
        h = 28 + (k % 2) * 4
        for i in range(h):
            lean = (i / h) ** 1.6 * 7.0
            w = 1.7 * (1 - i / h) + 0.3
            px, pz = bx - math.cos(a) * lean, bz - math.sin(a) * lean
            S.set(px, G + 5 + i, pz, S.pick(*T['spire']))  # overlap each level with the next, so the tip stays joined
            for dx in range(-2, 3):
                for dz in range(-2, 3):
                    if math.hypot(dx, dz) <= w:
                        S.set(px + dx, G + 4 + i, pz + dz, S.pick(*T['spire']))
    for x in range(C - 2, C + 3):
        for z in range(C - 2, C + 3):
            if math.hypot(x - C, z - C) <= 2.3:
                S.set(x, G + 4, z, trim + ('s' if trim.endswith('brick') else ''))
    S.set(C, G + 5, C, T['accent'] if not T.get('glow') else 'chiseled_' + ('stone_bricks' if variant == 2 else 'nether_bricks'))
    S.seal(C, G + 6, C, 'sanctum', variant)
    for (dx, dz) in [(-2, 0), (2, 0), (0, -2), (0, 2)]:
        S.set(C + dx, G + 5, C + dz, st(T['fire'], lit='true') if (dx + dz) > 0 else st('soul_lantern'))
    # ------------------------------------------------------------------ the gate: two great pylons, a lintel
    gz = C - 35
    for px in (C - 7, C + 4):
        for x in range(px, px + 4):
            for z in range(gz, gz + 4):
                for y in range(G + 1, G + 15):
                    taper = y > G + 11 and (x in (px, px + 3) and z in (gz, gz + 3))
                    if taper:
                        continue
                    S.set(x, y, z, T['accent'] if y == G + 1 or (y == G + 8 and (x + z) % 2 == 0) and not T.get('glow') else
                          (T['col'] if True else st('polished_basalt', axis='y')))
    for x in range(C - 9, C + 10):
        for z in range(gz, gz + 4):
            S.set(x, G + 15, z, trim + ('s' if trim.endswith('brick') else ''))
            S.set(x, G + 16, z, slab(slab_mat if not trim.endswith('brick') else trim))
    S.set(C - 10, G + 16, gz + 1, stairs(tst, 'east', 'top'))
    S.set(C + 10, G + 16, gz + 1, stairs(tst, 'west', 'top'))
    for x in (C - 2, C + 2):
        S.set(x, G + 13, gz + 1, st('chain'))
        S.set(x, G + 12, gz + 1, st(T['fire'] .replace('campfire', 'lantern').replace('soul_lantern', 'soul_lantern'), hanging='true'))
    # a processional way from the gate to the tiers
    for z in range(gz, C - 22):
        for x in range(C - 3, C + 4):
            S.set(x, G, z, fl() if abs(x - C) < 3 else trim + ('s' if trim.endswith('brick') else ''))
    outer(S, T, variant)
    # ------------------------------------------------------------------ theme dressing
    if variant == 0:
        cinder(S, T)
    elif variant == 1:
        grove(S, T)
    elif variant == 2:
        tide(S, T)
    else:
        fleshy(S, T)
    # caches in the colonnade
    for (a, table) in [(math.pi * 0.2, 'sanctum_cache'), (math.pi * 0.8, 'sanctum_cache')]:
        x, z = C + math.cos(a) * 17, C + math.sin(a) * 17
        S.chest(x, G + 3, z, 'north', table)
    return S


OUTER = {
    'cinder': [('magma_block', 2), ('crying_obsidian', 1), ('chipped:crying_blackstone', 2), ('blackstone', 2), ('basalt', 1)],
    'grove': [('sculk', 3), ('moss_block', 2), ('rooted_dirt', 2), ('chipped:crying_mossy_stone_bricks', 1)],
    'tide': [('sculk', 3), ('dark_prismarine', 2), ('wet_sponge', 1), ('chipped:engraved_dark_prismarine', 1)],
    'flesh': FLESH,
}


def outer(S, T, variant):
    """The outer precinct: a broken ring wall, four obelisks with fires on top, the curse running out across the ground,
    and a crown of spires whose tips meet high over the altar (the landmark)."""
    r = S.r
    col = T['col']
    trim_full = T['trim'] + ('s' if T['trim'].endswith('brick') else '')
    for x in range(SX):   # the precinct's ground and its ring wall
        for z in range(SZ):
            d = math.hypot(x - C, z - C)
            if 25.2 < d <= 36.6:
                S.set(x, G, z, S.pick(*T['ground']) if r.random() < 0.7 else S.pick(*T['floor']))
            if 33.6 < d <= 35.2 and not (abs(x - C) <= 4 and z < C):
                gap = math.sin(math.atan2(z - C, x - C) * 7 + variant) > 0.82
                h = 0 if gap else 2 + int(2.5 * (1 + math.sin(math.atan2(z - C, x - C) * 11)))
                for y in range(G + 1, G + 1 + h):
                    S.set(x, y, z, S.pick(*T['floor']))
                if h and r.random() < 0.3:
                    S.set(x, G + 1 + h, z, slab(T['trim'] if not T['trim'].endswith('brick') else T['trim']))
    for k in range(4):   # obelisks on the diagonals
        a = k * math.tau / 4 + math.pi / 4
        x, z = C + math.cos(a) * 29.5, C + math.sin(a) * 29.5
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                for y in range(G + 1, G + 3):
                    S.set(x + dx, y, z + dz, trim_full)
        spike(S, x, G + 3, z, 17, [(col, 4), (T['accent'], 1)], base=1.1)
        S.set(x, G + 21, z, trim_full)
        S.set(x, G + 22, z, st(T['fire'], lit='true'))
    ground_veins(S, C, C, 36, 18, OUTER[T['name']], length=(18, 34), y_hi=G + 3)
    corrupt(S, 0, G + 1, 0, SX - 1, SY - 1, SZ - 1, 16, 24, OUTER[T['name']])


def cinder(S, T):
    """Lava runs in channels cut radially across the outer terrace; basalt and magma crust the ground."""
    r = S.r
    for k in range(8):
        a = k * math.tau / 8
        for t in range(int(13.5 * 2), int(23 * 2)):
            d = t / 2
            x, z = C + math.cos(a) * d, C + math.sin(a) * d
            if math.sin(a) < -0.9:
                continue
            h = 1 if d > 18.5 else 2
            S.set(x, G + h, z, 'lava')
            S.set(x, G + h - 1, z, 'magma_block')
    # lava only where it is walled in on every side; anywhere it could spill, a crust of magma
    for _ in range(3):
        for (x, y, z), (state, _n) in list(S.cells.items()):
            if state == 'lava' and any(not S.is_solid(x + dx, y, z + dz) or S.get(x + dx, y, z + dz) == 'air'
                                       for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                S.set(x, y, z, 'magma_block')
    for _ in range(18):
        x, z = r.randint(0, SX - 1), r.randint(0, SZ - 1)
        if math.hypot(x - C, z - C) > 24:
            continue
        for y in range(G + 1, G + r.randint(2, 5)):
            if not S.is_solid(x, y, z):
                S.set(x, y, z, st('basalt', axis='y'))


def grove(S, T):
    """A vast tree has broken up through the arena floor; its roots heave the terraces, moss and vines over all."""
    r = S.r
    tx, tz = C + 12, C + 9
    oak_tree(S, tx, G + 1, tz, h=15, crown=5, log_name='dark_oak_log', leaf='dark_oak_leaves', thick=True)
    for (dx, dy, dz, rr) in [(-5, 11, 2, 4), (4, 12, -3, 4), (1, 9, 6, 3), (-2, 14, -5, 3), (6, 10, 4, 3)]:
        for t in range(1, 5):  # a limb out to each extra mass of leaves
            S.set(tx + dx * t / 5, G + 1 + dy - 3 + t * 0.6, tz + dz * t / 5, log('dark_oak_log', 'x' if abs(dx) > abs(dz) else 'z'))
        cx, cy, cz = tx + dx, G + 1 + dy, tz + dz
        for ax in range(-rr, rr + 1):
            for ay in range(-rr + 1, rr):
                for az in range(-rr, rr + 1):
                    if math.sqrt(ax * ax + (ay * 1.5) ** 2 + az * az) <= rr + r.random() * 0.7 - 0.3:
                        S.setif(cx + ax, cy + ay, cz + az, leaves('dark_oak_leaves'))
    for k in range(7):  # surface roots
        a = k * math.tau / 7 + 0.3
        for t in range(2, 12):
            x, z = tx + math.cos(a) * t, tz + math.sin(a) * t
            y = G + 1 + (3 if math.hypot(x - C, z - C) < 18.5 else 2 if math.hypot(x - C, z - C) < 23.5 else 0)
            S.set(x, y, z, log('dark_oak_log', 'x' if abs(math.cos(a)) > abs(math.sin(a)) else 'z'))
    for _ in range(200):
        x, z = r.randint(0, SX - 1), r.randint(0, SZ - 1)
        for y in range(SY - 2, G, -1):
            if S.is_solid(x, y, z):
                S.setif(x, y + 1, z, S.pick(('moss_carpet', 4), ('fern', 1), ('azalea', 1), ('short_grass', 2)))
                break
    for _ in range(40):  # vines hanging off the arches and spires
        x, z = r.randint(0, SX - 1), r.randint(0, SZ - 1)
        for y in range(SY - 2, G + 3, -1):
            if S.is_solid(x, y, z) and not S.is_solid(x, y, z - 1):
                for i in range(1, r.randint(2, 6)):
                    S.setif(x, y - i, z - 1, st('vine', south='true'))
                break


def tide(S, T):
    """A ring moat between the outer tiers, deep enough for kelp; coral crusts the stones; the sea has been here."""
    r = S.r
    for x in range(SX):
        for z in range(SZ):
            d = math.hypot(x - C, z - C)
            if 19.3 < d < 22.7 and not (abs(x - C) <= 2 and z < C):
                for y in range(G - 2, G + 2):
                    S.set(x, y, z, 'water')
                S.set(x, G - 3, z, S.pick(('sand', 2), ('gravel', 1)))
                if r.random() < 0.35:
                    S.set(x, G - 2, z, st('kelp_plant'))
                    S.set(x, G - 1, z, st('kelp', age='20'))
                elif r.random() < 0.3:
                    S.set(x, G - 2, z, st('seagrass'))
    for (dx, dz) in [(-1, 0), (0, 0), (1, 0)]:  # a bridge over the moat on the gate axis
        pass
    for _ in range(40):
        x, z = r.randint(0, SX - 1), r.randint(0, SZ - 1)
        if math.hypot(x - C, z - C) > 24:
            continue
        for y in range(SY - 2, G, -1):
            if S.is_solid(x, y, z) and S.get(x, y, z) != 'water' and not S.protected(x, y, z):
                S.set(x, y, z, S.pick(('dead_brain_coral_block', 2), ('dead_tube_coral_block', 2), ('dead_bubble_coral_block', 1)))
                break
    # water only where it is walled in; where it could spill, the trim stone closes it off
    for _ in range(3):
        for (x, y, z), (state, _n) in list(S.cells.items()):
            if state == 'water' and any(S.get(x + dx, y, z + dz) in (None, 'air') for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                S.set(x, y, z, T['trim'])
    for k in range(10):
        a = k * math.tau / 10
        x, z = C + math.cos(a) * 17, C + math.sin(a) * 17
        S.setif(x, G + 3, z, st('sea_pickle', pickles='3', waterlogged='false'))


def fleshy(S, T):
    """Eyes in the stones, bone arches, red growth spreading over everything."""
    r = S.r
    for _ in range(30):
        x, z = r.randint(0, SX - 1), r.randint(0, SZ - 1)
        if math.hypot(x - C, z - C) > 24:
            continue
        for y in range(SY - 2, G, -1):
            if S.is_solid(x, y, z) and not S.protected(x, y, z):
                S.set(x, y, z, S.pick(('ochre_froglight', 1), ('nether_wart_block', 4), ('shroomlight', 1)))
                break
    for k in range(4):  # great bone arches over the terraces
        a = k * math.tau / 4 + math.pi / 4
        for i in range(40):
            t = i / 39
            rad = 14 + t * 8
            x, z = C + math.cos(a) * rad, C + math.sin(a) * rad
            y = G + 3 + math.sin(t * math.pi) * 9
            S.set(x, y, z, 'bone_block')
            S.set(x, y + 1, z, 'bone_block')
    for _ in range(80):
        x, z = r.randint(0, SX - 1), r.randint(0, SZ - 1)
        for y in range(SY - 2, G, -1):
            if S.is_solid(x, y, z):
                S.setif(x, y + 1, z, S.pick(('crimson_roots', 3), ('crimson_fungus', 1)))
                break


if __name__ == '__main__':
    import sys
    out = sys.argv[1] if len(sys.argv) > 1 else '.'
    for v in range(4):
        S = build(v)
        n, p = S.save(f'{out}/sanctum_{v}.nbt')
        print('sanctum', v, THEMES[v]['name'], n, 'blocks', p, 'states')
