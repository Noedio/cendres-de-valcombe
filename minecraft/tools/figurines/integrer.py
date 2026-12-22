"""Range les statuettes fabriquées par faire.py dans les ressources du mod : python3 integrer.py <dossier> [ressources]."""
import sys, os, json, glob
import numpy as np
from PIL import Image
ICI = os.path.dirname(os.path.abspath(__file__))
COTES = {'': 512, '_loin': 256, '_petit': 128}      # textures : 30 statuettes tiennent dans un atlas de 4096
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
if __name__ == '__main__': integre(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else ICI+'/../../src/client/resources/assets/valcombe')
