"""Range les statuettes fabriquées par faire.py dans les ressources du mod : python3 integrer.py <dossier> [ressources]."""
import sys, os, json, glob
from PIL import Image
ICI = os.path.dirname(os.path.abspath(__file__))
PRES, LOIN = 512, 256          # textures : 30 statuettes tiennent dans un atlas de 4096
SEUIL = 4.0                    # blocs : au-delà, modèle allégé
def integre(d, R):
    for f in sorted(glob.glob(d+'/*.json')):
        n = os.path.basename(f)[:-5]; m = json.load(open(f)); r = n.removesuffix('_loin')
        for s in ('models/item/figurine', 'textures/item/figurine', 'items'): os.makedirs(f'{R}/{s}', exist_ok=True)
        json.dump({'fabric:type': 'valcombe:maillage', 'textures': {'t': f'valcombe:item/figurine/{n}', 'particle': f'valcombe:item/figurine/{n}'}, 'points': [round(x*100) for x in m['p']], 'uv': [round(x*10000) for x in m['u']], 'triangles': m['i']}, open(f'{R}/models/item/figurine/{n}.json', 'w'), separators=(',', ':'))
        c = LOIN if n != r else PRES; Image.open(d+f'/{n}.png').convert('RGB').resize((c, c), Image.LANCZOS).quantize(256, dither=Image.Dither.FLOYDSTEINBERG).save(f'{R}/textures/item/figurine/{n}.png', optimize=True)
        M = lambda x: {'type': 'minecraft:model', 'model': f'valcombe:item/figurine/{x}'}
        if n == r: json.dump({'model': {'type': 'minecraft:range_dispatch', 'property': 'valcombe:distance', 'entries': [{'threshold': 0, 'model': M(r)}, {'threshold': SEUIL, 'model': M(r+'_loin')}], 'fallback': M(r+'_loin')}}, open(f'{R}/items/figurine_{r}.json', 'w'), indent=1)
if __name__ == '__main__': integre(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else ICI+'/../../src/client/resources/assets/valcombe')
