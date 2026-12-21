"""Writes every curse's model, textures and animations into the mod's assets, plus preview sheets."""
import sys, os
from models import *
from PIL import ImageDraw

ASSETS = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk")
only = sys.argv[1:]
tiles = []
for fn in ALL:
    m = fn()
    if only and m.name not in only:
        continue
    m.write(ASSETS)
    frames = [m.render(size=300)]
    walk, atk = m.anims.get("walk"), m.anims.get("attack")
    if walk: frames.append(m.render(walk, walk.length * 0.25, size=300))
    if atk: frames.append(m.render(atk, atk.length * 0.45, size=300))
    extra = [a for n, a in m.anims.items() if n not in ("idle", "walk", "attack")]
    if extra: frames.append(m.render(extra[0], extra[0].length * 0.55, size=300))
    frames.append(m.render(size=300, yaw=-145 + 180 - 180 + 35 + 180))  # back view
    row = Image.new("RGBA", (300 * len(frames), 320), (24, 22, 30, 255))
    for i, f in enumerate(frames):
        row.paste(f, (300 * i, 20))
    ImageDraw.Draw(row).text((6, 4), f"{m.name}  atlas {m.atlas[0]}x{m.atlas[1]}  anims: {', '.join(m.anims)}", fill=(230, 230, 230))
    row.save(f"/tmp/prev_{m.name}.png")
    print(m.name, m.atlas, len(m.bones), "bones", sum(len(b.cubes) for b in m.bones), "cubes")
