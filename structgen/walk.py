"""Can a player walk it? From outside each template to its ward, every chest and every wave spot, and back out.
    python3 structgen/walk.py"""
import sys, os
sys.argv = sys.argv[:1] + ['/tmp/mc/client.jar'] + sys.argv[1:]
from preview import load
SOFT = ('air', 'light', 'banner', 'sign', 'rail', 'petals', 'carpet', 'roots', 'fungus', 'vines', 'cobweb', 'torch', 'hook', 'candle')
KIND = {'pit': 26, 'detention': 2, 'platform': 16, 'parade': 2, 'colony': 2, 'warehouse': 2, 'cocoon': 3, 'pavilion': 2}
bad = 0
for name, G in KIND.items():
    (sx, sy, sz), cells = load(os.path.join(os.path.dirname(os.path.abspath(__file__)), f'../src/main/resources/data/jjk/structure/{name}.nbt'))
    def solid(p):
        x, y, z = p
        c = cells.get(p)
        if c is None: return y <= G
        n = c[0].split(':')[1]
        if n == 'light_gray_concrete' or n == 'lightning_rod': return True
        if n == 'colony_barrier': return c[1]['open'] == 'false'
        return not (n in ('air', 'light') or any(n.endswith(k) or k in n and k != 'light' and k != 'air' for k in SOFT[2:]) or n == 'ladder')
    tall = lambda p: p in cells and any(cells[p][0].endswith(k) for k in ('_wall', '_fence', 'iron_bars'))
    ladder = lambda p: p in cells and cells[p][0].endswith('ladder')
    free = lambda p: not solid(p) and not solid((p[0], p[1] + 1, p[2]))
    stand = lambda p: free(p) and (solid((p[0], p[1] - 1, p[2])) and not tall((p[0], p[1] - 1, p[2])) or ladder(p))
    def nbrs(p):
        x, y, z = p; out = []
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            q = (x + dx, y, z + dz)
            if free(q):
                if stand(q): out.append(q)
                else:
                    for k in range(1, 4):
                        d = (q[0], y - k, q[2])
                        if solid(d): break
                        if stand(d): out.append(d); break
            up = (x + dx, y + 1, z + dz)
            if stand(up) and not solid((x, y + 2, z)): out.append(up)
        if ladder(p):
            for d in (1, -1):
                q = (x, y + d, z)
                if free(q): out.append(q)
        elif ladder((x, y - 1, z)): out.append((x, y - 1, z))
        return [q for q in out if -1 <= q[0] <= sx and -1 <= q[2] <= sz and q[1] >= 0]
    start = next((x, G + 1, -1) for x in [sx // 2]) if name not in ('platform',) else (6, G + 1, sz)
    def flood(s):
        seen, todo = {s}, [s]
        while todo:
            for q in nbrs(todo.pop()):
                if q not in seen: seen.add(q); todo.append(q)
        return seen
    seen = flood(start)
    near = lambda p: any((p[0] + a, p[1] + b, p[2] + c) in seen for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1))
    goals = [(p, c[0].split(':')[1], c[1]) for p, c in cells.items() if c[0].endswith(('curse_seal', ':chest', ':light'))]
    miss = [(p, n) for p, n, _ in goals if not near(p)]
    stuck = [(p, n) for p, n, _ in goals if n == 'light' and near(p) and start not in flood(p)]
    spots = {}
    for p, n, pr in goals:
        if n == 'light': spots[pr['level']] = spots.get(pr['level'], 0) + 1
    bad += len(miss) + len(stuck)
    print(name, 'spots', spots, 'chests', sum(n == 'chest' for _, n, _ in goals), 'UNREACHABLE' if miss else 'reachable', miss, 'NO WAY BACK ' + str(stuck) if stuck else '')
sys.exit(bad > 0)
