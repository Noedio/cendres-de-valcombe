"""Fabrique le personnage joueur d'un rôle à partir de sa statuette : python3 personnage.py <dossier> [rôle…]

Les fonctions de roles.py sont rejouées plusieurs fois, en ne gardant chaque fois qu'une partie de la figurine :
  tete    la tête sculptée et sa coiffure, portée sur la tête du joueur (remplace le cube)
  corps   le corps sans les bras, dont les quatre côtés sont photographiés sur le skin
  bras    les bras, remis le long du corps, photographiés de même
  objet   ce que tiennent les mains, une pièce par main
Sortie : <rôle>.png (skin complet), <rôle>_corps.png (sans le cube de la tête), <rôle>_{tete,droite,gauche}[_loin].json et .png
"""
import sys, os, json, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from PIL import Image
from scipy import ndimage as nd
import corps, roles, goule
from corps import A, Fig, Local, unit
from lisse import Lisse
from sculpture import Skin

FIN = 8                                   # le skin est peint à 512 px puis réduit
COTE = 256
NIVEAUX = {'tete': ((4000, 512), (1000, 256)), 'droite': ((1800, 256), (450, 128)), 'gauche': ((1800, 256), (450, 128))}
TETE, CORPS = ('tete', 'cheveux', 'barbe', 'moustache', 'capuche', 'chapeau'), ('jambes', 'tronc', 'jupe', 'ceinture', 'cape', 'mantelet', 'col')

class LocalSuivi(Local):
    """Une forme dessinée dans le repère de la tête ou du chapeau appartient à la tête, même ajoutée plus tard."""
    def __init__(s, v, c, M, e): super().__init__(v, c, M, e); s.partie = v.partie
def _suivi(nom):
    def f(s, *a, **o):
        with s.v.dans(s.partie or s.v.partie): return getattr(Local, nom)(s, *a, **o)
    return f
for n in ('ell', 'box', 'tube', 'revol', 'anneau'): setattr(LocalSuivi, n, _suivi(n))

class Partie(Fig):
    def __init__(s, garde, pas=.1): s.garde, s.partie, s.mains, s.reste, s.leve = garde, None, {}, {}, False; super().__init__(pas)
    def dans(s, partie):
        class C:
            def __enter__(c): c.avant, s.partie = s.partie, partie
            def __exit__(c, *_): s.partie = c.avant
        return C()
    def classe(s, lo, hi):
        """La partie d'une forme posée directement par le rôle, d'après sa place."""
        x, y, z = (A(lo, float)+A(hi, float))/2
        if y > 22 and abs(x) < 4.2 and abs(z) < 4.3: return 'tete'
        return 'corps' if abs(x) < 3.4 and y > 4.5 and (-3.6 if s.leve else -5) < z < 5 else 'objet'
    def garde_ca(s, lo, hi):
        p = s.partie or s.classe(lo, hi); return p == s.garde or (s.garde == 'bras' and p == 'manteau') or (s.garde == 'corps' and p == 'manteau')
    def pose(s, lo, hi, *a, **o):
        if s.garde_ca(lo, hi): super().pose(lo, hi, *a, **o)
    def habille(s, m, ep, cond, lo, hi, k=0.):
        if s.garde_ca(lo, hi): super().habille(m, ep, cond, lo, hi, k)
    def L(s, c, M=None, e=1.): return LocalSuivi(s, c, M, e)
    def lum(s, c, coul, portee):
        if s.garde == ('tete' if s.partie == 'tete' or c[1] > 22 and abs(c[0]) < 3 else 'objet'): super().lum(c, coul, portee)
    def socle(s, *a, **o):
        with s.dans('rien'): super().socle(*a, **o)
    def tete(s, tour=(0, 0, 0), regard=(0, 0), **o):          # la tête du joueur tourne d'elle-même
        with s.dans('tete'): return Fig.tete(s, **o)
    def bras(s, c, coude, main, m, *a, **o):
        s.leve = True; s.finit_bras(); o.setdefault('avant', 'peau')
        if s.garde == 'bras':
            with s.dans('bras'): d = Fig.bras(s, c, (3.3*s.carrure*c, 14.6, .1), (3.3*s.carrure*c, 9.9, -.2), m, *a, **o)
            s.reste[c] = (A([3.3*s.carrure*c, 9.9, -.2]), d, o['avant'])
        s.cote = c; return unit(A(main, float)-A(coude, float))
    def finit_bras(s, m=None, c=None):
        for k in [c] if c in s.reste else [] if c else list(s.reste):
            p, d, a = s.reste.pop(k)
            with s.dans('bras'): Fig.main(s, p, d, (-k, 0, .15), .45, m or a, k)
    def main(s, p, d, n, plie=.2, m='peau', c=None, *a, **o):
        c = c or s.cote; s.finit_bras(m, c)
        with s.dans('rien'): q = Fig.main(s, p, d, n, plie, m, c, *a, **o)
        s.mains.setdefault(c, q); return q
CHAUVES = ('mouchard',)       # tête redressée, ses cheveux traverseraient le capuchon
def _dans(nom, partie):
    def f(s, *a, **o):
        if nom == 'cheveux' and s.role in CHAUVES: return
        with s.dans(partie): return getattr(Fig, nom)(s, *a, **o)
    return f
for n in TETE[1:]: setattr(Partie, n, _dans(n, 'tete'))
for n in CORPS: setattr(Partie, n, _dans(n, 'manteau' if n in ('cape', 'mantelet') else 'corps'))

class PartieGoule(Lisse):
    """La Goule est sculptée à part : le tri se fait seulement d'après la place des formes."""
    def __init__(s, garde, pas=.1): super().__init__(pas); s.garde, s.mains, s.T = garde, {}, None
    def pose(s, lo, hi, *a, **o):
        x, y, z = (A(lo, float)+A(hi, float))/2; l = np.max(A(hi, float)-lo); fond = y < 4.4 and abs(z) > 3 or l > 17 and y < 5 or y < 6 and abs(x) > 4 or y < 2.7
        p = 'rien' if fond else 'tete' if y > 21.9 and abs(x) < 6 and l < 9 and z > -8 else 'corps' if abs(x) < 3.3 or l > 14 else 'rien'
        if s.libre or p == s.garde: super().pose(lo, hi, *a, **o)
    libre = False
    def bras(s):
        s.libre = True
        for c in (1, -1):
            X = 3.3*c; s.ell((X, 19.8, 0), (1.2, 1.2, 1.15), 'chair', .5); s.tube([(X, 19.8, 0), (X+.2*c, 17.2, -.1), (X, 14.8, .1)], [1.0, .9, .62], 'chair', .4); s.ell((X, 14.6, .1), (.72, .75, .72), 'chair', .3)
            for o in (-.24, .24): s.tube([(X+o, 14.6, 0), (X+o*1.5, 12.4, -.1), (X+o, 10.2, -.1)], [.36, .4, .24], 'chair', .25)
            s.ell((X, 9.6, -.1), (.5, .85, .8), 'chair', .4)
            for i in range(4): z = -.75+.5*i; s.tube([(X, 9.1, z), (X+.1*c, 8.3, z*1.1), (X, 7.6, z*1.1)], [.27, .25, .2], 'chair', .12); s.tube([(X, 7.8, z*1.1), (X-.15*c, 7.0, z*1.1)], [.2, .04], 'griffe')
            s.revol_linceul(X)
    def revol_linceul(s, X):
        def f(p):
            a = np.arctan2(p[..., 2], p[..., 0]-X); r = np.hypot(p[..., 0]-X, p[..., 2]); b = 15.6+2.2*corps.bruit(np.stack([a*2.2, 0*a, 0*a], -1), 5+int(X > 0))
            return np.maximum.reduce([(r-1.55-.14*np.sin(a*7+p[..., 1]*.5)-.05*(21-p[..., 1]))*.7, (b-p[..., 1])*.7, p[..., 1]-21])
        s.pose((X-2.2, 15, -2.2), (X+2.2, 21.2, 2.2), f, 'linceul', .1)

def sculpte(role, garde, pas):
    if role != 'goule':
        v = Partie(garde, pas); v.role = role; getattr(roles, role)(v); v.finit_bras(); v.peindre = corps.peindre; v.cou = None; v.mousse = False; v.crotte = False; return v
    v = PartieGoule(garde, pas)
    if garde == 'bras': v.bras()
    elif garde != 'objet': goule.sculpte(v)
    v.peindre = goule.peindre; v.cou = None; return v

# ---------------------------------------------------------------------------
# Skin : chaque côté du volume est photographié et étalé sur la face du cube
# ---------------------------------------------------------------------------
class Photo:
    def __init__(s, v, fen=None):
        s.v = v; s.plein = v.d < 0
        if fen: i0, i1 = [int((q-v.o[0])/v.pas) for q in fen]; s.plein = s.plein.copy(); s.plein[:i0] = False; s.plein[i1:] = False
        s.y = np.arange(v.n[1])*v.pas+v.o[1]; s.x = np.arange(v.n[0])*v.pas+v.o[0]; s.z = np.arange(v.n[2])*v.pas+v.o[2]
    def bords(s, axe, moitie=0):
        """Pour chaque hauteur, de où à où va le volume, en largeur (axe 0) ou en profondeur (axe 2)."""
        o = s.plein if not moitie else np.where((s.x*moitie > .06)[:, None, None], s.plein, False); h = o.any(2 if axe == 0 else 0); h = h if axe == 0 else h.T; c = s.x if axe == 0 else s.z
        ok = h.any(0); a = np.where(ok, c[np.argmax(h, 0)], np.nan); b = np.where(ok, c[len(c)-1-np.argmax(h[::-1], 0)], np.nan); i = np.flatnonzero(ok)
        if not len(i): return None
        return [nd.gaussian_filter1d(np.interp(np.arange(len(ok)), i, q[i]), .35/s.v.pas) for q in (a, b)]
    def vue(s, axe, sens, y, t, moitie=0):
        """y hauteurs, t de 0 à 1 en travers ; rend les couleurs vues depuis le côté « sens » de l'axe."""
        v = s.v; b = s.bords(2 if axe == 0 else 0, moitie if axe == 2 else 0); o = s.plein if not moitie else np.where((s.x*moitie > .06)[:, None, None], s.plein, False)
        Y, T = np.meshgrid(y, t, indexing='ij'); iy = np.clip((Y-v.o[1])/v.pas, 0, v.n[1]-1).round().astype(int); lo, hi = b[0][iy], b[1][iy]; m = (hi-lo)*.03; U = lo+m+(hi-lo-2*m)*T
        if axe == 2: ou = o; iu = np.clip((U-v.o[0])/v.pas, 0, v.n[0]-1).round().astype(int); C = ou if sens < 0 else ou[:, :, ::-1]; touche, prof = C.any(2)[iu, iy], np.argmax(C, 2)[iu, iy]
        else: iu = np.clip((U-v.o[2])/v.pas, 0, v.n[2]-1).round().astype(int); C = o if sens < 0 else o[::-1]; touche, prof = C.any(0)[iy, iu], np.argmax(C, 0)[iy, iu]
        n = v.n[axe]; prof = prof if sens < 0 else n-1-prof; W = prof*v.pas+v.o[axe]
        if not touche.any(): touche[:] = True
        j = nd.distance_transform_edt(~touche, return_distances=False, return_indices=True); U, W, Y = U[tuple(j)], W[tuple(j)], Y[tuple(j)]
        P = np.stack([U, Y, W] if axe == 2 else [W, Y, U], -1).reshape(-1, 3); return v.peindre(v, v.pose_sur(P)).reshape(*Y.shape, 3)
    def dessus(s, x, z):
        v = s.v; X, Z = np.meshgrid(x, z, indexing='ij'); ix, iz = [np.clip((q-v.o[a])/v.pas, 0, v.n[a]-1).round().astype(int) for q, a in ((X, 0), (Z, 2))]; C = s.plein[:, ::-1]; t = C.any(1)[ix, iz]; Y = (v.n[1]-1-np.argmax(C, 1)[ix, iz])*v.pas+v.o[1]
        if not t.any(): return np.full((*X.shape, 3), .2)
        j = nd.distance_transform_edt(~t, return_distances=False, return_indices=True); return v.peindre(v, v.pose_sur(np.stack([X[tuple(j)], Y[tuple(j)], Z[tuple(j)]], -1).reshape(-1, 3))).reshape(*X.shape, 3)

def dessus_jambe(avant, arriere):
    """Le dessus de la cuisse se voit quand le personnage marche : on y prolonge le tissu de devant et de derrière."""
    n = avant.shape[1]; t = ((np.arange(n)+.5)/n)[:, None, None]
    return (arriere[:FIN//2].mean(0)[None, ::-1]*(1-t)+avant[:FIN//2].mean(0)[None]*t)*.8

def skin(role, vc, vb, vt):
    k = Skin({}, FIN); im = np.zeros((64*FIN, 64*FIN, 4), np.float32)
    def met(partie, face, c):
        u, v, l, h = k._face(partie, face); assert c.shape[:2] == (h, l), (partie, face, c.shape, h, l); im[v:v+h, u:u+l, :3] = c; im[v:v+h, u:u+l, 3] = 1
    m = lambda n: (np.arange(n*FIN)+.5)/(n*FIN)
    haut = lambda y0, y1, n: y1-(y1-y0)*m(n)
    # Vu de face, le bras droit du personnage (+x) est à gauche de l'image : +x va vers la gauche.
    P = Photo(vc); y = haut(12.7, 21.5, 12)
    met('corps', 'avant', P.vue(2, -1, y, 1-m(8))); met('corps', 'arriere', P.vue(2, 1, y, m(8))); met('corps', 'droite', P.vue(0, 1, y, 1-m(4))); met('corps', 'gauche', P.vue(0, -1, y, m(4)))
    met('corps', 'haut', P.dessus(3-6*m(8), 1.7-3.4*m(4)).transpose(1, 0, 2)); met('corps', 'bas', np.full((4*FIN, 8*FIN, 3), .08))
    y = haut(3.25, 12.7, 12)
    for nom, c in (('jambe_droite', 1), ('jambe_gauche', -1)):
        a, r = P.vue(2, -1, y, 1-m(4), c), P.vue(2, 1, y, m(4), c); met(nom, 'avant', a); met(nom, 'arriere', r)
        dehors = P.vue(0, c, y, 1-m(4) if c > 0 else m(4)); bord = lambda q, g: q[:, :FIN//2].mean(1, keepdims=True) if g else q[:, -FIN//2:].mean(1, keepdims=True)
        t = (m(4) if c > 0 else 1-m(4))[None, :, None]; dedans = (bord(a, c < 0)*(1-t)+bord(r, c > 0)*t)*(.62-.25*np.sin(t*np.pi))
        met(nom, 'droite' if c > 0 else 'gauche', dehors); met(nom, 'gauche' if c > 0 else 'droite', dedans); met(nom, 'haut', dessus_jambe(a, r)); met(nom, 'bas', np.broadcast_to(a[-3:].mean((0, 1))*.5, (4*FIN, 4*FIN, 3)))
    ca = getattr(vb, 'carrure', 1.); b = np.flatnonzero((vb.d < 0).any((0, 2))); bas = b.min()*vb.pas+vb.o[1]
    for nom, c in (('bras_droit', 1), ('bras_gauche', -1)):
        X = 3.3*ca*c; P = Photo(vb, sorted((X-1.75*c, X+2.3*c))); y = haut(bas+.1, 21.0, 12)
        met(nom, 'avant', P.vue(2, -1, y, 1-m(4))); met(nom, 'arriere', P.vue(2, 1, y, m(4))); met(nom, 'droite', P.vue(0, 1, y, 1-m(4))); met(nom, 'gauche', P.vue(0, -1, y, m(4)))
        met(nom, 'haut', P.dessus(X+1.2-2.4*m(4), 1.2-2.4*m(4)).transpose(1, 0, 2)); u, v, l, h = k._face(nom, 'avant'); met(nom, 'bas', np.broadcast_to(im[v+h-FIN:v+h, u:u+l, :3].mean((0, 1))*.7, (4*FIN, 4*FIN, 3)))
    corps_seul = im.copy()
    P = Photo(vt, (-2.6, 2.6)); y = haut(21.9, 27.7, 8)
    met('tete', 'avant', P.vue(2, -1, y, 1-m(8))); met('tete', 'arriere', P.vue(2, 1, y, m(8))); met('tete', 'droite', P.vue(0, 1, y, 1-m(8))); met('tete', 'gauche', P.vue(0, -1, y, m(8)))
    met('tete', 'haut', P.dessus(2.2-4.4*m(8), 2.4-5*m(8)).transpose(1, 0, 2)); met('tete', 'bas', np.broadcast_to(corps_seul[16*FIN:20*FIN, 20*FIN:28*FIN, :3].mean((0, 1))*.5, (8*FIN, 8*FIN, 3)))
    def range_(q, f):
        n = 64*FIN//COTE; c = (q[..., :3]).reshape(COTE, n, COTE, n, 3).mean((1, 3)); a = q[::n, ::n, 3]; c = np.round(c.clip(0, 1)*51)*5; Image.fromarray(np.dstack([c, a*255]).astype(np.uint8), 'RGBA').save(f, optimize=True)
    range_(im, f'{role}.png'); range_(corps_seul, f'{role}_corps.png')

# ---------------------------------------------------------------------------
# Pièces sculptées, en pixels de joueur
# ---------------------------------------------------------------------------
ECHELLE, ECHELLE_OBJET = 1.6, 1.2            # un pas de statuette, en pixels de joueur
SOL = -10.6                                 # le sol, vu de la main
def piece(v, nom, role, place):
    for i, (tri, cote) in enumerate(NIVEAUX[nom]):
        P, I, UV, im = v.finit(tri, cote, v.peindre); f = f'{role}_{nom}'+('_loin' if i else ''); Image.fromarray(im).save(f'{f}.png')
        json.dump({'p': np.round(place(P), 3).ravel().tolist(), 'u': UV.round(4).ravel().tolist(), 'i': I.ravel().tolist()}, open(f'{f}.json', 'w'), separators=(',', ':'))
    return P

def objets(v, role):
    """Ce que tient chaque main : le morceau le plus proche du creux de la main, et ce qui le touche."""
    faits = []; lab, n = nd.label(nd.binary_dilation(v.d < 0, iterations=4)); pris = set()
    if not n: return faits
    loin, j = nd.distance_transform_edt(lab == 0, return_indices=True)
    for c, q in v.mains.items():
        i = tuple(np.clip(np.round((q-v.o)/v.pas).astype(int), 0, v.n-1))
        if loin[i]*v.pas > 1.6: continue
        k = lab[tuple(j[a][i] for a in range(3))]
        if k in pris or ((lab == k) & (v.d < 0)).sum()*v.pas**3 < .9: continue        # une miette ne se tient pas
        pris.add(k); w = Lisse(v.pas); w.__dict__.update(v.__dict__); w.d = np.where(lab == k, v.d, np.maximum(v.d, .3)).astype(np.float32)
        for a in ('net', 'fin', 'dl', 'ext'): w.__dict__.pop(a, None)
        nom = 'droite' if c > 0 else 'gauche'
        if role == 'fauconnier': w.d[:, :int((20.55-v.o[1])/v.pas)] = .3; q = q-A((0, .3, -3.2))      # l'oiseau sans le gant, perché devant le poing
        bas = (np.flatnonzero((w.d < 0).any((0, 2))).min()*v.pas+v.o[1]-q[1])*ECHELLE_OBJET; piece(w, nom, role, lambda P, q=q, h=A((0, max(0, SOL-bas), 0)): (P-q)*ECHELLE_OBJET+h); faits.append(nom)      # un bâton trop long glisse dans la main
    return faits

def fait(role, pas=.1):
    if os.environ.get('OBJETS'): return print(role, objets(sculpte(role, 'objet', pas), role), flush=True)      # seulement ce que tiennent les mains
    t = time.time(); vt = sculpte(role, 'tete', pas); c = A((0, 21.9, -.35 if role != 'goule' else -2.4))
    if role == 'goule': c[1] = 21.6
    vb = sculpte(role, 'bras', pas); vc = sculpte(role, 'corps', pas); skin(role, vc, vb, vt); del vb, vc
    vt.d = np.maximum(vt.d, (21.3-np.arange(vt.n[1])*vt.pas-vt.o[1])[None, :, None]*.8).astype(np.float32) if role == 'goule' else vt.d
    if 'peau' in vt.noms:                                  # le cou s'arrête aux épaules, et rien ne dépasse d'un heaume
        peau = vt.m == vt.noms['peau']; vt.d[:, :int((21.5-vt.o[1])/pas)][peau[:, :int((21.5-vt.o[1])/pas)]] = .3
        if role == 'templier': vt.m[peau] = vt.noms['acier']
    P = piece(vt, 'tete', role, lambda P: (P-c)*ECHELLE); o = objets(sculpte(role, 'objet', pas), role); print(role, 'tete', P.min(0).round(1), P.max(0).round(1), o, round(time.time()-t), 's', flush=True)

if __name__ == '__main__':
    dossier = sys.argv[1]; os.makedirs(dossier, exist_ok=True); os.chdir(dossier)
    for r in sys.argv[2:]: fait(r)
