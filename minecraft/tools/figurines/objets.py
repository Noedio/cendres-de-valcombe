"""Les objets de jeu sculptés (place, nuit, hub), avec les outils des statuettes : python3 objets.py <dossier> [objet…].

Mêmes unités que les statuettes : 16 pour un bloc, sol en y = 0, face vers -z. L'échelle dans le monde est donnée par la scène.
Chaque objet a un modèle de près et un modèle « _petit », choisis par le jeu selon la distance (voir integrer.py)."""
import sys, os, json, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from PIL import Image
import corps
from corps import Fig, peindre, fbm, lin
Y = (0, 1, 0)

def planches(v, c, r, mat='bois', sens='x', n=5, jeu=.12, graine=1):
    """Un plancher de planches un peu inégales : centre, demi-tailles, sens des planches."""
    R = np.random.RandomState(graine); i = 2 if sens == 'x' else 0; l = r[i]/n
    for k in range(n):
        p, q = list(c), list(r); p[i] = c[i]-r[i]+l*(2*k+1); q[i] = l-jeu/2; p[1] += R.uniform(-.08, .08); q[2-i] -= R.uniform(0, .25)
        v.box(p, q, mat, .14, tour=(R.uniform(-.6, .6), 0, R.uniform(-.4, .4)))
def clous(v, pts, r=.22, m='noirci'):
    for p in pts: v.ell(p, (r,)*3, m)

def horloge(v):
    """Cadran couché, vu d'en haut et d'en dessous : pierre, émail nuit, chiffres d'or."""
    v.mat('nuit', 'email', '1d2a4d'); c = 8.
    v.revol((0, c-1.1, 0), Y, [(0, 11.2), (.5, 12), (1.7, 12), (2.2, 11.2)], 'pierre', rond=.2)
    for s in (1, -1):
        y = c+s*1.05
        v.revol((0, min(y, y+s*.25), 0), Y, [(0, 10.1), (.25, 10.1)], 'nuit'); v.anneau((0, y+s*.12, 0), Y, 10.2, .34, 'or'); v.anneau((0, y+s*.2, 0), Y, 6.2, .16, 'or')
        for i in range(12):
            a = i*np.pi/6; u, w = np.sin(a), np.cos(a); long = 1.35 if i % 3 == 0 else .9
            v.box((8.2*u, y+s*.28, 8.2*w), (.34 if i % 3 == 0 else .22, .2, long), 'or', .1, tour=(0, np.degrees(a), 0))
        for i in range(8): a = i*np.pi/4+.39; v.tube([(1.6*np.sin(a), y+s*.25, 1.6*np.cos(a)), (5.4*np.sin(a), y+s*.25, 5.4*np.cos(a))], [.42, .05], 'or')
        v.revol((0, min(y, y+s*.9), 0), Y, [(0, 1.5), (.9, 1.5)], 'or', rond=.3)
def aiguille(v):
    """Aiguille forgée, étirée environ cinq fois en longueur dans le jeu : la pointe est donc sculptée ramassée. Vers -z."""
    y = 8.; v.mat('sang', 'email', '8e1a20')
    v.box((0, y, -5.4), (.55, .5, 5.6), 'or', .18); v.box((0, y+.42, -5.2), (.24, .2, 5.0), 'sang', .06); v.box((0, y-.42, -5.2), (.24, .2, 5.0), 'sang', .06)
    v.pose((-2.2, y-.6, -12.4), (2.2, y+.6, -10.2), lambda p: np.maximum(np.maximum(np.abs(p[..., 0])-1.05*np.clip((p[..., 2]+12.3)/1.0, 0, 1.9), np.abs(p[..., 1]-y)-.5)*.7, p[..., 2]+10.4), 'or')
    v.revol((0, y-.8, 0), Y, [(0, 2.0), (1.6, 2.0)], 'or', sz=.35, rond=.25); v.revol((0, y-1., 0), Y, [(0, 1.0), (2., 1.0)], 'sang', sz=.35, rond=.3)
    for z in (-3.2, -6.4, -9.6): v.box((0, y, z), (.95, .7, .1), 'or', .06)
def gibet(v):
    """Estrade de planches, potence à deux montants, corde, et la sellette de l'accusé. Largeur 24, hauteur 32."""
    planches(v, (0, 3.3, -.6), (12, .55, 6.4), 'bois', 'z', 9, graine=3)
    for x in (-10.8, 0, 10.8): v.box((x, 1.5, -.6), (.8, 1.5, 6.0), 'boisnoir', .15)
    v.box((0, 2.2, -6.6), (11.9, .8, .35), 'boisnoir', .1); v.box((0, 1.0, -7.8), (3.6, .9, 1.3), 'bois', .15)
    for x in (-9.6, 9.6):
        v.box((x, 17, 3.6), (1.15, 15, 1.15), 'boisnoir', .22, bruite=.25); v.box((x, 4.5, 3.6), (1.7, .8, 1.7), 'boisnoir', .2)
        s = -np.sign(x); v.tube([(x, 24.5, 3.6), (x+s*5.6, 30.2, 3.6)], .75, 'boisnoir')
        for y in (6.5, 27.8): v.anneau((x, y, 3.6), Y, 1.45, .22, 'noirci')
        clous(v, [(x, y, 2.3) for y in (10, 18, 29.8)])
    v.box((0, 31, 3.6), (12.1, 1.2, 1.25), 'boisnoir', .25, bruite=.25); clous(v, [(x, 31, 2.3) for x in (-10.6, -8.6, 8.6, 10.6)])
    for y in (30, 31, 32): v.anneau((0, y, 3.6), (1, 0, 0), 1.65, .3, 'corde')
    v.corde([(0, 30, 2.1), (0, 26, 2.1), (0, 23.6, 2.1)], .34)
    for k in range(5): v.anneau((0, 23.4-k*.55, 2.1), Y, .5, .3, 'corde')
    t = np.linspace(0, 2*np.pi, 13); v.corde([(1.75*np.sin(a), 18.9+2.2*np.cos(a), 2.1) for a in t], .34)
    # la sellette
    v.box((0, 7.0, -1.6), (2.7, .45, 2.3), 'bois', .2); 
    for x in (-1.9, 1.9):
        for z in (-3.1, -.1): v.tube([(x*1.15, 3.7, z*1.05-.05), (x, 6.8, z)], .38, 'boisnoir')
def beffroi(v):
    """Le portique de la cloche du Conseil ; la cloche elle-même est un objet à part, pour qu'elle se balance."""
    v.revol((0, 0, 0), Y, [(0, 8.6), (1.2, 8.4), (1.3, 7.6), (2.2, 7.4)], 'pierre', rond=.2)
    for x in (-5.6, 5.6):
        v.box((x, 14, 0), (.95, 12.4, .95), 'boisnoir', .2, bruite=.2); v.tube([(x*1.15, 2, 3.6), (x, 9, .4)], .55, 'boisnoir'); v.tube([(x*1.15, 2, -3.6), (x, 9, -.4)], .55, 'boisnoir')
        v.tube([(x, 20, 0), (x*.45, 25.2, 0)], .5, 'boisnoir'); v.anneau((x, 24.6, 0), Y, 1.2, .2, 'noirci')
    v.box((0, 26, 0), (7.4, .95, 1.0), 'boisnoir', .2); v.mat('ardoise', 'pierre', '4a4f5e')
    for s in (1, -1):
        for k in range(4): v.box((0, 27.7+k*1.35, s*(4.4-k*1.35)), (8.2-k*.15, .28, 1.15), 'ardoise', .1, tour=(s*40, 0, 0))
    v.box((0, 32.2, 0), (8.0, .4, .5), 'ardoise', .15)
    v.anneau((0, 25, 0), (1, 0, 0), .7, .2, 'noirci')
def cloche(v):
    """La cloche seule, accrochée par le haut (y = 16) : c'est là qu'elle tourne."""
    v.mat('bronze', 'or_', 'b9863a'); y = 16
    v.anneau((0, y, 0), (0, 0, 1), .9, .3, 'noirci'); v.revol((0, y-9.6, 0), Y, [(0, 5.2), (.7, 4.9), (2.4, 3.7), (5.6, 3.0), (7.4, 2.4), (8.5, .7)], 'bronze', rond=.2)
    v.revol((0, y-9.8, 0), Y, [(0, 4.5), (1.4, 3.7), (4.5, 2.4), (6, 1.4)], 'noir', creux=True)
    for h, r in ((9.0, 5.0), (7.1, 3.75), (3.0, 2.75)): v.anneau((0, y-h, 0), Y, r, .24, 'bronze')
    for i in range(10): a = i*np.pi/5; v.ell((3.45*np.sin(a), y-5.6, 3.45*np.cos(a)), (.35, .6, .35), 'bronze', .1)
    v.tube([(0, y-2.5, 0), (0, y-10.2, 0)], [.25, .3], 'noirci'); v.ell((0, y-10.4, 0), (.95,)*3, 'noirci'); v.corde([(0, y-11, 0), (.2, y-13.5, 0), (0, y-15.6, 0)], .24); v.ell((0, y-15.6, 0), (.5, .7, .5), 'corde')
def _main(v, bois, manche, bord):
    """Une main de bois dressée, paume vers -z, sur un poignet."""
    v.mat('chair', 'bois', bois, .8); v.mat('manche', 'velours', manche); v.crotte = False
    v.revol((0, .4, 0), Y, [(0, 3.5), (1, 3.2), (6.2, 2.5)], 'manche', sz=.8, mod=lambda a, h: .18*np.sin(a*8), rond=.2)
    v.anneau((0, 6.3, 0), Y, 2.55, .42, bord, sz=.8); v.anneau((0, .9, 0), Y, 3.5, .35, bord, sz=.8)
    v.tube([(0, 6, 0), (0, 9.4, 0)], [1.5, 1.75], 'chair'); v.ell((0, 12.2, 0), (3.1, 3.5, 1.25), 'chair', .8); v.ell((0, 12.2, -1.5), (1.9, 2.1, .6), 'chair', .5, creux=True)
    for x, h, w, inc in ((-2.35, 5.6, .72, -.55), (-.85, 7.2, .8, -.12), (.8, 7.6, .8, .12), (2.35, 6.3, .74, .5)):
        v.tube([(x, 14, 0), (x+inc*.6, 14+h*.52, -.12), (x+inc*1.6, 14+h, -.05)], [w*1.1, w, w*.8], 'chair', .35)
        for k in (.36, .68): v.anneau((x+inc*1.4*k, 14+h*k, -.08), (inc*.12, 1, 0), w*.98, .07, 'chair', .1)
    v.tube([(2.4, 10.6, -.2), (4.6, 13, -.5), (5.4, 15.8, -.5)], [1.15, .92, .72], 'chair', .6)
def main_levee(v): _main(v, 'c08d5c', '3a5f97', 'fer')
def main_comptee(v): _main(v, 'e2b25a', '9c2327', 'or')
def trone(v):
    """Le trône du cercle, aux mesures de l'ancien : assise à 10,6, dossier vers +z, hauteur 32."""
    v.mat('coussin', 'velours', '8f1d24'); v.crotte = False
    for x in (-5.6, 5.6):
        for z in (-5.6, 5.6): v.revol((x, 0, z), Y, [(0, 1.5), (.7, 1.7), (1.3, 1.0), (4, 1.25), (6.6, .95), (7.2, 1.4)], 'boisnoir', rond=.15)
        v.box((x, 13.2, -4.9), (.7, 2.6, .7), 'boisnoir', .2); v.tube([(x*1.05, 16, -6.3), (x*1.05, 16.3, -2), (x*1.05, 16, 5)], [1.0, .9, .85], 'bois'); v.ell((x*1.05, 16, -6.4), (1.2, 1.2, .95), 'bois', .3); v.anneau((x*1.05, 16, -7.1), (0, 0, 1), .62, .18, 'or')
        v.revol((x*1.02, 9, 6.1), Y, [(0, 1.2), (18.5, 1.05)], 'boisnoir', rond=.15); v.revol((x*1.02, 27.2, 6.1), Y, [(0, 1.45), (.6, 1.2), (1.1, .7)], 'or'); v.ell((x*1.02, 29.3, 6.1), (1.15, 1.3, 1.15), 'or', .2)
    v.box((0, 8, 0), (7, 1.05, 6.9), 'bois', .25); v.box((0, 8, -6.95), (6.4, .35, .25), 'or', .1)
    v.box((0, 9.9, -.6), (5.9, .95, 5.6), 'coussin', .75)
    for x in (-5.4, 5.4):
        for z in (-5.6, 4.4): v.ell((x, 9.7, z), (.55, .5, .55), 'or')
    v.box((0, 18, 6.3), (5.2, 9.4, .55), 'bois', .15); v.box((0, 18.2, 5.6), (3.9, 7.4, .6), 'coussin', .5)
    for x in (-2, 0, 2):
        for y in (13.5, 17, 20.5, 24): v.ell((x, y, 5.0), (.27, .27, .2), 'or')
    # fronton : arc, blason
    v.tube([(-5.7, 27, 6.1), (-3.4, 29.3, 6.1), (0, 30.6, 6.1), (3.4, 29.3, 6.1), (5.7, 27, 6.1)], [.8, .95, 1.1, .95, .8], 'boisnoir', .2); v.box((0, 28.2, 6.3), (3.6, 1.6, .5), 'bois', .15)
    v.pose((-2, 27, 4.4), (2, 32, 6), lambda p: np.maximum(np.maximum(np.abs(p[..., 0])-1.75*np.clip((p[..., 1]-27)/1.9, .05, 1), p[..., 1]-31.6), np.abs(p[..., 2]-5.2)-.5)*.75, 'or'); v.ell((0, 29.9, 4.75), (.85, 1.0, .35), 'coussin')
def trone_voile(v):
    """Le voile de deuil jeté sur le dossier d'un mort : mêmes repères que le trône."""
    v.mat('deuil', 'tissu', '1c1a22'); v.crotte = False
    def nappe(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]; chute = np.clip((31.5-y)/9, 0, 1); a = np.arctan2(x, 6-z)
        pli = chute*(.75*np.sin(a*9+.7*np.sin(y*.35))+.35*np.sin(a*17+y*.2)); bas = 15.2+1.6*np.sin(x*.9+1)+.9*np.sin(x*2.3)
        haut = 32.2-.035*x*x+.35*np.sin(x*1.3); q = np.stack([np.abs(x)-6.0, y-haut+1.2, np.abs(z-6.0)-1.4], -1)
        d = np.linalg.norm(np.maximum(q, 0), axis=-1)+np.minimum(q.max(-1), 0)-1.1-pli*.55; return np.maximum(np.abs(d)-.26, bas-y)*.7
    v.pose((-9, 12, 2), (9, 34, 10), nappe, 'deuil')
    v.tube([(-6.6, 25, 4.0), (0, 23.6, 3.6), (6.6, 25, 4.0)], .3, 'noir'); v.rose((0, 24, 3.4), 1.5, 'deuil', (0, .2, -1))

# --- objets de nuit, posés sur la table de chevet
def chevet(v):
    v.crotte = False; v.box((0, 12.6, 0), (9.6, .6, 6.2), 'bois', .25); v.box((0, 10.4, 0), (8.6, 1.6, 5.3), 'boisnoir', .15); v.box((0, 10.4, -5.4), (4.4, 1.1, .3), 'bois', .12); v.ell((0, 10.4, -5.9), (.5,)*3, 'or')
    for x in (-7.8, 7.8):
        for z in (-4.4, 4.4): v.revol((x, 0, z), Y, [(0, .7), (1, 1.05), (2, .75), (7, 1.05), (9.2, .95)], 'boisnoir', rond=.1)
        v.tube([(x, 3, -4.4), (x, 3, 4.4)], .5, 'boisnoir')
    v.revol((-6.8, 13.2, 1.8), Y, [(0, 2.1), (.35, 2.2), (.5, 1.0), (1.2, .85)], 'or', rond=.08); v.bougie((-6.8, 14.2, 1.8), 4.6, .8)
def fiole(v):
    v.mat('verre', 'verre', '3f8f5a'); v.mat('potion', 'verre', '6fcf5f'); v.mat('liege', 'bois', 'a8794a')
    v.revol((0, .3, 0), Y, [(0, 3.4), (.6, 4.5), (3, 5.3), (6, 4.6), (8.4, 1.9), (9.4, 1.4), (13, 1.35), (13.6, 1.9), (14.2, 1.8)], 'verre', rond=.2); v.revol((0, 1.2, 0), Y, [(0, 4.72), (2.2, 5.42), (4.2, 5.12)], 'potion', rond=.2)
    v.revol((0, 13.8, 0), Y, [(0, 1.3), (2.4, 1.55)], 'liege', rond=.2); v.anneau((0, 10, 0), Y, 1.5, .28, 'corde'); v.box((0, 5, -5.2), (2.1, 1.5, .22), 'papier', .1); v.ell((0, 5.2, -5.5), (.7, .7, .15), 'noir')
def lanterne(v): v.lanterne((0, 14.9, 0), 3.9)
def longue_vue(v):
    v.box((0, .5, 0), (6, .5, 3), 'boisnoir', .2)
    for x in (-3.5, 3.5): v.box((x, 2.4, 0), (.5, 2, 1.7), 'boisnoir', .2)
    a = np.array([-9.5, 4.6, 0]); d = np.array([1., .12, 0]); d /= np.linalg.norm(d)
    v.revol(a, d, [(0, 1.5), (.8, 1.7), (5.5, 1.5)], 'or', rond=.15); v.revol(a+d*5, d, [(0, 1.95), (6, 1.85)], 'cuir', rond=.15); v.revol(a+d*10.6, d, [(0, 2.4), (7.4, 2.35), (8.4, 2.8), (9, 2.7)], 'cuir', rond=.15)
    for t, r in ((5.2, 2.05), (10.8, 2.5), (17.6, 2.5), (19.2, 2.75)): v.anneau(a+d*t, d, r, .3, 'or')
    v.mat('lentille', 'verre', '8fb6d6'); v.revol(a+d*19.2, d, [(0, 2.3), (.5, 2.2)], 'lentille')
def dague(v):
    v.mat('lame', 'metal', 'b9c0ca'); v.mat('tissu', 'velours', '5a1420'); v.box((0, .5, 0), (11.4, .5, 4.4), 'tissu', .4, bruite=.5); y = 1.7
    v.pose((-11.5, 1, -1.6), (4, 2.6, 1.6), lambda p: (np.abs(p[..., 1]-y)*1.6+np.abs(p[..., 2])-1.35*np.clip((p[..., 0]+11.3)/3.2, 0, 1)*np.where(p[..., 0] > 3.6, 0, 1))*.5, 'lame')
    v.box((3.6, y, 0), (.55, .65, 3.3), 'or', .25); v.ell((3.6, y, 3.4), (.7,)*3, 'or'); v.ell((3.6, y, -3.4), (.7,)*3, 'or'); v.tube([(4, y, 0), (9, y, 0)], [.75, .8], 'cuirnoir', anneaux=(7, .07)); v.ell((9.7, y, 0), (1.05,)*3, 'or'); v.mat('rubis', 'verre', 'b0121f'); v.ell((9.9, y+.75, 0), (.55,)*3, 'rubis')
def encensoir(v):
    v.revol((0, 0, 0), Y, [(0, 2.6), (.6, 2.4), (1.2, 1.0), (2, 1.0), (3, 3.2), (5.4, 4.2), (6.2, 4.2)], 'or', rond=.12); v.revol((0, 6.2, 0), Y, [(0, 4.1), (1.8, 3.4), (3.6, 2.0), (5, .8), (6, .35)], 'or', rond=.12); v.anneau((0, 6.2, 0), Y, 4.25, .3, 'or')
    for i in range(6):
        a = i*np.pi/3; v.ell((3.4*np.sin(a), 8.1, 3.4*np.cos(a)), (.75, 1.0, .75), 'noir', creux=True)
    v.mat('braise', 'lueur', 'ff7a30'); v.revol((0, 6.8, 0), Y, [(0, 2.8), (1.6, 2.4)], 'braise'); v.lum((0, 8, 0), (1, .45, .15), 3.4)
    for i in range(3): a = i*2*np.pi/3+.5; v.chaine([(3.9*np.sin(a), 6.3, 3.9*np.cos(a)), (2.6*np.sin(a), 13, 2.6*np.cos(a)), (.4*np.sin(a), 17, .4*np.cos(a))], .42)
    v.anneau((0, 17.8, 0), (0, 0, 1), .9, .22, 'or')
def lettre(v):
    """Pour les rôles qui reçoivent une information : un pli cacheté et une plume."""
    v.box((-1, .5, 0), (6.4, .35, 4.4), 'papier', .12, tour=(0, 12, 0)); v.tube([(-7, .9, -3.2), (-1, .95, .7), (4.4, .9, -5.4)], .1, 'cuir'); v.mat('sceau', 'cire', 'a3202a'); v.revol((-1, .8, .3), Y, [(0, 1.7), (.45, 1.5)], 'sceau', mod=lambda a, h: .15*np.sin(a*7), rond=.15); v.anneau((-1, 1.25, .3), Y, .95, .13, 'sceau')
    v.mat('encre', 'verre', '20202c'); v.revol((7.6, 0, 1.5), Y, [(0, 2), (2.2, 2.1), (2.9, 1.1), (3.6, 1.2)], 'encre', rond=.2); v.mat('duvet', 'plume', 'e9e4d8'); v.plume((7.6, 3.2, 1.5), (10.6, 13.5, 3.5), 'duvet', 2.6, (1.2, 0, .8))

# --- l'aube
def porte_barree(v):
    """Deux planches clouées en croix et une couronne de deuil, à poser sur une porte."""
    for a, y in ((38, 15.5), (-38, 15.5)): v.box((0, y, .4 if a > 0 else -.5), (10.8, 1.35, .5), 'bois', .15, tour=(0, 0, a), bruite=.35)
    clous(v, [(x*8, 15.5+y*6.3, -.9) for x in (-1, 1) for y in (-1, 1)], .4); v.mat('if', 'feuille', '2f4a2a'); v.mat('ruban', 'soie', '1c1a22'); R = np.random.RandomState(4)
    v.anneau((0, 15.5, -1.8), (0, 0, 1), 4.3, 1.0, 'if')
    for i in range(46): a = i*.41; r = 4.3+R.uniform(-.9, .9); b = a+R.uniform(.3, .8); v.tube([(r*np.sin(a), 15.5+r*np.cos(a), -2.2), ((r+.9)*np.sin(b*.5+a*.5), 15.5+(r+.9)*np.cos(b*.5+a*.5), -3.1-R.rand()*.5)], [.5, .08], 'if')
    for x in (-1, 1): v.ell((x*1.35, 11.4, -3.2), (1.3, .75, .5), 'ruban', .1, tour=(0, 0, x*18)); v.tube([(0, 11.2, -3.2), (x*.8, 9, -3.2), (x*1.4, 6.6, -3)], [.45, .5, .55], 'ruban')
    v.ell((0, 11.3, -3.4), (.6,)*3, 'ruban')
def cercueil(v):
    """Cercueil fermé posé sur deux tréteaux, une rose sur le couvercle. Longueur 24 (vers z)."""
    def forme(lo, hi, m, e=0.):
        def f(p):
            z = p[..., 2]; w = np.interp(z, [-12, -5.5, 12], [3.0, 5.2, 2.7])-e; return np.maximum(np.maximum(np.abs(p[..., 0])-w, np.abs(p[..., 1]-(lo+hi)/2)-(hi-lo)/2), np.abs(z)-12+e)*.85
        v.pose((-6, lo, -12.3), (6, hi, 12.3), f, m)
    for z in (-7, 7): v.box((0, 3.4, z), (4.6, .5, .8), 'boisnoir', .15); [v.tube([(x*1.3, 0, z), (x, 3.2, z)], .5, 'boisnoir') for x in (-3.4, 3.4)]
    forme(4, 8.6, 'boisnoir', .35); forme(8.6, 9.5, 'bois'); forme(9.5, 10.1, 'boisnoir', .8)
    v.box((0, 10.3, -2.6), (.45, .22, 4.6), 'or', .1); v.box((0, 10.3, -4.4), (2.1, .22, .45), 'or', .1)
    for z in (-6, 0, 6): 
        for x in (-1, 1): v.anneau((x*np.interp(z, [-12, -5.5, 12], [3.0, 5.2, 2.7]), 6.2, z), (1, 0, 0), .8, .18, 'or')
    v.mat('petale', 'velours', '9e1b28'); v.tube([(1.2, 10.5, 7), (.4, 10.6, 3.5)], .14, 'herbe'); v.rose((.3, 10.9, 3), 1.2, 'petale', (-.1, .7, -1))

# --- le hub
def table_hub(v):
    """La table de la partie : le village en miniature, une maison par place. Plateau de 24 de large, à 12 de haut."""
    v.revol((0, 0, 0), Y, [(0, 6.4), (.9, 6), (1.6, 3), (4, 1.9), (8.6, 2.3), (10.2, 6)], 'boisnoir', rond=.15); v.revol((0, 10, 0), Y, [(0, 11.6), (.4, 12), (1.5, 12), (1.9, 11.7)], 'bois', rond=.15); v.anneau((0, 11, 0), Y, 12, .3, 'or'); v.mat('gazon', 'terre', '5c6f3c'); v.mousse = False
    v.pose((-11, 11, -11), (11, 14, 11), lambda p: np.maximum(np.hypot(p[..., 0], p[..., 2])-10.9, p[..., 1]-(12.2+.5*fbm(p*[.4, 0, .4], 5)))*.8, 'gazon'); v.revol((0, 12, 0), Y, [(0, 3.9), (.65, 3.9)], 'pierre', rond=.1)
    v.mat('mur', 'pierre', 'cbbd9f'); v.mat('toit', 'pierre', '6b3f35'); v.mat('fenetre', 'lueur', 'ffcf6a')
    for i in range(12):
        a = i*np.pi/6; c = np.array([8.1*np.sin(a), 12.4, 8.1*np.cos(a)]); O = v.L(c, (0, np.degrees(a), 0), 1.); h = 1.5+.35*(i*7 % 3)
        O.box((0, h/2, 0), (1.05, h/2+.2, 1.05), 'mur', .06); [O.box((s*.62, h+.72, 0), (.95, .13, 1.4), 'toit', .05, tour=(0, 0, -s*47)) for s in (1, -1)]; O.box((0, h+.35, 0), (.5, .5, 1.0), 'mur', .05)
        O.box((0, h*.52, -1.08), (.3, .35, .08), 'fenetre', .03)
    v.revol((0, 12.6, 0), Y, [(0, 1.1), (2.6, .95), (2.9, 1.3), (4.9, .1)], 'toit'); v.revol((0, 12.6, 0), Y, [(0, 1.12), (2.7, .97)], 'mur')
    R = np.random.RandomState(2); v.mat('sapin', 'feuille', '33502f')
    for i in range(14): a = R.rand()*6.28; r = R.choice([5.4, 10.1]); v.revol((r*np.sin(a), 12.4, r*np.cos(a)), Y, [(0, .7), (1.9, .05)], 'sapin')
# nom : (sculpture, triangles et texture de près, de loin)
P, L = 3000, 900
OBJETS = {f.__name__: (f, t) for f, t in ((horloge, (4500, 1000)), (aiguille, (1200, 400)), (gibet, (5000, 1400)), (beffroi, (3500, 900)), (cloche, (3000, 800)), (main_levee, (2200, 500)), (main_comptee, (2200, 500)), (trone, (5000, 900)), (trone_voile, (1800, 400)),
          (chevet, (3000, 600)), (fiole, (2200, 500)), (lanterne, (2600, 500)), (longue_vue, (2400, 500)), (dague, (2000, 400)), (encensoir, (3600, 600)), (lettre, (2400, 500)), (porte_barree, (3600, 900)), (cercueil, (3000, 800)), (table_hub, (7000, 1800)))}
def fait(nom, sortie, pas):
    t = time.time(); f, (pres, loin) = OBJETS[nom]; v = Fig(pas); v.cou = None; f(v)
    for n, tri, cote in ((nom, pres, 768), (nom+'_petit', loin, 256)):
        P_, I, UV, im = v.finit(tri, cote, peindre); Image.fromarray(im).save(f'{sortie}/{n}.png')
        json.dump({'p': P_.round(2).ravel().tolist(), 'u': UV.round(4).ravel().tolist(), 'i': I.ravel().tolist()}, open(f'{sortie}/{n}.json', 'w'), separators=(',', ':'))
        if n == nom: lo, hi = P_.min(0).round(1), P_.max(0).round(1)
    print(nom, lo, hi, round(time.time()-t), 's', flush=True)
if __name__ == '__main__':
    for n in sys.argv[2:] or OBJETS: fait(n, sys.argv[1], float(os.environ.get('PAS', .1)))
