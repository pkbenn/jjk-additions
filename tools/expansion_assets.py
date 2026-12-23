"""0.61 data and icons: spawn eggs, names, talisman recipes, the three new trophies. Run from the repo root."""
import json
import os
from PIL import Image, ImageColor

R = "src/main/resources/"
A, D = R + "assets/jjk/", R + "data/jjk/"
BOSSES = {"cannoneer": ("Cannoneer", "fire_charge"), "framebound_heir": ("Framebound Heir", "crimson_fungus"), "quicksilver_alchemist": ("Quicksilver Alchemist", "iron_ingot")}


def out(path, o):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(o, open(path, "w"), indent=2, ensure_ascii=False)


lang = json.load(open(A + "lang/en_us.json"))
for c, name in [("rival_sorcerer", "Rival Sorcerer")] + [(k, v[0]) for k, v in BOSSES.items()]:
    out(A + f"models/item/{c}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
    lang[f"entity.jjk.{c}"] = name
    lang[f"item.jjk.{c}_spawn_egg"] = name + " Spawn Egg"
for c, (name, item) in BOSSES.items():
    lang["item.jjk.talisman_" + c] = "Summoning Talisman: " + name
    out(A + f"models/item/talisman_{c}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "jjk:item/talisman_" + c}})
    out(D + f"recipe/talisman_{c}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["BTB", "TCT", "BTB"],
        "key": {"B": {"item": "jjk:curse_bone"}, "C": {"item": "jjk:calamity_core"}, "T": {"item": "minecraft:" + item}}, "result": {"id": "jjk:talisman_" + c, "count": 1}})
lang["block.jjk.colony_barrier"] = "Colony Barrier"

ICONS = {
    "shed_cocoon_husk": ("Shed Cocoon Husk", dict(o="#2C2014", a="#E8DCB4", b="#C4AE7A", c="#927648", d="#2A0C1C", p="#E8609A"), """
.......oo.......
.......oc.......
......oabo......
.....oaabbo.....
....occcbbbo....
....oaaddbbco...
...oaaaddpbbo...
...occcdpdcco...
...oaaddpdbbo...
...oaadpddbbo...
...occcddbcco...
....oaaddbbo....
....obbbbbco....
.....occcco.....
......obco......
.......oo......."""),
    "sphere_of_living_metal": ("Sphere of Living Metal", dict(o="#262C34", w="#FFFFFF", a="#DCE6EE", b="#A8B6C4", c="#73828F", d="#4C5864"), """
................
......oooo......
....ooaaaaoo....
...oaaaaabbbo...
..oawwaaabbbco..
..oawwaabbbbco..
.oaaaaaabbbcddo.
.oaaaabbbbccddo.
.oabbbbbcccdddo.
.obbbbcccaacddo.
..obccccaaccdo..
..occccccccddo..
...ooddddddoo...
.....oooooo.oo..
...oo......obco.
..oabo......oo.."""),
    "spent_cannon_core": ("Spent Cannon Core", dict(o="#1E1610", a="#E8C468", b="#B88A34", c="#7A5818", k="#30241C", g="#BFF6FF", h="#5CD0EA", i="#2A88A8"), """
................
....oooooooo....
...oabbbbbbco...
...oaoooooobo...
..ooakkkkkkcoo..
..obakhhhhkccbo.
..oakkhgghhkcco.
..oakhggggihkco.
..oakhggghihkco.
..oakkhhghikcco.
..obakhiiikkcbo.
..ooakkkkkkcoo..
...oaoooooobo...
...oabbbbccco...
....oooooooo....
................"""),
}
for n, (name, pal, art) in ICONS.items():
    img = Image.new("RGBA", (16, 16))
    rows = art.strip("\n").split("\n")
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (n, [len(r) for r in rows])
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch != ".":
                img.putpixel((x, y), ImageColor.getrgb(pal[ch]) + (255,))
    img.save(A + f"textures/item/{n}.png")
    out(A + f"models/item/{n}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "jjk:item/" + n}})
    lang["item.jjk." + n] = name
out(A + "lang/en_us.json", lang)

s = Image.new("RGB", (6 * 170, 170), (40, 38, 48))
for i, n in enumerate(list(ICONS) + ["talisman_" + b for b in BOSSES]):
    t = Image.open(A + f"textures/item/{n}.png").resize((160, 160), Image.NEAREST)
    s.paste(t, (i * 170 + 5, 5), t)
s.save("/tmp/icons61.png")
