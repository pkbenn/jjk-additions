"""A reference gallery of candidate blocks from the building-block mods (not shipped; for design only).
Writes /tmp/gallery.nbt and /tmp/gallery_key.txt (row, column -> block)."""
import random
from sg import *

CH = open([l for l in __import__('glob').glob('/tmp/modjars/chipped*.blocks')][0]).read().split()
CH = [c.split(':')[1] for c in CH]


def fam(key, n=16, excl=('carpet', 'glass', 'gilded', 'cracked_disordered', 'mossy')):
    import re
    out = [c for c in CH if re.search(r'(^|_)' + key + r'(_|$)', c) and not any(e in c for e in excl)]
    random.Random(key).shuffle(out)
    return ['chipped:' + c for c in sorted(out[:n])]


ROWS = [
    ('stone', fam('stone')), ('stone_bricks', fam('stone_bricks')), ('deepslate', fam('deepslate')), ('cobblestone', fam('cobblestone')),
    ('spruce_planks', fam('spruce_planks')), ('dark_oak_planks', fam('dark_oak_planks')), ('bamboo_planks', fam('bamboo_planks')),
    ('cherry_planks', fam('cherry_planks')), ('red_terracotta', fam('red_terracotta')), ('white_concrete', fam('white_concrete')),
    ('basalt', fam('basalt')), ('blackstone', fam('blackstone')), ('bone_block', fam('bone_block')), ('nether_wart', fam('nether_wart_block')),
    ('calcite', fam('calcite')), ('quartz', fam('quartz_block')), ('prismarine', fam('prismarine')), ('tuff', fam('tuff')),
    ('mud_bricks', fam('mud_bricks')), ('netherrack', fam('netherrack')), ('magma', fam('magma_block')), ('crying', fam('crying_obsidian')),
    ('lights', ['chipped:red_paper_lantern', 'chipped:white_paper_lantern', 'chipped:purple_paper_lantern', 'chipped:big_lantern', 'chipped:big_soul_lantern',
                'chipped:checkered_iron_lantern', 'chipped:checkered_iron_soul_lantern', 'chipped:burning_coal_lantern', 'chipped:blue_tube_soul_lantern',
                'chipped:broken_sea_lantern', 'chipped:bulbed_sea_lantern', 'chipped:dark_blue_paper_lantern']),
    ('glass', ['chipped:arched_pink_stained_glass_pillar', 'chipped:circular_pink_stained_glass', 'chipped:fancy_pink_stained_glass', 'chipped:ornate_pink_stained_glass',
               'chipped:large_diamond_pink_stained_glass', 'chipped:arched_white_stained_glass_pillar', 'chipped:circular_white_stained_glass',
               'chipped:ornate_white_stained_glass', 'chipped:fancy_white_stained_glass', 'chipped:raster_white_stained_glass', 'chipped:square_white_stained_glass',
               'chipped:arched_magenta_stained_glass_pillar', 'chipped:ornate_magenta_stained_glass', 'chipped:ornate_red_stained_glass', 'chipped:ornate_purple_stained_glass']),
    ('fences', ['mcwfences:gothic_metal_fence', 'mcwfences:cathedral_metal_fence', 'mcwfences:mesh_metal_fence', 'mcwfences:ornate_metal_fence', 'mcwfences:twilight_metal_fence',
                'mcwfences:spruce_stockade_fence', 'mcwfences:bamboo_stockade_fence', 'mcwfences:stone_pillar_wall', 'mcwfences:deepslate_brick_pillar_wall',
                'mcwfences:blackstone_pillar_wall', 'mcwfences:dark_oak_hedge', 'mcwfences:spruce_hedge', 'mcwfences:fortress_metal_fence', 'mcwfences:vintage_metal_fence']),
    ('paths', ['mcwpaths:andesite_flagstone', 'mcwpaths:andesite_running_bond', 'mcwpaths:andesite_strewn_rocky_path', 'mcwpaths:andesite_honeycomb_paving',
               'mcwpaths:andesite_square_paving', 'mcwpaths:andesite_basket_weave_paving', 'mcwpaths:andesite_windmill_weave', 'mcwpaths:blackstone_flagstone',
               'mcwpaths:blackstone_running_bond', 'mcwpaths:brick_flagstone', 'mcwpaths:andesite_diamond_paving', 'mcwpaths:andesite_clover_paving',
               'mcwpaths:blackstone_strewn_rocky_path', 'mcwpaths:andesite_crystal_floor']),
    ('furniture', ['handcrafted:spruce_bench[facing=north]', 'handcrafted:dark_oak_dining_bench[facing=north]', 'handcrafted:spruce_table', 'handcrafted:spruce_chair[facing=north]',
                   'handcrafted:spruce_desk[facing=north]', 'handcrafted:spruce_shelf[facing=north]', 'handcrafted:dark_oak_cupboard[facing=north]',
                   'handcrafted:spruce_counter[facing=north]', 'handcrafted:dark_oak_side_table', 'handcrafted:spruce_nightstand[facing=north]',
                   'handcrafted:dark_oak_couch[facing=north]', 'handcrafted:red_cushion', 'handcrafted:dark_oak_drawer[facing=north]', 'handcrafted:spruce_pillar_trim',
                   'handcrafted:dark_oak_corner_trim[facing=north]']),
    ('windows', ['mcwwindows:stone_brick_gothic[facing=north]', 'mcwwindows:stone_window[facing=north]', 'mcwwindows:oak_four_window[facing=north]',
                 'mcwwindows:spruce_plank_window[facing=north]', 'mcwwindows:metal_window[facing=north]', 'mcwwindows:metal_pane_window[facing=north]',
                 'mcwwindows:dark_oak_four_window[facing=north]', 'mcwwindows:stone_brick_arrow_slit[facing=north]', 'mcwwindows:blackstone_brick_gothic[facing=north]',
                 'mcwwindows:pink_mosaic_glass', 'mcwwindows:white_mosaic_glass', 'mcwwindows:red_curtain[facing=north]', 'mcwwindows:spruce_plank_four_window[facing=north]',
                 'mcwwindows:dark_oak_plank_window[facing=north]']),
]
ROOFS = ['deepslate', 'blackstone', 'dark_oak', 'spruce', 'red_terracotta', 'black_terracotta', 'stone_bricks', 'cobblestone', 'thatch', 'cherry', 'crimson', 'red_nether_bricks', 'bamboo', 'black']


def build():
    W = 2 * 18 + 2
    D = 3 * (len(ROWS) + 1) + 8 * 2 + 4
    S = Structure(W, 9, D)
    S.fill(0, 0, 0, W - 1, 0, D - 1, 'smooth_stone')
    key = []
    for r, (name, blocks) in enumerate(ROWS):
        z = 2 + 3 * r
        for c, b in enumerate(blocks[:18]):
            x = 1 + 2 * c
            S.set(x, 1, z, b)
            if 'window' in name or 'gothic' in b or 'fence' in name:
                S.set(x, 2, z, b)   # two tall, so the joined parts show
            key.append(f'{name:16s} r{r:2d} c{c:2d} {b}')
    # mini gable roofs, 5 wide x 4 deep, one per material
    z0 = 3 * len(ROWS) + 4
    for i, m in enumerate(ROOFS):
        x0, zz = 1 + (i % 7) * 5, z0 + (i // 7) * 8
        for z in range(zz, zz + 5):
            S.set(x0, 1, z, st(f'mcwroofs:{m}_roof', facing='east'))
            S.set(x0 + 1, 2, z, st(f'mcwroofs:{m}_roof', facing='east'))
            S.set(x0 + 2, 3, z, f'mcwroofs:{m}_top_roof')
            S.set(x0 + 3, 2, z, st(f'mcwroofs:{m}_roof', facing='west'))
        key.append(f'roof            {i:2d} at x{x0} z{zz} mcwroofs:{m}_roof')
    S.set(1, 1, D - 3, st('mcwbridges:asian_red_bridge'))
    S.set(2, 1, D - 3, st('mcwbridges:asian_red_bridge'))
    S.set(3, 1, D - 3, st('mcwbridges:asian_red_bridge'))
    return S, key


if __name__ == '__main__':
    S, key = build()
    print(S.save('/home/claude/jjk/run4/world/generated/jjk/structures/gallery.nbt' if False else '/tmp/gallery.nbt'))
    open('/tmp/gallery_key.txt', 'w').write('\n'.join(key))
    print(len(key), 'entries, size', S.size)
