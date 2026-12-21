"""Adds two reaction clips to every curse and shikigami model, without touching models or textures:
  hurt  - a short flinch: the body jolts back and squashes, the head snaps, then it all settles (0.4 s)
  death - the collapse while it dissolves: it buckles, sags and sinks (0.7 s, held)
Rewrites only animations/entity/<name>.animation.json.   python3 curses/reactions.py"""
import json, os, random
import models, shikigami

ASSETS = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk")


def add(m):
    root = [b.name for b in m.bones if not b.parent][0]
    heads = [b.name for b in m.bones if b.name == "head"] or [b.name for b in m.bones if "head" in b.name][:1]
    rnd = random.Random(m.name)
    side = rnd.choice((-1, 1))
    h = m.anim("hurt", 0.4, loop=False)
    h.rot(root, {0.0: (0, 0, 0), 0.05: (-18, 0, 7 * side), 0.16: (6, 0, -3 * side), 0.4: (0, 0, 0)})
    h.pos(root, {0.0: (0, 0, 0), 0.05: (0, -1.2, 2.4), 0.16: (0, 0.3, -0.5), 0.4: (0, 0, 0)})
    h.scale(root, {0.0: (1, 1, 1), 0.05: (1.07, 0.9, 1.07), 0.16: (0.97, 1.04, 0.97), 0.4: (1, 1, 1)})
    for hd in heads:
        h.rot(hd, {0.0: (0, 0, 0), 0.07: (-24, 10 * side, 0), 0.2: (8, -3 * side, 0), 0.4: (0, 0, 0)})
    d = m.anim("death", 0.7, loop="hold")
    d.rot(root, {0.0: (0, 0, 0), 0.08: (-16, 0, 6 * side), 0.3: (22, 0, 14 * side), 0.7: (38, 0, 22 * side)})
    d.pos(root, {0.0: (0, 0, 0), 0.08: (0, 0.6, 0), 0.7: (0, -4, 0)})
    for hd in heads:
        d.rot(hd, {0.0: (0, 0, 0), 0.1: (-30, 0, 0), 0.7: (35, 12 * side, 0)})
    return m


if __name__ == "__main__":
    for fn in models.ALL + shikigami.ALL:
        m = add(fn())
        path = os.path.join(ASSETS, "animations/entity", m.name + ".animation.json")
        with open(path, "w") as f:
            json.dump(m.animation_json(), f, separators=(",", ":"))
        print(m.name, "->", ", ".join(m.anims))
