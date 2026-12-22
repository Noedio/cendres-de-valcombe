"""Une fonction par rôle. +x est à gauche de l'image quand on regarde la figurine de face."""
from corps import *

def aubergiste(v):
    v.socle('bleu', 'bois'); v.mat('chemise', 'tissu', 'e4dcc6'); v.mat('tablier', 'tissu', 'c9b48c'); v.mat('gilet', 'tissu', '7c3b2a'); v.mat('bas', 'tissu', '4d4538'); v.mat('poil', 'cheveux', '8a4a22'); v.mat('biere', 'verre', 'c98a22'); v.mat('mousse', 'cire', 'fbf4e0'); v.rase = .4
    v.jambes(botte='cuir', ecart=1.8, haut=6.6); v.tronc('chemise', ventre=1.15, carrure=1.12)
    v.habille('gilet', .28, lambda p: np.maximum(.9+.06*(p[..., 1]-12)-np.abs(p[..., 0]), 12.2-p[..., 1]), (-4.4, 12, -5), (4.4, 21, 4)); v.habille('tablier', .42, lambda p: np.maximum.reduce([np.abs(p[..., 0])-1.9+.05*(p[..., 1]-14), p[..., 2]+.5, 13.5-p[..., 1], p[..., 1]-18.9]), (-3, 13, -6), (3, 19, 0))
    v.jupe('tablier', bas=6.2, haut=14.6, rb=4.7, rh=3.65, plis=7, amp=.25, sz=.98, ouvert=None, z=-.35); v.ceinture('cuir', 14.3, 3.55, None, .25, .99)
    g = v.bras(1, (5.4, 16.4, -.6), (5.9, 18.6, -4.2), 'chemise', 1.15, retrousse=True); c = v.tient((5.9, 18.6, -4.2), g, (0, 1, 0))
    O = v.L(c+[0, 0, -1.0]); O.revol((0, -1.35, 0), (0, 1, 0), [(0, 1.12), (.25, 1.0), (2.5, 1.0)], 'bois', mod=lambda a, h: .05*np.sin(a*12), rond=.1); O.revol((0, -1.35, 0), (0, 1, 0), [(.35, 1.1), (.7, 1.1)], 'fer', rond=.06); O.revol((0, -1.35, 0), (0, 1, 0), [(1.8, 1.1), (2.15, 1.1)], 'fer', rond=.06); O.anneau((0, 0, .95), (1, 0, 0), .82, .2, 'bois')
    for a, r in ((0, .62), (1.3, .5), (2.6, .55), (3.9, .5), (5.1, .55)): O.ell((.5*np.cos(a), 1.35+.1*np.sin(a*3), .5*np.sin(a)), (r, r*.75, r), 'mousse', .15)
    O.tube([(-.75, 1.1, -.65), (-.85, .5, -.75), (-.82, .1, -.72)], [.2, .17, .12], 'mousse', .1)
    d = v.bras(-1, (-6.0, 15.8, .6), (-3.9, 13.9, -2.9), 'chemise', 1.15, retrousse=True); v.main((-3.9, 13.9, -2.9), d, (.3, -.2, 1), .75)
    v.tube([(-3.2, 13.7, -3.4), (-3.4, 11.5, -4.0), (-3.2, 9.6, -4.1)], [.35, .6, .5], 'blanc', .1)
    v.tete(e=1.16, gros=.75, age=.4, bouche='sourire', nez=1.35, sourcil='poil'); v.moustache('poil', 1.35); v.cheveux('poil', 'tonsure')
    B = v.L((-5.0, 3.1, 4.2)); B.revol((0, 0, 0), (0, 1, 0), [(0, 1.9), (1.4, 2.35), (2.8, 2.5), (4.2, 2.35), (5.6, 1.9)], 'bois', mod=lambda a, h: -.10*np.exp(-(((a*14/6.283) % 1-.5)/.08)**2), rond=.12); B.revol((0, 5.2, 0), (0, 1, 0), [(0, 1.7), (.45, 1.7)], 'noir', creux=True)
    for h, r in ((.5, 2.12), (1.6, 2.46), (3.9, 2.46), (5.0, 2.14)): B.revol((0, h, 0), (0, 1, 0), [(0, r), (.34, r)], 'fer', rond=.05)

def templier(v):
    v.socle('bleu', 'dalles'); v.mat('tabard', 'tissu', 'ece7dc'); v.mat('croix', 'tissu', 'b0202a'); v.mat('maille', 'metal', '767c86'); v.mat('bas', 'metal', '767c86')
    v.jambes('maille', 'acier', 1.7, haut=8.2); v.tronc('tabard', carrure=1.18)
    for c in (1, -1): v.ell((1.8*c, 8.5, -.7), (1.1, .95, .85), 'acier', .1); v.ell((3.8*c, 20.2, 0), (1.55, 1.05, 1.5), 'acier', .1, tour=(0, 0, -18*c)); v.anneau((4.1*c, 19.5, 0), (.5*c, 1, 0), 1.35, .16, 'acier', .05)
    v.jupe('tabard', bas=5.6, haut=14.6, rb=4.2, rh=2.75, plis=8, amp=.3, sz=.84, courbe=1.0); v.pose((-2, 5, -6), (2, 13, -1), lambda p: np.maximum.reduce([np.abs(p[..., 0])-.55*np.clip((12.4-p[..., 1])/6, 0, 1), p[..., 1]-12.4, p[..., 2]+1.2]), None, creux=True)
    v.ceinture('cuir', 14.4, 2.75, 'or', .36, .8)
    v.motif('tabard', lambda p, n: (((np.abs(p[:, 0]) < .55+.35*np.clip(np.abs(p[:, 1]-17.6)-1.6, 0, 1)) & (np.abs(p[:, 1]-17.6) < 2.6)) | ((np.abs(p[:, 1]-17.9) < .55+.35*np.clip(np.abs(p[:, 0])-1.3, 0, 1)) & (np.abs(p[:, 0]) < 2.1))) & (p[:, 2] < -.6), (.62, .07, .10))
    # épée tenue pointe en bas
    g = v.bras(1, (5.9, 15.6, .2), (4.9, 15.4, -4.4), 'maille', 1.1); c = v.tient((4.9, 15.4, -4.4), g, (0, 1, 0), 'acier', e=1.15)
    S = v.L(c); S.tube([(0, -1.2, 0), (0, 1.5, 0)], .26, 'cuirnoir', anneaux=(6, .04)); S.ell((0, 1.95, 0), (.5, .5, .35), 'or'); S.tube([(-2.0, -1.35, 0), (0, -1.25, 0), (2.0, -1.35, 0)], [.32, .26, .32], 'or'); S.box((0, -6.4, 0), (.62, 5.2, .15), 'acier', .1); S.box((0, -5.6, 0), (.14, 4.0, .3), 'fer', .1)
    # écu
    d = v.bras(-1, (-5.7, 16.2, -.4), (-4.2, 14.9, -4.0), 'maille', 1.1); v.main((-4.2, 14.9, -4.0), d, (0, 0, 1), .9, 'acier')
    O = v.L((-4.9, 14.0, -5.75), (0, 14, 0)); 
    def ecu(g):
        def f(p):
            q = (p-O.c)@O.M; x, y, z = np.abs(q[..., 0]), q[..., 1], q[..., 2]-.06*q[..., 0]**2; b = 3.0*np.sqrt(np.clip(1-(np.clip(.6-y, 0, 9)/5.0)**2, 0, 1)); return np.maximum.reduce([(x-b-g)*.75, y-3.6-g, -4.4-g-y, np.abs(z)-(.16 if g else .24)])
        return f
    v.pose((-9, 8.5, -8), (-1, 18.5, -4), ecu(.25), 'or'); v.pose((-9, 8.5, -8), (-1, 18.5, -4), ecu(0), 'tabard')
    v.motif('tabard', lambda p, n: ((np.abs(((p-O.c)@O.M)[:, 0]) < .5) | (np.abs(((p-O.c)@O.M)[:, 1]-1.0) < .5))*(p[:, 2] < -4.9)*(p[:, 0] < -.9)*1., (.62, .07, .10))
    # heaume
    T = v.tete(visage=False, e=1.15); T.revol((0, -2.9, 0), (0, 1, 0), [(0, 1.75), (1.2, 2.08), (4.2, 2.12), (5.1, 1.95), (5.45, 1.2)], 'acier', sz=1.08, rond=.15); T.box((0, .55, -2.2), (1.7, .17, .8), 'noir', .05, creux=True); T.box((0, .1, -2.3), (.17, 2.6, .17), 'or', .06); T.box((0, .55, -2.22), (.17, .5, .25), 'or', .06); T.box((0, .95, -2.0), (1.85, .14, .35), 'or', .06)
    for x in (.7, 1.15):
        for y in (-.6, -1.05, -1.5): [T.ell((x*c, y, -2.05), (.11, .11, .5), 'noir', 0, True) for c in (1, -1)]
    T.anneau((0, 2.2, 0), (0, 1, 0), 2.0, .12, 'or', .03, sz=1.08); v.col('maille', 1.7, 21.0, .6)
    v.mat('cape', 'tissu', 'e6e0d2'); v.cape('cape', 'croix', bas=4.0, ouv=1.35, rb=6.0, plis=7)

def sorciere(v):
    v.socle('rouge'); v.mat('robe', 'tissu', '3b2a4a'); v.mat('chale', 'laine', '55702f'); v.mat('peau', 'peau', '9aa566'); v.mat('levre', 'peau', '6d6a3c'); v.mat('poil', 'cheveux', 'b9b4a8'); v.mat('chapeau', 'tissu', '2a2130'); v.mat('ruban', 'soie', '7a3fa0'); v.mat('serpent', 'cuir', '3f8a3a'); v.mat('potion', 'lueur', '7dfc4a'); v.iris = (.75, .62, .08); v.teint = .35
    v.jupe('robe', rb=5.6, rh=2.5, plis=10, amp=.5); v.tronc('robe', buste=.75, carrure=.92); v.ceinture('corde', 14.5, 2.45, None, .3)
    v.mantelet('chale', bas=17.0, rb=4.4, dents=15)
    g = v.bras(1, (5.6, 17.2, -.6), (6.6, 20.3, -4.0), 'robe', .95, 1.5); v.main((6.6, 20.3, -4.0), g+A([0, .2, 0]), (0, 0, -1), .45, ecarte=.5)
    q = [(3.6, 21.0, -1.6), (4.8, 19.9, -2.3), (5.9, 18.7, -1.6), (6.5, 17.6, -2.6), (5.6, 18.6, -3.8), (5.3, 20.0, -3.2), (6.8, 20.6, -2.6), (7.7, 19.9, -4.0), (7.6, 20.4, -5.6), (8.2, 21.6, -6.4)]; v.tube(q, [.1, .25, .36, .42, .44, .44, .42, .38, .33, .3], 'serpent', .05, n=50, anneaux=(34, .02)); v.ell((8.25, 21.9, -6.8), (.48, .34, .62), 'serpent', .15); v.tube([(8.25, 21.8, -7.3), (8.3, 21.75, -7.9)], [.05, .03], 'rouge')
    for x in (.3, -.3): v.ell((8.25+x, 22.1, -7.05), (.1,)*3, 'flamme')
    d = v.bras(-1, (-5.4, 16.0, -.5), (-4.6, 13.6, -3.6), 'robe', .95, 1.5); v.main((-4.6, 13.6, -3.6), d+A([0, -.2, 0]), (0, -1, 0), .35, ecarte=.7)
    T = v.tete(tour=(-4, 0, 0), age=1., nez=1.9, menton=1.35, bouche='sourire', fronce=1., fem=False); T.ell((.35, -.45, -2.62), (.13,)*3, 'levre', .05); T.ell((-.75, -1.55, -1.55), (.12,)*3, 'levre', .05)
    v.cheveux('poil', 'long', sous=1.2); v.chapeau('chapeau', bord=4.2, haut=5.8, r=2.0, ruban='ruban', pointe=True, casse=1.7, tour=(6, 0, 0))
    C = v.L((-4.9, 3.2, -4.1)); C.revol((0, .55, 0), (0, 1, 0), [(0, .9), (.6, 1.75), (1.5, 2.05), (2.3, 1.85), (2.7, 1.6), (3.0, 1.85)], 'noirci', rond=.12); C.revol((0, 2.9, 0), (0, 1, 0), [(0, 1.45), (.9, 1.5)], 'potion', creux=True)
    for a in (0.5, 2.6, 4.7): C.tube([(1.2*np.cos(a), .9, 1.2*np.sin(a)), (1.5*np.cos(a), .1, 1.5*np.sin(a))], [.28, .2], 'noirci')
    for x, z, r in ((.4, .3, .5), (-.6, -.2, .4), (.1, -.8, .33), (-.3, .7, .3), (.9, -.4, .25)): C.ell((x, 3.0, z), (r, r*.8, r), 'potion')
    v.lum((-4.9, 7.2, -4.1), (.35, 1, .2), 3.2)
    for a in range(9): v.tube([(-4.9+2.2*np.cos(a*.7), 3.3, -4.1+2.2*np.sin(a*.7)), (-4.9+.7*np.cos(a*.7), 3.6, -4.1+.7*np.sin(a*.7))], .28, 'boisnoir')

def commere(v):
    v.socle('bleu', 'dalles'); v.mat('robe', 'tissu', '8c4a3a'); v.mat('corsage', 'tissu', '4c6a7c'); v.mat('tablier', 'tissu', 'e6dfcc'); v.mat('chale', 'laine', 'b98a3a'); v.mat('fichu', 'tissu', 'd9cdb4'); v.mat('poil', 'cheveux', '6d4a30'); v.mat('osier', 'bois', 'a77d47'); v.mat('pomme', 'cire', 'b8322a')
    v.jupe('robe', rb=5.7, rh=2.8, plis=11, amp=.45, sz=.92); v.jupe('tablier', bas=5.6, haut=14.7, rb=5.35, rh=2.9, plis=7, amp=.34, sz=.98, ouvert=1.05, ep=.35, z=-.25); v.tronc('corsage', ventre=.45, buste=1.05); v.ceinture('tablier', 14.6, 2.85, None, .3, .9)
    v.mantelet('chale', bas=17.6, rb=4.5, dents=21); v.tube([(.3, 18.6, -3.2), (.5, 16.9, -3.7), (.3, 15.6, -3.6)], [.5, .55, .25], 'chale', .2); v.tube([(-.3, 18.6, -3.2), (-.7, 17.0, -3.7), (-.9, 16.0, -3.6)], [.5, .5, .25], 'chale', .2)
    g = v.bras(1, (5.2, 17.0, -1.6), (2.85, 20.9, -4.0), 'corsage', 1.0, mpoignet='tablier'); v.main((2.85, 20.9, -4.0), (-.12, 1, -.12), (-1, -.1, .45), .16)
    d = v.bras(-1, (-5.0, 15.8, 0), (-5.0, 15.0, -3.6), 'corsage', 1.0, mpoignet='tablier'); v.tient((-5.0, 15.0, -3.6), d, (1, 0, 0))
    P = v.L((-5.0, 10.7, -4.4)); P.anneau((0, 1.6, 0), (0, 0, 1), 2.25, .22, 'osier', torsade=16, sz=1); P.revol((0, 0, 0), (0, 1, 0), [(0, 1.5), (1.9, 2.15)], 'osier', mod=lambda a, h: .09*np.sin(a*14)*np.sign(np.sin(h*9)), rond=.1); P.revol((0, 1.3, 0), (0, 1, 0), [(0, 1.75), (.9, 1.9)], 'noir', creux=True); P.anneau((0, 1.9, 0), (0, 1, 0), 2.1, .22, 'osier', torsade=20)
    for x, z in ((.7, .5), (-.8, .4), (0, -.8), (.1, .1), (1.0, -.6), (-1.0, -.6)): P.ell((x, 1.95+.3*(abs(x)+abs(z) < .3), z), (.68, .62, .68), 'pomme'); P.tube([(x, 2.45, z), (x+.1, 2.9, z)], .05, 'bois')
    v.tete(tour=(0, 14, -5), age=.55, gros=.4, bouche='ouverte', fem=True, fronce=-.5, nez=1.15, regard=(.35, 0)); v.cheveux('poil', 'chignon'); v.capuche('fichu', 'fichu', (1.62, 1.95), .1, .98); v.tube([v.T.P(.5, -2.5, -1.2), v.T.P(.2, -2.75, -1.5), v.T.P(-.5, -2.5, -1.2)], [.3, .4, .3], 'fichu', .1)

def astrologue(v):
    v.socle('bleu', 'dalles'); v.mat('robe', 'velours', '27356f'); v.mat('doublure', 'soie', '8a6cc0'); v.mat('poil', 'cheveux', 'dcd8d0'); v.iris = (.12, .3, .55)
    et = lambda p, n: etoiles(p); v.motif('robe', et, (.98, .82, .42))
    v.jupe('robe', rb=5.3, rh=2.6, plis=9, amp=.45); v.tronc('robe', carrure=.95); v.ceinture('or', 14.5, 2.5, None, .3); v.cape('robe', 'doublure', ouv=1.25, rb=6.4)
    v.mantelet('robe', bas=18.4, rb=4.3, bord='or')
    g = v.bras(1, (5.5, 16.8, -.6), (5.9, 18.6, -4.4), 'robe', 1.0, 1.55); v.main((5.9, 18.6, -4.4), (0, .15, -1), (0, 1, .1), .32, ecarte=.4)
    S = v.L((5.9, 22.6, -5.7)); S.ell((0, 0, 0), (.85,)*3, 'flamme'); v.lum((5.9, 22.6, -5.7), (1, .72, .3), 3.0)
    for ax, r in (((0, 1, .25), 2.3), ((1, .3, .2), 2.15), ((.2, .3, 1), 2.45)): S.anneau((0, 0, 0), ax, r, .15, 'or')
    S.tube([(0, -3.0, 0), (0, -2.2, 0)], [.35, .2], 'or'); S.ell((1.95, .9, .7), (.36,)*3, 'email'); S.ell((-1.2, -1.75, -.6), (.3,)*3, 'acier')
    d = v.bras(-1, (-5.3, 15.8, -.3), (-4.9, 15.2, -4.0), 'robe', 1.0, 1.55); c = v.tient((-4.9, 15.2, -4.0), d, (0, 1, 0))
    v.tube([c-[0, 11.8, 0], c+[0, 7.5, 0]], [.26, .26], 'bois'); E = v.L(c+[0, 8.9, 0])
    def etoile(p):
        q = p-E.c; an = np.arctan2(q[..., 0], q[..., 1]); r = np.hypot(q[..., 0], q[..., 1]); k = np.abs((an/(2*np.pi/5)+.5) % 1-.5)*2; R = 1.65*(1-.6*k)+.1; return np.maximum((r-R)*.6, np.abs(q[..., 2])-.42*(1-r/2.1))
    v.pose(E.c-2, E.c+2, etoile, 'or')
    v.tete(age=.9, nez=1.2, bouche='calme'); v.cheveux('poil', 'mi', sous=1.2); v.barbe('poil', 4.2); v.chapeau('robe', bord=2.5, haut=6.2, r=1.98, ruban='or', pointe=True, casse=.5, tour=(7, 0, 0))
    v.livre((-4.6, 3.75, -4.6), repere((.6, 0, 1), (0, 1, 0)), 1.5, 1.9, m='cuir'); v.livre((-4.5, 4.4, -4.7), repere((.2, 0, 1), (0, 1, 0)), 1.3, 1.7, m='email')
def etoiles(p):
    t = np.zeros(len(p)); an = np.arctan2(p[:, 0], p[:, 2]); u, w = an*3.4, p[:, 1]/2.0; i, j = np.floor(u), np.floor(w); R = lambda k: (np.sin(i*127.1+j*311.7+k*74.7)*43758.5) % 1
    x, y = (u-i-.3-.4*R(1))*1.35, (w-j-.3-.4*R(2))*2.0; r = np.hypot(x, y); a = np.arctan2(x, y); k = np.abs((a/(2*np.pi/5)+.5) % 1-.5)*2; return ((r < (.34+.2*R(3))*(1-.62*k)) & (R(4) > .25))*.95

def veilleuse(v):
    v.socle('bleu', 'bois'); v.mat('robe', 'tissu', 'dfe3ea'); v.mat('cape', 'laine', '3a5a86'); v.mat('doublure', 'soie', '9fb4d6'); v.mat('poil', 'cheveux', '7a4a26'); v.mat('laiton', 'or_', 'c99a45'); v.iris = (.2, .38, .3)
    v.jupe('robe', rb=5.0, rh=2.2, plis=10, amp=.42); v.tronc('robe', buste=.85, carrure=.86, taille=.92); v.ceinture('doublure', 14.7, 2.1, None, .28); v.cape('cape', 'doublure', ouv=1.45, rb=6.0); v.mantelet('cape', bas=18.7, rb=4.1); v.ell((0, 20.6, -2.6), (.5, .5, .3), 'or')
    g = v.bras(1, (4.6, 16.0, -1.2), (2.3, 17.0, -5.0), 'robe', .9, 1.25); c = v.tient((2.3, 17.0, -5.0), g, (0, 1, 0))
    O = v.L(c+[-.2, .9, -.3]); O.tube([(0, -1.9, 0), (0, .1, 0)], .26, 'laiton'); O.revol((0, 0, 0), (0, 1, 0), [(0, .5), (.15, 1.35), (.4, 1.5)], 'laiton', rond=.06); O.revol((0, .3, 0), (0, 1, 0), [(0, 1.15), (.3, 1.3)], 'laiton', creux=True); O.revol((0, .2, 0), (0, 1, 0), [(0, .6), (.6, .58)], 'laiton'); v.bougie(O.P(0, .6, 0), 2.0, .43)
    d = v.bras(-1, (-4.7, 16.4, -1.4), (-1.6, 18.2, -4.6), 'robe', .9, 1.25); v.main((-1.6, 18.2, -4.6), (.55, .75, -.65), (.75, -.1, .35), .22)
    v.tete(fem=True, tour=(8, 0, 0), bouche='calme', regard=(.12, -.25)); v.cheveux('poil', 'court'); v.capuche('cape', 'doublure', (1.7, 2.1), .5, 1.03)
    for x, z, h in ((-5.3, -3.6, 1.6), (-6.3, -2.2, .9), (-4.3, -5.0, .7)): v.bougie((x, 3.1, z), h, .5)

def greffier(v):
    v.socle('bleu', 'bois'); v.mat('robe', 'tissu', '2c2a33'); v.mat('col', 'tissu', 'eeeae0'); v.mat('poil', 'cheveux', '9a9590'); v.mat('verre', 'verre', 'b9d3df'); v.mat('livre', 'cuir', '7a2b25'); v.mat('plume', 'plume', 'efece4'); v.iris = (.25, .3, .35)
    v.jupe('robe', rb=5.1, rh=2.45, plis=10, amp=.42); v.tronc('robe', carrure=.88); v.ceinture('cuir', 14.5, 2.35, 'or', .28); v.mantelet('col', bas=19.2, rb=3.5, haut=21.9, amp=.1); v.col('col', 1.6, 21.5, .4)
    g = v.bras(-1, (-5.0, 15.7, -.4), (-3.0, 15.3, -4.2), 'robe', .95, mpoignet='col'); v.main((-3.0, 15.3, -4.2), (.55, .1, -.8), (0, 1, .1), .25)
    v.livre((-1.5, 17.1, -6.1), repere((0, .72, -.7), (0, -.7, -.72)) @ np.diag([1, 1, 1]), 1.5, 1.8, True, 'livre')
    d = v.bras(1, (5.1, 16.0, -.6), (4.0, 17.9, -4.4), 'robe', .95, mpoignet='col'); c = v.tient((4.0, 17.9, -4.4), d, (.35, .9, .1)); v.plume(c+[-.75, -1.7, -.2], c+[1.7, 4.6, .6], 'plume', 1.3, (.35, 0, .3))
    v.tete(tour=(12, 0, 0), age=.8, nez=1.3, regard=(0, -.35), fronce=.5); v.cheveux('poil', 'tonsure'); v.barbe('poil', .5, moustache=True)
    for x in (1, -1): v.T.anneau((.72*x, .05, -2.22), (0, .12, 1), .55, .085, 'or'); v.T.tube([(1.25*x, .12, -2.15), (1.85*x, .15, -.6), (1.95*x, .1, .2)], .06, 'or')
    v.T.tube([(-.2, .12, -2.32), (.2, .12, -2.32)], .08, 'or')
    for i, (a, m) in enumerate(((20, 'livre'), (-12, 'email'), (35, 'cuir'), (5, 'livre'))): v.livre((-5.2+.1*i, 3.6+.75*i, 3.6), repere((np.sin(np.radians(a)), 0, np.cos(np.radians(a))), (0, 1, 0)), 1.6, 2.0, m=m, ep=.36)
    v.revol((5.6, 3.1, -3.4), (0, 1, 0), [(0, .9), (.8, 1.0), (1.3, .5), (1.6, .6)], 'noirci', rond=.1); v.plume((5.6, 4.4, -3.4), (6.6, 8.6, -2.7), 'plume', .9)
    v.rouleau((3.2, 3.55, -6.2), (6.6, 3.55, -5.2), .4)

def inquisiteur(v):
    v.socle('bleu', 'dalles'); v.mat('manteau', 'cuir', '2b2730'); v.mat('robe', 'tissu', '6d1a20'); v.mat('chapeau', 'tissu', '242028'); v.mat('poil', 'cheveux', '4a4442'); v.iris = (.35, .45, .5); v.rase = .2
    v.jambes('robe', 'cuirnoir', 1.6); v.jupe('robe', rb=4.4, rh=2.4, bas=6.5, plis=9, amp=.3);
    v.tronc('robe', carrure=1.02); v.habille('manteau', .3, lambda p: np.where(p[..., 2] > 0, -1, .75-np.abs(p[..., 0])), (-4.6, 12, -4), (4.6, 21.3, 4)); v.ceinture('cuirnoir', 14.5, 2.6, 'acier', .36)
    v.cape('manteau', 'robe', ouv=.72, rb=5.8, amp=.45, plis=8); v.mantelet('manteau', bas=18.0, rb=4.5, amp=.12); v.col('manteau', 1.75, 21.6, .55)
    v.revol((0, 18.3, -3.55), (0, .15, -1), [(-.3, 1.0), (.1, .95)], 'or', rond=.06); O = v.L((0, 18.35, -3.7), (-6, 0, 0)); O.ell((0, 0, 0), (.78, .42, .25), 'blanc'); O.ell((0, 0, -.15), (.36, .36, .2), 'email'); O.ell((0, 0, -.32), (.16, .16, .1), 'noir')
    g = v.bras(1, (5.5, 16.7, -.6), (5.6, 18.4, -4.6), 'manteau', 1.05, 1.3); c = v.tient((5.6, 18.4, -4.6), g, (1, 0, 0)); v.lanterne(c+[0, -.45, 0], 1.12)
    d = v.bras(-1, (-5.4, 15.8, -.3), (-4.7, 14.6, -4.0), 'manteau', 1.05, 1.3); c = v.tient((-4.7, 14.6, -4.0), d, (0, 1, 0)); v.tube([c-[0, 11.2, 0], c+[0, 1.2, 0]], .27, 'boisnoir'); v.ell(c+[0, 1.6, 0], (.6, .6, .6), 'acier'); v.anneau(c+[0, .8, 0], (0, 1, 0), .3, .14, 'or')
    v.tete(age=.6, fronce=1.2, nez=1.25, bouche='triste', menton=1.15); v.cheveux('poil', 'court', sous=1.2); v.barbe('poil', .75, large=.62); C = v.chapeau('chapeau', bord=4.3, haut=2.9, r=1.98, ruban='robe', tour=(5, 0, 0), releve=.12); C.box((0, .42, -2.05), (.5, .42, .12), 'or', .06); C.box((0, .42, -2.15), (.28, .2, .12), 'robe', .04)

def embaumeur(v):
    import goule
    v.socle('bleu', 'dalles'); v.mat('robe', 'cuir', '4a3a30'); v.mat('masque', 'cuir', 'b99a6c'); v.mat('chapeau', 'tissu', '26232a'); v.mat('dent', 'os', 'e6dcbc'); v.mat('verre', 'verre', '7a1f1f'); v.mat('tablier', 'cuir', '8a6a48')
    v.jupe('robe', rb=5.2, rh=2.5, plis=9, amp=.42); v.tronc('robe', carrure=1.0); v.habille('tablier', .32, lambda p: np.maximum(np.abs(p[..., 0])-1.7-.10*np.clip(15-p[..., 1], 0, 9), p[..., 2]), (-4, 5.5, -7), (4, 19.4, 0)); v.ceinture('cuirnoir', 14.5, 2.75, 'acier', .3); v.mantelet('robe', bas=18.3, rb=4.3, haut=22.4)
    T = v.tete(visage=False, e=1.17); T.ell((0, .1, 0), (2.0, 2.45, 2.15), 'masque'); T.tube([(0, .1, -1.4), (0, -.25, -3.0), (0, -1.0, -4.6), (0, -1.9, -5.9)], [1.2, .85, .48, .08], 'masque', .5); T.tube([(0, .75, -2.1), (0, .2, -3.3), (0, -.55, -4.7)], .07, 'cuirnoir')
    for x in (1, -1):
        T.anneau((1.05*x, .55, -2.12), (.42*x, .1, -1), .58, .15, 'or', .03); T.ell((1.03*x, .55, -2.03), (.5, .5, .25), 'verre', tour=(0, -22*x, 0)); T.tube([(1.35*x, .5, -1.6), (2.05*x, .6, 0), (1.6*x, .6, 1.6)], .14, 'cuirnoir'); T.tube([(.75*x, -.9, -2.0), (1.6*x, -1.2, -.6), (1.7*x, -1.1, .8)], .12, 'cuirnoir')
        for i in range(4): T.ell(((.95-.17*i)*x, -.45-.2*i, -2.3-.62*i), (.09,)*3, 'or')
    v.chapeau('chapeau', bord=3.8, haut=2.6, r=2.1, ruban='robe', y=1.45)
    g = v.bras(1, (5.4, 16.5, -.4), (5.4, 15.9, -4.2), 'robe', 1.05, 1.3, avant='cuirnoir'); c = v.tient((5.4, 15.9, -4.2), g, (0, 1, 0), 'cuirnoir'); v.tube([c-[0, 10.2, 0], c+[0, 5.4, 0]], .28, 'bois'); v.tube([c+[-.9, 5.5, 0], c+[.9, 5.5, 0]], .28, 'bois'); v.box(c+[0, -11.0, 0], (1.15, 1.6, .16), 'fer', .12); v.revol(c+[0, -9.8, 0], (0, 1, 0), [(0, .5), (1.4, .36)], 'fer')
    d = v.bras(-1, (-5.2, 16.0, -.6), (-3.7, 16.4, -4.6), 'robe', 1.05, 1.3, avant='cuirnoir'); v.main((-3.7, 16.4, -4.6), (.1, .1, -1), (0, 1, 0), .35, 'cuirnoir', ecarte=.4); goule.crane(v, A([-3.6, 18.55, -5.8]), .62, (0, -12, 0), petit=True)
    O = v.L((-3.6, 9.6, 5.3), (-8, 14, 5))      # cercueil dressé derrière
    def biere(p, g=0):
        q = (p-O.c)@O.M; y = q[..., 1]; l = np.where(y > 3, 2.3-(y-3)*.27, 2.3-(3-y)*.105)-g; return np.maximum.reduce([(np.abs(q[..., 0])-l)*.95, np.abs(y)-6.6+g, np.abs(q[..., 2])-1.0])
    v.pose((-8, 2.6, 3), (1, 17, 8), biere, 'boisnoir'); v.pose((-8, 2.6, 3), (1, 17, 8), lambda p: np.maximum(biere(p, .4), np.abs(((p-O.c)@O.M)[..., 2]+.2)-1.0), 'bois'); O.box((0, 3.0, -1.2), (.2, 1.9, .15), 'or', .06); O.box((0, 3.6, -1.2), (1.05, .2, .15), 'or', .06)

def chapelain(v):
    v.socle('bleu', 'dalles'); v.mat('bure', 'laine', '6e4c33'); v.mat('poil', 'cheveux', '5b4330'); v.mat('livre', 'cuir', '3b2a55'); v.mat('rubis', 'verre', 'c01830'); v.rase = .35
    v.jupe('bure', rb=5.3, rh=2.75, plis=10, amp=.45); v.tronc('bure', ventre=.45, carrure=1.0); v.mantelet('bure', bas=18.0, rb=4.4); v.col('bure', 1.95, 21.5, .75, z=.25)
    v.anneau((0, 14.4, -.05), (0, 1, 0), 2.95, .26, 'corde', sz=.86, torsade=40); v.corde([(1.3, 14.3, -2.6), (1.5, 12, -3.5), (1.4, 9.5, -4.1), (1.5, 8, -4.5)], .22); v.ell((1.5, 7.9, -4.5), (.34, .5, .34), 'corde'); v.corde([(1.0, 14.3, -2.7), (.8, 12.4, -3.4), (.9, 10.6, -3.9)], .22); v.ell((.9, 10.5, -3.9), (.34, .5, .34), 'corde')
    g = v.bras(1, (5.6, 17.2, -.6), (5.2, 20.0, -4.2), 'bure', 1.05, 1.55); c = v.tient((5.2, 20.0, -4.2), g, (0, 1, 0)); O = v.L(c+[0, 0, 0]); O.tube([(0, -1.6, 0), (0, 2, 0)], .27, 'or'); O.box((0, 4.5, 0), (.36, 3.2, .26), 'or', .1); O.box((0, 5.5, 0), (2.0, .36, .26), 'or', .1); O.anneau((0, 5.5, 0), (0, 0, 1), 1.35, .17, 'or'); O.ell((0, 5.5, -.28), (.38,)*3, 'rubis')
    for x, y in ((2.05, 5.5), (-2.05, 5.5), (0, 7.8)): O.ell((x, y, 0), (.42, .42, .32), 'or')
    d = v.bras(-1, (-5.1, 15.8, -.5), (-2.7, 15.9, -4.3), 'bure', 1.05, 1.5); v.main((-2.7, 15.9, -4.3), (.9, .35, -.2), (0, .1, 1), .55); v.livre((-1.5, 17.1, -4.0), (-8, 0, 12), 1.35, 1.8, m='livre'); v.box((-1.55, 17.3, -4.42), (.12, .9, .08), 'or', .03, (-8, 0, 12)); v.box((-1.6, 17.6, -4.45), (.55, .12, .08), 'or', .03, (-8, 0, 12))
    v.tete(age=.35, gros=.4, bouche='sourire', fronce=-.5); v.cheveux('poil', 'tonsure'); v.bougie((-5.6, 3.1, -3.2), 2.6, .55); v.bougie((-6.6, 3.1, -1.7), 1.5, .5); v.bougie((-4.7, 3.1, -4.6), 1.3, .45)

def fauconnier(v):
    v.socle('bleu'); v.mat('tunique', 'tissu', '3f5f38'); v.mat('chemise', 'tissu', 'd9cba6'); v.mat('bas', 'tissu', '5a4632'); v.mat('poil', 'cheveux', '3b2618'); v.mat('plumes', 'plume', '6b4a30'); v.mat('ventre', 'plume', 'e0cfa8'); v.mat('plume', 'plume', 'b03a2a'); v.rase = .3
    v.jambes(ecart=1.7, av=(-.5, .5)); v.jupe('tunique', bas=8.6, rb=4.0, rh=2.5, plis=9, amp=.35); v.tronc('tunique', carrure=1.05); v.ceinture('cuir', 14.4, 2.45); v.mantelet('cuir', bas=18.6, rb=4.2, dents=13); v.col('chemise', 1.5, 21.4, .35)
    g = v.bras(1, (6.0, 17.4, -.8), (5.9, 19.6, -4.6), 'chemise', 1.05); v.tube([A([5.9, 19.6, -4.6])-g*2.6, A([5.9, 19.6, -4.6])+g*.2], [1.05, .72], 'cuir', .05); v.main((5.9, 19.6, -4.6), (-.1, .3, -1), (-1, -.2, 0), .8, 'cuir', e=1.1); v.oiseau((5.9, 23.4, -5.2), (0, 22, 0), 1.18); v.corde([(5.6, 20.4, -5.4), (5.2, 18.9, -5.9), (5.3, 17.4, -5.6)], .1, 'cuirnoir')
    d = v.bras(-1, (-5.7, 16.0, .4), (-3.9, 14.0, -2.6), 'chemise', 1.05, mpoignet='cuir'); v.main((-3.9, 14.0, -2.6), (.75, -.45, -.3), (.3, 0, 1), .5)
    v.box((-2.9, 12.3, -2.2), (1.05, 1.1, .6), 'cuir', .3, (0, 25, 0)); v.box((-2.95, 12.9, -2.7), (1.1, .5, .3), 'cuirnoir', .15, (0, 25, 0))
    v.tete(age=.2, tour=(0, -12, 0), regard=(.35, .2), bouche='sourire', menton=1.1); v.cheveux('poil', 'court', sous=1.25); C = v.chapeau('tunique', bord=2.75, haut=1.9, r=2.02, ruban='cuir', releve=.35, tour=(4, 0, -6)); v.plume(C.P(-1.7, .4, -.6), C.P(-3.2, 4.4, 2.2), 'plume', 1.2, (-.5, .3, 0))
    for z in (1, -1): v.box((-5.4, 6.6, 3.8+z*1.6), (.25, 3.6, .25), 'bois', .08)
    v.tube([(-5.4, 9.6, 1.6), (-5.4, 9.6, 6.0)], .3, 'bois')

def pelerine(v):
    v.socle('bleu'); v.mat('robe', 'tissu', 'e9e2d2'); v.mat('cape', 'laine', '8a6f9e'); v.mat('doublure', 'tissu', 'd6c3dd'); v.mat('voile', 'tissu', 'f3efe6'); v.mat('lys', 'cire', '9e1f3c'); v.mat('coquille', 'os', 'f0dcc4'); v.mat('poil', 'cheveux', 'b98a4a'); v.iris = (.2, .35, .6)
    v.jupe('robe', rb=4.9, rh=2.2, plis=10); v.tronc('robe', buste=.8, carrure=.86, taille=.92); v.ceinture('cuir', 14.7, 2.1, 'or', .22); v.cape('cape', 'doublure', ouv=1.35, rb=6.0); v.mantelet('cape', bas=18.4, rb=4.2, bord='or')
    for x in (1.7, -1.7):
        O = v.L((x, 19.1, -3.3), (-18, -14*x/1.7, 0)); O.ell((0, 0, 0), (.62, .62, .22), 'coquille'); [O.tube([(0, -.55, -.12), (.55*np.sin(a), .52*np.cos(a), -.17)], [.05, .11], 'coquille') for a in np.linspace(-1.1, 1.1, 6)]
    g = v.bras(1, (5.0, 16.4, -.8), (4.8, 17.4, -4.4), 'robe', .9, 1.3); c = v.tient((4.8, 17.4, -4.4), g, (0, 1, 0)); v.tube([c-[0, 14.0, 0], c+[0, 6.4, 0]], .27, 'bois'); O = v.L(c+[0, 8.5, 0]); O.anneau((0, 0, 0), (0, 0, 1), 1.9, .2, 'or')
    for a, L in ((0, 2.5), (.62, 2.0), (-.62, 2.0)): O.tube([(0, -1.6, 0), (np.sin(a)*1.1, -.3, 0), (np.sin(a)*1.35, L-1.4, 0)], [.18, .55, .05], 'lys', .12)
    O.ell((0, -1.9, 0), (.42,)*3, 'or'); O.revol((-1.5, -10.5, 0), (0, 1, 0), [(0, .5), (.7, .85), (1.4, .5), (1.8, .3), (2.5, .5), (3.0, .2)], 'cuir', rond=.1); O.tube([(-1.5, -7.5, 0), (0, -7.1, 0)], .08, 'corde')
    d = v.bras(-1, (-4.8, 15.9, -.6), (-1.6, 17.3, -3.9), 'robe', .9, 1.3); v.main((-1.6, 17.3, -3.9), (.75, .65, -.1), (.1, 0, 1), .15)
    v.chaine([(-1.2, 17.0, -4.3), (-1.7, 15.2, -4.4), (-1.2, 14.0, -4.4)], .16); v.box((-1.2, 13.2, -4.4), (.12, .6, .1), 'or', .03); v.box((-1.2, 13.4, -4.4), (.4, .12, .1), 'or', .03)
    v.tete(fem=True, tour=(-4, 6, 0), bouche='sourire', regard=(0, .15)); v.cheveux('poil', 'court'); v.capuche('voile', 'voile', (1.62, 2.05), .05, 1.0)
    for x, z in ((-5.5, -3), (-6.4, .4), (5.9, 3.6), (-4.2, -5.5)): v.tube([(x, 3, z), (x+.2, 4.3, z)], .1, 'herbe'); v.rose((x+.2, 4.4, z), .55, 'voile')

def arbaletrier(v):
    v.socle('bleu'); v.mat('gambison', 'tissu', '4f6a8f'); v.mat('bas', 'tissu', '6a5a48'); v.mat('maille', 'metal', '7b818b'); v.mat('poil', 'cheveux', '5a3a20'); v.mat('plume', 'plume', 'd8d2c2'); v.rase = .6
    v.jambes(ecart=1.9, av=(-.7, .6)); v.jupe('maille', bas=8.6, rb=3.9, rh=2.6, plis=11, amp=.22); v.jupe('gambison', bas=9.8, rb=3.9, rh=2.7, plis=9, amp=.28); v.tronc('gambison', carrure=1.08); v.ceinture('cuir', 14.4, 2.6)
    v.motif('gambison', lambda p, n: ((np.abs((p[:, 0]*.8+p[:, 1]*.62) % 1.5-.75) < .07) | (np.abs((p[:, 0]*.8-p[:, 1]*.62) % 1.5-.75) < .07))*.75, (.16, .22, .34)); v.mantelet('maille', bas=19.0, rb=4.0, amp=.1); v.col('maille', 1.7, 21.6, .55)
    v.tube([(-2.4, 11.5, 3.2), (-3.4, 19.5, 3.0)], [.95, 1.15], 'cuir'); [v.plume((-3.4+a, 19.5, 3.0+b), (-3.7+a*1.3, 22.0+c, 3+b), 'plume', .5, (0, 0, 0)) for a, b, c in ((.4, .3, 0), (-.4, .3, .4), (0, -.4, .2), (.1, .1, .7))]
    ax = unit((.62, .74, -.28)); O = v.L((.9, 16.6, -5.4), repere(ax, (0, 0, -1))); O.box((0, -.6, 0), (.42, 5.4, .46), 'bois', .15); O.box((0, -5.2, .15), (.5, 1.3, .7), 'bois', .2); O.box((0, 1.4, -.45), (.12, 3.2, .08), 'fer', .03)
    O.tube([(-4.6, 2.3, -.1), (-2.6, 3.9, -.1), (0, 4.5, -.1), (2.6, 3.9, -.1), (4.6, 2.3, -.1)], [.2, .36, .5, .36, .2], 'acier', n=30); O.tube([(-4.6, 2.3, -.35), (0, .2, -.6), (4.6, 2.3, -.35)][:2], .09, 'corde'); O.tube([(0, .2, -.6), (4.6, 2.3, -.35)], .09, 'corde'); O.anneau((0, 5.3, 0), (0, 0, 1), .62, .15, 'fer'); O.tube([(0, .2, -.65), (0, 4.4, -.65)], .13, 'bois'); O.tube([(0, 4.3, -.65), (0, 4.8, -.65), (0, 5.7, -.65)], [.1, .3, .03], 'fer'); O.tube([(0, -1.6, .4), (0, -2.8, 1.0)], .13, 'fer')
    g = v.bras(1, (5.6, 16.6, .2), tuple(O.P(1.7, .9, .8)), 'gambison', 1.05, mpoignet='cuir'); v.tient(O.P(1.7, .9, .8), unit((-.9, .3, -.5)), ax, 'peau')
    d = v.bras(-1, (-5.6, 15.4, .0), tuple(O.P(-1.6, -2.3, .7)), 'gambison', 1.05, mpoignet='cuir'); v.tient(O.P(-1.6, -2.3, .7), unit((.95, -.1, -.4)), ax, 'peau')
    v.tete(age=.25, fronce=.8, menton=1.15); T = v.T; T.revol((0, 1.0, .15), (0, 1, -.06), [(0, 2.12), (.9, 2.05), (1.6, 1.6), (2.05, .9), (2.25, .15)], 'acier', sz=1.08); C = v.chapeau('acier', bord=3.3, haut=.3, r=2.1, y=1.15, tombe=.45); T.box((0, 2.2, .1), (.1, 1.0, 2.0), 'acier', .06, .1)
    v.tube([T.P(1.75, .5, -.6), T.P(1.3, -1.6, -1.0), T.P(0, -2.45, -1.2), T.P(-1.3, -1.6, -1.0), T.P(-1.75, .5, -.6)], .13, 'cuir')

def chatelain(v):
    v.socle('bleu', 'dalles'); v.mat('robe', 'velours', '8f1c26'); v.mat('cape', 'velours', '3a3f8f'); v.mat('hermine', 'laine', 'f1ede2'); v.mat('poil', 'cheveux', 'a7a199'); v.mat('rubis', 'verre', 'c01830'); v.mat('saphir', 'verre', '2f62d0'); v.iris = (.2, .35, .5)
    mou = lambda p, n: (((p[:, 1]*.9+np.arctan2(p[:, 0], p[:, 2])*0) % 1.5 < .75) & (((np.arctan2(p[:, 0], p[:, 2])*4+np.floor(p[:, 1]*.9/1.5)*.5) % 1) < .24))*.95; v.motif('hermine', mou, (.10, .09, .10))
    v.jupe('robe', rb=5.4, rh=2.7, plis=10); v.tronc('robe', ventre=.35, carrure=1.1); v.habille('or', .22, lambda p: np.maximum(np.abs(p[..., 0])-.55, p[..., 2]), (-1, 3.4, -8), (1, 20, 0)); v.ceinture('or', 14.4, 2.85, 'rubis', .32); v.cape('cape', 'hermine', ouv=1.15, rb=6.6, ep=.6); v.mantelet('hermine', bas=17.6, rb=4.8);
    v.tube([(-2.6, 19.8, -2.9), (-1.4, 18.0, -4.1), (0, 17.2, -4.3), (1.4, 18.0, -4.1), (2.6, 19.8, -2.9)], .24, 'or', anneaux=(16, .06)); v.ell((0, 16.7, -4.4), (.7, .8, .3), 'or'); v.ell((0, 16.7, -4.65), (.4, .5, .25), 'saphir')
    g = v.bras(1, (5.7, 16.7, -.5), (5.5, 18.0, -4.3), 'robe', 1.1, mpoignet='hermine'); c = v.tient((5.5, 18.0, -4.3), g, (.1, 1, 0)); u = unit((.1, 1, 0)); v.tube([c-u*3.2, c+u*4.6], .24, 'or', anneaux=(5, .04)); O = v.L(c+u*5.6); O.ell((0, 0, 0), (.95,)*3, 'or'); O.anneau((0, 0, 0), (0, 1, 0), .97, .14, 'rubis'); O.box((0, 1.6, 0), (.18, .8, .18), 'or', .05); O.box((0, 1.75, 0), (.6, .18, .18), 'or', .05)
    d = v.bras(-1, (-5.6, 15.9, -.5), (-4.3, 16.0, -4.4), 'robe', 1.1, mpoignet='hermine'); v.main((-4.3, 16.0, -4.4), (.05, .1, -1), (0, 1, 0), .4, ecarte=.5); v.ell((-4.25, 17.75, -5.7), (1.05,)*3, 'or'); v.anneau((-4.25, 17.75, -5.7), (0, 1, 0), 1.05, .13, 'saphir'); v.box((-4.25, 19.3, -5.7), (.13, .6, .13), 'or', .04); v.box((-4.25, 19.45, -5.7), (.42, .13, .13), 'or', .04)
    v.tete(age=.6, gros=.2, nez=1.1); v.cheveux('poil', 'mi', sous=1.6, frange=False); v.barbe('poil', 1.8); T = v.T
    T.revol((0, 1.15, .1), (0, 1, 0), [(0, 2.1), (3.0, 2.5)], 'or', ep=.28, sz=1.05, ouvert=lambda a, h, r: (h-1.25*T.e-1.35*T.e*np.abs(np.cos(a*4))**1.6)*.6); T.anneau((0, 1.3, .1), (0, 1, 0), 2.14, .2, 'or', sz=1.05); T.revol((0, 1.5, .1), (0, 1, 0), [(0, 1.8), (.8, 1.9), (1.7, 1.2), (1.9, .3)], 'robe')
    for i in range(8): a = i*np.pi/4; T.ell((2.42*np.sin(a), 3.75, .1-2.5*np.cos(a)), (.27,)*3, 'rubis' if i % 2 == 0 else 'or'); T.ell((2.2*np.sin(a), 1.85, .1-2.3*np.cos(a)), (.24, .3, .24), 'saphir' if i % 2 else 'rubis')

def sonneur(v):
    v.socle('bleu', 'bois'); v.mat('tunique', 'laine', '9a6f3c'); v.mat('bas', 'tissu', '4c4a55'); v.mat('chaperon', 'laine', '5b3340'); v.mat('poil', 'cheveux', 'a8602c'); v.mat('bronze', 'or_', 'b58438'); v.rase = .5
    v.jambes(ecart=1.8, av=(.4, -.3), haut=6.8); v.jupe('tunique', bas=7.8, rb=4.3, rh=2.8, plis=9); v.tronc('tunique', ventre=.5, carrure=1.15); v.anneau((0, 14.3, 0), (0, 1, 0), 3.0, .27, 'corde', sz=.86, torsade=40); v.corde([(-1.3, 14.2, -2.7), (-1.5, 12.2, -3.4), (-1.3, 10.4, -3.7)]); v.mantelet('chaperon', bas=17.8, rb=4.6, dents=13); v.col('chaperon', 1.9, 21.4, .7, z=.2)
    g = v.bras(1, (6.3, 18.4, -.6), (5.6, 22.0, -3.4), 'tunique', 1.15); c = v.tient((5.6, 22.0, -3.4), (-.1, .9, -.45), (1, 0, -.1)); v.tube([c+[-1.1, 0, .1], c+[1.1, 0, -.1]], .28, 'bois')
    v.tube([c+[0, 0, 0], c+[.35, 1.2, -.5]], .24, 'bois'); M = repere((-.35, -1, .4)); v.cloche(c+[.65, 1.7, -.8], repere((-.42, -1, .5)), .98, 'bronze')
    d = v.bras(-1, (-5.7, 16.0, -.2), (-5.4, 14.6, -3.9), 'tunique', 1.15); c = v.tient((-5.4, 14.6, -3.9), d, (0, 1, 0)); v.corde([c+[0, 1.6, .1], c, c-[0, 3.2, 0], c-[-.1, 5.0, .3]], .24)
    v.cloche((-5.2, 7.75, -4.2), None, 1.5, 'bronze'); v.anneau((-5.2, 8.0, -4.2), (0, 0, 1), .5, .18, 'noirci'); v.corde([(-5.3, 9.9, -4.2), (-5.2, 8.5, -4.2)], .24)
    v.tete(tour=(-6, 0, 6), age=.3, gros=.35, bouche='sourire', nez=1.3, fronce=-.8, regard=(.3, .3)); v.cheveux('poil', 'court'); v.barbe('poil', .9, moustache=False)

def cartographe(v):
    v.socle('bleu', 'bois'); v.mat('manteau', 'tissu', '2f6a66'); v.mat('gilet', 'cuir', '8a5a34'); v.mat('chemise', 'tissu', 'e8dfc8'); v.mat('bas', 'tissu', '6b5a45'); v.mat('poil', 'cheveux', '4a3020'); v.mat('carte', 'papier', 'e2cf9c'); v.iris = (.3, .25, .12); v.rase = .4
    v.jambes(ecart=1.6, av=(-.4, .5)); v.jupe('manteau', bas=6.4, rb=4.9, rh=2.65, plis=9, ouvert=None); v.tronc('gilet', carrure=1.0); v.habille('manteau', .3, lambda p: np.where(p[..., 2] > .3, -1, 1.35-np.abs(p[..., 0])), (-4.4, 12.5, -4), (4.4, 21.2, 4)); v.ceinture('cuirnoir', 14.4, 2.55); v.col('chemise', 1.55, 21.4, .42); v.tube([(0, 20.9, -2.0), (.3, 19.6, -2.6), (.2, 18.8, -2.6)], [.4, .5, .2], 'chemise', .1)
    O = v.L((0, 16.6, -6.4), (-24, 0, 0))
    def carte(p): q = (p-O.c)@O.M; return np.maximum.reduce([np.abs(q[..., 2]-.05*q[..., 0]**2+.12*np.sin(q[..., 1]*1.4))-.15, np.abs(q[..., 0])-3.7, np.abs(q[..., 1])-2.3])*.8
    v.pose((-5, 12.5, -9), (5, 20.5, -3), carte, 'carte'); O.tube([(-3.7, -2.35, .75), (-3.7, 2.35, .75)], .42, 'carte'); O.tube([(3.7, -2.35, .75), (3.7, 2.35, .75)], .42, 'carte')
    def terre(p, n): q = (p-O.c)@O.M; b = fbm(np.stack([q[:, 0]*.42+3, q[:, 1]*.42, 0*q[:, 0]], -1), 17); return ((np.abs(q[:, 0]) < 3.2) & (np.abs(b-.5) < .022))*.9+((np.abs(q[:, 0]) < 3.2) & (b > .52))*.3
    v.motif('carte', terre, (.36, .20, .10)); v.motif('carte', lambda p, n: (lambda q: ((np.hypot(q[:, 0]-1.6, q[:, 1]+1.0) < .75) & (np.minimum(np.abs(q[:, 0]-1.6), np.abs(q[:, 1]+1.0)) < .11)) | (np.abs(np.hypot(q[:, 0]-1.6, q[:, 1]+1.0)-.55) < .06) | ((np.abs(np.sin(q[:, 0]*2.2+1)*.6-q[:, 1]-.3) < .08) & (np.abs(q[:, 0]) < 2.4) & (q[:, 0]*3 % 1 < .6)))((p-O.c)@O.M)*.9, (.66, .12, .10))
    for c in (1, -1): d = v.bras(c, (5.3*c, 16.0, -.8), (4.7*c, 15.9, -4.5), 'manteau', 1.0, mpoignet='chemise'); v.main((4.7*c, 15.9, -4.5), (-.35*c, .1, -1), (-.6*c, .75, .2), .75)
    v.tube([(-3.4, 12.6, 2.8), (2.8, 22.2, 2.6)], .85, 'cuir'); v.tube([(2.75, 22.1, 2.6), (3.2, 22.8, 2.6)], [.5, .5], 'carte'); v.tube([(3.2, 20.0, -1.9), (0, 17.6, -2.7), (-2.6, 15.2, -2.0)], .24, 'cuirnoir')
    v.tete(age=.2, tour=(9, 0, 0), regard=(0, -.35)); v.cheveux('poil', 'mi', sous=1.25); v.barbe('poil', .45, large=.7); C = v.chapeau('gilet', bord=3.5, haut=2.0, r=2.02, ruban='manteau', releve=.55, tour=(5, 0, 5)); v.mat('plume', 'plume', 'e6e0d0'); v.plume(C.P(1.6, .4, .6), C.P(3.6, 3.6, 3.2), 'plume', 1.1, (.4, .5, 0))
    B = v.L((5.2, 3.6, -4.3), (0, 0, 0)); B.revol((0, -.4, 0), (0, 1, 0), [(0, 1.5), (.7, 1.5)], 'or', rond=.1); B.revol((0, .2, 0), (0, 1, 0), [(0, 1.2), (.2, 1.2)], 'papier'); B.tube([(-.8, .45, .5), (0, .47, 0)], [.03, .16], 'fer'); B.tube([(0, .47, 0), (.8, .45, -.5)], [.16, .03], 'rouge'); v.rouleau((-6.6, 3.6, -3.4), (-3.6, 3.6, -5.8), .45); v.rouleau((-6.9, 3.6, -1.9), (-4.6, 3.55, -4.4), .4)

def ecuyer(v):
    v.socle('bleu', 'dalles'); v.mat('tunique', 'tissu', 'c79a2e'); v.mat('mi', 'tissu', '2f4f8f'); v.mat('bas', 'tissu', '7a2a2a'); v.mat('chemise', 'tissu', 'e6decb'); v.mat('poil', 'cheveux', 'c08a3e'); v.iris = (.2, .4, .3)
    v.jambes(ecart=1.5, av=(.3, -.3), haut=7.0); v.jupe('tunique', bas=8.8, rb=3.9, rh=2.4, plis=9); v.tronc('tunique', carrure=.92); v.habille('mi', .12, lambda p: p[..., 0]+.0, (-5, 8, -5), (0, 21.4, 5)); v.ceinture('cuir', 14.5, 2.4); v.col('chemise', 1.5, 21.4, .4); v.cape('mi', 'tunique', bas=9.5, ouv=1.0, rb=4.6, amp=.35, plis=7)
    g = v.bras(1, (5.2, 16.4, -.6), (4.6, 17.0, -4.3), 'chemise', .95, mpoignet='cuir'); c = v.tient((4.6, 17.0, -4.3), g, (.12, 1, 0)); u = unit((.12, 1, 0)); v.tube([c-u*3.0, c+u*6.4], .34, 'or'); O = v.L(c+u*8.0, repere(u)); O.anneau((0, 0, 0), (0, 0, 1), 1.5, .34, 'or'); O.ell((0, -1.8, 0), (.6, .3, .6), 'or'); O.ell((0, 1.9, 0), (.4,)*3, 'or'); O.box((1.1, -10.2, 0), (.9, .28, .28), 'or', .08); O.box((1.0, -9.0, 0), (.75, .26, .28), 'or', .08); O.box((1.75, -9.6, 0), (.22, .8, .28), 'or', .08)
    d = v.bras(-1, (-5.0, 15.8, -.2), (-4.6, 14.6, -3.7), 'chemise', .95, mpoignet='cuir'); v.main((-4.6, 14.6, -3.7), (0, -.5, -.9), (0, -1, .3), .45)
    S = v.L((-4.7, 8.6, -5.0), (12, 10, 0))
    def ecu(p, g=0.): q = (p-S.c)@S.M; x, y = np.abs(q[..., 0]), q[..., 1]; b = 2.8*np.sqrt(np.clip(1-(np.clip(.6-y, 0, 9)/5.4)**2, 0, 1)); return np.maximum.reduce([(x-b-g)*.75, y-3.9-g, -4.8-g-y, np.abs(q[..., 2]-.05*q[..., 0]**2)-(.2 if g else .3)])
    v.pose((-9, 3, -8), (0, 14, -2), lambda p: ecu(p, .25), 'fer'); v.pose((-9, 3, -8), (0, 14, -2), ecu, 'email'); S.box((0, -.2, -.3), (.35, 4.0, .16), 'or', .05); S.box((0, 1.2, -.3), (2.5, .35, .16), 'or', .05); S.ell((0, 1.2, -.4), (.7, .7, .35), 'or')
    v.tete(bouche='calme', regard=(.1, .25), tour=(-4, 4, 0), nez=.8, menton=.9, fronce=-.5, e=1.14); v.cheveux('poil', 'mi')

def somnambule(v):
    v.socle('bleu', 'bois'); v.mat('chemise', 'tissu', 'dfe4ea'); v.mat('bonnet', 'tissu', '6f86b8'); v.mat('poil', 'cheveux', '6a4a30'); v.motif('bonnet', lambda p, n: ((p[:, 1]*1.1+p[:, 0]*.3) % 1.5 < .5)*.9, lin((.92, .92, .96)))
    v.jupe('chemise', bas=5.2, haut=15, rb=4.6, rh=2.6, plis=9, amp=.4); v.jambes('peau', None, 1.4, av=(-1.0, .9)); v.tronc('chemise', ventre=.25, carrure=.98); v.col('chemise', 1.6, 21.2, .4); [v.ell((0, y, -2.55-.18*(y < 17)), (.17,)*3, 'or') for y in (19.6, 18.3, 17.0, 15.7)]
    for c, y in ((1, 18.9), (-1, 18.4)): d = v.bras(c, (3.9*c, 18.9, -3.4), (3.0*c, y, -6.5), 'chemise', 1.05, 1.4); v.main((3.0*c, y, -6.5), (-.05*c, .12, -1), (0, -1, 0), .22, ecarte=.2)
    v.tete(yeux='clos', tour=(4, 0, 7), bouche='calme', age=.2, nez=1.1, fronce=-1); v.cheveux('poil', 'court', sous=1.2); T = v.T; T.anneau((0, 1.15, .15), (0, 1, .0), 1.98, .36, 'chemise', sz=1.06); T.tube([(0, 1.0, .2), (.2, 2.4, .5), (-1.2, 3.7, 1.0), (-2.9, 3.0, 1.2), (-3.5, 1.2, 1.0)], [1.95, 1.65, 1.0, .6, .3], 'bonnet', .1, n=30); T.ell((-3.55, .7, 1.0), (.62,)*3, 'chemise')
    O = v.L((-5.6, 5.0, 3.6)); O.box((0, 0, 0), (1.9, .3, 1.7), 'bois', .1); [O.box((x, -1.2, z), (.2, 1.2, .2), 'bois', .05) for x in (1.5, -1.5) for z in (1.3, -1.3)]; v.bougie(O.P(0, .3, 0), .9, .5); O.revol((0, .3, 0), (0, 1, 0), [(0, 1.0), (.25, 1.15)], 'or')
    v.ell((5.6, 3.6, -3.6), (.7, .5, 1.3), 'bonnet', tour=(0, 20, 0)); v.ell((5.7, 3.95, -3.2), (.42, .35, .7), 'noir', tour=(0, 20, 0)); v.ell((4.1, 3.6, -5.6), (.7, .5, 1.3), 'bonnet', tour=(0, 55, 0)); v.ell((4.4, 3.95, -5.35), (.42, .35, .7), 'noir', tour=(0, 55, 0))

def excommunie(v):
    v.socle('bleu'); v.mat('haillon', 'laine', '6a5d4e'); v.mat('sombre', 'laine', '43392f'); v.mat('ombre', 'tissu', '1c1618'); v.mat('braise', 'lueur', 'ff3b22'); v.mat('peau', 'peau', 'b59a84')
    v.jambes('peau', None, 1.4); v.jupe('sombre', bas=5.2, rb=4.9, rh=2.6, plis=9, amp=.5); v.tronc('haillon', carrure=.95); v.corde([(-2.2, 14.8, -1.6), (0, 14.4, -2.5), (2.2, 14.6, -1.6)], .28); v.corde([(.5, 14.4, -2.5), (.8, 12.4, -3.3), (.6, 10.5, -3.8)])
    v.cape('haillon', 'sombre', bas=3.8, ouv=.85, rb=6.2, dechire=1., amp=.6, plis=8); v.mantelet('haillon', bas=17.4, rb=4.6, dents=9, amp=.3)
    g = v.bras(1, (5.0, 16.6, -.8), (3.9, 17.0, -5.0), 'haillon', 1.0, 1.4); v.main((3.9, 17.0, -5.0), (-.15, .1, -1), (0, 1, 0), .35, ecarte=.5)
    d = v.bras(-1, (-5.2, 15.8, -.4), (-4.7, 15.6, -4.2), 'haillon', 1.0, 1.4); c = v.tient((-4.7, 15.6, -4.2), d, (0, 1, 0)); v.tube([c-[0, 12.2, 0], c-[-.2, 5, 0], c+[0, 2, 0], c+[.35, 5.2, .1], c+[-.4, 7.4, .2]], [.28, .32, .3, .4, .5], 'boisnoir', n=30)
    for P in ((3.9, 17.0, -5.0), (-4.7, 15.6, -4.2)): v.anneau(P, (0, .1, 1), .78, .2, 'fer')
    v.chaine([(3.9, 16.2, -5.0), (3.0, 13.4, -5.0), (.4, 11.9, -4.9), (-2.8, 12.6, -4.6), (-4.5, 14.8, -4.3)], .36)
    T = v.tete(visage=False, tour=(8, 0, 0)); T.ell((0, .1, -.3), (1.7, 2.2, 1.75), 'ombre'); T.ell((0, -1.7, -.1), (1.35, 1.2, 1.1), 'ombre'); [T.ell((.62*x, .15, -2.0), (.27, .17, .16), 'braise', tour=(0, 0, 10*x)) for x in (1, -1)]; v.capuche('haillon', 'ombre', (1.4, 1.95), .8, 1.04); [v.lum(T.P(.62*x, .15, -2.2), (1, .15, .08), 1.2) for x in (1, -1)]
    v.box((5.4, 5.6, 4.0), (1.7, 2.8, .5), 'pierre', .2, (6, -24, 8), bruite=.5); v.box((-5.6, 4.3, 3.6), (1.3, 1.5, .5), 'pierre', .15, (-10, 30, -14), bruite=.5)

def martyr(v):
    v.socle('bleu'); v.mat('robe', 'tissu', 'ece6d8'); v.mat('poil', 'cheveux', '6b4526'); v.mat('sang', 'tissu', '9a1a1c'); v.mat('halo', 'lueur', 'ffd76a'); v.mat('plume', 'plume', 'd6cfc0'); v.crotte = False
    v.jupe('robe', bas=4.6, rb=4.7, rh=2.4, plis=9); v.jambes('peau', None, 1.2); v.tronc('robe', carrure=.98); v.corde([(-2.3, 14.6, -1.2), (0, 14.4, -2.2), (2.3, 14.6, -1.2), (2.3, 14.6, 1.0), (0, 14.7, 1.9), (-2.3, 14.6, 1.0), (-2.3, 14.6, -1.2)], .24); v.col('robe', 1.75, 21.0, .35)
    for i, (P, D) in enumerate((((2.3, 19.4, -1.9), (.75, .45, -1)), ((-2.0, 12.6, -2.4), (-.8, .3, -1)), ((-2.8, 18.6, -1.5), (-1.0, .5, -.7)))):
        P, D = A(P), unit(D); v.tube([P-D*.6, P+D*4.4], .13, 'bois'); v.ell(P, (.42, .5, .35), 'sang', .1); [v.box(P+D*4.0+np.cross(D, w)*.3, (.33, .33, .33), 'plume', .1, repere(D)) for w in ((0, 1, 0), (0, -1, 0))]
        v.motif('robe', lambda p, n, P=P: np.clip(1.3-np.hypot((p[:, 0]-P[0])*1.5, np.where(p[:, 1] < P[1], (p[:, 1]-P[1])*.45, (p[:, 1]-P[1])*1.8))-.5*fbm(p*2.5, 3), 0, .9)*(p[:, 2] < .3), (.55, .07, .07))
    for c in (1, -1): d = v.bras(c, (4.6*c, 15.8, -1.6), (.62*c, 17.0, -4.6), 'robe', 1.0, 1.35); v.main((.62*c, 17.0, -4.6), (-.12*c, 1, -.12), (-c, 0, 0), .03, pouce=.15)
    v.tete(yeux='clos', tour=(-9, 0, 0), bouche='calme', fronce=-1.2, age=.15); v.cheveux('poil', 'long', frange=False); v.barbe('poil', .8, large=.85); T = v.T; O = v.L(T.P(0, .9, 2.4), T.M); O.anneau((0, 0, 0), (0, 0, 1), 3.5, .26, 'halo'); O.anneau((0, 0, 0), (0, 0, 1), 2.95, .1, 'halo')
    for i in range(16): a = i*np.pi/8; r = 5.0 if i % 2 == 0 else 4.4; O.tube([(3.5*np.sin(a), 3.5*np.cos(a), 0), (r*np.sin(a), r*np.cos(a), 0)], [.2, .06], 'halo')
    R = np.random.RandomState(2)
    for i in range(16): a = i*.39+.1; v.tube([(7.2*np.cos(a), 3.4, 7.2*np.sin(a)), (4.6*np.cos(a+.25), 4.2+R.rand()*.6, 4.6*np.sin(a+.25))], [.36, .3], 'boisnoir' if i % 3 else 'bois')

def alchimiste(v):
    v.socle('rouge', 'dalles'); v.mat('robe', 'tissu', '7a2432'); v.mat('tablier', 'cuir', '7d5534'); v.mat('poil', 'cheveux', 'd9d4c8'); v.mat('verre', 'verre', 'a9d6c4'); v.mat('potion', 'lueur', '6cf04a'); v.mat('violet', 'lueur', 'b45cf0'); v.mat('gant', 'cuir', '3f3430'); v.iris = (.25, .5, .15)
    v.jupe('robe', rb=5.1, rh=2.45, plis=10); v.tronc('robe', carrure=.92); v.habille('tablier', .34, lambda p: np.maximum(np.abs(p[..., 0])-1.7-.12*np.clip(15-p[..., 1], 0, 9), p[..., 2]), (-4, 5.6, -7), (4, 19.2, 0)); v.ceinture('cuirnoir', 14.5, 2.7, 'or', .3); v.col('robe', 1.7, 21.4, .5)
    for i, x in enumerate((-2.0, -1.0, 1.0, 2.0)): v.tube([(x, 14.9, -2.45-.25*(abs(x) < 1.5)), (x, 13.4, -2.6-.25*(abs(x) < 1.5))], .27, 'potion' if i % 2 else 'violet'); v.ell((x, 15.0, -2.45-.25*(abs(x) < 1.5)), (.25, .25, .25), 'bois')
    def fiole(c, e, m): O = v.L(c, None, e); O.revol((0, -1.7, 0), (0, 1, 0), [(0, 1.45), (.2, 1.55), (1.9, .5), (2.4, .42), (3.2, .42), (3.4, .62), (3.6, .6)], 'verre', rond=.05); O.revol((0, -1.62, 0), (0, 1, 0), [(0, 1.5), (.2, 1.61), (1.1, 1.1)], m); O.ell((0, 2.2, 0), (.35, .4, .35), m); O.ell((.5, 2.9, .1), (.25,)*3, m); O.ell((-.1, 3.4, 0), (.2,)*3, m); v.lum(O.P(0, -.8, 0), (.3, 1, .2) if m == 'potion' else (.7, .3, 1), 3.2*e)
    g = v.bras(1, (5.6, 17.1, -.6), (5.4, 20.0, -4.3), 'robe', 1.0, 1.35, avant='gant'); c = v.tient((5.4, 20.0, -4.3), g, (0, 1, 0), 'gant'); fiole(c+[0, 1.7, -.1], 1.12, 'potion')
    d = v.bras(-1, (-5.1, 15.8, -.4), (-3.4, 15.8, -4.5), 'robe', 1.0, 1.35, avant='gant'); c = v.tient((-3.4, 15.8, -4.5), d, (0, 1, 0), 'gant'); fiole(c+[0, 1.2, -.1], .8, 'violet')
    v.tete(age=.9, bouche='sourire', nez=1.35, fronce=.9, regard=(.2, .1)); v.cheveux('poil', 'tonsure'); T = v.T; R = np.random.RandomState(1)
    for x in (1, -1):
        for i in range(6): a = 1.3+i*.3; X, Z = 2.0*np.sin(a)*x, -2.0*np.cos(a); T.tube([(X*.9, .8, Z*.9), (X*1.35, .9+R.rand()*.8, Z*1.2+.2), (X*1.65, .4+R.rand()*1.8, Z*1.35+.3)], [.42, .4, .06], 'poil', .1)
        T.anneau((.78*x, 1.5, -1.95), (.25*x, .35, -1), .6, .2, 'or'); T.ell((.77*x, 1.48, -1.88), (.5, .5, .3), 'verre', tour=(-18, -14*x, 0)); T.tube([(1.3*x, 1.45, -1.6), (1.95*x, 1.1, 0), (1.2*x, 1.0, 2.0)], .17, 'cuirnoir')
    v.barbe('poil', 1.0, large=.6)
    O = v.L((-5.4, 3.1, 4.0)); O.box((0, 2.2, 0), (2.3, .28, 1.7), 'bois', .08); [O.box((x, 1, z), (.22, 1.2, .22), 'bois', .05) for x in (1.9, -1.9) for z in (1.3, -1.3)]; fiole(O.P(-1, 4.0, -.2), .75, 'violet'); fiole(O.P(1.0, 3.9, .2), .7, 'potion')

def mouchard(v):
    v.socle('rouge', 'dalles'); v.mat('cape', 'tissu', '33303f'); v.mat('doublure', 'soie', '8a1f2c'); v.mat('pourpoint', 'cuir', '4c3b34'); v.mat('bas', 'tissu', '2c2a33'); v.mat('masque', 'cuir', '19161c'); v.mat('grimoire', 'cuir', '5d1a24'); v.mat('poil', 'cheveux', '2c2220'); v.iris = (.45, .55, .2); v.rase = .45
    v.jambes('bas', 'cuirnoir', 1.6, av=(-.6, .6)); v.jupe('pourpoint', bas=10.2, rb=3.4, rh=2.4, plis=8, amp=.25); v.tronc('pourpoint', carrure=.98); [v.tube([(-1.0, y, -2.5), (1.0, y-.7, -2.5)], .1, 'corde') and v.tube([(1.0, y, -2.5), (-1.0, y-.7, -2.5)], .1, 'corde') for y in (19.4, 18.4, 17.4, 16.4)]; v.ceinture('cuirnoir', 14.4, 2.45, 'acier'); v.cape('cape', 'doublure', ouv=1.2, rb=5.9); v.mantelet('cape', bas=18.6, rb=4.3)
    v.tube([(2.0, 14.6, -2.6), (2.7, 13.9, -2.8)], .24, 'cuir'); v.tube([(1.3, 15.3, -2.6), (2.0, 14.6, -2.6)], .2, 'boisnoir'); v.tube([(1.6, 14.3, -2.7), (2.3, 15.0, -2.6)], .15, 'acier'); v.tube([(2.7, 13.9, -2.8), (4.2, 12.3, -2.9)], [.36, .1], 'cuirnoir')
    g = v.bras(1, (4.9, 16.6, -2.0), (1.5, 20.0, -4.6), 'cape', .95, mpoignet='cuirnoir'); v.main((1.5, 20.0, -4.6), (-.62, .82, .12), (-.35, -.1, .9), .95, 'cuirnoir', index=.05)
    d = v.bras(-1, (-5.2, 15.8, -.6), (-2.6, 15.0, -4.2), 'cape', .95, mpoignet='cuirnoir'); v.main((-2.6, 15.0, -4.2), (.8, .1, -.3), (-.1, .1, 1), .5, 'cuirnoir'); v.livre((-2.5, 16.5, -3.6), (-6, -10, -14), 1.7, 2.1, m='grimoire', ep=.5); v.revol((-2.5, 16.7, -4.1), (0, .1, -1), [(-.1, .62), (.14, .6)], 'or'); 
    v.tete(regard=(-.4, .05), fronce=.6, menton=.95, bouche='sourire'); T = v.T
    def mq(p):
        q = (p-T.c)@T.M/T.e; x = np.abs(q[..., 0]); o = np.hypot((x-.72)/.5, (q[..., 1]-.06)/.33)-1; f = np.hypot((x-.72)/1.35, (q[..., 1]-.15-.22*x)/.78)-1; return np.maximum.reduce([f*.6, -o*.35, q[..., 2]+.6])*T.e
    v.habille('masque', .26, mq, T.c-2.8, T.c+2.8); v.cheveux('poil', 'court'); v.capuche('cape', 'doublure', (1.6, 2.05), .8, 1.0)

def heritiere(v):
    v.socle('rouge', 'dalles'); v.mat('robe', 'velours', '8e1430'); v.mat('jupon', 'soie', 'e2c98f'); v.mat('poil', 'cheveux', '1f1a22'); v.mat('peau', 'peau', 'ecc9b0'); v.mat('levre', 'peau', 'a81c34'); v.mat('rubis', 'verre', 'd01838'); v.mat('dentelle', 'tissu', 'f0e8dc'); v.iris = (.25, .5, .3)
    v.jupe('jupon', rb=5.7, rh=2.2, plis=12, amp=.3); v.jupe('robe', rb=6.2, rh=2.35, plis=11, amp=.5, z=.45, sz=.9)
    v.habille('jupon', .16, lambda p: np.maximum(np.abs(p[..., 0])-.24*np.clip(14.2-p[..., 1], 0, 11), p[..., 2]), (-4, 3.3, -8), (4, 14.2, 0))
    v.tronc('robe', buste=.95, carrure=.84, taille=.86); v.ceinture('or', 14.6, 2.0, 'rubis', .2)
    v.ell((0, 20.3, -.5), (2.1, 1.0, 1.35), 'peau', .5); v.anneau((0, 20.0, -.35), (0, 1, .3), 2.3, .27, 'dentelle', .1, sz=.66, mod=lambda a: .1*np.sin(a*22)); v.anneau((0, 21.1, -.3), (0, 1, .35), 1.35, .13, 'or'); v.ell((0, 20.55, -1.85), (.26, .36, .2), 'rubis')
    for c in (1, -1): v.ell((2.9*c, 19.5, 0), (1.35, 1.25, 1.3), 'robe', .3)
    g = v.bras(1, (5.1, 17.0, -.8), (4.4, 19.8, -4.3), 'robe', .82, mpoignet='dentelle'); v.main((4.4, 19.8, -4.3), g+A([0, .5, 0]), (-1, 0, -.15), .62, index=.35); O = v.L((4.0, 22.9, -5.6), (0, 18, 0)); O.anneau((0, 0, 0), (0, 0, 1), .95, .2, 'or'); O.ell((0, 1.15, 0), (.45, .3, .45), 'or'); O.revol((0, 1.2, 0), (0, 1, 0), [(0, .35), (.5, .72), (.75, .6), (.95, .35)], 'rubis')
    d = v.bras(-1, (-5.0, 15.9, -.2), (-3.4, 14.7, -3.4), 'robe', .82, mpoignet='dentelle'); c = v.tient((-3.4, 14.7, -3.4), d, (.25, 1, -.1)); u = unit((.25, 1, -.1)); v.tube([c-u*.8, c+u*.8], .2, 'or'); O = v.L(c+u*.7, repere(u))       # éventail
    for i in range(9): a = np.radians(-64+16*i); O.tube([(0, 0, -.03*i), (1.6*np.sin(a), 1.6*np.cos(a), -.03*i), (3.1*np.sin(a), 3.1*np.cos(a), -.03*i)], [.1, .34, .46], 'robe' if i % 2 else 'jupon', .05)
    v.tete(fem=True, tour=(-5, -6, 0), bouche='sourire', fronce=.7, regard=(.2, 0), nez=.85); v.cheveux('poil', 'chignon'); T = v.T; T.revol((0, 1.5, .1), (0, 1, .12), [(0, 1.75), (1.6, 2.0)], 'or', ep=.2, sz=1.05, ouvert=lambda a, h, r: np.maximum(h-.35-1.3*np.abs(np.cos(a*3.5))**2*np.clip(1-np.abs(a)/1.9, 0, 1), np.abs(a)-1.7)*.6); T.ell((0, 2.3, -1.85), (.24, .32, .2), 'rubis'); [T.ell((1.95*x, -.8, -.05), (.17, .28, .17), 'rubis') for x in (1, -1)]

def margrave(v):
    v.socle('rouge', 'dalles'); v.mat('pourpoint', 'velours', '3d2350'); v.mat('creve', 'soie', 'c8952e'); v.mat('fourrure', 'laine', '6b4a30'); v.mat('cape', 'velours', '6e1622'); v.mat('bas', 'soie', '2b2432'); v.mat('poil', 'cheveux', '3a2a22'); v.mat('plume', 'plume', 'ece4d4'); v.mat('laiton', 'or_', 'd2a048'); v.rase = .3
    v.jambes('bas', 'cuirnoir', 1.8, haut=5.6, revers=False); v.jupe('pourpoint', bas=9.2, rb=4.6, rh=3.1, plis=10, amp=.35, sz=.95); v.tronc('pourpoint', ventre=.9, carrure=1.12); v.habille('creve', .2, lambda p: np.maximum(np.abs(p[..., 0])-.5, p[..., 2]), (-1, 9.4, -7), (1, 20.4, 0)); [v.ell((0, y, -2.7-.95*np.exp(-((y-14.6)/2.8)**2)), (.2,)*3, 'or') for y in (19.2, 18.0, 16.8)]
    v.ceinture('cuirnoir', 13.6, 3.5, 'or', .3, .97); v.cape('cape', 'fourrure', ouv=1.35, rb=6.5, ep=.6); v.mantelet('fourrure', bas=18.3, rb=4.9, amp=.3); v.col('creve', 1.75, 21.5, .4)
    v.tube([(-2.8, 19.6, -3.2), (-1.5, 17.7, -4.2), (0, 17.0, -4.5), (1.5, 17.7, -4.2), (2.8, 19.6, -3.2)], .22, 'or', anneaux=(15, .06)); v.revol((0, 16.4, -4.5), (0, .1, -1), [(-.15, .75), (.2, .7)], 'or', rond=.05)
    g = v.bras(1, (6.2, 17.0, -.6), (6.2, 18.7, -4.6), 'pourpoint', 1.15, mpoignet='fourrure'); c = v.tient((6.2, 18.7, -4.6), g, (0, 1, 0)); O = v.L(c+[0, 0, -.1]); O.tube([(0, -1.4, 0), (0, 3.4, 0)], .2, 'laiton'); O.ell((0, 3.6, 0), (.35,)*3, 'laiton'); O.tube([(-2.3, 2.8, 0), (0, 3.2, 0), (2.3, 3.5, 0)], [.14, .24, .14], 'laiton')
    for x, y in ((-2.3, 2.8), (2.3, 3.5)):
        for a in (0, 2.1, 4.2): O.tube([(x, y, 0), (x+1.1*np.cos(a), y-3.1, 1.1*np.sin(a))], .06, 'laiton')
        O.revol((x, y-3.7, 0), (0, 1, 0), [(0, .4), (.35, 1.0), (.65, 1.25)], 'laiton'); [O.revol((x+.4*np.cos(a), y-3.05, .4*np.sin(a)), (0, 1, 0), [(0, .38), (.22, .38)], 'or') for a in ((0, 2, 4) if x < 0 else (1,))]
    d = v.bras(-1, (-6.0, 15.8, .2), (-5.1, 14.4, -3.6), 'pourpoint', 1.15, mpoignet='fourrure'); c = v.tient((-5.1, 14.4, -3.6), d, (0, 1, 0)); v.tube([c-[0, 11, 0], c+[0, .8, 0]], .27, 'boisnoir'); v.ell(c+[0, 1.3, 0], (.62,)*3, 'or')
    v.tete(age=.45, gros=.75, fronce=1., nez=1.15, bouche='triste'); v.cheveux('poil', 'mi', sous=1.3); v.moustache('poil', 1.25); v.T.tube([(0, -1.9, -1.95), (0, -2.6, -2.1), (0, -3.2, -1.9)], [.35, .32, .05], 'poil', .1); T = v.T; T.ell((-.35, 1.95, .1), (2.75, .85, 2.7), 'pourpoint', tour=(6, 0, 10)); T.anneau((0, 1.35, .1), (0, 1, .05), 2.05, .3, 'creve', sz=1.05); v.plume(T.P(1.7, 1.7, -1.2), T.P(-.8, 4.9, 2.8), 'plume', 1.6, (.9, 1.4, 0)); T.ell((1.65, 1.6, -1.35), (.4, .4, .3), 'or')

def faussaire(v):
    v.socle('rouge', 'bois'); v.mat('robe', 'tissu', '5a3a6e'); v.mat('corset', 'cuir', '2f2632'); v.mat('chemise', 'tissu', 'e9dfd0'); v.mat('poil', 'cheveux', '8f2f1c'); v.mat('plume', 'plume', '26222e'); v.mat('cire_rouge', 'cire', 'b01522'); v.mat('levre', 'peau', 'a83a3e'); v.iris = (.2, .45, .25); v.mat('peau', 'peau', 'e6bda0')
    v.jupe('robe', rb=5.5, rh=2.2, plis=11, amp=.48); v.tronc('chemise', buste=.9, carrure=.86, taille=.88); v.habille('corset', .2, lambda p: p[..., 1]-18.0+.4*np.cos(p[..., 0]*1.6), (-4, 13.3, -4), (4, 18.6, 4)); [v.tube([(-.5, y, -2.35-.35*(y > 16)), (.5, y-.55, -2.35-.35*(y > 16))], .08, 'corde') and v.tube([(.5, y, -2.35-.35*(y > 16)), (-.5, y-.55, -2.35-.35*(y > 16))], .08, 'corde') for y in (17.4, 16.6, 15.8, 15.0)]
    v.ell((0, 20.5, -.4), (1.9, .9, 1.3), 'peau', .5); v.anneau((0, 20.1, -.3), (0, 1, .3), 2.3, .27, 'chemise', .1, sz=.64); v.tube([(0, 21, -1.6), (0, 19.9, -2.2)], .07, 'or'); v.anneau((0, 19.5, -2.45), (0, 0, 1), .3, .09, 'or')
    g = v.bras(1, (5.2, 16.8, -.6), (4.9, 18.9, -4.3), 'chemise', 1.0, 1.0, mpoignet='corset'); c = v.tient((4.9, 18.9, -4.3), g, (.3, .95, 0)); v.plume(c+[-1.0, -3.0, 0], c+[2.0, 7.6, .8], 'plume', 2.1, (.5, 0, .4)); v.tube([c+[-.7, -2.0, 0], c+[-1.15, -3.5, 0]], [.16, .03], 'or')
    d = v.bras(-1, (-5.0, 15.8, -.5), (-3.6, 16.2, -4.4), 'chemise', 1.0, 1.0, mpoignet='corset'); v.tient((-3.6, 16.2, -4.4), d, (-.2, 1, 0)); O = v.L((-3.9, 15.6, -5.6), (-8, 6, 8))
    v.pose(O.c-5, O.c+5, lambda p: (lambda q: np.maximum.reduce([np.abs(q[..., 2]-.35*np.sin(q[..., 1]*.8)-.06*q[..., 0]**2)-.14, np.abs(q[..., 0])-1.7, np.abs(q[..., 1])-3.1])*.8)((p-O.c)@O.M), 'papier'); O.tube([(-1.8, 3.1, .1), (1.8, 3.1, .1)], .36, 'papier'); O.tube([(-1.8, -3.1, -.2), (1.8, -3.1, -.2)], .4, 'papier'); v.motif('papier', lambda p, n: lignes(O, p, 1.05*1.0, 3.2)+((np.abs(((p-O.c)@O.M)[:, 0]) < 1.2) & ((((p-O.c)@O.M)[:, 1]/.5) % 1 < .35) & (np.abs(((p-O.c)@O.M)[:, 1]-.4) < 2.0) & (np.abs(((p-O.c)@O.M)[:, 2]) < 1.2))*.7*0, (.28, .2, .15))
    O.revol((.8, -1.9, -.1), (0, 0, -1), [(-.2, .62), (.25, .58)], 'cire_rouge', mod=lambda a, h: .08*np.sin(a*5), rond=.1); O.tube([(.8, -2.3, -.1), (.6, -3.4, -.3)], .17, 'rouge'); O.tube([(1.0, -2.3, -.1), (1.3, -3.3, -.3)], .17, 'rouge')
    v.tete(fem=True, tour=(0, 8, -4), bouche='sourire', fronce=.8, regard=(-.25, 0)); v.cheveux('poil', 'long'); T = v.T; T.anneau((0, 1.5, .2), (0, 1, .25), 2.02, .2, 'robe', sz=1.07)
    E = v.L((5.4, 3.1, -4.4)); E.revol((0, 0, 0), (0, 1, 0), [(0, 1.1), (.9, 1.2), (1.4, .6), (1.8, .75)], 'noirci', rond=.1); E.tube([(-2.4, .3, -.6), (-.9, .3, -1.2)], .32, 'cire_rouge'); v.rouleau((-6.4, 3.6, -2.6), (-4.0, 3.6, -5.4), .42); v.rouleau((-6.9, 3.55, -1.0), (-5.6, 3.55, -3.8), .38); v.livre((-5.4, 3.7, 3.4), repere((.4, 0, 1), (0, 1, 0)), 1.6, 2.0, m='corset'); v.livre((-5.3, 4.45, 3.4), repere((-.2, 0, 1), (0, 1, 0)), 1.5, 1.8, m='rouge')

def fleuriste(v):
    v.socle('bleu'); v.mat('robe', 'tissu', '6f9a55'); v.mat('tablier', 'tissu', 'f0e6d2'); v.mat('paille', 'bois', 'dcb964'); v.mat('poil', 'cheveux', 'd09a48'); v.mat('osier', 'bois', 'a77d47'); v.mat('rose', 'cire', 'c0263a'); v.mat('rosec', 'cire', 'ec8fa6'); v.mat('jaune', 'cire', 'f0c548'); v.iris = (.2, .42, .55); v.mat('chemise', 'tissu', 'f3ede0')
    v.jupe('robe', rb=5.5, rh=2.25, plis=11, amp=.46); v.habille('tablier', .26, lambda p: np.maximum(np.abs(p[..., 0])-1.5-.14*(14.5-p[..., 1]), p[..., 2]), (-4, 6, -8), (4, 14.5, 0)); v.tronc('chemise', buste=.88, carrure=.86, taille=.9); v.habille('robe', .2, lambda p: np.maximum(p[..., 1]-17.7-.7*np.abs(p[..., 0])*(np.abs(p[..., 0]) < 9), -9), (-2.6, 13.6, -4), (2.6, 20.8, 4)); v.ceinture('tablier', 14.6, 2.15, None, .26); v.col('chemise', 1.55, 21.2, .32)
    g = v.bras(1, (5.0, 16.9, -.8), (4.3, 19.4, -4.4), 'chemise', 1.0, retrousse=True); c = v.tient((4.3, 19.4, -4.4), g, (.1, 1, -.1)); v.tube([c-[.2, 2.6, -.2], c+[.35, 3.4, -.35]], .13, 'herbe'); v.rose(c+[.4, 3.5, -.4], 1.35, 'rose', (.1, 1, -.4)); [v.ell(c+[.25+.5*x, 1.6+.7*(x > 0), -.2], (.62, .16, .32), 'herbe', tour=(0, 0, 30*x)) for x in (1, -1)]
    d = v.bras(-1, (-5.0, 15.8, 0), (-5.0, 15.0, -3.6), 'chemise', 1.0, retrousse=True); v.tient((-5.0, 15.0, -3.6), d, (1, 0, 0)); P = v.L((-5.0, 10.4, -4.4)); P.anneau((0, 1.8, 0), (0, 0, 1), 2.3, .22, 'osier', torsade=16); P.revol((0, 0, 0), (0, 1, 0), [(0, 1.5), (1.9, 2.2)], 'osier', mod=lambda a, h: .09*np.sin(a*14)*np.sign(np.sin(h*9)), rond=.1); P.anneau((0, 1.9, 0), (0, 1, 0), 2.15, .22, 'osier', torsade=20); P.ell((0, 1.8, 0), (1.95, .6, 1.95), 'herbe')
    for i, (x, z) in enumerate(((0, -1.4), (1.25, -.6), (-1.25, -.7), (0, .1), (.9, .95), (-.9, .9))): v.rose(P.P(x, 2.35, z), .78, ('rose', 'rosec', 'jaune')[i % 3], (x*.3, 1, z*.35-.15))
    v.tete(fem=True, bouche='sourire', regard=(.1, 0), tour=(0, -5, 4)); v.cheveux('poil', 'tresses', sous=1.3); C = v.chapeau('paille', bord=4.1, haut=1.7, r=2.0, ruban='robe', tour=(11, 0, 0), tombe=.25)
    [v.rose(C.P(1.9*np.sin(a), .5, -1.95*np.cos(a)), .62, m, (np.sin(a), .5, -np.cos(a))) for a, m in ((.5, 'rose'), (1.0, 'jaune'), (.05, 'rosec'))]
    for i, (x, z, m) in enumerate(((5.6, -3.6, 'rosec'), (6.6, -1.6, 'jaune'), (4.4, -5.4, 'rose'), (-6.6, 1.6, 'rosec'), (6.4, 2.4, 'rose'), (-5.4, 4.6, 'jaune'))): v.tube([(x, 3, z), (x+.15, 4.7, z)], .12, 'herbe'); v.ell((x+.4, 3.9, z), (.5, .13, .25), 'herbe', tour=(0, 0, 30)); v.rose((x+.15, 4.8, z), .72, m)

def jongleur(v):
    v.socle('bleu', 'dalles'); v.mat('rg', 'tissu', 'b4262e'); v.mat('jn', 'tissu', 'e3b23a'); v.mat('bas', 'tissu', 'e3b23a'); v.mat('b1', 'email', '2f6fc0'); v.mat('b2', 'email', 'c62f3a'); v.mat('b3', 'email', '3c9a50'); v.mat('blancf', 'tissu', 'f2ecdf'); v.iris = (.2, .4, .5)
    v.jambes('bas', 'bas', 1.7, av=(-1.3, .9), revers=False); v.jupe('jn', bas=9.6, rb=3.8, rh=2.4, plis=9, amp=.3); v.tronc('jn', carrure=.95); v.habille('rg', .1, lambda p: np.where(p[..., 1] > 14.5, p[..., 0], -p[..., 0]), (-5, 9.4, -5), (5, 21.3, 5)); v.habille('rg', .1, lambda p: np.maximum(3.45-p[..., 1], np.hypot(p[..., 0]+1.8, p[..., 2]*.4)-1.75), (-4.5, 3.3, -5.5), (-.05, 9.3, 4)); v.ceinture('cuirnoir', 14.5, 2.45)
    [v.tube([(.6*c+1.6*c, 4.3, -2.2 if c > 0 else -.4), (2.1*c, 5.2, -4.0 if c > 0 else -2.0)], [.45, .08], 'rg' if c < 0 else 'bas', .2) for c in (1, -1)]
    for i in range(9): a = 2*np.pi*i/9; X, Z = 3.6*np.sin(a), -3.0*np.cos(a); v.tube([(X*.4, 21.4, Z*.4), (X*.85, 20.7, Z*.85), (X*1.12, 19.0, Z*1.15)], [.6, .85, .1], 'rg' if i % 2 else 'jn', .1); v.ell((X*1.13, 18.8, Z*1.16), (.3,)*3, 'or')
    for c, (co, ma) in ((1, ((5.4, 16.4, -1.6), (4.9, 18.4, -5.0))), (-1, ((-5.4, 16.0, -1.6), (-4.7, 16.9, -5.2)))): d = v.bras(c, co, ma, 'rg' if c > 0 else 'jn', 1.0, 1.0, mpoignet='blancf'); v.main(ma, (0, .25, -1), (0, 1, .2), .35, ecarte=.4)
    for i, (x, y) in enumerate(((4.9, 20.5), (6.6, 25.0), (4.4, 29.6), (0, 32.0), (-4.4, 29.4), (-6.6, 24.5), (-4.7, 19.0))): z = -6.2 if i in (0, 6) else -5.6; v.ell((x, y, z), (.98,)*3, ('b1', 'jn', 'b2', 'b3')[i % 4]); v.anneau((x, y, z), (.4*(i % 3-1), 1, .3), .97, .1, 'or')
    v.tete(bouche='sourire', regard=(0, .35), tour=(-8, 0, 5), fronce=-.2, nez=1.05, sourcil='cils', e=1.13); T = v.T; v.capuche('jn', 'jn', (1.42, 1.75), 0, .9)
    for (dx, dz, m) in ((1, -.2, 'rg'), (-1, -.2, 'rg'), (0, 1, 'jn')): P = [(1.2*dx, 1.9, .6*dz+.2), (2.7*dx, 3.3, 2.0*dz+.3), (4.0*dx, 2.6, 3.6*dz+.3), (4.3*dx, 1.0, 4.2*dz+.3)]; T.tube(P, [1.35, .95, .5, .16], m, .3, n=24); T.ell((4.3*dx, .7, 4.2*dz+.3), (.42,)*3, 'or')

def bavard(v):
    v.socle('bleu', 'dalles'); v.mat('habit', 'tissu', 'a5252c'); v.mat('gilet', 'soie', 'd9b45a'); v.mat('bas', 'tissu', 'e8e0cc'); v.mat('jabot', 'tissu', 'f4efe4'); v.mat('poil', 'cheveux', 'd8d2c6'); v.mat('chapeau', 'tissu', '25222b'); v.mat('bronze', 'or_', 'c8953c'); v.iris = (.2, .35, .5)
    v.jambes('bas', 'cuirnoir', 1.7, haut=5.0, revers=False); v.tronc('gilet', ventre=.8, carrure=1.08); v.jupe('gilet', bas=11, rb=3.7, rh=3.1, plis=8, amp=.12, sz=.98); v.habille('habit', .32, lambda p: np.where(p[..., 2] > .2, -1, 1.7-np.abs(p[..., 0])), (-4.8, 12, -5.5), (4.8, 21.3, 4)); v.cape('habit', 'gilet', bas=6.5, haut=16.0, ouv=1.0, rb=5.2, rh=3.7, plis=6, amp=.3)
    [v.ell((0, y, -2.55-1.35*np.exp(-((y-14.6)/3.0)**2)), (.19,)*3, 'or') for y in (17.6, 16.4, 15.2, 14.0, 12.8)]; v.col('habit', 1.8, 21.4, .5); v.tube([(0, 21.0, -1.9), (.15, 19.8, -2.8), (0, 18.6, -2.9)], [.5, .75, .35], 'jabot', .1, anneaux=(4, .12))
    g = v.bras(1, (6.0, 17.8, -.8), (5.7, 21.0, -3.8), 'habit', 1.1, mpoignet='jabot'); c = v.tient((5.7, 21.0, -3.8), g+A([0, .3, 0]), (.75, .55, -.1)); u = unit((-.75, -.55, .1)); v.tube([c+u*1.0, c-u*2.2], .24, 'bois'); v.cloche(c-u*2.4, repere(u), 1.0, 'bronze')
    d = v.bras(-1, (-5.7, 16.0, -.6), (-4.3, 16.6, -4.6), 'habit', 1.1, mpoignet='jabot'); v.tient((-4.3, 16.6, -4.6), d, (0, 1, 0)); O = v.L((-4.2, 15.6, -5.75), (-6, 4, 5))
    v.pose(O.c-6, O.c+6, lambda p: (lambda q: np.maximum.reduce([np.abs(q[..., 2]-.35*np.sin(q[..., 1]*.7)-.05*q[..., 0]**2)-.14, np.abs(q[..., 0])-1.9, np.abs(q[..., 1])-3.8])*.8)((p-O.c)@O.M), 'papier'); O.tube([(-2.1, 3.8, .15), (2.1, 3.8, .15)], .38, 'papier'); O.tube([(-2.1, -3.8, -.15), (2.1, -3.8, -.15)], .42, 'papier'); v.motif('papier', lambda p, n: lignes(O, p, 1.15, 4.0), (.28, .2, .15))
    v.tete(age=.35, gros=.65, bouche='ouverte', nez=1.3, fronce=-.8, tour=(-5, 0, -4), regard=(0, .1)); v.cheveux('poil', 'mi', sous=1.25);
    C = v.L(v.T.P(0, 1.25, .15), v.T.M, v.T.e); C.revol((0, -.05, 0), (0, 1, 0), [(0, 2.05), (1.2, 1.95), (1.8, 1.5), (2.0, .4)], 'chapeau', rond=.1)
    def tricorne(p): q = (p-C.c)@C.M/C.e; a = np.arctan2(q[..., 0], -q[..., 2]); r = np.hypot(q[..., 0], q[..., 2]); k = np.abs(np.cos(a*1.5))**1.6; R = 2.35+2.1*k; h = np.clip((q[..., 1]+.25)/1.6, 0, 1); return np.maximum.reduce([np.abs(r-2.0-(R-2.0)*(.55+.45*h))-.17-.3*(h < .15), -.3-q[..., 1], q[..., 1]-1.55+.55*k])*C.e*.55
    v.pose(C.c-5, C.c+5, tricorne, 'chapeau'); [C.ell((4.35*np.sin(a), .95, -4.35*np.cos(a)), (.3,)*3, 'or') for a in (0, 2.094, 4.189)]; C.ell((1.6, .8, -2.75), (.42, .42, .25), 'or')

def voyageur(v):
    v.socle('gris'); v.mat('cape', 'laine', '7a6a4a'); v.mat('doublure', 'tissu', '4d5a4a'); v.mat('tunique', 'tissu', 'a5552e'); v.mat('bas', 'tissu', '5a4d3c'); v.mat('echarpe', 'laine', '3f7a78'); v.mat('chapeau', 'cuir', '6a4a2e'); v.mat('ballot', 'tissu', '7a2438'); v.mat('poil', 'cheveux', '5a3a24'); v.rase = .3
    v.motif('ballot', lambda p, n: ((np.abs((p[:, 0]*.9+p[:, 1]*.5) % 1.1-.55) < .13) & (np.abs((p[:, 1]*.9-p[:, 0]*.5) % 1.1-.55) < .13))*.9, lin((.93, .85, .65)))
    v.jambes(ecart=1.7, av=(-1.1, 1.0)); v.jupe('tunique', bas=9.0, rb=3.9, rh=2.4, plis=9); v.tronc('tunique', carrure=1.0); v.ceinture('cuir', 14.4, 2.45); v.cape('cape', 'doublure', bas=5.6, ouv=1.45, rb=5.8, amp=.5, dechire=.35); v.mantelet('cape', bas=18.4, rb=4.4)
    v.anneau((0, 21.3, -.2), (0, 1, .12), 1.75, .62, 'echarpe', .1); v.tube([(.9, 21.0, -2.0), (1.5, 18.9, -3.5), (1.2, 16.4, -3.5)], [.55, .72, .5], 'echarpe', .1); v.box((-2.6, 12.8, -2.4), (1.0, 1.0, .55), 'cuir', .3, (0, 22, 0)); v.box((-2.65, 13.3, -2.85), (1.05, .5, .25), 'cuirnoir', .12, (0, 22, 0))
    g = v.bras(1, (5.6, 16.6, -.8), (5.1, 18.8, -3.4), 'tunique', 1.05, mpoignet='cuir'); ax = unit((.12, .62, .75)); c = v.tient((5.1, 18.8, -3.4), unit((-.1, .75, -.65)), ax); v.tube([c-ax*2.4, c+ax*9.6], .27, 'bois'); B = v.L(c+ax*9.0+A([0, -1.7, 0])); B.ell((0, 0, 0), (1.95, 1.75, 1.95), 'ballot'); B.tube([(0, 1.2, 0), (0, 2.1, 0)], [.9, .5], 'ballot', .3); [B.tube([(0, 1.9, 0), (1.3*x, 2.9, .3*x)], [.5, .3], 'ballot', .1) for x in (1, -1)]
    d = v.bras(-1, (-5.3, 15.8, -.4), (-5.0, 15.3, -4.2), 'tunique', 1.05, mpoignet='cuir'); c = v.tient((-5.0, 15.3, -4.2), d, (0, 1, 0)); v.tube([c-[0, 12, 0], c-[.2, 6, 0], c+[0, 0, 0], c+[.2, 4.5, 0]], [.25, .3, .28, .36], 'boisnoir', n=24)
    v.box((-.4, 17.2, 4.4), (2.4, 2.9, 1.3), 'cuir', .5); v.tube([(-3.0, 20.6, 4.4), (2.4, 20.6, 4.4)], .85, 'doublure'); v.box((-.4, 16.0, 5.9), (1.4, 1.2, .5), 'cuir', .3)
    v.tete(age=.35, tour=(0, 6, 0), bouche='sourire', menton=1.1); v.cheveux('poil', 'mi', sous=1.2); v.barbe('poil', .5); C = v.chapeau('chapeau', bord=3.9, haut=2.2, r=2.0, ruban='cuirnoir', tombe=.6, releve=.15, tour=(4, 0, -5)); v.mat('plume', 'plume', '4f8f8a'); v.plume(C.P(-1.7, .4, -.5), C.P(-3.0, 3.4, 2.0), 'plume', .9)
