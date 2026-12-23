"""Cutaway pictures and layer maps of the templates, for looking at them without the game.
    python3 structgen/preview.py <client.jar> <out folder> <name> [cut]      cut: hide everything in front of this z / above y, e.g. z<18 or y>10"""
import io, sys, zipfile, math, re
import nbtlib, numpy as np
from PIL import Image, ImageDraw
jar = zipfile.ZipFile(sys.argv[1]); names = set(jar.namelist())
ALIAS = {'moss_carpet': 'moss_block', 'light': None, 'air': None, 'iron_bars': 'iron_bars', 'curse_seal': (230, 40, 60), 'colony_barrier': (150, 200, 240), 'chest': (200, 130, 40), 'ladder': 'ladder', 'soul_campfire': (70, 220, 230),
         'soul_lantern': (90, 230, 230), 'lantern': (250, 200, 90), 'decorated_pot': (170, 90, 60), 'skeleton_skull': (220, 220, 210), 'anvil': 'anvil', 'end_rod': (250, 245, 235), 'pink_petals': 'pink_petals', 'white_wall_banner': (245, 240, 220)}

def colour(name):
    n = name.split(':')[1]
    if n in ALIAS:
        a = ALIAS[n]
        if a is None or isinstance(a, tuple): return a
        n = a
    base = re.sub(r'_(stairs|slab|wall|fence|wall_sign|pane|trapdoor)$', '', n)
    base = re.sub(r'_wall$', '', base)
    for c in (n, n + '_top', n + '_side', n + '_front', base, base + 's', base + '_planks', base + '_top', base + '_side', base + '_block_side', base.replace('hyphae', 'stem'), base.replace('_wood', '_log'), base.replace('smooth_quartz', 'quartz_block_bottom').replace('quartz_pillar', 'quartz_block_side'), 'quartz_block_side' if 'quartz' in n else ''):
        p = f'assets/minecraft/textures/block/{c}.png'
        if p in names:
            im = np.asarray(Image.open(io.BytesIO(jar.read(p))).convert('RGBA')).reshape(-1, 4).astype(float)
            im = im[im[:, 3] > 40]
            return tuple(int(v) for v in im[:, :3].mean(0))
    print('no colour for', name); return (255, 0, 255)

def load(path):
    f = nbtlib.load(path); pal = [str(p['Name']) for p in f['palette']]
    props = [{k: str(v) for k, v in p.get('Properties', {}).items()} for p in f['palette']]
    return tuple(int(v) for v in f['size']), {tuple(int(v) for v in b['pos']): (pal[int(b['state'])], props[int(b['state'])], b.get('nbt')) for b in f['blocks']}

def render(cells, size, keep, s=9, barrier=False):
    cache = {}; vis = {}
    for p, (n, pr, _) in cells.items():
        if n not in cache: cache[n] = colour(n)
        if cache[n] is not None and keep(*p) and (barrier or not n.endswith('colony_barrier')): vis[p] = (cache[n], n, pr)
    W = int((size[0] + size[2]) * s * .87) + 40; H = int((size[0] + size[2]) * s * .5 + size[1] * s) + 60
    im = Image.new('RGB', (W, H), (24, 22, 30)); d = ImageDraw.Draw(im)
    ox, oy = 20 + size[2] * s * .87, size[1] * s + 30
    def P(x, y, z): return (ox + (x - z) * s * .87, oy + (x + z) * s * .5 - y * s)
    # seen from the north-east-front: flip z so the front (z = 0) faces the viewer
    D = size[2]
    for (x, y, z) in sorted(vis, key=lambda p: (p[0] + (D - p[2]) , p[1])):
        c, n, pr = vis[(x, y, z)]; Z = D - 1 - z
        h = .5 if '_slab' in n and pr.get('type') == 'bottom' or 'carpet' in n or 'petals' in n else 1
        thin = any(k in n for k in ('_wall', 'fence', 'lantern', 'chain', 'ladder', 'bars', 'pane', 'sign', 'rod', 'vines', 'candle', 'roots', 'rail', 'cobweb', 'fungus', 'banner', 'skull', 'hook')) and 'sea' not in n
        q = .3 if thin else 0
        a, b, e, f = x + q, x + 1 - q, Z + q, Z + 1 - q
        full = lambda p: p in vis and not any(k in vis[p][1] for k in ('_slab', '_wall', 'lantern', 'pane', 'ladder', 'chain', 'bars', 'stairs'))
        t = tuple(min(255, int(v * 1.12)) for v in c); l = tuple(int(v * .82) for v in c); r = tuple(int(v * .62) for v in c)
        if not full((x, y + 1, z)) or h < 1: d.polygon([P(a, y + h, e), P(b, y + h, e), P(b, y + h, f), P(a, y + h, f)], fill=t)
        if not full((x, y, z - 1)): d.polygon([P(a, y + h, f), P(b, y + h, f), P(b, y, f), P(a, y, f)], fill=l)
        if not full((x + 1, y, z)): d.polygon([P(b, y + h, e), P(b, y + h, f), P(b, y, f), P(b, y, e)], fill=r)
    return im

if __name__ == '__main__':
    out, name = sys.argv[2], sys.argv[3]
    size, cells = load(f'src/main/resources/data/jjk/structure/{name}.nbt')
    cut = sys.argv[4] if len(sys.argv) > 4 else 'True'
    keep = eval('lambda x, y, z: ' + cut)
    im = render(cells, size, keep)
    if name == 'colony': im = Image.blend(im, render(cells, size, lambda x, y, z: cells[(x, y, z)][1].get('open') != 'true', barrier=True), .35)
    im.save(f'{out}/{name}{"" if cut == "True" else "_cut"}.png')
