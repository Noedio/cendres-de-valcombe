"""Fabrique les statuettes réalistes : python3 faire.py <dossier> [rôle…] — trois modèles : de près, allégé, minuscule.

NIVEAUX=2 ne refait que le minuscule (0 : de près, 1 : allégé, 2 : minuscule)."""
import sys, os, json, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from PIL import Image
import corps, roles, goule
PRES, LOIN, PETIT = (8000, 1024), (2500, 512), (800, 256)
NIVEAUX = os.environ.get('NIVEAUX', '012')
def fait(role, sortie, pas=.1):
    t = time.time()
    if role == 'goule': v = goule.Lisse(pas); goule.sculpte(v); pe = goule.peindre
    else: v = corps.Fig(pas); getattr(roles, role)(v); pe = corps.peindre
    niveaux = ((role, PRES), (role+"_loin", LOIN if role != "goule" else (5000, 512)), (role+"_petit", PETIT if role != "goule" else (1600, 256)))
    for nom, (tri, cote) in (n for i, n in enumerate(niveaux) if str(i) in NIVEAUX):
        P, I, UV, im = v.finit(tri, cote, pe); Image.fromarray(im).save(f'{sortie}/{nom}.png')
        json.dump({'p': P.round(2).ravel().tolist(), 'u': UV.round(4).ravel().tolist(), 'i': I.ravel().tolist()}, open(f'{sortie}/{nom}.json', 'w'), separators=(',', ':'))
    print(role, len(I), 'haut', P[:, 1].max().round(1), 'large', np.abs(P[:, [0, 2]]).max().round(1), round(time.time()-t), 's', flush=True)
if __name__ == '__main__':
    pas = float(os.environ.get('PAS', .1))
    for r in sys.argv[2:]: fait(r, sys.argv[1], pas)
