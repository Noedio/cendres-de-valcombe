"""Range dans les ressources du mod les statuettes de faire.py et les personnages de personnage.py.

python3 integrer.py <dossier des statuettes ou « - »> [dossier des personnages]"""
import sys, os, json, glob
import numpy as np
from PIL import Image
ICI = os.path.dirname(os.path.abspath(__file__))
COTES = {'': 384, '_loin': 256, '_petit': 128}      # textures : statuettes, personnages et jetons tiennent dans un atlas de 4096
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
# Personnages : la tête se porte dans la case du casque, les objets dans les mains. Le jeu réduit un objet porté sur la
# tête à 0,625 et couche un objet tenu : les points sont donnés à l'avance dans son repère.
POSE = {'tete': lambda p: np.stack([p[:, 0]*1.6, (p[:, 1]+1)*1.6, p[:, 2]*1.6], 1), 'droite': lambda p: np.stack([p[:, 0], 7.5-p[:, 2], p[:, 1]+1], 1)}
POSE['gauche'] = POSE['droite']
COTES_PERSO, SEUIL_PERSO = {'tete': (256, 128), 'droite': (128, 64), 'gauche': (128, 64)}, 6
def personnages(d, R):
    for s in ('models/item', 'textures/item/personnage', 'textures/entity/role', 'items'): os.makedirs(f'{R}/{s}', exist_ok=True)
    for f in sorted(glob.glob(d+'/*_corps.png')):
        r = os.path.basename(f)[:-10]
        for n in (r, r+'_corps'): Image.open(f'{d}/{n}.png').save(f'{R}/textures/entity/role/{n}.png', optimize=True)
        for piece, pose in POSE.items():
            if not os.path.exists(f'{d}/{r}_{piece}.json'): continue
            for i, x in enumerate(('', '_loin')):
                n = f'{r}_{piece}{x}'; m = json.load(open(f'{d}/{n}.json')); P = pose(np.array(m['p']).reshape(-1, 3))
                json.dump({'fabric:type': 'valcombe:maillage', 'textures': {'t': f'valcombe:item/personnage/{n}', 'particle': f'valcombe:item/personnage/{n}'}, 'points': np.round(P*100).astype(int).ravel().tolist(), 'uv': [round(u*10000) for u in m['u']], 'triangles': m['i']}, open(f'{R}/models/item/personnage_{n}.json', 'w'), separators=(',', ':'))
                c = COTES_PERSO[piece][i]; im = Image.open(f'{d}/{n}.png').convert('RGB').resize((c, c), Image.LANCZOS); Image.fromarray((np.round(np.asarray(im)/5)*5).astype(np.uint8)).save(f'{R}/textures/item/personnage/{n}.png', optimize=True)
            M = lambda x: {'type': 'minecraft:model', 'model': f'valcombe:item/personnage_{r}_{piece}{x}'}
            json.dump({'model': {'type': 'minecraft:range_dispatch', 'property': 'valcombe:distance', 'entries': [{'threshold': 0, 'model': M('')}, {'threshold': SEUIL_PERSO, 'model': M('_loin')}], 'fallback': M('_loin')}}, open(f'{R}/items/personnage_{r}_{piece}.json', 'w'), indent=1)
if __name__ == '__main__':
    R = ICI+'/../../src/client/resources/assets/valcombe'
    if sys.argv[1] != '-': integre(sys.argv[1], R)
    if len(sys.argv) > 2: personnages(sys.argv[2], R)
