"""Corps humain, vêtements, visages, mains et peinture communs aux statuettes réalistes. La figurine regarde vers -z."""
from lisse import *
A = np.array
def unit(a): a = A(a, float); return a/np.linalg.norm(a)
def lin(c): return A(c, float)**1.75                 # couleur telle qu'on la voit -> couleur de calcul
def hexa(h): return tuple(int(h[i:i+2], 16)/255 for i in (0, 2, 4))
def repere(axe, avant=(0, 0, -1)):
    """Matrice dont l'axe y suit « axe » et l'axe -z regarde vers « avant »."""
    y = unit(axe); z = -A(avant, float); z = z-y*(z@y)
    if np.linalg.norm(z) < 1e-3: z = A([1., 0, 0])-y*y[0]
    z = unit(z); return np.stack([np.cross(y, z), y, z], 1)
# type de matière : (brillance)
BRILLE = dict(tissu=.0, laine=.0, velours=.10, cuir=.22, peau=.13, cheveux=.22, metal=.6, or_=.95, email=.55, bois=.08, pierre=.05, terre=0, papier=.03, os=.2, verre=1.0, oeil=.9, corde=0, cire=.3, feuille=.12, plume=.15, soie=.35)

class Local:
    """Formes dessinées dans un repère d'objet (origine, axes, échelle)."""
    def __init__(s, v, c, M=None, e=1.): s.v, s.c, s.M, s.e = v, A(c, float), np.eye(3) if M is None else rotation(M), e
    def P(s, *q): return s.c+s.e*(s.M@A(q if len(q) == 3 else q[0], float))
    def D(s, *q): return s.M@A(q if len(q) == 3 else q[0], float)
    def ell(s, c, r, mat, k=0., creux=False, tour=(0, 0, 0)): s.v.ell(s.P(c), A(r)*s.e, mat, k*s.e, creux, s.M@rotation(tour))
    def box(s, c, r, mat, rond=.1, k=0., creux=False, tour=(0, 0, 0), bruite=0.): s.v.box(s.P(c), A(r)*s.e, mat, rond*s.e, s.M@rotation(tour), k*s.e, creux, bruite)
    def tube(s, pts, r, mat, k=0., **o): s.v.tube([s.P(p) for p in pts], np.broadcast_to(A(r, float)*s.e, (len(pts),)), mat, k*s.e, **o)
    def revol(s, a, axe, prof, mat, k=0., **o): s.v.revol(s.P(a), s.D(axe), [(h*s.e, r*s.e) for h, r in prof], mat, k*s.e, avant=s.D(0, 0, -1), **{n: (x*s.e if n == 'ep' else x) for n, x in o.items()})
    def anneau(s, c, axe, R, r, mat, k=0., **o): s.v.anneau(s.P(c), s.D(axe), R*s.e, r*s.e, mat, k*s.e, **o)

class Fig(Lisse):
    def __init__(s, pas=.1):
        super().__init__(pas); s.PAL = {}; s.T = None; s.motifs = []; s.cou = 21.6
        for n, t, c in (('pierre', 'pierre', '9a9894'), ('terre', 'terre', '6e5d4c'), ('or', 'or_', 'd9ab4c'), ('fer', 'metal', '8e939c'), ('acier', 'metal', 'a9b0ba'), ('noirci', 'metal', '3c3a40'), ('bois', 'bois', '7a5535'), ('boisnoir', 'bois', '43301f'), ('cuir', 'cuir', '6b452b'),
                        ('cuirnoir', 'cuir', '352b2a'), ('corde', 'corde', 'b39a6b'), ('papier', 'papier', 'e6d9b4'), ('peau', 'peau', 'dba788'), ('levre', 'peau', 'bd7565'), ('oeil', 'oeil', 'f0ece2'), ('noir', 'tissu', '17131a'), ('os', 'os', 'ddd0ac'), ('cire', 'cire', 'efe4c4'),
                        ('blanc', 'tissu', 'e8e2d4'), ('herbe', 'feuille', '5d7a35'), ('rouge', 'tissu', '9c2327'), ('bouche', 'peau', '4a1c1c'), ('dents', 'os', 'eee6d0'), ('cils', 'tissu', '2a1c18')): s.mat(n, t, c)
        s.mat('flamme', 'lueur', 'ffc04a'); s.iris = (.30, .22, .12)
    def mat(s, n, t, c, contraste=1.):
        c = hexa(c) if isinstance(c, str) else c; b = lin(c); s.PAL[n] = (b*(1-.45*contraste), np.minimum(b*(1+.28*contraste), 1), t, A(c))
    def L(s, c, M=None, e=1.): return Local(s, c, M, e)
    # --- formes de révolution : profil [(hauteur, rayon)] le long d'un axe
    def revol(s, a, axe, prof, mat, k=0., sx=1., sz=1., mod=None, ep=0., creux=False, avant=(0, 0, -1), doub=None, ouvert=None, rond=0.):
        a = A(a, float); M = repere(axe, avant); H, R = A(prof, float).T; m = (R.max()+(.8 if mod else 0))*max(sx, sz); L0, L1 = a+M[:, 1]*H[0], a+M[:, 1]*H[-1]; mi = min(sx, sz)
        lo, hi = np.minimum(L0, L1)-m*np.sqrt(np.clip(1-M[:, 1]**2, 0, 1))-.05, np.maximum(L0, L1)+m*np.sqrt(np.clip(1-M[:, 1]**2, 0, 1))+.05
        pente = np.abs(np.diff(R)/np.maximum(np.diff(H), 1e-3)); att = 1/np.sqrt(1+np.minimum(pente.max(), 1.2)**2)
        def f(p, e0=0., e1=None):
            q = (p-a)@M; h = q[..., 1]; r = np.hypot(q[..., 0]/sx, q[..., 2]/sz); an = np.arctan2(q[..., 0], -q[..., 2]); Rr = np.interp(h, H, R)
            if mod: Rr = Rr+mod(an, h)
            d = (r-Rr+e0)*mi*att; bord = np.maximum(h-H[-1], H[0]-h)
            if e1 is not None: d = np.maximum(d, (Rr-e1-r)*mi*att)
            if ouvert: d = np.maximum(d, ouvert(an, h, r))
            if rond: return np.hypot(np.maximum(d+rond, 0), np.maximum(bord+rond, 0))+np.minimum(np.maximum(d, bord)+rond, 0)-rond
            return np.maximum(d, bord)
        if ep and doub: s.pose(lo, hi, lambda p: f(p, 0, ep*.55), mat, k); s.pose(lo, hi, lambda p: f(p, ep*.5, ep), doub, 0)
        elif ep: s.pose(lo, hi, lambda p: f(p, 0, ep), mat, k)
        else: s.pose(lo, hi, f, mat, k, creux)
    def anneau(s, c, axe, R, r, mat, k=0., sx=1., sz=1., torsade=0, mod=None):
        c = A(c, float); M = repere(axe)
        def f(p):
            q = (p-c)@M; an = np.arctan2(q[..., 0], -q[..., 2]); Rr = R+(mod(an) if mod else 0); d = np.hypot((np.hypot(q[..., 0]/sx, q[..., 2]/sz)-Rr)*min(sx, sz), q[..., 1])-r
            return d+(r*.18*np.sin(an*torsade+np.arctan2(q[..., 1], np.hypot(q[..., 0], q[..., 2])-R)) if torsade else 0)
        m = R*max(sx, sz)+r+(.6 if mod else 0); e = np.sqrt(np.clip(1-M[:, 1]**2, 0, 1))*m+r; s.pose(c-e, c+e, f, mat, k)
    # --- socle
    def socle(s, camp='bleu', sol='terre', graine=1):
        s.mat('email', 'email', {'bleu': '2f63ab', 'rouge': 'a3202a', 'gris': '5c5f6b'}[camp]); y = (0, 1, 0)
        s.revol((0, 0, 0), y, [(0, 9), (1.1, 9)], 'pierre', rond=.3); s.revol((0, 0, 0), y, [(1, 8.4), (2.5, 8.4)], 'email'); s.anneau((0, 1.15, 0), y, 8.5, .24, 'or'); s.anneau((0, 2.55, 0), y, 8.5, .32, 'or')
        for i in range(16): a = i*np.pi/8+.2; s.ell((8.45*np.cos(a), 1.83, 8.45*np.sin(a)), (.33,)*3, 'or')
        R = np.random.RandomState(graine)
        if sol == 'terre':
            s.pose((-8.3, 2, -8.3), (8.3, 4, 8.3), lambda p: np.maximum(np.hypot(p[..., 0], p[..., 2])-8.2, p[..., 1]-(2.75+.9*fbm(p*[.45, 0, .45], 3+graine)+.3*bruit(p*[1.6, 0, 1.6], 9)))*.7, 'terre')
            for i in range(30):
                a, r = R.rand()*6.283, 7.6*np.sqrt(R.rand()); q = .13+.36*R.rand()**2; s.ell((r*np.cos(a), 3.3, r*np.sin(a)), (q*1.4, q, q*1.1), 'pierre', .1, tour=(R.rand()*40, R.rand()*180, 0))
        else:
            s.revol((0, 2.4, 0), y, [(0, 8.2), (.75, 8.2)], 'pierre' if sol == 'dalles' else 'bois')
            if sol == 'dalles':
                for i in range(-3, 4):
                    s.box((i*2.7+1, 3.2, 0), (.07, .16, 8), None, .02, creux=True)
                    for j in range(-3, 4): s.box((j*2.7+1.0, 3.2, i*2.7+(1.3 if j % 2 else 0)), (1.35, .16, .07), None, .02, creux=True)
            else:
                for i in range(-5, 6): s.box((i*1.5, 3.2, 0), (.06, .14, 8.4), None, .02, creux=True)
        s.sol = 3.15
    # --- bas du corps
    def jambes(s, bas='bas', botte='cuir', ecart=1.5, av=(0, 0), haut=8.2, revers=True, pied=1.):
        for c, z in ((1, av[0]), (-1, av[1])):
            h, g, a = A([1.25*c, 12.8, 0]), A([(ecart+.1)*c, 8.6, z*.6-.5]), A([ecart*1.08*c, 4.3, z+.2])
            s.tube([h, h*.45+g*.55+[.12*c, 0, 0], g], [1.45, 1.22, .92], bas, .3); s.tube([g, g*.5+a*.5+[.08*c, 0, .3], a], [.9, .92, .6], bas, .3)
            if botte:
                b = g+(a-g)*np.clip((8.6-haut)/4.3, 0, 1); s.tube([b, b*.4+a*.6+[0, 0, .15], a], [1.08, 1.02, .76], botte, .05)
                if revers: s.revol(b+[0, -.5, 0], unit(b-a), [(0, 1.12), (.9, 1.3)], botte, .05, rond=.12)
                s.tube([a+[0, -.2, .1], a+[.1*c, -.55, -1.0], a+[.22*c, -.72, -2.1*pied]], [.74, .68, .5], botte, .3); s.box(a+[.12*c, -1.05, -.85], (.68, .16, 1.7*pied), 'cuirnoir', .12)
            else:
                s.tube([a+[0, -.25, .1], a+[.1*c, -.5, -.9], a+[.2*c, -.8, -1.7]], [.55, .52, .42], 'peau', .3)
                for i in range(5): s.ell(a+[(.2+(i-2)*-.24)*c, -.88, -2.15+abs(i-1)*.08], (.15, .14, .28), 'peau', .1)
    def tronc(s, m, ventre=0., buste=0., carrure=1., taille=1., col=True):
        s.carrure = carrure; v = ventre
        s.revol((0, 0, 0), (0, 1, 0), [(11.4, 2.45+.5*v), (12.6, 2.6+.7*v), (14.4, 2.12*taille+1.2*v), (16.2, 2.35*taille+.8*v), (18.2, 2.75*carrure+.3*v), (19.6, 2.8*carrure), (20.6, 2.3*carrure), (21.2, 1.35)], m, .2, sz=.76, mod=lambda a, h: .06*np.sin(a*5+3*np.sin(h*1.7))*np.clip((17-h)/3, 0, 1))
        if v: s.ell((0, 14.4, -.9), (2.5+v, 2.7, 1.8+1.1*v), m, .9)
        for c in (1, -1):
            s.ell((3.0*carrure*c, 19.9, 0), (1.25, 1.15, 1.2), m, .7)
            if buste: s.ell((1.05*c, 18.3, -1.6), (1.1*buste, 1.05*buste, .95*buste), m, .6)
            elif not v: s.ell((1.2*c, 18.9, -1.35), (1.25, .9, .75), m, .7)
    def jupe(s, m, bas=3.4, haut=14.6, rb=5.0, rh=2.3, plis=9, amp=.42, sz=.86, ouvert=None, doub=None, ep=0., k=.15, graine=0, courbe=1.25, z=0.):
        """Robe, jupe ou pan de tunique : tombe de la taille avec des plis qui s'ouvrent vers le bas."""
        H = np.linspace(bas, haut, 9); t = (haut-H)/(haut-bas); pr = [(h, rh+(rb-rh)*x**(1/courbe) if courbe > 1 else rh+(rb-rh)*x) for h, x in zip(H, t)]
        def mod(a, h):
            x = np.clip((haut-h)/(haut-bas), 0, 1); w = fbm(np.stack([np.cos(a)*1.3+graine, np.sin(a)*1.3, h*.05], -1), 5)*4
            return amp*x**.7*((np.abs(np.sin(a*plis/2+w))**.7)*2-1.2)+.10*np.sin(h*2.1+a*3+w*2)*(1-x)*x*3
        o = None
        if ouvert: o = lambda a, h, r: (ouvert*(np.clip((haut-h)/(haut-bas), 0, 1)*.8+.2)-np.abs(a))*r*.7
        s.revol((0, 0, z), (0, 1, 0), pr, m, k, sz=sz, mod=mod, ouvert=o, doub=doub, ep=ep)
    def ceinture(s, m='cuir', y=14.5, r=2.35, boucle='or', larg=.38, sz=.8):
        s.revol((0, y-larg, 0), (0, 1, 0), [(0, r+.12), (2*larg, r+.06)], m, sz=sz, rond=.1)
        if boucle: s.box((0, y, -r*sz-.18), (.5, larg+.12, .14), boucle, .08); s.box((0, y, -r*sz-.3), (.25, larg-.15, .14), m, .05)
    def cape(s, m, doub, bas=3.7, haut=21.5, rb=6.2, rh=3.3, ouv=1.7, plis=9, amp=.5, dechire=0., graine=0, z=.5, ep=.42):
        def forme(p, a0, a1):
            x, y, zz = p[..., 0], p[..., 1], p[..., 2]; h = np.clip((y-bas)/(haut-bas), 0, 1); q = zz-z*(1-h)-.1; a = np.arctan2(x, q); w = fbm(np.stack([a*1.3+graine, y*.08, 0*a], -1), 5); ph = a*plis+5*w
            R = rh+(rb-rh)*(1-h)**1.25+amp*(np.abs(np.sin(ph))**.8*2-1)*(1-.6*h)+.12*np.sin(ph*2.3+y*.3)*(1-h); R = R*np.sqrt(np.clip(1-(np.clip(y-haut+3, 0, 3)/3.25)**2, .01, 1)); r = np.hypot(x*.95, q*1.08); b = bas+(dechire*2.6*bruit(np.stack([a*4+graine, 0*a, 0*a], -1), 8)**1.5 if dechire else .12*np.sin(ph))
            o = np.pi-ouv*(.62+.38*(1-h)); return np.maximum.reduce([(r-R-a1)*.65, (R+a0-r)*.65, (np.abs(a)-o)*r*.7, (b-y)*.75, y-haut])
        for a0, a1, mm in ((0, ep/2, m), (-ep/2, .03, doub)): s.pose((-rb-1.5, bas, -rb-1), (rb+1.5, haut, rb+2), lambda p: forme(p, a0, a1), mm)
    def mantelet(s, m, bas=18.2, haut=21.7, rb=4.5, rh=1.7, amp=.18, plis=11, sz=.78, dents=0, bord=None):
        mod = lambda a, h: amp*np.sin(a*plis/2*2+2*np.sin(a*2))*np.clip((haut-h)/(haut-bas), 0, 1)
        o = (lambda a, h, r: (bas+.75*np.abs(np.sin(a*dents/2))-h)*.8) if dents else None
        s.revol((0, 0, .05), (0, 1, 0), [(bas, rb), (bas+(haut-bas)*.45, rb*.93), (bas+(haut-bas)*.7, rb*.80), (bas+(haut-bas)*.88, rb*.60), (haut, rh)], m, .1, sz=sz, mod=mod, ouvert=o)
        if bord: s.anneau((0, bas+.1, .05), (0, 1, 0), rb+.05, .26, bord, .08, sz=sz, mod=lambda a: mod(a, bas))
    def col(s, m, r=1.65, y=21.2, ep=.45, z=-.15): s.anneau((0, y, z), (0, 1, 0), r, ep, m, .15, sz=.9)
    # --- bras et mains
    def bras(s, c, coude, main, m, large=1., poignet=1., mpoignet=None, avant='peau', retrousse=False, k=.35):
        """c : +1 pour le côté +x (à gauche de l'image vue de face), -1 pour l'autre. Rend la direction de l'avant-bras."""
        s.cote = c; e, g, p = A([3.05*s.carrure*c, 19.9, 0]), A(coude, float), A(main, float); d = unit(p-g)
        s.tube([e, (e+g)/2+[.1*c, 0, .1], g], [1.2*large, 1.05*large, .92*large], m, k)
        for i in range(3): s.anneau(g+(e-g)*(.12+.16*i), e-g+A([.5*(i-1), .3, 0]), .9*large, .16, m, .16)
        if retrousse: s.anneau(g+d*.9, d, .78*large, .3, m, .1); s.tube([g, g*.5+p*.5, p], [.72, .68, .44], avant, .1)
        else:
            q = p-d*.15; s.tube([g, g*.55+q*.45, q], [.92*large, .84*large, .62*large*poignet], m, .3)
            for i in range(2): s.anneau(g+(p-g)*(.14+.17*i), d+A([.3, 0, .3*(i-.5)]), .84*large, .13, m, .14)
            if poignet > 1.25: s.revol(p-d*2.2, d, [(0, .7), (1.2, .75*poignet), (2.3, 1.05*poignet)], m, .3, ep=0); s.revol(p-d*.9, d, [(0, .3), (1.05, .95*poignet)], 'noir', creux=True); s.tube([p-d*1.6, p], [.5, .45], avant)
            elif mpoignet: s.revol(p-d*1.0, d, [(0, .74*large), (1.0, .86*large)], mpoignet, rond=.12)
        s.tube([p-d*.3, p+d*.25], [.44, .46], avant, .1); return d
    def main(s, p, d, n, plie=.2, m='peau', c=None, pouce=.4, ecarte=.0, e=1.0, index=None):
        """p poignet, d sens des doigts, n vers où regarde la paume. Rend le creux de la main."""
        c = c or s.cote; p = A(p, float); d = unit(d); n = A(n, float); n = unit(n-d*(n@d)); l = np.cross(d, n)*c; e *= 1.12        # l : du côté du pouce
        s.ell(p+d*.85*e, (.30*e, .82*e, .72*e), m, .22, tour=np.stack([n, d, np.cross(n, d)], 1))
        for i, L in enumerate((.95, 1.05, 1., .82)):
            x = (1.5-i)*.37*e; b = p+d*(1.35-.05*abs(i-1))*e+l*x; q = plie if index is None or i else index; P = [b]; t = 0
            for lo, dt in ((.62, 72), (.45, 95), (.36, 62)):
                t += np.radians(dt)*q; P.append(P[-1]+(d*np.cos(t)+n*np.sin(t)+l*x*ecarte*.5)*lo*L*e)
            s.tube(P, A([.215, .2, .185, .15])*e, m, .07)
        b = p+d*.45*e+l*.5*e; s.tube([b, b+(l*.55+d*.45+n*.25)*.75*e, b+(l*(.75-.75*pouce)+d*(.95-.1*pouce)+n*(.2+.85*pouce))*1.05*e, b+(l*(.75-1.25*pouce)+d*(1.35-.3*pouce)+n*(.2+1.0*pouce))*1.2*e], A([.32, .27, .22, .17])*e, m, .14)
        return p+d*1.25*e+n*.62*e
    def tient(s, p, d, axe, m='peau', c=None, e=1.0, plie=.92):
        """Main fermée sur un manche dirigé selon « axe » ; rend le centre du manche."""
        c = c or s.cote; d = unit(d); axe = unit(axe); l = unit(axe-d*(axe@d)); n = np.cross(l, d)*c; return s.main(p, d, n, plie, m, c, pouce=.95, e=e)
    # --- tête
    def tete(s, tour=(0, 0, 0), c=(0, 24.6, -.55), e=1.17, age=0., fem=False, gros=0., yeux='ouverts', bouche='calme', nez=1., sourcil='poil', oreilles=True, visage=True, menton=1., fronce=0., regard=(0, 0)):
        T = s.T = s.L(A(c)-[0, .4*fem, 0], tour, e); s.regard = regard; s.yeux = yeux; s.age = age; s.fem = fem; g = gros
        s.tube([(0, 20.4, .1), (0, 21.8, -.05), T.P(0, -1.2, .5)], [1.25+.3*g, .95+.35*g-(.12 if fem else 0), 1.0+.3*g], 'peau', .4)
        T.ell((0, .65, .3), (1.78, 1.8, 2.05), 'peau'); T.ell((0, -.75, -.45), (1.32+.3*g-(.1 if fem else 0), 1.5, 1.35), 'peau', .8); T.ell((0, -2.0, -1.25), ((.42 if fem else .58)*menton+.3*g, .42*menton, .5*menton), 'peau', .55)
        if g: T.ell((0, -1.95, -.5), (1.2+.4*g, .6, 1.2), 'peau', .5)
        if not visage: return T
        T.ell((0, .45, -1.55), (1.25, .55, .35), 'peau', .5)                     # front
        for x in (1, -1):
            T.ell((.72*x, .12, -2.0), (.46, .3, .38), None, .32, True); T.ell((.98*x, -.55, -1.3), (.62+.15*g, .5+.1*g, .5), 'peau', .5)
            if age > .5: T.ell((1.05*x, -1.15, -1.55), (.3, .45, .22), None, .5, True)
            T.ell((.70*x, .08, -1.46), (.45, .42, .41), 'oeil' if yeux == 'ouverts' else 'peau')
            pl = .37 if yeux == 'ouverts' else -.02
            T.tube([(.30*x, .06+pl*.3, -1.74), (.50*x, .12+pl*.78, -1.90), (.88*x, .12+pl*.78, -1.83), (1.14*x, .02+pl*.2, -1.5)], [.08, .13, .13, .09], 'peau', .07)      # paupières
            T.tube([(.32*x, 0, -1.74), (.54*x, -.25, -1.85), (.87*x, -.25, -1.78), (1.12*x, -.02, -1.5)], [.07, .10+.05*age, .10+.05*age, .08], 'peau', .07)
            if fem or yeux != 'ouverts': T.tube([(.36*x, .05+pl*.35, -1.86), (.54*x, .06+pl*.76, -2.02), (.90*x, .06+pl*.76, -1.94), (1.2*x, .06+pl*.3, -1.58)], [.03, .055, .06, .03], 'cils')
            if sourcil: T.tube([(.3*x, .56-.2*fronce, -1.98), (.7*x, .72, -1.95), (1.22*x, .58+.08*fronce, -1.55)], A([.12, .13, .06])*(.75 if fem else 1.15+.3*age), sourcil, .04)
            if oreilles: T.ell((1.78*x, .0, .15), (.2, .52, .36), 'peau', .12, tour=(0, 25*x, 0)); T.ell((1.95*x, .05, .08), (.1, .3, .18), 'peau', .06, True)
        T.tube([(0, .42, -1.78), (0, -.1, -2.05), (0, -.62*(.5+.5*nez), -2.12-.3*nez)], [.17, .2, .27*(.6+.4*nez)], 'peau', .28)
        for x in (1, -1): T.ell((.22*x*(.6+.4*nez), -.68, -2.05-.08*nez), (.19, .16, .22), 'peau', .12); T.ell((.13*x, -.86, -2.2-.1*nez), (.07, .06, .09), 'bouche', 0, True)
        if bouche == 'ouverte':
            T.ell((0, -1.42, -1.95), (.46, .38, .6), 'bouche', .08, True); T.anneau((0, -1.42, -1.86), (0, .1, 1), .43, .11, 'levre', .06, sz=.85); T.box((0, -1.2, -1.72), (.3, .09, .1), 'dents', .04)
        else:
            u = {'calme': 0, 'sourire': .16, 'triste': -.13}[bouche]
            x, h, l = .62, -1.33, .8 if not fem else 1.
            T.tube([(-x, h+u, -1.62), (-.24, h+.05-u*.12, -1.9), (0, h+.01-u*.15, -1.94), (.24, h+.05-u*.12, -1.9), (x, h+u, -1.62)], A([.05, .105, .09, .105, .05])*l, 'levre', .05)
            T.tube([(-x*.8, h-.13+u*.75, -1.68), (0, h-.19-u*.2, -1.86), (x*.8, h-.13+u*.75, -1.68)], A([.05, .115, .05])*l, 'levre', .05)
            T.tube([(-x-.04, h-.05+u*1.1, -1.66), (-.3, h-.065-u*.05, -1.96), (0, h-.08-u*.15, -2.0), (.3, h-.065-u*.05, -1.96), (x+.04, h-.05+u*1.1, -1.66)], .035, 'bouche', 0)
        return T
    def cheveux(s, m, style='court', frange=True, sous=9):
        """sous : hauteur du chapeau, au-dessus de laquelle il n'y a plus de cheveux."""
        T = s.T; frange = frange and sous > 3
        def calotte(p, y0=.55, z0=-.95):
            q = (p-T.c)@T.M/T.e; r = np.linalg.norm((q-[0, .62, .36])/[1.98, 2.02, 2.2], axis=-1); an = np.arctan2(q[..., 0], q[..., 2]); d = (r-1)*1.9+.07*np.sin(an*22+q[..., 1]*2+3*fbm(q, 3))
            front = -(q[..., 2]-(z0+.25*np.abs(q[..., 0])**1.5-np.clip((q[..., 1]-1.35)*2.0, 0, 9)))     # dégage le visage
            return np.maximum.reduce([d, q[..., 1]-sous, np.minimum(front, 9), -(q[..., 1]-(-1.2 if style != 'tonsure' else -.5))])*T.e*.8
        b = 2.6*T.e
        if style == 'tonsure':
            
            for dy, R0, r0 in ((.15, 1.78, .42), (-.35, 1.8, .4)): T.anneau((0, .75+dy, .3), (0, 1, .42), R0, r0, m, .15, sz=1.1, mod=lambda a: .07*np.sin(a*21+dy*9))
            return
        s.pose(T.c-b, T.c+b, calotte, m, .05)
        R = np.random.RandomState(3)
        if frange and style in ('court', 'mi', 'long'):
            for x in np.linspace(-1.35, 1.35, 9): T.tube([(x*.7, 2.25, -.6), (x*1.0, 1.75, -1.65+.18*x*x), (x*1.12+.12, 1.0+.1*R.rand(), -1.93+.32*x*x)], [.3, .3, .1], m, .1)
        if style in ('mi', 'long'):
            L = 2.4 if style == 'mi' else 5.6
            for x in (1, -1):
                for i in range(7):
                    a = 1.28+i*.29; X, Z = 2.0*np.sin(a)*x, -.2+2.1*-np.cos(a)*1; P = [(X*.9, 1.1, Z*.9+.2), (X*1.05, -.6, Z*1.05+.25), (X*1.12+.2*x*R.rand(), -.6-L*.45, Z*1.0+.35), (X*(1.1+.12*R.rand()), -.7-L*(.85+.25*R.rand()), Z*.85+.35)]
                    if i == 0 and L > 3: P[-1] = (P[-1][0]*.95, P[-1][1], P[-1][2]-.7)
                    T.tube(P, [.38, .5, .46, .1], m, .14)
        if style == 'chignon':
            T.ell((0, 1.9, 1.9), (1.0, .95, .95), m, .15); T.anneau((0, 1.7, 1.6), (0, .6, .8), .8, .22, m, .1, torsade=9)
            for x in (1, -1): T.tube([(.1*x, 2.3, -1.0), (1.2*x, 1.55, -1.35), (1.85*x, .5, -.5), (1.6*x, .3, .8)], [.3, .38, .36, .25], m, .12)
        if style == 'tresses':
            for x in (1, -1):
                T.tube([(.08*x, 2.3, -1.0), (1.25*x, 1.4, -1.35), (1.9*x, .2, -.5)], [.3, .38, .36], m, .12)
                for i in range(9): T.ell(((1.95+.05*i-.02*i*i)*x+(.13 if i % 2 else -.13), -.3-.55*i, -.35-.13*i), (.36-.016*i, .42, .34-.012*i), m, .08, tour=(0, 0, 25 if i % 2 else -25))
                T.anneau((2.0*x, -5.1, -1.5), (0, 1, 0), .2, .1, 'rouge')
    def barbe(s, m, longueur=2., moustache=True, large=1.):
        T = s.T; R = np.random.RandomState(5); L = longueur
        for i, x in enumerate(np.linspace(-1, 1, 11)):
            c = 1-x*x; X = 1.55*x*large; P = [(X, -.75-.75*c, -.35-1.15*c), (X*1.02, -1.35-.85*c-.2*L*c, -.6-1.35*c), (X*(.95-.12*L), -1.6-.5*c-L*(.25+.45*c), -.75-1.35*c), (X*(.75-.12*L)+.15*(R.rand()-.5), -1.8-.4*c-L*(.35+.75*c), -.75-1.2*c)]
            T.tube(P, [.3, .42, .36+.03*L, .07], m, .16)
        if L > 2.5:
            for i in range(9): x = (i-4)*.28; T.tube([(x, -2.2, -1.95), (x*1.2+.1*np.sin(i*5), -2.6-L*.3, -2.05), (x*.8+.12*np.sin(i*3), -2.4-L*(.75+.2*R.rand()), -1.85)], [.3, .33, .07], m, .1)
        T.tube([(.45, -1.72, -1.72), (0, -1.8, -1.85), (-.45, -1.72, -1.72)], [.2, .28, .2], m, .1)
        if moustache: s.moustache(m)
    def moustache(s, m, L=1.):
        for x in (1, -1): s.T.tube([(.04*x, -1.06, -2.12), (.45*x, -1.16, -2.02), (.85*x*L, -1.36, -1.62), (1.05*x*L, -1.32+.4*(L-1), -1.4)], [.17, .23, .16, .04], m, .06)
    def capuche(s, m, doub='noir', ouv=(1.45, 2.0), pointe=.6, large=1.):
        T = s.T
        def f(p, e0, e1):
            q = (p-T.c)@T.M/T.e; h = q-[0, .45, .45]; h = h-np.stack([0*h[..., 0], 0*h[..., 0], pointe*np.clip(h[..., 1]-.6, 0, 3)*.5], -1); r = np.linalg.norm(h/(A([2.52, 2.75, 2.7])*large), axis=-1); pl = .05*np.sin(q[..., 1]*4+q[..., 2]*2)
            d = np.maximum((r-1)*2.2-e1+pl, e0-(r-1)*2.2-pl); o = np.hypot(q[..., 0]/ouv[0], (q[..., 1]+.1)/ouv[1])-1; tr = np.where(q[..., 2] < -.3, -o*1.2, -9); return np.maximum.reduce([d, tr, -(q[..., 1]+3.0)])*T.e*.8
        b = 3.6*T.e*large; s.pose(T.c-b, T.c+b, lambda p: f(p, 0, .26), m, .05); s.pose(T.c-b, T.c+b, lambda p: f(p, -.16, .03), doub)
        T.anneau((0, -.1, -1.45*large), (0, 0, 1), 1.0, .2, m, .15, sx=ouv[0]*1.03, sz=ouv[1]*1.02)
    def chapeau(s, m, bord=3.6, haut=2.4, r=1.95, ruban=None, pointe=False, releve=0., tour=(0, 0, 0), y=1.25, tombe=.25, ep=.17, casse=0.):
        """Chapeau à bord ; pointe=True pour un chapeau conique (casse : la pointe retombe)."""
        T = s.T; C = s.L(T.P(0, y, .15), T.M@rotation(tour), T.e)
        def fb(p):
            q = (p-C.c)@C.M/C.e; ra = np.hypot(q[..., 0], q[..., 2]*.97); an = np.arctan2(q[..., 0], q[..., 2]); u = np.clip((ra-r)/(bord-r), 0, 1.2); h = -tombe*u**1.5+releve*np.abs(np.sin(an))**2*u**2*2.2+.09*np.sin(an*5)*u
            d = np.abs(q[..., 1]-h)-ep; return np.hypot(np.maximum(d+.08, 0), np.maximum(ra-bord+.08, 0))*C.e*.85+np.minimum(np.maximum(d, ra-bord)+.08, 0)*C.e*.85-.08*C.e
        b = (bord+1.2)*C.e; s.pose(C.c-b, C.c+b, fb, m)
        if pointe: C.tube([(0, 0, 0), (0, haut*.4, .1), (casse*.35, haut*.75, .35), (casse, haut*(1-.12*abs(casse)), .9)], [r, r*.62, r*.32, .1], m, .15, n=30); C.revol((0, -.05, 0), (0, 1, 0), [(0, r+.04), (haut*.22, r*.86)], m, .1); [C.anneau((0.05*casse, haut*x, .1), (.2*(-1)**i, 1, .15), r*(1-.95*x), .13, m, .15) for i, x in enumerate((.33, .5, .62))]
        else: C.revol((0, -.05, 0), (0, 1, 0), [(0, r), (haut*.6, r*.95), (haut*.88, r*.86), (haut, r*.6)], m, .1, mod=lambda a, h: -.12*np.exp(-(a/.4)**2)*np.clip(h-haut*.5, 0, 1), rond=.12)
        if ruban: C.revol((0, .12, 0), (0, 1, 0), [(0, r+.1), (.6, r*.96+.08)], ruban, rond=.05)
        return C
    def habille(s, m, ep, cond, lo, hi, k=0.):
        """Couche d'étoffe qui épouse ce qui est déjà sculpté, là où cond(p) < 0."""
        lo, hi = A(lo, float), A(hi, float); sl, p = s.zone(lo, hi); d = s.d[sl].copy(); e = np.maximum.reduce([d-ep, cond(p)*.8, *[np.maximum(lo[i]-p[..., i], p[..., i]-hi[i]) for i in range(3)]]).astype(np.float32)
        s.m[sl] = np.where(e < d, s.id(m), s.m[sl]); s.d[sl] = np.minimum(d, e)
    # --- petits accessoires
    def lanterne(s, c, e=1.):
        s.mat('vitre', 'lueur', 'ffd070'); O = s.L(c, None, e); O.anneau((0, 0, 0), (0, 0, 1), .5, .1, 'noirci'); O.revol((0, -1.35, 0), (0, 1, 0), [(0, 1.15), (.35, .75), (.85, .25)], 'noirci'); O.revol((0, -3.2, 0), (0, 1, 0), [(0, .72), (1.9, .72)], 'vitre'); O.revol((0, -3.65, 0), (0, 1, 0), [(0, 1.05), (.5, .95)], 'noirci', rond=.08)
        for i in range(6): a = i*np.pi/3; O.tube([(.82*np.cos(a), -3.3, .82*np.sin(a)), (.82*np.cos(a), -1.2, .82*np.sin(a))], .12, 'noirci')
        s.lum(O.P(0, -2.2, 0), (1, .62, .22), 3.6*e)
    def cloche(s, c, M=None, e=1., m='or'):
        O = s.L(c, M, e); O.revol((0, -2.6, 0), (0, 1, 0), [(0, 1.75), (.25, 1.62), (.9, 1.2), (1.9, .98), (2.4, .72), (2.62, .2)], m, rond=.08); O.revol((0, -2.7, 0), (0, 1, 0), [(0, 1.45), (.5, 1.2), (1.6, .7)], 'noir', creux=True); O.anneau((0, -2.45, 0), (0, 1, 0), 1.66, .12, m); O.anneau((0, -.95, 0), (0, 1, 0), 1.0, .08, m)
        O.tube([(0, -.6, 0), (0, -2.6, 0)], [.1, .12], 'noirci'); O.ell((0, -2.75, 0), (.36,)*3, 'noirci'); return O
    def corde(s, pts, r=.22, m='corde', tours=0): L = np.linalg.norm(np.diff(A(pts, float), axis=0), axis=1).sum(); s.tube(pts, r, m, .03, n=6*len(pts), anneaux=(L/.55, .05))
    def chaine(s, pts, r=.3):
        P = A(pts, float); t = np.r_[0, np.cumsum(np.linalg.norm(np.diff(P, axis=0), axis=1))]; n = int(t[-1]/(r*1.35)); u = np.linspace(0, t[-1], n+1); Q = np.stack([np.interp(u, t, P[:, i]) for i in range(3)], 1)
        for i in range(n): d = unit(Q[i+1]-Q[i]); s.anneau((Q[i]+Q[i+1])/2, unit(np.cross(d, (0, .3, 1) if i % 2 else (1, .2, .1))), r, r*.32, 'fer', sz=1.)
    def rouleau(s, a, b, r=.45, m='papier'): d = unit(A(b, float)-a); s.tube([a, b], r, m); s.ell(a, (r*.5,)*3, 'noir', creux=True); s.ell(b, (r*.5,)*3, 'noir', creux=True)
    def oiseau(s, c, M, e=1., m='plumes', ventre='ventre', bec='or'):
        O = s.L(c, M, e); O.ell((0, 0, 0), (.95, 1.75, .95), m, tour=(18, 0, 0)); O.ell((0, .1, -.42), (.75, 1.35, .7), ventre, .1, tour=(18, 0, 0)); O.ell((0, 1.95, -.55), (.72, .72, .78), m, .35); O.tube([(0, 1.95, -1.15), (0, 1.9, -1.6), (0, 1.5, -1.75)], [.26, .2, .04], bec, .05)
        for x in (1, -1):
            O.ell((.36*x, 2.12, -1.08), (.17,)*3, 'or'); O.ell((.38*x, 2.13, -1.19), (.11,)*3, 'noir'); O.tube([(.8*x, 1.1, -.3), (1.05*x, -.1, .25), (.6*x, -2.2, 1.1)], [.42, .62, .12], m, .08, anneaux=(7, .04)); O.tube([(.35*x, -1.4, -.3), (.38*x, -2.0, -.45)], [.35, .16], ventre, .1)
            for k in (-.18, 0, .18): O.tube([(.38*x+k, -2.05, -.4), (.38*x+k*1.6, -2.2, -.85)], [.13, .07], bec)
        O.box((0, -2.2, 1.15), (.55, 1.1, .14), m, .1, tour=(28, 0, 0), k=.15)
    def plume(s, a, b, m, larg=.5, courbe=(0, 0, .5), hampe='os'):
        a, b = A(a, float), A(b, float); mi = (a+b)/2+A(courbe); ax = unit(b-a); M = repere(ax)
        s.tube([a, a*.55+mi*.45, mi, mi*.4+b*.6, b], A([.05, .55, .9, .7, .08])*larg*.5, m, .03, n=24, anneaux=(13, .03)); s.tube([a-ax*.5, a, mi, b], [.05, .08, .07, .03], hampe)
    def rose(s, c, r, m, axe=(0, 1, 0)):
        O = s.L(c, repere(axe), r)
        for k, (R0, n, y) in enumerate(((.95, 5, 0), (.68, 4, .22), (.4, 3, .42))):
            for i in range(n): a = 2*np.pi*(i/n+k*.13); O.ell((R0*.55*np.sin(a), y*.7, R0*.55*np.cos(a)), (.5*R0+.1, .5, .22), m, .05, tour=repere((0, 1, 0), (np.sin(a), 0, np.cos(a)))@rotation((-28+12*k, 0, 0)))
        O.ell((0, .3, 0), (.32, .5, .32), m, .05)
    def bougie(s, c, h=1.8, r=.42, flamme=True):
        O = s.L(c); O.revol((0, 0, 0), (0, 1, 0), [(0, r*1.05), (h, r)], 'cire', mod=lambda a, y: .06*np.sin(a*3+1)*np.sin(a*5), rond=.08); O.tube([(r*.9, h*.95, 0), (r*1.02, h*.45, 0)], [.1, .13], 'cire', .05)
        if flamme: O.tube([(0, h, 0), (0, h+.25, 0)], .05, 'noir'); O.tube([(0, h+.3, 0), (0, h+.65, 0), (.03, h+1.35, 0)], [.17, .28, .03], 'flamme'); s.lum(c+A([0, h+.7, 0]), (1, .55, .18), 2.6)
    def lum(s, c, coul, portee): s.lumieres = getattr(s, 'lumieres', [])+[(A(c, float), A(coul, float), portee)]
    def livre(s, c, M, larg=1.3, haut=1.7, ouvert=False, m='cuir', ep=.35):
        O = s.L(c, M)
        if ouvert:
            for x in (1, -1): O.box((x*larg*.95, 0, .02), (larg, haut, .1), m, .05, tour=(0, 12*x, 0)); O.box((x*larg*.9, 0, -.2), (larg*.88, haut*.92, .17), 'papier', .1, tour=(0, 12*x, 0)); 
            s.motif('papier', lambda p, n, O=O: lignes(O, p, larg, haut), (.32, .24, .17))
        else: O.box((0, 0, 0), (larg, haut, ep), m, .08); O.box((larg*.1, 0, 0), (larg*.95, haut*.93, ep*.72), 'papier', .03); O.box((-larg*.97, 0, 0), (.12, haut, ep), m, .1)
    def motif(s, m, f, coul): s.motifs.append((m, f, lin(coul)))
def lignes(O, p, larg, haut):
    q = (p-O.c)@O.M/O.e; return ((np.abs(q[:, 1]) < haut*.75) & (np.abs(q[:, 0]) > .22*larg) & (np.abs(q[:, 0]) < larg*1.55) & (np.abs(q[:, 2]) < 1) & ((q[:, 1]/.34) % 1 < .4) & (bruit(np.stack([q[:, 0]*4, np.floor(q[:, 1]/.34)*7, 0*q[:, 0]], -1), 3) > .3))*.75

def relief(v, p, M):
    h = np.zeros(len(p)); rid = lambda a: 1-np.abs(2*a-1); T = v.T
    F = {'peau': lambda q: .015*fbm(q*6, 5)+(.05*v.age*rid(fbm(q*[1.2, 3.5, 1.2], 7)) if getattr(v, 'age', 0) > .4 else 0), 'tissu': lambda q: .035*fbm(q*[5, 2, 5], 8)+.05*fbm(q*1.2, 4), 'laine': lambda q: .12*fbm(q*4.5, 8), 'velours': lambda q: .04*fbm(q*1.5, 8), 'soie': lambda q: .03*fbm(q*[3, .8, 3], 8),
         'cuir': lambda q: .07*fbm(q*3, 4)+.04*rid(fbm(q*2, 9)), 'cheveux': lambda q: .11*fbm(q*[7, 1.1, 7], 3), 'metal': lambda q: .025*fbm(q*2.5, 9), 'or_': lambda q: .03*fbm(q*3, 9), 'bois': lambda q: .10*fbm(q*[5, .7, 5], 3)+.05*rid(fbm(q*[2, .3, 2], 6)), 'pierre': lambda q: .16*fbm(q*2.2, 4), 'terre': lambda q: .22*fbm(q*3, 4),
         'papier': lambda q: .04*fbm(q*2, 4), 'os': lambda q: .05*fbm(q*3, 6), 'corde': lambda q: .10*fbm(q*6, 9), 'cire': lambda q: .03*fbm(q*2, 9), 'feuille': lambda q: .07*fbm(q*4, 9), 'plume': lambda q: .12*fbm(q*[6, 1.6, 6], 2)}
    for n, z in M.items():
        f = F.get(v.PAL[n][2])
        if f and z.any(): h[z] = f(p[z])
    return h

def peindre(v, p):
    N = v.normale(p); q = p-N*(np.clip(v.lit(v.d, p), -.4, .4)[:, None]+.1); m = v.m[tuple(np.clip(np.round((q-v.o)/v.pas).astype(int), 0, v.n-1).T)]; noms = {n: k for n, k in v.noms.items() if n}; M = {n: m == k for n, k in noms.items()}
    e = .05; h0 = relief(v, p, M); G = np.stack([relief(v, p+d, M)-h0 for d in np.eye(3)*e], -1)/e; G -= N*(G*N).sum(-1, keepdims=True); n = N-G*.7; n /= np.linalg.norm(n, axis=-1, keepdims=True)
    if not hasattr(v, 'ext'): v.ext = nd.distance_transform_edt(v.d > 0).astype(np.float32)*v.pas
    ao = np.zeros(len(p))
    for h, w in ((.35, .28), (.8, .30), (1.7, .24), (3.4, .18)): ao += w*np.clip((v.lit(v.ext, p+N*h)+.05)/h, 0, 1)
    def ombre(L, dur=7):
        r = np.ones(len(p)); t = .35
        while t < 15: r = np.minimum(r, np.clip(.2+dur*v.lit(v.ext, p+N*.22+L*t)/t, 0, 1)); t += .45
        return r
    K, F, B, V = unit((.55, .85, -.85)), unit((-.8, .3, -.6)), unit((-.3, .5, .9)), unit((.1, .25, -1)); oK = ombre(K); oK = np.where(np.logical_or.reduce([M[n] for n in M if v.PAL[n][2] in ('peau', 'oeil')] or [oK < 0]), .42+.58*oK, oK); dif = lambda L, w=.14: np.clip(((n@L)+w)/(1+w), 0, 1)
    lum = ((.55+.45*n[:, 1])*ao**1.2)[:, None]*[.66, .70, .80]+(dif(K)*oK)[:, None]*[1.20, 1.08, .90]+(dif(F)*ao)[:, None]*[.30, .32, .40]+(dif(B)*ao)[:, None]*[.34, .38, .50]
    spec = lambda L, k: np.clip(n@unit(L+V), 0, 1)**k
    a = np.zeros((len(p), 3)); tot = np.zeros(len(p)); g1, g2 = fbm(p*.8, 31), fbm(p*3.5, 37); br = np.zeros(len(p)); met = np.zeros(len(p), bool)
    for nom, k in noms.items():
        lo, hi, ty, vu = v.PAL[nom]; sig = .5 if ty in ('lueur', 'oeil') or nom in ('cils', 'levre', 'poil') else .8; b = np.argwhere(v.m == k)
        if not len(b): continue
        l0 = np.maximum(b.min(0)-4, 0); l1 = b.max(0)+5; z = np.all((q > v.o+l0*v.pas) & (q < v.o+l1*v.pas), 1)
        if not z.any(): continue
        w = nd.map_coordinates(nd.gaussian_filter((v.m[tuple(slice(i, j) for i, j in zip(l0, l1))] == k).astype(np.float32), sig), ((q[z]-v.o)/v.pas-l0).T, order=1, mode='nearest')**1.6
        c = {'peau': .4, 'oeil': .2, 'metal': .3, 'or_': .3, 'tissu': .42, 'velours': .45, 'soie': .35, 'email': .4, 'laine': .6, 'cire': .4}.get(ty, 1.); t = np.clip(.62+c*(.9*(g1[z]-.5)+.8*(g2[z]-.5))+np.clip(h0[z]*2.5-.1, -.15, .25), 0, 1); a[z] += (lo+(hi-lo)*t[:, None])*w[:, None]; tot[z] += w
        br[M[nom]] = BRILLE.get(ty, 0); met |= M[nom] & (ty in ('metal', 'or_'))
    a /= np.maximum(tot, 1e-4)[:, None]
    def mix(z, c, t): z = z & (np.asarray(t) > 0); a[z] = a[z]*(1-t[z, None])+A(c)*t[z, None]
    ty = lambda *t: np.logical_or.reduce([M[n] for n in M if v.PAL[n][2] in t]+[np.zeros(len(p), bool)])
    cr = np.clip((1-ao)*1.2-.2, 0, .6); mix(ty('peau'), lin((.58, .30, .23)), cr*.6); mix(ty('os', 'papier', 'cire'), lin((.45, .30, .17)), cr); mix(ty('metal', 'or_'), lin((.22, .16, .12)), cr*1.2)
    if v.T is not None and 'peau' in M:
        l = (p-v.T.c)@v.T.M/v.T.e; G = lambda x, y, z, r: np.exp(-(((np.abs(l[:, 0]) if x else l[:, 0])-x)**2+(l[:, 1]-y)**2+(l[:, 2]-z)**2)/r**2); pe = M['peau']; f = getattr(v, 'teint', 1.)
        mix(pe, lin((.80, .36, .30)), f*np.clip(.42*G(1.0, -.55, -1.6, .55)+.42*G(0, -.65, -2.45, .4)+.25*G(1.9, 0, 0, .5), 0, .5)); mix(pe, lin((.52, .27, .24)), .30*G(.7, -.12, -1.9, .42)*(1+v.age)*.7)
        barbe = getattr(v, 'rase', 0)
        if barbe: mix(pe, lin((.36, .30, .28)), barbe*np.clip((-.75-l[:, 1])*2, 0, 1)*np.clip((-l[:, 2]-.2)*2, 0, 1)*(.6+.8*(g2-.3)))
        for x in (1, -1):
            u = l-[.70*x, .08, -1.46]; r = np.linalg.norm(u, axis=1); u /= np.maximum(r, 1e-3)[:, None]; g = unit((v.regard[0], v.regard[1], -1)); co = u@g; z = M.get('oeil', pe & False) & (r < .7)
            mix(z, lin((.62, .50, .46)), np.clip((.72-co)*2.2, 0, .8)); mix(z, lin(v.iris), np.where(co > .80, .95, 0)); mix(z, (.004, .004, .006), np.where(co > .935, 1., 0)); mix(z, (1.3, 1.3, 1.3), np.where(u@unit(g+[.28, .3, 0]) > .985, 1., 0))
    mix(ty('pierre', 'terre'), lin((.36, .44, .20)), np.clip((fbm(p*.7, 71)-.5)*5+n[:, 1]*.4-.2, 0, .75)*((p[:, 1] > 2.9) & (getattr(v, 'mousse', True))))
    z = ty('tissu', 'laine', 'velours', 'soie', 'cuir') & (p[:, 1] < 7) & (getattr(v, 'crotte', True)); mix(z, lin((.38, .30, .22)), np.clip((5.6-p[:, 1])/3.2+(g1-.55)*1.2, 0, .5))
    for mm, f, c in v.motifs:
        if mm in M:
            z = M[mm]
            if z.any(): t = np.zeros(len(p)); t[z] = sum(np.asarray(f(p[z]+o, N[z]), float) for o in A([(1, 1, 1), (-1, -1, 1), (-1, 1, -1), (1, -1, -1)])*.028)/4; mix(z, c, t)
    c = a*lum*.92+(br*(spec(K, 26)*oK+.35*spec(F, 14)+.3*spec(B, 10)*ao))[:, None]*np.where(met[:, None], a*1.5+.12, .75)
    R = n*2*(n@V)[:, None]-V; ciel = np.clip(R[:, 1]*.5+.5, 0, 1)**2*ao; c += np.where(met, .6*ciel, 0)[:, None]*a+np.where(ty('verre', 'soie', 'oeil'), .12*ciel, 0)[:, None]
    for P, coul, r in getattr(v, 'lumieres', []):
        d = P-p; l = np.linalg.norm(d, axis=1); c += (np.exp(-(l/r)**2)*np.clip(.35+.65*(n*d).sum(1)/np.maximum(l, .01), 0, 1))[:, None]*coul*(a+.05)*2.2
    c = np.clip(c/(1+.12*c), 0, 1)**(1/1.75)
    for n_, z in M.items():
        if v.PAL[n_][2] == 'lueur': c[z] = v.PAL[n_][3]
    return c
