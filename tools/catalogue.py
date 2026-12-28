"""Lithotheca schema 1. Keep display names, registry IDs and four search facets independent."""
from collections import defaultdict
from pathlib import Path

# Canonical form and builder vocabulary. Reject any new form until it has an entry.
FORMS = {
    'bookshelf': 'bookcase library shelves',
    'bookshelf_door': 'secret hidden passage bookcase library door',
    'cabinet': 'cupboard wardrobe display kitchen',
    'chair': 'seat seating dining',
    'table': 'dining coffee low desk',
    'light_switch': 'controller circuit link blinds',
    'picture_light': 'art gallery painting wall spotlight',
    'table_lamp': 'light bedside shade',
    'desk_lamp': 'light study reading office',
    'flush_ceiling_light': 'flushmount overhead lamp',
    'wall_sconce': 'light wall lamp',
    'pendant_light': 'hanging ceiling lamp',
    'four_poster_bed': 'bedroom canopy bedding linen',
    'bedside_table': 'nightstand bedroom night stand',
    'dressing_table': 'vanity dresser console bedroom',
    'mirror': 'silver reflective looking glass frame',
    'panelling': 'paneling wainscot wainscoting dado wall panel',
    'coffered_ceiling': 'coffer soffit ceiling',
    'cornice': 'crown moulding molding trim',
    'blinds': 'shutters slats window venetian shade',
    'arch': 'archway opening doorway',
    'alcove': 'niche recess display',
    'surround': 'fireplace mantel mantle jamb hearth',
    'block': 'full cube', 'layer': 'horizontal slab expandable',
    'layer_vertical': 'wall expandable', 'slice_vertical': 'corner filler expandable',
    'stairs': 'steps stair', 'stairs_shallow_bottom': 'stair steps shallow lower',
    'stairs_shallow_top': 'stair steps shallow upper',
}
LABELS = {'layer_vertical':'Vertical Layer', 'slice_vertical':'Vertical Slice',
          'stairs_shallow_bottom':'Shallow Stairs', 'stairs_shallow_top':'Shallow Stairs',
          'four_poster_bed':'Four Poster Bed', 'bookshelf_door':'Hidden Bookshelf Door'}
STYLES = ('georgian', 'modern', 'gothic')
FLOORS = {'polished':'Polished', 'floorboards':'Floorboards', 'basketweave':'Basketweave',
          'herringbone':'Herringbone'}
LIGHTS = {'picture_light','desk_lamp','table_lamp','wall_sconce','pendant_light','flush_ceiling_light'}


def entry(name):
    form = max((suffix for suffix in FORMS if name.endswith('_'+suffix)), key=len)
    tokens = name.split('_')
    style = next((s.title() for s in STYLES if s in tokens), None)
    wood = tokens[0] if tokens[0] in ('oak','walnut') else None
    material = wood.title() if wood else 'Oak and Walnut' if 'basketweave' in tokens else 'Bronze'
    finish = 'Polished'
    words = ['melia', 'erydon', 'oikos', FORMS[form]]
    floor = next((label for token,label in FLOORS.items() if token in tokens), None)
    if material == 'Bronze':
        if form != 'light_switch':
            words.append('lighting lamp small large')
            if style == 'Gothic':
                if form == 'table_lamp':
                    finish = 'Silk'
                    words.append('warm grey duck egg ivory')
                else:
                    finish = 'Candle'
                    words.append('candleholder candelabra chandelier taper')
            elif style == 'Georgian' and form in ('pendant_light','flush_ceiling_light','table_lamp'):
                finish = 'Alabaster'
                words.append('selenephos')
    else:
        words.append('wood timber')
        if floor:
            finish = ('Inlaid ' if style else '') + floor
            if style: words.append('inlay border trim')
            if floor == 'Basketweave': words.append('oak walnut weave')
            if floor == 'Floorboards': words.append('boards planks')
            if floor != 'Polished' or style: words.append('parquet floor flooring')
            style = style or ('Flooring' if floor != 'Polished' else 'Joinery')
        elif form.startswith('bookshelf'):
            finish = 'Leather' if 'leather' in tokens else 'Alum Tawed'
            style = 'Library'
            if finish == 'Alum Tawed': words.append('white pale parchment')
        elif 'glazed' in tokens:
            style, finish = 'Cabinetry', 'Glazed'
            words.append('glass vitrine')
        elif form == 'blinds':
            style, finish = 'Window Treatments', 'Slatted'
        elif form == 'chair':
            if 'shell' in tokens:
                style, finish = 'Modern', 'Bentwood'
                words.append('eames plywood')
            elif 'thronos' in tokens:
                style, finish = 'Greek', 'Gilt'
                words.append('throne classical meander gold')
            elif 'klismos' in tokens:
                style = 'Greek'
                words.append('classical')
        elif form == 'mirror':
            finish = 'Silver Gloss'
        elif form == 'four_poster_bed':
            finish = 'Linen'
        elif form in ('arch','surround','alcove','cornice','panelling','coffered_ceiling') and style != 'Modern':
            finish = 'Carved'
    if not style: raise ValueError(name)
    return dict(id='oikos:'+name, category=style, material=material, finish=finish,
                form=LABELS.get(form, form.replace('_',' ').title()), searchTerms=words)


def generate(root, write, ids):
    version = next(line.split('=')[1] for line in (Path(__file__).resolve().parents[1]/'gradle.properties')
                   .read_text().splitlines() if line.startswith('mod_version='))
    if len(ids) != len(set(ids)): raise ValueError('Duplicate catalogue ID')
    entries = [entry(key.removeprefix('oikos:')) for key in sorted(ids)]
    write(root/'assets/oikos/lithotheca.json', dict(schemaVersion=1, modId='oikos', modVersion=version,
          minecraftVersion='1.20.1', loader='fabric', entries=entries))
    tags = defaultdict(list)
    for row in entries:
        key = row['id']
        metal = row['material'] == 'Bronze'
        tags['material/metal' if metal else 'material/wood'].append(key)
        if metal:
            tags['color/bronze'].append(key)
            tags['oikos/switches' if key.endswith('_switch') else 'oikos/lights'].append(key)
        else:
            for wood in ('oak', 'walnut'):
                if key.startswith('oikos:'+wood+'_') or key.startswith('oikos:basketweave_'):
                    tags['oikos/'+wood].append(key)
        for suffix,tag in [('blinds','blinds'), ('arch','arches'), ('alcove','alcoves'), ('surround','surrounds'),
                           ('four_poster_bed','four_poster_beds'), ('bedside_table','bedside_tables'),
                           ('dressing_table','dressing_tables'), ('mirror','mirrors'),
                           ('bookshelf_door','hidden_doors'), ('wall_sconce','sconces')]:
            if key.endswith('_'+suffix): tags['oikos/'+tag].append(key)
    for label,values in tags.items():
        namespace, tag = label.split('/')
        for kind in ('blocks','items'):
            write(root/f'data/{namespace}/tags/{kind}/{tag}.json', dict(replace=False, values=values))
