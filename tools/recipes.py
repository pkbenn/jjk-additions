"""Writes every jjk recipe. Run from the project root: python3 tools/recipes.py

Recipes are chains now (0.54.0). Curse remains are worked into parts at the Cursed Workbench; the stronger parts are then
finished with cursed energy in the Cursed Crucible (type jjk:infusion); tools and armour are made from parts plus
ordinary Minecraft progression (iron, gold, diamonds, echo shards, netherite).

  Grade 4 remains (chitin):     chitin plate, cursed twine, ward paper
  Grade 3 remains (sinew):      sinew cord, bound grip, raw cursed steel  -> crucible (Grade 3, 150 CE) -> cursed steel ingot
  Grade 2/1 remains (bone):     ossified plate, bone frame               -> crucible (Grade 2, 450 CE) -> tempered bone frame
  Special Grade (calamity core): unsealed core                           -> crucible (Special Grade, 1200 CE) -> sealed calamity core
"""
import json, os

OUT = 'src/main/resources/data/jjk/recipe'
M = {
    'C': 'jjk:curse_chitin', 'S': 'jjk:cursed_sinew', 'B': 'jjk:curse_bone', 'K': 'jjk:calamity_core',
    # parts
    'P': 'jjk:chitin_plate', 'T': 'jjk:cursed_twine', 'W': 'jjk:ward_paper', 'O': 'jjk:sinew_cord', 'G': 'jjk:bound_grip',
    'X': 'jjk:cursed_steel_ingot', 'Q': 'jjk:ossified_plate', 'F': 'jjk:tempered_bone_frame', 'Z': 'jjk:sealed_calamity_core',
}

def ing(v):
    v = M.get(v, v)
    return {'tag': v[1:]} if v.startswith('#') else {'item': v if ':' in v else 'minecraft:' + v}

def shaped(name, pattern, key=None, count=1, cursed=True, category='equipment'):
    key = key or {}
    chars = {c for row in pattern for c in row if c != ' '}
    k = {}
    for c in sorted(chars):
        k[c] = ing(key[c] if c in key else M[c])
    return name, {'type': 'jjk:cursed_shaped' if cursed else 'minecraft:crafting_shaped', 'category': category,
                  'pattern': pattern, 'key': k, 'result': {'id': 'jjk:' + name, 'count': count}}

def shapeless(name, items, count=1, category='misc'):
    return name, {'type': 'jjk:cursed_shapeless', 'category': category,
                  'ingredients': [ing(i) for i in items], 'result': {'id': 'jjk:' + name, 'count': count}}

def infusion(name, ingredient, result, energy, grade):
    return name, {'type': 'jjk:infusion', 'ingredient': ing(ingredient), 'energy': energy, 'min_grade': grade,
                  'result': {'id': result, 'count': 1}}

R = [
    # ---- the stations
    shaped('cursed_workbench', ['CPC', 'CTC'], {'P': 'paper', 'T': 'crafting_table'}, cursed=False, category='misc'),
    shaped('cursed_crucible', ['WPW', 'DKD', 'DDD'], {'D': 'polished_deepslate', 'K': 'cauldron'}, category='misc'),

    # ---- parts: Grade 4 remains
    shaped('chitin_plate', [' C ', 'CIC', ' C '], {'I': 'iron_ingot'}, category='misc'),
    shapeless('cursed_twine', ['string', 'string', 'string', 'C'], 2),
    shapeless('ward_paper', ['paper', 'paper', 'paper', 'C', 'ink_sac'], 3),
    # ---- parts: Grade 3 remains
    shapeless('sinew_cord', ['S', 'S', 'string']),
    shaped('bound_grip', ['O', 'k', 'L'], {'k': 'stick', 'L': 'leather'}, category='misc'),
    shaped('raw_cursed_steel', [' P ', 'SIS', ' g '], {'I': 'iron_ingot', 'g': 'gold_ingot'}, category='misc'),
    infusion('cursed_steel_ingot', 'jjk:raw_cursed_steel', 'jjk:cursed_steel_ingot', 150, 1),
    # ---- parts: Grade 2 and Grade 1 remains
    shaped('ossified_plate', ['BXB', 'BaB'], {'a': 'amethyst_shard'}, category='misc'),
    shaped('bone_frame', ['BdB', 'BXB', 'BdB'], {'d': 'diamond'}, category='misc'),
    infusion('tempered_bone_frame', 'jjk:bone_frame', 'jjk:tempered_bone_frame', 450, 2),
    # ---- parts: Special Grade remains
    shaped('unsealed_core', ['EnE', 'EKE', 'EnE'], {'E': 'echo_shard', 'n': 'netherite_scrap'}, category='misc'),
    infusion('sealed_calamity_core', 'jjk:unsealed_core', 'jjk:sealed_calamity_core', 1200, 4),

    # ---- Grade 4 tier: chitin
    shaped('straw_doll', ['HTH', 'TPT', ' n '], {'H': 'hay_block', 'n': 'iron_nugget'}),
    shaped('veil_talisman', ['WiW', 'WgW'], {'i': 'ink_sac', 'g': 'glowstone_dust'}, count=2, category='misc'),
    shaped('cursed_spirit_orb', ['aCa', 'CeC', 'aCa'], {'a': 'amethyst_shard', 'e': 'ender_pearl'}, count=2, category='misc'),

    # ---- Grade 3 tier: sinew and cursed steel
    shaped('maki_glasses', ['nOn', 'tqt'], {'n': 'gold_nugget', 't': 'tinted_glass', 'q': 'quartz'}),
    shaped('slaughter_demon', ['  X', ' X ', 'G  ']),
    shaped('miwa_katana', ['  X', ' X ', 'PG ']),
    shaped('kamo_bow', [' Or', 'XbO', ' Or'], {'b': 'bow', 'r': 'redstone'}),
    shaped('throat_medicine', [' g ', 'ShS', ' m '], {'g': 'glowstone_dust', 'h': 'honey_bottle', 'm': 'glistering_melon_slice'}, category='misc'),

    # ---- Grade 2 tier: bone, ossified plates, cursed steel, diamonds
    shaped('cursed_corpse', ['wOw', 'ObO', 'wOw'], {'w': '#minecraft:wool', 'b': 'jjk:bone_frame'}, category='misc'),
    shaped('vibraslap', [' QX', ' OX', 'G  ']),
    shaped('mai_revolver', ['XXX', 'QdO', ' G '], {'d': 'diamond'}),
    shaped('nobara_hammer', ['XQX', ' G ', ' k '], {'k': 'stick'}),
    shaped('kashimo_staff', ['  l', ' Q ', 'Gr '], {'l': 'lightning_rod', 'r': 'redstone_block'}),
    shaped('meimei_axe', ['XXQ', 'XG ', ' G ']),
    shaped('gojo_blindfold', ['wOw', 'ede'], {'w': 'black_wool', 'e': 'ender_eye', 'd': 'diamond'}),
    shaped('momo_broom', ['  Q', ' k ', 'hmh'], {'k': 'stick', 'h': 'hay_block', 'm': 'phantom_membrane'}),

    # ---- Grade 1 tier: a sealed calamity core, a tempered frame, netherite
    shaped('nanami_blunt_blade', ['  N', ' Z ', 'FG '], {'N': 'netherite_ingot'}),
    shaped('dragon_bone', [' FF', ' ZF', 'G  ']),
    shaped('yuta_katana', ['  N', ' F ', 'ZG '], {'N': 'netherite_ingot'}),
    shaped('black_rope', ['QOQ', 'OZO', 'QOQ']),

    # ---- the Finger Altar: what calls Sukuna has to be sealed first
    shaped('finger_altar', ['ErE', 'QZQ', 'BBB'], {'E': 'echo_shard', 'r': 'red_candle'}, category='misc'),

    # ---- the Rebirth Seal (technique reroll): two sealed cores and a finger, then bound with cursed energy
    shaped('unbound_rebirth_seal', ['WZW', 'FfF', 'WZW'], {'f': 'jjk:sukuna_finger'}, category='misc'),
    infusion('rebirth_seal', 'jjk:unbound_rebirth_seal', 'jjk:rebirth_seal', 1500, 3),
]

# ---- armour: each set built from its tier's parts
ARMOR = {
    'chitin':  {'helmet': ['PCP', 'C C'], 'chestplate': ['C C', 'PPP', 'CPC'], 'leggings': ['PPP', 'C C', 'C C'], 'boots': ['C C', 'P P']},
    'sinew':   {'helmet': ['OXO', 'O O'], 'chestplate': ['O O', 'XOX', 'OXO'], 'leggings': ['XOX', 'O O', 'O O'], 'boots': ['O O', 'X X']},
    'ossuary': {'helmet': ['QBQ', 'B B'], 'chestplate': ['B B', 'QdQ', 'QQQ'], 'leggings': ['QQQ', 'B B', 'B B'], 'boots': ['B B', 'Q Q']},
}
for mat, pieces in ARMOR.items():
    for piece, pat in pieces.items():
        R.append(shaped(f'{mat}_{piece}', pat, {'d': 'diamond'}))
for piece in ('helmet', 'chestplate', 'leggings', 'boots'):
    R.append(shapeless(f'calamity_{piece}', [f'jjk:ossuary_{piece}', 'Z', 'netherite_ingot'], category='equipment'))


def totals():
    """Raw cost of every result, all the way down (curse remains, vanilla items, cursed energy)."""
    recipes = {d['result']['id']: d for _, d in R}
    from collections import Counter
    memo = {}
    def cost(item):
        if item in memo: return memo[item]
        d = recipes.get(item)
        c = Counter()
        if d is None or item in ('jjk:cursed_workbench', 'jjk:cursed_crucible'):
            c[item] += 1
            memo[item] = c
            return c
        n = d['result']['count']
        if d['type'] == 'jjk:infusion':
            sub = Counter(); sub.update(cost(d['ingredient'].get('item', d['ingredient'].get('tag')))); sub['cursed energy'] += d['energy']
        elif 'pattern' in d:
            sub = Counter()
            for row in d['pattern']:
                for ch in row:
                    if ch != ' ':
                        i = d['key'][ch]; sub.update(cost(i.get('item', '#' + i.get('tag', ''))))
        else:
            sub = Counter()
            for i in d['ingredients']: sub.update(cost(i.get('item', '#' + i.get('tag', ''))))
        for k in sub: c[k] += sub[k] / n
        memo[item] = c
        return c
    return cost


if __name__ == '__main__':
    for f in os.listdir(OUT):
        if f.endswith('.json'): os.remove(os.path.join(OUT, f))
    for name, data in R:
        json.dump(data, open(os.path.join(OUT, name + '.json'), 'w'), indent=2)
    print(len(R), 'recipes,', sum(1 for _, d in R if d['type'] == 'jjk:infusion'), 'infusions')
    cost = totals()
    for item in ('jjk:slaughter_demon', 'jjk:chitin_chestplate', 'jjk:mai_revolver', 'jjk:yuta_katana', 'jjk:calamity_chestplate', 'jjk:finger_altar'):
        c = cost(item)
        print(item, {k.replace('minecraft:', '').replace('jjk:', ''): round(v, 1) for k, v in sorted(c.items(), key=lambda kv: -kv[1]) if v})
