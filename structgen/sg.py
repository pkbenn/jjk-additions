"""
A small toolkit for designing Minecraft structures in code and saving them as vanilla structure templates (.nbt).

Coordinates are template-local: x, y, z from 0. Cells never set are left out of the template entirely ("structure
void"), so placing it leaves the world there untouched; cells set to air carve.

Block states are written like commands: "minecraft:oak_stairs[facing=east,half=top]". A bare name gets the
"minecraft:" namespace.
"""
import math
import random
import nbtlib
from nbtlib import Compound, List, Int, String, Byte

DATA_VERSION = 3955  # Minecraft 1.21.1


def parse(state):
    name, props = state, {}
    if '[' in state:
        name, rest = state.split('[', 1)
        for kv in rest.rstrip(']').split(','):
            if kv:
                k, v = kv.split('=')
                props[k.strip()] = v.strip()
    if ':' not in name:
        name = 'minecraft:' + name
    return name, props


def st(name, **props):
    """Build a state string: st('oak_stairs', facing='east', half='top')."""
    if not props:
        return name
    return name + '[' + ','.join(f'{k}={v}' for k, v in props.items()) + ']'


OPP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}


class Structure:
    def __init__(self, sx, sy, sz, seed=1):
        self.size = (sx, sy, sz)
        self.cells = {}  # (x, y, z) -> (state, nbt or None)
        self.r = random.Random(seed)

    # ------------------------------------------------------------- basics
    def inside(self, x, y, z):
        return 0 <= x < self.size[0] and 0 <= y < self.size[1] and 0 <= z < self.size[2]

    def set(self, x, y, z, state, nbt=None):
        x, y, z = int(round(x)), int(round(y)), int(round(z))
        if self.inside(x, y, z):
            self.cells[(x, y, z)] = (state, nbt)

    def get(self, x, y, z):
        c = self.cells.get((int(x), int(y), int(z)))
        return c[0] if c else None

    def is_solid(self, x, y, z):
        s = self.get(x, y, z)
        return s is not None and not s.startswith('air') and 'minecraft:air' not in s and s not in ('water', 'lava')

    def protected(self, x, y, z):
        """Block entities and lights that decoration passes must not paint over."""
        c = self.cells.get((int(round(x)), int(round(y)), int(round(z))))
        return c is not None and (c[1] is not None or any(k in c[0] for k in ('campfire', 'lantern', 'candle', 'chain')))

    def setif(self, x, y, z, state):
        """Only where nothing solid is yet."""
        if not self.is_solid(x, y, z):
            self.set(x, y, z, state)

    def air(self, x, y, z):
        self.set(x, y, z, 'air')

    def fill(self, x0, y0, z0, x1, y1, z1, state):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, state() if callable(state) else state)

    def clear(self, x0, y0, z0, x1, y1, z1):
        self.fill(x0, y0, z0, x1, y1, z1, 'air')

    def cyl(self, cx, cz, r, y0, y1, state, hollow=False):
        for x in range(int(cx - r - 1), int(cx + r + 2)):
            for z in range(int(cz - r - 1), int(cz + r + 2)):
                d = math.hypot(x - cx, z - cz)
                if d <= r + 0.5 and (not hollow or d > r - 0.6):
                    for y in range(y0, y1 + 1):
                        self.set(x, y, z, state() if callable(state) else state)

    def pick(self, *choices):
        """Weighted pick: pick(('stone', 3), ('cobblestone', 1))."""
        total = sum(w for _, w in choices)
        t = self.r.random() * total
        for s, w in choices:
            t -= w
            if t <= 0:
                return s
        return choices[-1][0]

    def chance(self, p):
        return self.r.random() < p

    # ------------------------------------------------------------- block entities
    def chest(self, x, y, z, facing, table, kind='chest'):
        self.set(x, y, z, st(kind, facing=facing), {'id': 'minecraft:' + kind, 'LootTable': 'jjk:chests/' + table})

    def barrel(self, x, y, z, facing, table):
        self.set(x, y, z, st('barrel', facing=facing), {'id': 'minecraft:barrel', 'LootTable': 'jjk:chests/' + table})

    def seal(self, x, y, z, kind, variant=0):
        self.set(x, y, z, 'jjk:curse_seal', {'id': 'jjk:curse_seal', 'kind': kind, 'variant': variant, 'woken': 0})

    def sign(self, x, y, z, facing, lines, wood='spruce'):
        msgs = ['"' + (lines[i] if i < len(lines) else '') + '"' for i in range(4)]
        self.set(x, y, z, st(f'{wood}_wall_sign', facing=facing),
                 {'id': 'minecraft:sign', 'front_text': {'messages': msgs, 'color': 'black', 'has_glowing_text': 0},
                  'back_text': {'messages': ['""'] * 4, 'color': 'black', 'has_glowing_text': 0}, 'is_waxed': 1})

    # ------------------------------------------------------------- checks
    def check(self):
        """Every modded block named here must exist, with valid properties (modblocks.json is dumped from the mods' jars)."""
        import json, os
        known = json.load(open(os.path.join(os.path.dirname(__file__), 'modblocks.json')))
        bad = set()
        for (state, _) in self.cells.values():
            name, props = parse(state)
            if name.split(':')[0] in ('minecraft', 'jjk'):
                continue
            if name not in known:
                bad.add(f'unknown block {name}')
                continue
            for k, v in props.items():
                allowed = known[name].get(k)
                if allowed is not None and v not in allowed and not any(k in str(x) for x in known[name].get('AND', [])):
                    bad.add(f'{name}: {k}={v} not in {allowed}')
        if bad:
            raise SystemExit('Invalid blocks:\n  ' + '\n  '.join(sorted(bad)))

    # ------------------------------------------------------------- save
    def save(self, path):
        self.check()
        palette, index, blocks = [], {}, []
        for (x, y, z), (state, nbt) in sorted(self.cells.items()):
            if state not in index:
                name, props = parse(state)
                entry = {'Name': String(name)}
                if props:
                    entry['Properties'] = Compound({k: String(v) for k, v in props.items()})
                index[state] = len(palette)
                palette.append(Compound(entry))
            b = {'pos': List[Int]([Int(x), Int(y), Int(z)]), 'state': Int(index[state])}
            if nbt:
                b['nbt'] = to_nbt(nbt)
            blocks.append(Compound(b))
        root = Compound({
            'DataVersion': Int(DATA_VERSION),
            'size': List[Int]([Int(v) for v in self.size]),
            'palette': List[Compound](palette),
            'blocks': List[Compound](blocks),
            'entities': List[Compound]([]),
        })
        nbtlib.File(root).save(path, gzipped=True)
        return len(blocks), len(palette)


def to_nbt(v):
    if isinstance(v, bool):
        return Byte(1 if v else 0)
    if isinstance(v, int):
        return Int(v)
    if isinstance(v, float):
        return nbtlib.Float(v)
    if isinstance(v, str):
        return String(v)
    if isinstance(v, dict):
        return Compound({k: to_nbt(x) for k, x in v.items()})
    if isinstance(v, list):
        if not v:
            return List[Compound]([])
        items = [to_nbt(x) for x in v]
        return List[type(items[0])](items)
    raise TypeError(v)


# ================================================================= building pieces

def stairs(mat, facing, half='bottom', shape=None):
    p = {'facing': facing, 'half': half}
    if shape:
        p['shape'] = shape
    return st(mat + '_stairs', **p)


def slab(mat, typ='bottom'):
    return st(mat + '_slab', type=typ)


def leaves(name='oak_leaves'):
    return st(name, persistent='true')


def log(name, axis='y'):
    return st(name, axis=axis)


def roof(S, x0, x1, z0, z1, y0, mat, full, flare=2, gable=None, trim=None, wall_top=None):
    """
    A gabled roof with its ridge along x, covering x0..x1 and z0..z1 (eaves included), starting at height y0 at the
    eaves. The first `flare` rows rise half a block each and the rest a full block, giving the concave sweep of a
    Japanese roof. gable: block to close the triangular ends with (at x0+1 and x1-1), down to wall_top.
    trim: stairs/slab material for the barge boards along the gable edges. Returns {z: surface y}.
    """
    flare -= flare % 2  # an odd flare would leave the stepped rows as floating slabs with gaps between them
    span = z1 - z0
    surf = {}
    for i in range(span // 2 + 1):
        hb = i if i < flare else flare + 2 * (i - flare)
        y = y0 + hb // 2
        for z, facing in ((z0 + i, 'south'), (z1 - i, 'north')):
            center = (z0 + i == z1 - i)
            for x in range(x0, x1 + 1):
                edge = x in (x0, x1)
                mt = trim if (edge and trim) else mat
                if center:
                    S.set(x, y, z, full if hb % 2 == 0 else slab(mt, 'top'))
                    S.set(x, y + 1, z, slab(mt))
                elif hb % 2:
                    S.set(x, y, z, slab(mt, 'top'))
                else:
                    S.set(x, y, z, stairs(mt, facing))
                if i >= flare and hb % 2 == 0 and not edge:
                    S.set(x, y - 1, z, full)
            surf[z] = y
    if gable and wall_top is not None:
        for z, y in surf.items():
            for yy in range(wall_top, y):
                for x in (x0 + 1, x1 - 1):
                    if not S.is_solid(x, yy, z) or S.get(x, yy, z) == 'air':
                        S.set(x, yy, z, gable)
    return surf


def lantern_toro(S, x, y, z, stone='andesite', light='lantern'):
    """A stone lantern (toro): base, post, the lit box, a cap."""
    S.set(x, y, z, f'polished_{stone}')
    S.set(x, y + 1, z, f'{stone}_wall')
    S.set(x, y + 2, z, slab(f'polished_{stone}', 'top'))
    S.set(x, y + 3, z, st(light, hanging='false'))
    S.set(x, y + 4, z, f'polished_{stone}_slab')


def oak_tree(S, x, y, z, h=9, crown=4, log_name='oak_log', leaf='oak_leaves', thick=False):
    """A big, full broadleaf tree with a few branches and a lumpy crown."""
    r = S.r
    for i in range(h):
        S.set(x, y + i, z, log(log_name))
        if thick:
            S.set(x + 1, y + i, z, log(log_name))
            S.set(x, y + i, z + 1, log(log_name))
            S.set(x + 1, y + i, z + 1, log(log_name))
    blobs = [(x, y + h, z, crown)]
    for k in range(4):
        a = k * math.pi / 2 + r.random() * 0.8
        bl = 2 + r.randint(0, 2)
        by = y + h - 3 + r.randint(0, 2)
        for t in range(1, bl + 1):
            S.set(x + round(math.cos(a) * t), by + t // 2, z + round(math.sin(a) * t), log(log_name, 'x' if abs(math.cos(a)) > abs(math.sin(a)) else 'z'))
        blobs.append((x + round(math.cos(a) * bl), by + bl // 2 + 1, z + round(math.sin(a) * bl), crown - 1))
    for (bx, by, bz, br) in blobs:
        for dx in range(-br, br + 1):
            for dy in range(-br + 1, br):
                for dz in range(-br, br + 1):
                    d = math.sqrt(dx * dx + (dy * 1.4) ** 2 + dz * dz)
                    if d <= br + r.random() * 0.6 - 0.2 and not S.is_solid(bx + dx, by + dy, bz + dz):
                        S.set(bx + dx, by + dy, bz + dz, leaves(leaf))


def scatter_ground(S, x0, x1, z0, z1, y, items, density):
    """Plants on the ground layer y (placed at y+1) where nothing is."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if S.chance(density) and not S.is_solid(x, y + 1, z) and S.is_solid(x, y, z):
                S.set(x, y + 1, z, S.pick(*items))


# ------------------------------------------------------------- Macaw's Roofs helpers
# A roof piece's facing points uphill (towards the ridge), like a stair. Shapes and corner joints are left for the game
# to work out on placement (the site pieces place with shape updates on).

def mroof(mat, facing, kind='roof'):
    return f'mcwroofs:{mat}_{kind}[facing={facing},half=bottom,shape=straight]'


def gable_z(S, x0, x1, z0, z1, y0, mat, kind='roof', ridge=True, skip=None):
    """Like gable(), but with the ridge running along z (the roof slopes down to the east and west)."""
    n = (x1 - x0 + 1) // 2
    for i in range(n):
        for z in range(z0, z1 + 1):
            for x, f in ((x0 + i, 'east'), (x1 - i, 'west')):
                if skip and skip(x, z):
                    continue
                S.set(x, y0 + i, z, mroof(mat, f, kind))
    top = y0 + n
    if ridge and (x1 - x0 + 1) % 2:
        for z in range(z0, z1 + 1):
            if not (skip and skip(x0 + n, z)):
                S.set(x0 + n, top, z, f'mcwroofs:{mat}_top_roof')
    return top


def gable(S, x0, x1, z0, z1, y0, mat, kind='roof', ridge=True, skip=None, cap=None):
    """A gabled roof with its ridge along x over x0..x1, z0..z1, eaves at height y0. Steep kinds rise 2 per row.
    skip(x, z) -> True leaves a hole (fallen roof). Returns the ridge height."""
    rise = 2 if kind == 'steep_roof' else 1
    n = (z1 - z0 + 1) // 2
    for i in range(n):
        for x in range(x0, x1 + 1):
            for z, f in ((z0 + i, 'south'), (z1 - i, 'north')):
                if skip and skip(x, z):
                    continue
                y = y0 + i * rise
                S.set(x, y, z, mroof(mat, f, kind))
                if rise == 2:
                    S.set(x, y + 1, z, mroof(mat, f, 'upper_steep_roof'))
    top = y0 + n * rise
    if ridge:
        zs = [z0 + n] if (z1 - z0 + 1) % 2 else []
        for x in range(x0, x1 + 1):
            for z in zs:
                if not (skip and skip(x, z)):
                    S.set(x, top, z, cap or f'mcwroofs:{mat}_top_roof')
    return top


def hip(S, x0, x1, z0, z1, y0, mat, kind='roof', skip=None, ridge_cap=True):
    """A hipped roof over the rectangle, sloping in from all four sides; a ridge along the long axis on top."""
    i = 0
    while True:
        a0, a1, b0, b1 = x0 + i, x1 - i, z0 + i, z1 - i
        if a1 - a0 < 1 or b1 - b0 < 1:
            break
        y = y0 + i
        for x in range(a0, a1 + 1):
            for z in range(b0, b1 + 1):
                if x not in (a0, a1) and z not in (b0, b1):
                    continue
                if skip and skip(x, z):
                    continue
                if z == b0:
                    f = 'south'
                elif z == b1:
                    f = 'north'
                elif x == a0:
                    f = 'east'
                else:
                    f = 'west'
                S.set(x, y, z, mroof(mat, f, kind))
        i += 1
    a0, a1, b0, b1 = x0 + i, x1 - i, z0 + i, z1 - i
    if ridge_cap:
        for x in range(min(a0, a1), max(a0, a1) + 1):
            for z in range(min(b0, b1), max(b0, b1) + 1):
                S.set(x, y0 + i, z, f'mcwroofs:{mat}_top_roof')
    return y0 + i


# ------------------------------------------------------------- curse helpers: corruption, charms, spikes
SOFT = ('stairs', 'slab', 'fence', '_wall', 'pane', 'door', 'carpet', 'lantern', 'candle', 'chain', 'roof', 'window',
        'curtain', 'bench', 'chair', 'desk', 'table', 'cushion', 'sign', 'banner', 'glass', 'leaves', 'petals', 'grass',
        'fern', 'flower', 'rose', 'tulip', 'torch', 'bars', 'bell', 'chest', 'barrel', 'lectern', 'vine', 'cobweb',
        'bush', 'lily', 'pot', 'shelf', 'cupboard', 'drawer', 'seal', 'campfire', 'skull', 'button', 'rod', 'pickle',
        'coral', 'kelp', 'dripstone', 'fungus', 'roots', 'water', 'lava', 'air', 'snow', 'path', 'paving', 'flagstone',
        'gate', 'bridge', 'moss_carpet', 'cluster', 'sculk_vein', 'pillar', 'column', 'gold_block', 'quartz')
NOT_VEIN = ('seal', 'chest', 'barrel', 'lantern', 'candle', 'campfire', 'shroomlight', 'sea_lantern', 'glowstone')


def cube(s):
    return s is not None and not any(k in s for k in SOFT)


def exposed(S, x, y, z):
    for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
        n = S.get(x + dx, y + dy, z + dz)
        if n is None or n.startswith('air') or not cube(n):
            return True
    return False


def top(S, x, z, y_hi=None):
    """The highest full block in a column, or None."""
    for y in range((S.size[1] - 1) if y_hi is None else y_hi, -1, -1):
        if cube(S.get(x, y, z)):
            return y
    return None


def creep(S, x, y, z, steps, blocks, bias=(0.0, -0.35, 0.0), box=None):
    """Corruption crawling over surfaces: a walk across exposed full blocks, recolouring each one it crosses.
    bias leans the walk (downward by default, so it runs down walls like something dripping)."""
    x, y, z = int(x), int(y), int(z)
    nbrs = [(dx, dy, dz) for dx in (-1, 0, 1) for dy in (-1, 0, 1) for dz in (-1, 0, 1)
            if (dx, dy, dz) != (0, 0, 0) and abs(dx) + abs(dy) + abs(dz) <= 2]
    for _ in range(steps):
        s = S.get(x, y, z)
        if cube(s) and not any(k in s for k in NOT_VEIN):
            S.set(x, y, z, S.pick(*blocks))
        opts = []
        for dx, dy, dz in nbrs:
            nx, ny, nz = x + dx, y + dy, z + dz
            if box and not (box[0] <= nx <= box[3] and box[1] <= ny <= box[4] and box[2] <= nz <= box[5]):
                continue
            if cube(S.get(nx, ny, nz)) and exposed(S, nx, ny, nz):
                w = 1.0 + dx * bias[0] + dy * bias[1] * 3 + dz * bias[2]
                opts.append(((nx, ny, nz), max(0.05, w)))
        if not opts:
            return
        x, y, z = S.pick(*opts)


def corrupt(S, x0, y0, z0, x1, y1, z1, walks, steps, blocks, bias=(0.0, -0.35, 0.0)):
    """Start `walks` creeping veins at random exposed blocks inside the box."""
    box = (x0, y0, z0, x1, y1, z1)
    tries = 0
    while walks > 0 and tries < walks * 200:
        tries += 1
        x, y, z = S.r.randint(x0, x1), S.r.randint(y0, y1), S.r.randint(z0, z1)
        if cube(S.get(x, y, z)) and exposed(S, x, y, z):
            creep(S, x, y, z, steps, blocks, bias, box)
            walks -= 1


def ground_veins(S, cx, cz, radius, n, blocks, length=(10, 26), y_hi=None, glow=None, glow_p=0.0):
    """Veins radiating out across the ground from a centre, like cracks of something spreading under the soil."""
    r = S.r
    for i in range(n):
        a = i * math.tau / n + r.uniform(-0.3, 0.3)
        d = r.uniform(0, radius * 0.25)
        x, z = cx + math.cos(a) * d, cz + math.sin(a) * d
        for _ in range(r.randint(*length)):
            a += r.uniform(-0.5, 0.5)
            x, z = x + math.cos(a), z + math.sin(a)
            if math.hypot(x - cx, z - cz) > radius:
                break
            y = top(S, int(round(x)), int(round(z)), y_hi)
            if y is None:
                continue
            s = S.get(round(x), y, round(z))
            if any(k in s for k in NOT_VEIN):
                continue
            S.set(x, y, z, glow if glow and r.random() < glow_p else S.pick(*blocks))


def talisman(S, x, y, z, facing, colour='white'):
    """A paper charm pasted on a wall (a plain wall banner hangs like a long ofuda strip)."""
    S.set(x, y, z, st(f'{colour}_wall_banner', facing=facing))


def dangle(S, x, y, z, n, end=None, link='chain'):
    """Something hanging down from (x, y, z): n links, then an end piece."""
    for i in range(n):
        S.set(x, y - i, z, st(link) if link == 'chain' else link)
    if end:
        S.set(x, y - n, z, end)


def spike(S, x, y, z, h, blocks, base=1.6, lean=(0.0, 0.0), tip=None, solid_base=True):
    """A tapering spike (tooth, spire, thorn) rising h blocks from (x, y, z), leaning by `lean` blocks per block up."""
    for i in range(h):
        t = i / max(1, h - 1)
        rad = base * (1 - t) + 0.25
        px, pz = x + lean[0] * i, z + lean[1] * i
        for dx in range(-int(rad) - 1, int(rad) + 2):
            for dz in range(-int(rad) - 1, int(rad) + 2):
                if dx * dx + dz * dz <= rad * rad + 0.3:
                    S.set(px + dx, y + i, pz + dz, S.pick(*blocks))
    if tip:
        S.set(x + lean[0] * h, y + h, z + lean[1] * h, tip)


def sphere(S, cx, cy, cz, r, state, hollow=False, ry=None):
    ry = ry or r
    for x in range(int(cx - r - 1), int(cx + r + 2)):
        for y in range(int(cy - ry - 1), int(cy + ry + 2)):
            for z in range(int(cz - r - 1), int(cz + r + 2)):
                d = math.sqrt(((x - cx) / r) ** 2 + ((y - cy) / ry) ** 2 + ((z - cz) / r) ** 2)
                if d <= 1.0 and (not hollow or d > 1.0 - 1.2 / r):
                    S.set(x, y, z, state() if callable(state) else state)


def line(S, a, b, state, thick=0.0):
    """A straight run of blocks from point a to point b (beams, ribs, struts), optionally thickened."""
    n = int(max(abs(b[0] - a[0]), abs(b[1] - a[1]), abs(b[2] - a[2])) * 1.5) + 1
    for i in range(n + 1):
        t = i / n
        x, y, z = (a[k] + (b[k] - a[k]) * t for k in range(3))
        if thick <= 0:
            S.set(x, y, z, state() if callable(state) else state)
        else:
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1):
                    for dz in (-1, 0, 1):
                        if dx * dx + dy * dy + dz * dz <= thick * thick:
                            S.set(x + dx, y + dy, z + dz, state() if callable(state) else state)


# the curse's palette: what corruption is made of
MIASMA = [('chipped:crying_blackstone', 2), ('crying_obsidian', 1), ('sculk', 4), ('chipped:sad_blackstone', 1)]
FLESH = [('nether_wart_block', 4), ('chipped:eyed_nether_wart_block', 1), ('chipped:bubbling_nether_wart_block', 2),
         ('chipped:spongy_nether_wart_block', 2), ('crimson_hyphae', 1)]
