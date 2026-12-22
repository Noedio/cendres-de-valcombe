"""Range les statuettes fabriquées par faire.py dans les ressources du mod : python3 integrer.py <dossier> [ressources]."""
import sys, os, json, glob
import numpy as np
from PIL import Image
ICI = os.path.dirname(os.path.abspath(__file__))
COTES = {'': 448, '_loin': 256, '_petit': 128}      # textures : statuettes, objets, personnages et jetons tiennent dans un atlas de 4096
SEUILS = {'': 0, '_loin': 5.5, '_petit': 14}        # blocs à partir desquels chaque modèle sert
def integre(d, R):
    for f in sorted(glob.glob(d+'/*.json')):
        n = os.path.basename(f)[:-5]; m = json.load(open(f)); r = n.removesuffix('_loin').removesuffix('_petit')
        for s in ('models/item', 'textures/item/figurine', 'items'): os.makedirs(f'{R}/{s}', exist_ok=True)
        json.dump({'fabric:type': 'valcombe:maillage', 'textures': {'t': f'valcombe:item/figurine/{n}', 'particle': f'valcombe:item/figurine/{n}'}, 'points': [round(x*100) for x in m['p']], 'uv': [round(x*10000) for x in m['u']], 'triangles': m['i']}, open(f'{R}/models/item/figurine_{n}.json', 'w'), separators=(',', ':'))
        c = COTES[n[len(r):]]; im = Image.open(d+f'/{n}.png').convert('RGB').resize((c, c), Image.LANCZOS)
        im = Image.fromarray((np.round(np.asarray(im)/5)*5).astype(np.uint8))       # 51 tons par couleur : invisible, et deux fois plus léger
        im.save(f'{R}/textures/item/figurine/{n}.png', optimize=True)
        M = lambda x: {'type': 'minecraft:model', 'model': f'valcombe:item/figurine_{x}'}
        if n == r: json.dump({'model': {'type': 'minecraft:range_dispatch', 'property': 'valcombe:distance', 'entries': [{'threshold': t, 'model': M(r+x)} for x, t in SEUILS.items()], 'fallback': M(r+'_petit')}}, open(f'{R}/items/figurine_{r}.json', 'w'), indent=1)
GRANDS = ('gibet', 'trone', 'horloge', 'beffroi', 'table_hub', 'chevet')    # vus de près et larges : texture de 512, 256 pour les autres
def integre_objets(d, R):
    """Les objets de jeu de objets.py : un modèle de près, un modèle allégé à partir de 9 blocs."""
    for s in ('models/item', 'textures/item/figurine', 'items'): os.makedirs(f'{R}/{s}', exist_ok=True)
    for f in sorted(glob.glob(d+'/*.json')):
        n = os.path.basename(f)[:-5]; m = json.load(open(f)); r = n.removesuffix('_petit'); c = 128 if n != r else 512 if r in GRANDS else 256
        json.dump({'fabric:type': 'valcombe:maillage', 'textures': {'t': f'valcombe:item/figurine/objet_{n}', 'particle': f'valcombe:item/figurine/objet_{n}'}, 'points': [round(x*100) for x in m['p']], 'uv': [round(x*10000) for x in m['u']], 'triangles': m['i']}, open(f'{R}/models/item/objet_{n}.json', 'w'), separators=(',', ':'))
        im = Image.open(d+f'/{n}.png').convert('RGB').resize((c, c), Image.LANCZOS); Image.fromarray((np.round(np.asarray(im)/5)*5).astype(np.uint8)).save(f'{R}/textures/item/figurine/objet_{n}.png', optimize=True)
        M = lambda x: {'type': 'minecraft:model', 'model': f'valcombe:item/objet_{x}'}
        if n == r:       # le trône garde le nom de l'ancien modèle : les villages déjà bâtis le montrent aussi
            json.dump({'model': {'type': 'minecraft:range_dispatch', 'property': 'valcombe:distance', 'entries': [{'threshold': 0, 'model': M(r)}, {'threshold': 9, 'model': M(r+'_petit')}], 'fallback': M(r)}}, open(f'{R}/items/{"trone" if r == "trone" else "objet_"+r}.json', 'w'), indent=1)
if __name__ == '__main__': (integre_objets if '--objets' in sys.argv else integre)(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 and sys.argv[2] != "--objets" else ICI+'/../../src/client/resources/assets/valcombe')
