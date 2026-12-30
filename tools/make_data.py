"""Writes the Far Shores models, recipes, loot, world generation, goals and text.

Run from anywhere: python3 tools/make_data.py path/to/minecraft-client.jar
The jar is only read for the shape of a few standard files (stairs, slabs, the compass dial). It has to be the
newest version's. Afterwards, tools/older_data.py turns what this writes into what the older versions read.
"""
import json, os, sys, zipfile

HOME = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
ROOT = os.path.join(HOME, '26.x', 'common', 'src', 'main', 'resources')
SHARED = os.path.join(HOME, 'shared', 'src', 'main', 'resources')
JAR = zipfile.ZipFile(sys.argv[1])
M = 'farshores'


def vanilla(path):
    return JAR.read(path).decode()


def write(path, data):
    # Text and particles are the same in every version.
    path = os.path.join(SHARED if path.startswith((f'assets/{M}/lang', f'assets/{M}/particles')) else ROOT, path + '.json')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(data if not isinstance(data, str) else json.loads(data), f, indent=2, ensure_ascii=False)
        f.write('\n')


def asset(path, data):
    write(f'assets/{M}/{path}', data)


def data(path, value):
    write(f'data/{M}/{path}', value)


def item_model(name, model):
    asset(f'items/{name}', {'model': {'type': 'minecraft:model', 'model': f'{M}:{model}'}})


def flat(name, texture=None):
    asset(f'models/item/{name}', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{M}:{texture or "item/" + name}'}})


# ---- Models
asset('blockstates/driftwood', {'variants': {
    'axis=x': {'model': f'{M}:block/driftwood_horizontal', 'x': 90, 'y': 90}, 'axis=y': {'model': f'{M}:block/driftwood'}, 'axis=z': {'model': f'{M}:block/driftwood_horizontal', 'x': 90}}})
for suffix, parent in (('', 'cube_column'), ('_horizontal', 'cube_column_horizontal')):
    asset(f'models/block/driftwood{suffix}', {'parent': f'minecraft:block/{parent}', 'textures': {'end': f'{M}:block/driftwood_top', 'side': f'{M}:block/driftwood'}})
item_model('driftwood', 'block/driftwood')
for name in ('driftwood_planks', 'sea_glass'):
    asset(f'blockstates/{name}', {'variants': {'': {'model': f'{M}:block/{name}'}}})
    asset(f'models/block/{name}', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{M}:block/{name}'}})
    item_model(name, f'block/{name}')
for kind, models in (('stairs', ('', '_inner', '_outer')), ('slab', ('', '_top'))):
    asset(f'blockstates/driftwood_{kind}', vanilla(f'assets/minecraft/blockstates/birch_{kind}.json').replace('minecraft:block/birch', f'{M}:block/driftwood'))
    for suffix in models:
        asset(f'models/block/driftwood_{kind}{suffix}', vanilla(f'assets/minecraft/models/block/birch_{kind}{suffix}.json').replace('minecraft:block/birch', f'{M}:block/driftwood'))
    item_model(f'driftwood_{kind}', f'block/driftwood_{kind}')
asset('blockstates/moonbell', {'variants': {f'open={str(o).lower()}': {'model': f'{M}:block/moonbell_{"open" if o else "closed"}'} for o in (False, True)}})
for state in ('open', 'closed'):
    textures = {'cross': f'{M}:block/moonbell_{state}'}
    if state == 'open':
        textures['cross_emissive'] = f'{M}:block/moonbell_glow'
    asset(f'models/block/moonbell_{state}', {'parent': f'minecraft:block/cross{"_emissive" if state == "open" else ""}', 'textures': textures})
flat('moonbell', 'block/moonbell_open')
item_model('moonbell', 'item/moonbell')


def box(lo, hi, faces):
    return {'from': lo, 'to': hi, 'faces': {side: ({'texture': tex} if uv is None else {'texture': tex, 'uv': uv}) for side, (tex, uv) in faces.items()}}


def around(tex, uv, *sides):
    return {s: (tex, uv) for s in sides}


ALL = ('north', 'south', 'east', 'west', 'up', 'down')
SKIRT, THIN, ROOF = [0, 0, 12, 12], [0, 0, 1, 12], [0, 0, 12, 12]
asset('blockstates/diving_bell', {'variants': {'': {'model': f'{M}:block/diving_bell'}}})
asset('models/block/diving_bell', {
    'ambientocclusion': False,
    'textures': {'side': f'{M}:block/diving_bell_side', 'top': f'{M}:block/diving_bell_top', 'glow': f'{M}:block/diving_bell_glow', 'rope': f'{M}:block/bell_rope', 'particle': f'{M}:block/diving_bell_top'},
    'elements': [
        # Four hollow walls hang a block below the bell itself, so a diver's head fits inside.
        box([-4, -14, -4], [20, 10, -2], {**around('#side', SKIRT, 'north', 'south'), **around('#side', THIN, 'east', 'west'), **around('#top', [0, 0, 12, 1], 'up', 'down')}),
        box([-4, -14, 18], [20, 10, 20], {**around('#side', SKIRT, 'north', 'south'), **around('#side', THIN, 'east', 'west'), **around('#top', [0, 0, 12, 1], 'up', 'down')}),
        box([-4, -14, -2], [-2, 10, 18], {**around('#side', [1, 0, 11, 12], 'east', 'west'), **around('#top', [0, 0, 1, 10], 'up', 'down')}),
        box([18, -14, -2], [20, 10, 18], {**around('#side', [1, 0, 11, 12], 'east', 'west'), **around('#top', [0, 0, 1, 10], 'up', 'down')}),
        box([-2, 8, -2], [18, 10, 18], around('#top', [1, 1, 11, 11], 'up', 'down')),
        box([1, 10, 1], [15, 13, 15], {**around('#top', [0, 0, 7, 1.5], 'north', 'south', 'east', 'west'), 'up': ('#top', [2, 2, 9, 9])}),
        box([5, 13, 5], [11, 15, 11], {**around('#top', [0, 0, 3, 1], 'north', 'south', 'east', 'west'), 'up': ('#top', [4, 4, 7, 7])}),
        box([7, 15, 7], [9, 16, 9], around('#rope', [0, 0, 2, 1], 'north', 'south', 'east', 'west')),
        box([5, 3, 5], [11, 8, 11], around('#glow', None, 'north', 'south', 'east', 'west', 'down')),
    ]})
flat('diving_bell')
item_model('diving_bell', 'item/diving_bell')
asset('blockstates/bell_rope', {'variants': {'float=false': {'model': f'{M}:block/bell_rope'}, 'float=true': {'model': f'{M}:block/bell_float'}}})
rope = lambda top: box([7, 0, 7], [9, top, 9], around('#rope', [0, 0, 2, 16], 'north', 'south', 'east', 'west'))
asset('models/block/bell_rope', {'ambientocclusion': False, 'textures': {'rope': f'{M}:block/bell_rope', 'particle': f'{M}:block/bell_rope'}, 'elements': [rope(16)]})
asset('models/block/bell_float', {'ambientocclusion': False, 'textures': {'rope': f'{M}:block/bell_rope', 'float': f'{M}:block/bell_float', 'particle': f'{M}:block/bell_float'},
                                  'elements': [rope(10), box([4, 10, 4], [12, 18, 12], around('#float', [0, 0, 16, 16], *ALL)), box([7, 18, 7], [9, 21, 9], around('#rope', [0, 0, 2, 3], 'north', 'south', 'east', 'west', 'up'))]})
flat('message_in_a_bottle')
item_model('message_in_a_bottle', 'item/message_in_a_bottle')
for i in list(range(32)):
    flat(f'heart_compass_{i:02}')
flat('heart_compass_still')
dial = json.loads(vanilla('assets/minecraft/items/compass.json').replace('minecraft:item/compass_', f'{M}:item/heart_compass_'))['model']['on_true']
asset('items/heart_compass', {'model': {'type': 'minecraft:condition', 'property': 'minecraft:has_component', 'component': 'minecraft:lodestone_tracker', 'on_true': dial,
                                        'on_false': {'type': 'minecraft:model', 'model': f'{M}:item/heart_compass_still'}}})
asset('particles/current', {'textures': [f'{M}:current_{i}' for i in range(3)]})
asset('particles/gull', {'textures': [f'{M}:gull_{i}' for i in range(4)]})

asset('blockstates/cold_lantern', {'variants': {'': {'model': f'{M}:block/cold_lantern'}}})
asset('models/block/cold_lantern', {
    'textures': {'all': f'{M}:block/cold_lantern', 'particle': f'{M}:block/cold_lantern'},
    'elements': [
        dict(box([4, 0, 4], [12, 10, 12], {**around('#all', [0, 0, 8, 10], 'north', 'south', 'east', 'west'), **around('#all', [8, 0, 16, 8], 'up', 'down')}), light_emission=12),
        box([6, 10, 6], [10, 12, 10], around('#all', [8, 0, 12, 2], 'north', 'south', 'east', 'west', 'up')),
        box([7, 12, 7], [9, 13, 9], around('#all', [0, 10, 2, 11], 'north', 'south', 'east', 'west', 'up'))]})
item_model('cold_lantern', 'block/cold_lantern')
for name in ('black_bottle', 'divers_helmet', 'cold_lure', 'conch', 'lanternjaw_spawn_egg'):
    flat(name)
    item_model(name, f'item/{name}')
for name in ('keel', 'ship_in_a_bottle', 'bosuns_pipe'):
    flat(name)
    item_model(name, f'item/{name}')
flat('storm_pearl')
item_model('storm_pearl', 'item/storm_pearl')
for i in range(4):
    flat(f'storm_glass_{i}')
glass = lambda i: {'type': 'minecraft:model', 'model': f'{M}:item/storm_glass_{i}'}
asset('items/storm_glass', {'model': {'type': 'minecraft:range_dispatch', 'property': 'minecraft:custom_model_data', 'entries': [{'threshold': i, 'model': glass(i)} for i in range(1, 4)], 'fallback': glass(0)}})
asset('particles/spray', {'textures': [f'{M}:spray_{i}' for i in range(3)]})
asset('blockstates/crate', {'variants': {'': {'model': f'{M}:block/crate'}}})
for name in ('crate', 'cargo', 'fresh_cargo', 'sealed_cargo'):
    asset(f'models/block/{name}', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{M}:block/{name}'}})
    item_model(name, f'block/{name}')
asset('blockstates/lighthouse_lamp', {'variants': {'': {'model': f'{M}:block/lighthouse_lamp'}}})
asset('models/block/lighthouse_lamp', {
    'parent': 'minecraft:block/block', 'textures': {'all': f'{M}:block/lighthouse_lamp', 'particle': f'{M}:block/lighthouse_lamp'},
    'elements': [dict(box([2, 0, 2], [14, 16, 14], {**around('#all', [0, 0, 6, 16], 'north', 'south', 'east', 'west'), **around('#all', [8, 0, 14, 12], 'up', 'down')}), light_emission=15)]})
item_model('lighthouse_lamp', 'block/lighthouse_lamp')
for name in ('harbor_chart', 'harbormaster_spawn_egg'):
    flat(name)
    item_model(name, f'item/{name}')
asset('equipment/divers', {'layers': {'humanoid': [{'texture': f'{M}:divers'}]}})

# ---- Drops, recipes, tags
SURVIVES = {'type': 'minecraft:survives_explosion'}


def drops(block, item=None):
    data(f'loot_table/blocks/{block}', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'condition': SURVIVES, 'entries': [{'type': 'minecraft:item', 'name': f'{M}:{item or block}'}]}]})


for b in ('driftwood', 'driftwood_planks', 'driftwood_stairs', 'moonbell', 'sea_glass', 'diving_bell', 'cold_lantern', 'crate', 'lighthouse_lamp'):
    drops(b)
data('loot_table/blocks/driftwood_slab', vanilla('data/minecraft/loot_table/blocks/birch_slab.json').replace('minecraft:birch_slab', f'{M}:driftwood_slab').replace('minecraft:blocks/birch_slab', f'{M}:blocks/driftwood_slab'))
data('recipe/driftwood_planks', {'type': 'minecraft:crafting_shapeless', 'category': 'building', 'group': 'planks', 'ingredients': [f'{M}:driftwood'], 'result': {'count': 4, 'id': f'{M}:driftwood_planks'}})
data('recipe/driftwood_stairs', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'group': 'wooden_stairs', 'key': {'#': f'{M}:driftwood_planks'}, 'pattern': ['#  ', '## ', '###'], 'result': {'count': 4, 'id': f'{M}:driftwood_stairs'}})
data('recipe/driftwood_slab', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'group': 'wooden_slab', 'key': {'#': f'{M}:driftwood_planks'}, 'pattern': ['###'], 'result': {'count': 6, 'id': f'{M}:driftwood_slab'}})
data('recipe/diving_bell', {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'key': {'C': 'minecraft:copper_ingot', 'S': 'minecraft:string', 'T': 'minecraft:torch'}, 'pattern': [' S ', 'CCC', 'CTC'], 'result': {'id': f'{M}:diving_bell'}})
data('recipe/heart_compass', {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'key': {'P': 'minecraft:prismarine_shard', 'H': 'minecraft:heart_of_the_sea', 'C': 'minecraft:compass'}, 'pattern': [' P ', 'PHP', ' C '], 'result': {'id': f'{M}:heart_compass'}})

data('recipe/sea_glass', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'key': {'G': 'minecraft:glass', 'P': 'minecraft:prismarine_shard'}, 'pattern': ['GGG', 'GPG', 'GGG'], 'result': {'count': 8, 'id': f'{M}:sea_glass'}})
data('recipe/crate', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'key': {'P': '#minecraft:planks', 'S': 'minecraft:stick'}, 'pattern': ['SPS', 'P P', 'SPS'], 'result': {'count': 4, 'id': f'{M}:crate'}})
data('recipe/lighthouse_lamp', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'key': {'C': 'minecraft:copper_ingot', 'G': f'{M}:sea_glass', 'L': 'minecraft:sea_lantern'}, 'pattern': ['CCC', 'GLG', 'CCC'], 'result': {'id': f'{M}:lighthouse_lamp'}})
data('recipe/divers_helmet', {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'key': {'C': 'minecraft:copper_ingot', 'G': f'{M}:sea_glass'}, 'pattern': ['CCC', 'CGC', 'C C'], 'result': {'id': f'{M}:divers_helmet'}})
data('recipe/cold_lantern', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'key': {'C': 'minecraft:copper_ingot', 'L': f'{M}:cold_lure'}, 'pattern': [' C ', 'CLC', ' C '], 'result': {'count': 4, 'id': f'{M}:cold_lantern'}})
# Dried kelp by the door was a weather glass long before there were any glasses.
data('recipe/storm_glass', {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'key': {'C': 'minecraft:copper_ingot', 'B': 'minecraft:glass_bottle', 'K': 'minecraft:dried_kelp'}, 'pattern': [' C ', 'KBK', ' C '], 'result': {'id': f'{M}:storm_glass'}})
data('recipe/keel', {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'key': {'L': '#minecraft:logs', 'I': 'minecraft:iron_ingot', 'S': 'minecraft:string'}, 'pattern': ['S S', 'ILI', 'LLL'], 'result': {'id': f'{M}:keel'}})
data('recipe/bosuns_pipe', {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'key': {'I': 'minecraft:iron_nugget', 'C': 'minecraft:copper_ingot'}, 'pattern': ['  I', 'CCI', ' C '], 'result': {'id': f'{M}:bosuns_pipe'}})
data('loot_table/entities/lanternjaw', {'type': 'minecraft:entity', 'pools': [
    {'rolls': 1, 'condition': {'type': 'minecraft:killed_by_player'}, 'entries': [{'type': 'minecraft:item', 'name': f'{M}:cold_lure'}]},
    {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'minecraft:bone', 'modifier': {'type': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 0, 'max': 2}}}]}]})


def tag(path, *values):
    write(f'data/minecraft/tags/{path}', {'values': [f'{M}:{v}' for v in values]})


tag('block/mineable/axe', 'driftwood', 'driftwood_planks', 'driftwood_stairs', 'driftwood_slab')
tag('block/impermeable', 'sea_glass')
for kind in ('block', 'item'):
    tag(f'{kind}/logs_that_burn', 'driftwood')
    tag(f'{kind}/planks', 'driftwood_planks')
    tag(f'{kind}/wooden_stairs', 'driftwood_stairs')
    tag(f'{kind}/wooden_slabs', 'driftwood_slab')
    tag(f'{kind}/small_flowers', 'moonbell')
tag('item/head_armor', 'divers_helmet')
tag('block/mineable/pickaxe', 'diving_bell', 'cold_lantern', 'lighthouse_lamp')
tag('block/mineable/axe', 'crate')
tag('entity_type/can_breathe_under_water', 'lanternjaw')

# ---- World generation
KINDS = {
    'castaway_cay': (5, ['ocean', 'lukewarm_ocean', 'warm_ocean', 'deep_ocean', 'deep_lukewarm_ocean']),
    'lantern_isle': (4, ['deep_ocean', 'deep_cold_ocean', 'deep_lukewarm_ocean', 'cold_ocean', 'ocean']),
    'choir_stones': (3, ['deep_ocean', 'deep_cold_ocean', 'deep_lukewarm_ocean', 'cold_ocean']),
}
for kind, (weight, biomes) in KINDS.items():
    data(f'worldgen/structure/{kind}', {'type': f'{M}:island', 'kind': kind, 'biomes': f'#{M}:has_island/{kind}', 'spawn_overrides': {}, 'step': 'surface_structures'})
    data(f'tags/worldgen/biome/has_island/{kind}', {'values': [f'minecraft:{b}' for b in biomes]})
data('tags/worldgen/structure/islands', {'values': [f'{M}:{k}' for k in KINDS]})
data('worldgen/structure_set/islands', {
    'placement': {'type': 'minecraft:random_spread', 'spacing': 26, 'separation': 12, 'salt': 726154113, 'exclusion_zone': {'other_set': 'minecraft:ocean_monuments', 'chunk_count': 8}},
    'structures': [{'structure': f'{M}:{k}', 'weight': w} for k, (w, _) in KINDS.items()]})

data('worldgen/structure/trench', {
    'type': f'{M}:trench', 'biomes': f'#{M}:has_island/trench', 'step': 'top_layer_modification',
    'spawn_overrides': {'monster': {'bounding_box': 'piece', 'spawns': [{'type': f'{M}:lanternjaw', 'count': 1, 'weight': 1}]}}})
data('tags/worldgen/biome/has_island/trench', {'values': [f'minecraft:{b}' for b in ('deep_ocean', 'deep_cold_ocean', 'deep_lukewarm_ocean')]})
data('tags/worldgen/structure/trenches', {'values': [f'{M}:trench']})
data('worldgen/structure_set/trenches', {
    'placement': {'type': 'minecraft:random_spread', 'spacing': 30, 'separation': 14, 'salt': 1190264377},
    'structures': [{'structure': f'{M}:trench', 'weight': 1}]})

data('worldgen/structure/harbor', {'type': f'{M}:harbor', 'biomes': f'#{M}:has_island/harbor', 'step': 'top_layer_modification', 'spawn_overrides': {}})
data('tags/worldgen/biome/has_island/harbor', {'values': [f'minecraft:{b}' for b in ('ocean', 'cold_ocean', 'lukewarm_ocean', 'warm_ocean', 'deep_ocean', 'deep_cold_ocean', 'deep_lukewarm_ocean')]})
data('tags/worldgen/structure/harbors', {'values': [f'{M}:harbor']})
data('worldgen/structure_set/harbors', {
    'placement': {'type': 'minecraft:random_spread', 'spacing': 28, 'separation': 14, 'salt': 902716553, 'exclusion_zone': {'other_set': f'{M}:islands', 'chunk_count': 6}},
    'structures': [{'structure': f'{M}:harbor', 'weight': 1}]})


# ---- What the islands and the sea floor hold
def entry(name, weight=1, lo=1, hi=1):
    e = {'type': 'minecraft:item', 'name': name if ':' in name else f'minecraft:{name}', 'weight': weight}
    if hi > 1:
        e['modifier'] = {'type': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}}
    return e


def chest(name, *pools):
    data(f'loot_table/chests/{name}', {'type': 'minecraft:chest', 'pools': [
        {'rolls': rolls if isinstance(rolls, int) else {'type': 'minecraft:uniform', 'min': rolls[0], 'max': rolls[1]}, 'entries': entries} for rolls, entries in pools]})


chest('castaway_camp',
      ((3, 5), [entry('cooked_cod', 6, 1, 4), entry('string', 5, 1, 4), entry('stick', 4, 2, 6), entry('charcoal', 4, 1, 5), entry('paper', 4, 1, 4), entry('leather_boots', 2), entry('fishing_rod', 2), entry('compass', 2)]),
      (1, [entry('copper_ingot', 3, 3, 7), entry('iron_ingot', 2, 1, 4), entry('emerald', 1, 1, 3)]))
chest('lantern_shrine',
      ((3, 5), [entry('candle', 6, 1, 4), entry('glow_berries', 5, 2, 6), entry('honey_bottle', 3), entry('bone_meal', 4, 2, 6), entry('moss_block', 3, 2, 6), entry('amethyst_shard', 3, 1, 4), entry('book', 3, 1, 2)]),
      (1, [entry('gold_ingot', 3, 2, 5), entry('ender_pearl', 1, 1, 2), entry('golden_apple', 1)]))
chest('choir_offering',
      ((3, 4), [entry('amethyst_shard', 6, 2, 6), entry('prismarine_shard', 5, 2, 6), entry('nautilus_shell', 3), entry('echo_shard', 1), entry('flint', 4, 1, 4), entry('copper_ingot', 4, 2, 6)]),
      (1, [entry('gold_ingot', 3, 2, 5), entry('diamond', 1, 1, 2), entry('spyglass', 2)]))
chest('sunken_cache',
      # Always somewhere further to go.
      (1, [entry(f'{M}:message_in_a_bottle')]),
      (1, [entry('heart_of_the_sea', 2), entry('nautilus_shell', 3, 1, 3), entry('trident', 1), entry('diamond', 2, 1, 3)]),
      ((3, 5), [entry('prismarine_shard', 6, 2, 6), entry('prismarine_crystals', 5, 2, 5), entry('gold_ingot', 4, 1, 5), entry('iron_ingot', 4, 2, 6), entry('emerald', 3, 1, 4), entry('lapis_lazuli', 3, 3, 8), entry('experience_bottle', 2, 1, 3)]))

CACHE = os.path.join(ROOT, 'data', M, 'loot_table', 'chests', 'sunken_cache.json')
cache = json.load(open(CACHE))
cache['pools'].insert(1, {'rolls': 1, 'condition': {'type': 'minecraft:random_chance', 'chance': 0.5}, 'entries': [entry(f'{M}:black_bottle')]})
write(f'data/{M}/loot_table/chests/sunken_cache', cache)
chest('lost_bell',
      ((3, 5), [entry('copper_ingot', 6, 2, 7), entry('string', 4, 1, 5), entry('gold_ingot', 4, 1, 4), entry('glow_ink_sac', 4, 1, 4), entry('prismarine_crystals', 4, 1, 5), entry('ender_pearl', 2, 1, 2), entry('experience_bottle', 3, 1, 4)]),
      (1, [entry(f'{M}:cold_lantern', 3, 1, 2), entry('diamond', 2, 1, 2), entry('nautilus_shell', 3, 1, 3)]))
chest('harbor_stores',
      ((3, 5), [entry('string', 5, 2, 6), entry('cooked_cod', 5, 1, 4), entry('salmon', 4, 1, 4), entry('lantern', 3, 1, 2), entry('copper_ingot', 4, 2, 6), entry('paper', 4, 1, 5), entry('ink_sac', 4, 1, 4), entry('emerald', 3, 1, 3), entry('bread', 4, 1, 3), entry('fishing_rod', 2)]))
data('loot_table/gameplay/sealed_cargo', {'type': 'minecraft:gift', 'pools': [{'rolls': 1, 'entries': [
    entry(f'{M}:black_bottle', 5), entry(f'{M}:message_in_a_bottle', 4, 1, 2), entry(f'{M}:cold_lantern', 3, 1, 2), entry('nautilus_shell', 3, 1, 2), entry('echo_shard', 2, 1, 2), entry('heart_of_the_sea', 1)]}]})
LAST_PAGES = {'type': 'minecraft:item', 'name': 'minecraft:written_book', 'modifier': {'type': 'minecraft:set_components', 'components': {
    'minecraft:custom_name': {'translate': f'item.{M}.logbook', 'italic': False},
    'minecraft:written_book_content': {'title': 'Logbook', 'author': '?', 'generation': 3, 'pages': [{'translate': f'logbook.{M}.tenth_stone.{i}'} for i in (1, 2, 3)]}}}}
chest('tenth_stone',
      (1, [entry(f'{M}:conch')]), (1, [LAST_PAGES]), (1, [entry('heart_of_the_sea')]),
      ((4, 6), [entry('diamond', 4, 1, 4), entry('amethyst_shard', 5, 4, 10), entry('echo_shard', 3, 1, 3), entry('gold_ingot', 4, 3, 8), entry('nautilus_shell', 4, 1, 4), entry('ancient_debris', 1), entry('experience_bottle', 4, 3, 8)]))

# ---- Goals
GOALS = [
    ('root', None, f'{M}:message_in_a_bottle', None), ('ride_current', 'root', 'minecraft:oak_boat', None), ('castaway_cay', 'root', f'{M}:driftwood', None), ('lantern_isle', 'root', f'{M}:moonbell', None),
    ('choir_stones', 'root', f'{M}:sea_glass', None), ('diving_bell', 'root', f'{M}:diving_bell', None),
    ('sunken_cache', 'diving_bell', 'minecraft:chest', {'trigger': 'minecraft:player_generates_container_loot', 'conditions': {'loot_tables': f'{M}:chests/sunken_cache'}}),
    ('heart_compass', 'sunken_cache', f'{M}:heart_compass', None),
    ('harbor', 'root', f'{M}:lighthouse_lamp', None), ('cargo', 'harbor', f'{M}:cargo', None), ('fresh_cargo', 'cargo', f'{M}:fresh_cargo', None), ('sealed_cargo', 'cargo', f'{M}:sealed_cargo', None), ('captain', 'cargo', 'minecraft:spyglass', None),
    ('the_dark', 'sunken_cache', f'{M}:divers_helmet', None), ('lanternjaw', 'the_dark', f'{M}:cold_lure', None),
    ('tenth_stone', 'the_dark', 'minecraft:amethyst_block', {'trigger': 'minecraft:player_generates_container_loot', 'conditions': {'loot_tables': f'{M}:chests/tenth_stone'}}),
    ('conch', 'tenth_stone', f'{M}:conch', None),
    ('storm', 'root', f'{M}:storm_glass', None), ('bow_on', 'storm', 'minecraft:oak_boat', None), ('eye', 'storm', 'minecraft:ender_eye', None),
    ('keel', 'root', f'{M}:keel', None), ('ship', 'keel', 'minecraft:oak_planks', None), ('hands_off', 'ship', f'{M}:bosuns_pipe', None), ('bottled_ship', 'ship', f'{M}:ship_in_a_bottle', None), ('hushwhale', 'eye', f'{M}:storm_pearl', None)]
for name, parent, icon, criterion in GOALS:
    display = {'icon': {'id': icon}, 'title': {'translate': f'advancements.{M}.{name}.title'}, 'description': {'translate': f'advancements.{M}.{name}.description'}}
    adv = {'criteria': {'done': criterion or {'trigger': 'minecraft:impossible'}}, 'display': display}
    if parent:
        adv['parent'] = f'{M}:voyage/{parent}'
    else:
        display['background'] = f'{M}:block/driftwood_planks'
    data(f'advancement/voyage/{name}', adv)

# ---- Words
lang = {
    f'itemGroup.{M}': 'Far Shores',
    f'block.{M}.driftwood': 'Driftwood', f'block.{M}.driftwood_planks': 'Driftwood Planks', f'block.{M}.driftwood_stairs': 'Driftwood Stairs', f'block.{M}.driftwood_slab': 'Driftwood Slab',
    f'block.{M}.moonbell': 'Moonbell', f'block.{M}.sea_glass': 'Sea Glass', f'block.{M}.diving_bell': 'Diving Bell', f'block.{M}.bell_rope': 'Bell Rope',
    f'item.{M}.diving_bell': 'Diving Bell', f'item.{M}.diving_bell.shallow': 'The water is too shallow here', f'item.{M}.diving_bell.blocked': 'Something is in the way above the water',
    f'item.{M}.message_in_a_bottle': 'Message in a Bottle', f'item.{M}.message_in_a_bottle.illegible': 'You can make nothing of it here. Try nearer open sea',
    f'item.{M}.heart_compass': 'Heart of the Sea Compass', f'item.{M}.heart_compass.settles': 'The heart stirs, and settles to the %s', f'item.{M}.heart_compass.still': 'The heart is still. There is nothing new within its reach',
    f'item.{M}.logbook': 'Water-Stained Logbook', f'item.{M}.sea_chart': 'Chart to %s',
    f'island.{M}.name': '%1$s %2$s',
}
for i, w in enumerate(['east', 'south-east', 'south', 'south-west', 'west', 'north-west', 'north', 'north-east']):
    lang[f'bearing.{M}.{w.replace("-", "_")}'] = w
for i, w in enumerate(["Hollow", "Sorrow's", "Gannet", "Old Marrow", "Widow's", "Quiet", "Whistling", "Lost Lamb", "Pilot's", "Saltwife's", "Seven Bell", "Grey Heron", "Drowned Man's", "Farewell", "Little Ember", "Mercy", "Nightjar", "Long Wait", "Cold Kettle", "Stranger's"]):
    lang[f'island.{M}.first.{i}'] = w
for i, w in enumerate(['Rest', 'Reach', 'Rock', 'Holm', 'Landing', 'Watch', 'Haven', 'Point', 'Key', 'Skerry', 'Hope', 'Lee', 'Sound', 'End']):
    lang[f'island.{M}.last.{i}'] = w
for i, w in enumerate(['Follow the gulls.', 'I have left the fire burning.', 'It is lovelier at night.', 'Do not mind the singing.', 'We only meant to stay a day.', 'The current knows the way. Let it.', 'If you find this, go and see.', 'There is more below.']):
    lang[f'item.{M}.sea_chart.line.{i}'] = w
lang.update({
    f'block.{M}.cold_lantern': 'Cold Lantern', f'item.{M}.black_bottle': 'Message in a Black Bottle', f'item.{M}.black_bottle.illegible': 'You can make nothing of it here. Try nearer deep water',
    f'item.{M}.divers_helmet': "Diver's Helmet", f'item.{M}.cold_lure': 'Cold Lure', f'item.{M}.conch': 'Conch', f'item.{M}.conch.ashore': 'It only means something to a boat, or from the wheel of a ship',
    f'item.{M}.lanternjaw_spawn_egg': 'Lanternjaw Spawn Egg', f'entity.{M}.lanternjaw': 'Lanternjaw', f'effect.{M}.following_sea': 'Following Sea',
    f'item.{M}.trench_chart': 'Chart to the Deep', f'item.{M}.trench_chart.line': 'Lamps do not sway.',
    f'{M}.pressure': 'The water leans on you. Your breath will not last long down here'})
lang.update({
    f'block.{M}.crate': 'Crate', f'block.{M}.lighthouse_lamp': 'Lighthouse Lamp', f'item.{M}.cargo': 'Crate of Cargo', f'item.{M}.fresh_cargo': 'Crate of Fresh Goods', f'item.{M}.sealed_cargo': 'Sealed Crate',
    f'item.{M}.harbor_chart': 'Rolled Harbor Chart', f'item.{M}.harbor_chart.open': 'Harbor Chart', f'item.{M}.harbor_chart.blank': 'There are no harbors anywhere near here', f'item.{M}.harbor_chart.entry': '%1$s, %2$s blocks %3$s',
    f'item.{M}.harbor_chart.line': 'Bring a boat. There is work.', f'item.{M}.harbormaster_spawn_egg': 'Harbormaster Spawn Egg', f'entity.{M}.harbormaster': 'Harbormaster',
    f'cargo.{M}.label.to': 'For %s', f'cargo.{M}.label.where': '%1$s blocks %2$s of %3$s', f'cargo.{M}.label.pays': 'Pays %s emeralds on delivery', f'cargo.{M}.label.fresh': 'Full price within %s, less after that',
    f'cargo.{M}.label.sealed': 'And something for your trouble. Do not open.',
    f'cargo.{M}.heading': '%1$s  %2$s, %3$s blocks', f'cargo.{M}.heading.fresh': '  (fresh for %s)', f'cargo.{M}.heading.stale': '  (past its best)',
    f'harbor.{M}.delivered.one': '%2$s signs for the crate and counts out %3$s emeralds.', f'harbor.{M}.delivered': '%2$s signs for %1$s crates and counts out %3$s emeralds.',
    f'harbor.{M}.delivered.late': 'Some of it was past its best.', f'harbor.{M}.delivered.sealed': 'Nobody looks at the sealed one. You are handed something, wrapped in cloth.',
    f'harbor.{M}.rank': 'They know you in the harbors now, as %s. The pay will be better.', f'harbor.{M}.rank.deckhand': 'a deckhand', f'harbor.{M}.rank.mate': 'a mate', f'harbor.{M}.rank.captain': 'a captain', f'harbor.{M}.rank.old_hand': 'an old hand'})
for i, w in enumerate(['Port %s', '%s Haven', '%s Quay']):
    lang[f'harbor.{M}.name.{i}'] = w
for i, w in enumerate(['Halyard', 'Fennel', 'Merrow', 'Corrigan', 'Tansy', 'Wick', 'Ansel', 'Lantern', 'Gannet', 'Sorrel', 'Pale', 'Morrow', 'Hollin', 'Orrin', 'Thrift', 'Samphire', 'Kestrel', 'Wren', 'Ember', 'Marl', 'Quill', 'Bracken', 'Dunlin', 'Osprey']):
    lang[f'harbor.{M}.word.{i}'] = w
for kind, goods in {
    'ordinary': ['Crate of Rope and Tar', 'Crate of Salt Cod', 'Crate of Lamp Oil', 'Crate of Copper Nails', 'Crate of Sailcloth', 'Crate of Letters'],
    'fresh': ['Oysters on Ice', 'Moonbells in Wet Moss', 'Live Crabs', 'Crate of Lemons', 'Honey Cakes', 'Seedlings'],
    'sealed': ['A Crate That Hums', 'A Crate That Is Always Cold', 'A Small Crate, Very Heavy', 'A Crate Wrapped in Kelp', 'A Crate Addressed in Another Hand', 'A Crate That Leans Toward the Deep']}.items():
    for i, w in enumerate(goods):
        lang[f'cargo.{M}.{kind}.{i}'] = w
lang.update({
    f'item.{M}.storm_glass': 'Storm Glass', f'item.{M}.storm_glass.clear': 'The glass is clear', f'item.{M}.storm_glass.near': '%1$s  A storm, %2$s blocks off', f'item.{M}.storm_glass.inside': '%1$s  The eye, %2$s blocks in',
    f'item.{M}.storm_glass.eye': 'The glass is quite clear. It is only that you are in the middle', f'item.{M}.storm_pearl': 'Storm Pearl', f'effect.{M}.stillness': 'Stillness',
    f'entity.{M}.hushwhale': 'Hushwhale', f'entity.{M}.hushwhale.gift': 'It hums, and lets something small and cold roll into your hand', f'entity.{M}.hushwhale.touched': 'It hums. It knows you', f'entity.{M}.great_wave': 'Great Wave',
    f'storm.{M}.eye': 'The Eye', f'storm.{M}.wave': 'A great wave from the %s. Turn your bow to it, or run before it', f'storm.{M}.broadside': 'It took you broadside',
    f'harbor.{M}.weather': '"There is weather to the %1$s, some %2$s blocks off. Mind it, or go and see."', f'harbor.{M}.weather.here': '"There is weather on us, from the %1$s. The light will hold it off. Stay in, unless you like that sort of thing."',
    f'commands.{M}.storm.called': 'A storm rises ahead of you, about %s blocks off', f'commands.{M}.storm.where': 'A storm %1$s blocks to the %2$s, its eye at %3$s, %4$s, about %5$s min left in it', f'commands.{M}.storm.none': 'There is no storm anywhere near here',
    f'commands.{M}.storm.cleared': 'Storms stilled: %s', f'gamerule.{M}.storms': 'Storms at sea',
    # How the older versions ask for it.
    f'gamerule.{M}:storms': 'Storms at sea'})
lang.update({
    f'entity.{M}.ship': 'Sloop', f'item.{M}.keel': 'Keel', f'item.{M}.keel.no_room': 'She needs open water here, twelve blocks of it', f'item.{M}.ship_in_a_bottle': 'Ship in a Bottle', f'item.{M}.ship_in_a_bottle.named': '%s in a Bottle',
    f'item.{M}.bosuns_pipe': "Bosun's Pipe", f'item.{M}.bosuns_pipe.none': 'Nothing answers. You have no ship on this sea', f'item.{M}.bosuns_pipe.there': '%1$s  %2$s, %3$s blocks', f'item.{M}.bosuns_pipe.aboard': 'You are standing on her',
    f'ship.{M}.needs.planks': 'She needs %s more planks', f'ship.{M}.needs.logs': 'She needs %s more logs for a mast', f'ship.{M}.needs.wool': 'She needs %s more wool for a sail',
    f'ship.{M}.built': 'She floats. Step aboard and take the wheel', f'ship.{M}.wants.barrel': 'A barrel would make a hold of this', f'ship.{M}.fitted.hold': 'She has a hold now, under the hatch', f'ship.{M}.fitted.lamp': 'A light for her stern',
    f'ship.{M}.named': 'She is the %s now', f'ship.{M}.not_yours': 'She belongs to someone else', f'ship.{M}.hold_full': 'She will not go into a bottle with cargo in her hold', f'ship.{M}.crew_aboard': 'Not with other people aboard',
    f'ship.{M}.solid': 'She is well built. To pack her away, hold %s and use an empty bottle on her', f'ship.{M}.helm': '%1$s more sail, %2$s less, %3$s and %4$s to steer. %5$s lets go, and she keeps her course', f'ship.{M}.helm.taken': 'Someone has the wheel',
    f'ship.{M}.sail.0': 'Sail down', f'ship.{M}.sail.1': 'Half sail', f'ship.{M}.sail.2': 'Full sail', f'ship.{M}.sail.wind': '%1$s, %2$s', f'ship.{M}.wind.astern': 'wind behind her', f'ship.{M}.wind.abeam': 'wind across her', f'ship.{M}.wind.ahead': 'wind against her',
    f'ship.{M}.land': 'Something ahead. She has dropped her sail', f'storm.{M}.broadside.ship': 'It took her broadside, and her sail came down'})
BOOKS = {
    'tenth_stone': [
        'They will tell you there are nine. I built the ninth fire on the ninth island and thought that was the end of it.',
        'It was never patient. It was only a long way down, and we were a long time coming.\n\nMind the lights on the way. The ones that hold still are mine.',
        'Take the shell. Sound it with a deck under you and the sea will come up behind and carry you, wherever you point.\n\nThere is always somewhere further to go.'],
    'castaway_cay': [
        'Day 9\n\nThe current set us down here as gently as you would put a cup on a shelf. No boat now. Plenty of fish. The gulls have opinions.',
        'Day 31\n\nI keep the fire high in case of sails. At dusk there is a light under the water, out past the shallows. It does not move. It is not the moon.',
        'Day 40\n\nI make it about %1$s paces to the %2$s of this book, more or less. Then down, and look for the light.\n\nI mean to go. The fire will keep.'],
    'lantern_isle': [
        'They told us nobody lived here, and they were right. But someone trims the lamp.',
        'The bells are shut all day and you would walk past them. Then the sun goes, and one opens, and the one beside it sees and opens too, until the whole hill is awake.',
        'There was a second lamp once. The old chart has it some %1$s paces to the %2$s, where there is only water now.\n\nOn still nights I think it is still lit.'],
    'choir_stones': [
        'Nine stones. I have counted them each morning and most mornings it is nine.',
        'They hum when the wind drops, never when it blows. The pool answers. I have stopped finding this strange, which I suppose is the strange part.',
        'The lowest note does not come from the stones at all. It comes from the %2$s, some %1$s paces off, from a long way down.\n\nIt sounds like someone being patient.'],
}
for kind, pages in BOOKS.items():
    for i, page in enumerate(pages, 1):
        lang[f'logbook.{M}.{kind}.{i}'] = page
for name, (title, text) in {
    'root': ('Far Shores', 'Open a message in a bottle'), 'ride_current': ('Carried Along', 'Let a current take your boat for a while'), 'castaway_cay': ('The Fire Will Keep', 'Set foot on a castaway cay'),
    'lantern_isle': ('Someone Trims the Lamp', 'Set foot on a lantern isle'), 'choir_stones': ('Most Mornings It Is Nine', 'Set foot among the choir stones'), 'diving_bell': ('Deep Breath', 'Breathe from a diving bell under water'),
    'sunken_cache': ('Look for the Light', 'Open the cache a logbook led you to'), 'the_dark': ('Past the End of the Rope', 'Go down into the dark of a trench'), 'lanternjaw': ('Lamps Do Not Sway', 'Kill a lanternjaw'),
    'tenth_stone': ('Some Mornings It Is Ten', 'Open the chest at the foot of the Tenth Stone'), 'conch': ('Following Sea', 'Sound a conch from a boat'), 'harbor': ('A Light That Holds Still', 'Set foot in a harbor'), 'cargo': ('Signed For', 'Bring a crate to the harbor it is for'), 'fresh_cargo': ('Still Cold', 'Deliver fresh goods in time'),
    'sealed_cargo': ('Do Not Open', 'Deliver a sealed crate'), 'captain': ('Known in the Harbors', 'Deliver fifteen crates'), 'storm': ('Weather With an Edge', 'Sail into a storm'), 'bow_on': ('Bow to It', 'Ride over a great wave without being turned over'), 'eye': ('The Quiet in the Middle', 'Reach the eye of a storm'),
    'keel': ('Laid Down', 'Set a keel on the water'), 'ship': ('She Floats', 'Finish a ship of your own'), 'hands_off': ('She Knows the Way', 'Leave the wheel and let her sail on by herself'), 'bottled_ship': ('How Did You Get It In There', 'Put your ship in a bottle'),
    'hushwhale': ('It Came Up to Look', 'Lay a hand on the hushwhale'), 'heart_compass': ('It Settles', 'Follow a Heart of the Sea Compass towards somewhere new')}.items():
    lang[f'advancements.{M}.{name}.title'] = title
    lang[f'advancements.{M}.{name}.description'] = text
asset('lang/en_us', lang)
