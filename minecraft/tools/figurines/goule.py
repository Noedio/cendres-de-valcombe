from lisse import *
def sculpte(v):
    """La Goule : squelette desséché, crâne cornu, linceul déchiré."""
    v.cou = 21.5
    # --- socle
    def dis(y0, y1, r, a=0.18): return lambda p: np.hypot(np.maximum(np.hypot(p[..., 0], p[..., 2])-(r-a), 0), np.maximum(np.abs(p[..., 1]-(y0+y1)/2)-((y1-y0)/2-a), 0))-a
    D = lambda y0, y1, r, m, a=.18: v.pose((-r, y0, -r), (r, y1, r), dis(y0, y1, r, a), m)
    D(0, 1.1, 9.0, 'pierre', .3); D(1.0, 2.5, 8.4, 'email'); D(.95, 1.35, 8.75, 'or'); D(2.3, 2.85, 8.8, 'or', .25)
    for i in range(16):
        a = i*np.pi/8+.2; v.ell((8.45*np.cos(a), 1.83, 8.45*np.sin(a)), (.33,)*3, 'or')
    v.pose((-8.3, 2, -8.3), (8.3, 4, 8.3), lambda p: np.maximum(np.hypot(p[..., 0], p[..., 2])-8.2, p[..., 1]-(2.8+1.0*fbm(p*[.45, 0, .45], 3)+.35*bruit(p*[1.6, 0, 1.6], 9)))*.7, 'terre')
    R = np.random.RandomState(4)
    for i in range(46):
        a, r = R.rand()*6.283, 7.4*np.sqrt(R.rand()); q = .15+.42*R.rand()**2; v.ell((r*np.cos(a), 3.4, r*np.sin(a)), (q*1.4, q, q*1.1), 'pierre', .1, tour=(R.rand()*40, R.rand()*180, 0))
    # stèle brisée, crâne et ossements
    v.box((5.6, 5.0, 3.6), (1.7, 2.4, .5), 'pierre', .15, (7, -28, 9), bruite=.5); v.box((-5.9, 4.0, 2.8), (1.3, 1.2, .5), 'pierre', .15, (-12, 30, -20), bruite=.5)
    crane(v, np.array([-5.0, 4.75, -3.9]), .52, (8, 24, 10), petit=True)
    v.tube([(2.4, 3.6, -7.0), (4.2, 3.75, -6.2), (5.6, 3.7, -4.9)], [.28, .2, .28], 'os'); v.ell((2.3, 3.7, -7.2), (.4, .36, .3), 'os', .1); v.ell((5.8, 3.75, -4.7), (.4, .36, .36), 'os', .1)
    # --- jambes
    for s in (1, -1):
        X = lambda *P: [(x*s, y, z) for x, y, z in P]
        v.tube(X((1.45, 12.4, .3), (2.1, 10.4, -1.3), (2.45, 8.7, -2.5)), [1.35, 1.15, .72], 'chair', .4)
        v.tube(X((1.9, 11.8, -.9), (2.6, 10.2, -1.9), (2.7, 9.1, -2.6)), [.5, .62, .3], 'chair', .45)     # vaste externe
        v.ell(X((2.5, 8.45, -2.75))[0], (.82, .9, .78), 'chair', .35)                                    # rotule
        v.tube(X((2.5, 8.2, -2.4), (2.55, 6.6, -1.0), (2.35, 4.7, .2)), [.7, .56, .46], 'chair', .35)
        v.tube(X((2.4, 8.0, -1.8), (2.6, 6.9, -.3), (2.4, 4.9, .5)), [.4, .62, .25], 'chair', .4)        # mollet
        v.tube(X((2.5, 8.2, -3.0), (2.6, 6.4, -1.6), (2.4, 4.8, -.3)), [.25, .2, .2], 'chair', .25)       # tibia
        v.ell(X((2.35, 4.3, .5))[0], (.55, .6, .75), 'chair', .4)
        v.tube(X((2.35, 4.4, .1), (2.5, 4.35, -1.4), (2.6, 3.95, -2.5)), [.55, .55, .5], 'chair', .4)
        for o in (-.75, -.05, .65):
            v.tube(X((2.55+o*.5, 4.15, -2.1), (2.6+o*1.1, 4.25, -3.1), (2.65+o*1.4, 3.75, -3.9)), [.36, .33, .28], 'chair', .22)
            v.tube(X((2.65+o*1.4, 3.85, -3.8), (2.65+o*1.5, 3.8, -4.4), (2.65+o*1.55, 3.4, -4.9)), [.27, .2, .04], 'griffe', .05)
    # --- tronc
    v.ell((0, 12.6, .2), (2.2, 1.5, 1.5), 'chair', .5)
    for s in (1, -1): v.tube([(2.1*s, 13.4, .5), (2.15*s, 13.3, -.6), (1.2*s, 12.2, -1.3)], [.5, .48, .3], 'chair', .4)  # crêtes iliaques
    v.tube([(0, 12.6, .3), (0, 14.8, .35), (0, 16.6, 0)], [1.5, 1.2, 1.7], 'chair', .6)
    v.ell((0, 18.0, -.4), (2.75, 2.9, 1.95), 'creux', .5); v.ell((0, 20.0, -.4), (2.9, 1.3, 1.7), 'chair', .7)
    for s in (1, -1):
        for i in range(7):
            y = 19.9-i*.78; w = 2.75+.42*np.sin((i+1)/7*np.pi)-(.35 if i > 5 else 0); f = 1.0 if i < 5 else .72
            v.tube([(.9*s, y+.7, 1.6), (w*s, y+.35, .3), (w*.86*s, y-.35, -1.5), (w*.45*s*(2-f), y-.62+i*.05, -2.45), (.32*s+(1-f)*2.6*s, y-.3+(1-f)*-.6, -2.62)], [.24, .27, .27, .25, .2], 'chair', .16)
        v.tube([(.35*s, 20.5, -2.0), (1.8*s, 20.9, -2.1), (3.4*s, 21.0, -1.2)], [.34, .26, .34], 'chair', .25)      # clavicules
        v.ell((1.5*s, 19.4, -2.0), (1.2, .75, .45), 'chair', .6)                                                 # pectoral desséché
        v.tube([(.55*s, 15.4, -1.3), (.6*s, 14.2, -1.15), (.45*s, 12.8, -1.25)], [.42, .4, .3], 'chair', .35)
    v.tube([(0, 20.4, -2.25), (0, 18.6, -2.65), (0, 16.6, -2.45)], [.42, .36, .26], 'chair', .3)
    # --- bras
    def bras(e, c, p, s):
        e, c, p = map(np.array, (e, c, p)); m = (e+c)/2; q = (c+p)/2
        v.ell(e, (1.15, 1.1, 1.1), 'chair', .5); v.tube([e, m+[.15*s, 0, -.25], c], [.95, .85, .58], 'chair', .4)
        v.tube([e+(c-e)*.25+[0, 0, -.5], m+[0, 0, -.65], c], [.3, .5, .25], 'chair', .35); v.ell(c, (.62, .66, .62), 'chair', .35)
        v.tube([c, c*.7+p*.3+[.12*s, .1, 0], p], [.6, .66, .4], 'chair', .35)
        for o in (-.22, .22): v.tube([c+[o, 0, -.1], q+[o*1.3, .28, -.2], p+[o, .25, 0]], [.2, .24, .13], 'chair', .2)
    def doigt(P, r=.33):
        P = np.array(P, float); v.tube(P[:4], [r*1.05, r, r*.95, r*.8], 'chair', .16)
        for a in P[1:3]: v.ell(a, (r*1.22,)*3, 'chair', .15)
        v.tube([P[3], P[4], P[5]], [r*.82, r*.62, .03], 'griffe', .04)
    bras((4.1, 20.1, -.9), (6.9, 17.0, -2.4), (6.6, 19.5, -6.6), 1)
    v.ell((6.6, 20.0, -7.5), (1.05, .6, 1.0), 'chair', .4, tour=(-18, 0, 0))
    for dx, L in ((-.85, .9), (-.28, 1.05), (.32, 1.02), (.88, .85)):
        x = 6.6+dx; b = dx*.5; doigt([(x, 20.2, -8.1), (x+b*.7, 21.1, -9.2*1+.15*(1-L)*10), (x+b*1.3, 20.9, -10.4*L-.4*(1-L)), (x+b*1.5, 20.0, -11.1*L), (x+b*1.5, 19.2, -11.4*L), (x+b*1.3, 18.2, -11.2*L)])
    doigt([(5.7, 19.8, -7.2), (4.8, 19.5, -7.9), (4.3, 18.9, -8.6), (4.1, 18.3, -9.0), (4.1, 17.7, -9.2), (4.3, 17.0, -9.2)], .35)
    bras((-4.1, 20.1, -.9), (-6.7, 15.5, -.4), (-7.0, 11.4, -2.7), -1)
    v.ell((-7.05, 10.6, -3.1), (.55, 1.0, .95), 'chair', .4, tour=(15, 0, 0))
    for dz, L in ((-.75, .95), (-.25, 1.05), (.25, 1.0), (.72, .85)):
        z = -3.2+dz; b = dz*.45; doigt([(-7.1, 10.0, z-.2), (-7.35, 9.0-.2*L, z+b-.3), (-7.3, 8.9-1.1*L, z+b*1.6-.45), (-7.05, 8.9-2.0*L, z+b*1.8-.5), (-6.9, 8.9-2.7*L, z+b*1.8-.5), (-6.6, 8.9-3.7*L, z+b*1.7-.45)])
    doigt([(-6.8, 10.8, -3.8), (-6.2, 10.1, -4.5), (-5.9, 9.3, -4.9), (-5.8, 8.6, -5.0), (-5.75, 8.0, -5.0), (-5.6, 7.2, -4.9)], .34)
    # --- pagne et corde
    def pagne(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]; t = (12.9-y)/7; f = -2.0-.5*t+.28*np.sin(x*3.4+t*1.2)*np.clip(t*1.5, .2, 1)+.05*x*x
        bas = 5.9+1.5*bruit(np.stack([x*1.9, 0*x, 0*x], -1), 4)+.5*bruit(np.stack([x*6, 0*x, 0*x], -1), 6)
        return np.maximum.reduce([(np.abs(z-f)-.14)*.8, np.abs(x)-(1.25+.35*t), y-13, bas-y])
    v.pose((-1.8, 5.8, -3.2), (1.8, 13, -1.2), pagne, 'sang')
    def corde(dy): 
        def f(p):
            a = np.arctan2(p[..., 2], p[..., 0]); r = np.hypot(p[..., 0]/2.5, (p[..., 2]-.05)/1.95)*2.2-2.2
            return np.hypot(r, p[..., 1]-13.0-dy-.14*p[..., 0])-.27-.05*np.sin(a*34+dy*6)
        return f
    for dy in (-.24, .24): v.pose((-3, 12, -2.6), (3, 14, 2.6), corde(dy), 'corde')
    v.ell((1.2, 13.1, -2.1), (.5, .45, .4), 'corde', .1); v.tube([(1.2, 13, -2.2), (1.45, 11.4, -2.75), (1.3, 9.8, -2.9)], [.22, .2, .2], 'corde', anneaux=(9, .035)); v.tube([(1.1, 13, -2.2), (.75, 12.0, -2.75), (.8, 11, -2.9)], [.2, .19, .19], 'corde', anneaux=(6, .035))
    # --- linceul
    def linceul(p):
        x, y, z = p[..., 0], p[..., 1], p[..., 2]; h = np.clip((y-3)/18.5, 0, 1); a = np.arctan2(x, z-(.4-1.4*h))
        w = fbm(np.stack([a*1.6, y*.12, 0*a], -1), 5); ph = a*8.5+5*w+.05*y
        pli = (np.abs(np.sin(ph/1))**.8*2-1)*.5*(1-.55*h)+.22*np.sin(ph*2.3+y*.25)*(1-h)
        R = 3.75+3.3*(1-h)**1.4+pli; r = np.hypot(x*(.93-.1*h), z-(.4-1.4*h))
        o = 2.0+.16*np.sin(y*.7)+.1*np.sin(y*1.9)
        q = np.stack([a*5, 0*a, 0*a], -1); bas = 3.5+3.0*bruit(q, 8)**1.6+.9*bruit(q*4, 12)
        trou = (fbm(p*[.55, .33, .55], 21)-.70)*5; trou = np.where((y < 13) & (y > 4.5), trou, -1)
        return np.maximum.reduce([(np.abs(r-R)-.2)*.62, (np.abs(a)-o)*r*.7, (bas-y)*.7, y-21.4, trou*.5])
    v.pose((-9, 3, -8.5), (9, 21.6, 9), linceul, 'linceul')
    pl = lambda p, f: (np.abs(np.sin(p[..., 0]*f+p[..., 2]*f*.8+2.5*fbm(p*.3, 2)*2))-.5)*.32
    for s in (1, -1):                 # épaules et manches déchirées
        e, b = np.array([3.6*s, 20.6, -.7]), np.array([(6.1 if s > 0 else -5.9), (17.7 if s > 0 else 17.0), (-2.0 if s > 0 else -.7)])
        def manche(p, e=e, b=b, s=s):
            ab = b-e; t = ((p-e)@ab)/(ab@ab); u = np.clip(t, 0, 1); q = p-e-u[..., None]*ab; ang = np.arctan2(q[..., 2], q[..., 1]); r = np.linalg.norm(q, axis=-1)
            bord = (t-(.78+.42*bruit(np.stack([ang*2.2, 0*ang, 0*ang], -1), 5+s)))*np.linalg.norm(ab)
            pli = .16*np.sin(t*13+3*np.sin(ang))+.1*np.sin(ang*5)
            return np.maximum(np.maximum((r-1.75-.12*u-pli), -(r-1.35))*.75, bord*.6)
        v.pose(np.minimum(e, b)-2.2, np.maximum(e, b)+2.2, manche, 'linceul', .15)
    for K, (dy, rr) in enumerate(((0, 1.0), (.95, .8), (1.75, .62))):       # col en plis superposés
        P = np.array([(-3.5, 20.9, -2.0), (-3.3, 21.4, .1), (-1.9, 21.7, 1.6), (0, 21.8, 2.0), (1.9, 21.7, 1.6), (3.3, 21.4, .1), (3.5, 20.9, -2.0)])*[1-.1*K, 1, 1-.12*K]+[0, dy*.75, -.35*K]
        v.tube(P, np.array([.45, .8, .95, 1.0, .95, .8, .45])*rr, 'linceul', .22, anneaux=(7+K*2, .07))
    # --- cou et tête
    v.tube([(0, 20.6, -.4), (0, 22, -1.3), (0, 23.4, -2.2)], [1.15, .85, .95], 'chair', .5)
    for s in (1, -1): v.tube([(.4*s, 20.8, -2.0), (.85*s, 22.2, -2.0), (1.5*s, 23.8, -2.2)], [.24, .3, .26], 'chair', .2)
    v.tube([(0, 20.9, -1.8), (0, 22.4, -2.3), (0, 23.2, -2.9)], [.32, .36, .3], 'chair', .2, anneaux=(6, .04))
    crane(v, np.array([0, 25.3, -3.0]), 1.0, (-4, 0, 0))

def crane(v, c, e, tour, petit=False):
    Ro = rotation(tour).T
    P = lambda x, y, z: c+e*(np.array([x, y, z])@Ro)
    L = lambda *q: [P(*a) for a in q]; E = lambda p, r, m, k=0., cr=False: v.ell(P(*p), np.array(r)*e, m, k*e, cr, tour if not cr or True else 0)
    T = lambda q, r, m, k=0., **o: v.tube(L(*q), np.array(r)*e, m, k*e, **o)
    E((0, .75, .45), (2.2, 2.1, 2.65), 'os'); E((0, .5, -1.0), (1.85, 1.75, 1.6), 'os', .6); E((0, -1.1, -1.7), (1.25, 1.2, 1.15), 'os', .7)
    for s in (1, -1):
        E((2.35*s, .35, -.7), (.55, 1.0, 1.1), None, .5, True)                                         # tempes
        T([(.3*s, .5, -2.75), (1.15*s, 1.02, -2.7), (2.05*s, 1.3, -1.75)], [.32, .4, .32], 'os', .3)       # arcade
        T([(1.0*s, -.75, -2.45), (1.75*s, -.6, -1.9), (2.2*s, -.35, -.6), (2.1*s, -.2, .4)], [.4, .42, .27, .3], 'os', .3)   # pommette
        T([(1.95*s, .8, -1.7), (1.95*s, 0, -1.75), (1.75*s, -.6, -1.9)], [.3, .24, .35], 'os', .2)
    for s in (1, -1):
        E((.98*s, .12, -2.45), (.68, .6, 1.0), 'noir', .15, True)
        if not petit: E((.95*s, .02, -1.75), (.3, .22, .6), 'lueur')
        v.tube(L((.2*s, -.55, -2.9), (.3*s, -1.0, -2.95)), np.array([.13, .24])*e, 'noir') if False else None
        T2 = L((.16*s, -.45, -3.0), (.3*s, -1.02, -3.0)); a, b = T2
        v.pose(np.minimum(a, b)-.5*e, np.maximum(a, b)+.5*e, lambda p, a=a, b=b: (lambda h: np.linalg.norm(p-a-h[..., None]*(b-a), axis=-1)-(.12+.13*h)*e)(np.clip(((p-a)@(b-a))/((b-a)@(b-a)), 0, 1)), 'noir', .08*e, True)
    T([(0, .55, -2.6), (0, .0, -2.95), (0, -.4, -3.0)], [.3, .22, .13], 'os', .15)
    if petit:
        for i in range(-3, 4): T([(i*.34, -1.9, -2.55+.06*i*i), (i*.34, -2.35, -2.5+.06*i*i)], [.17, .13], 'dent', .05)
        return
    E((0, -2.75, -1.5), (1.15, .75, 1.3), 'noir', .1, False)
    # Mâchoire ouverte
    for s in (1, -1):
        T([(1.85*s, -.7, -.1), (1.8*s, -2.2, -.45), (1.45*s, -3.2, -1.5), (.6*s, -3.62, -2.6), (0, -3.68, -2.8)], [.3, .4, .4, .42, .48], 'os', .25)
        T([(1.75*s, -.5, -1.1), (1.7*s, -1.8, -1.0), (1.55*s, -2.9, -1.2)], [.42, .4, .4], 'chair', .2)      # muscle de la mâchoire
        for x, l, r in ((.21, .62, .2), (.6, .55, .19), (1.0, 1.15, .23), (1.36, .5, .18)):
            z = -2.72+.42*x*x; T([(x*s, -1.75, z), (x*s, -1.9-l*.6, z-.08), (x*s*.97, -1.95-l, z+.05)], [r, r*.85, .05 if l > 1 else .1], 'dent', .04)
            z2 = -2.72+.42*x*x; l2 = .95 if .5 < x < .7 else .5; T([(x*s*1.02, -3.42+.1*x, z2), (x*s, -3.2+l2*.8, z2-.02)], [r*.95, .05 if l2 > .9 else .12], 'dent', .04)
        T([(1.55*s, 2.1, .3), (3.1*s, 2.75, .7), (4.5*s, 4.0, .6), (4.75*s, 5.5, -.5), (3.9*s, 6.5, -1.9)], [.98, .86, .66, .42, .06], 'corne', .3, n=40, anneaux=(15, .055))
        E((1.6*s, 2.0, .3), (1.15, .75, 1.15), 'os', .4)

PAL = {'pierre': ((.20, .20, .22), (.50, .49, .49)), 'terre': ((.10, .075, .06), (.29, .22, .165)), 'or': ((.42, .26, .08), (.95, .72, .32)), 'email': ((.22, .015, .03), (.50, .05, .065)),
       'os': ((.42, .34, .23), (.86, .79, .64)), 'dent': ((.50, .40, .24), (.90, .84, .67)), 'chair': ((.22, .195, .165), (.52, .47, .375)), 'creux': ((.10, .05, .05), (.24, .12, .11)),
       'griffe': ((.03, .025, .025), (.20, .16, .14)), 'noir': ((.01, .005, .008), (.05, .02, .025)), 'linceul': ((.035, .028, .04), (.135, .108, .13)), 'sang': ((.17, .012, .02), (.43, .05, .05)),
       'corde': ((.24, .165, .09), (.56, .43, .26)), 'corne': ((.07, .02, .018), (.42, .075, .05)), 'lueur': ((1, .25, .06), (1, .36, .1))}
def peindre(v, p):
    N = v.normale(p); q = p-N*.12; m = v.m[tuple(np.clip(np.round((q-v.o)/v.pas).astype(int), 0, v.n-1).T)]
    noms = {k: n for n, k in v.noms.items()}; M = {n: m == v.noms.get(n, 255) for n in PAL}
    # reliefs fins : gradient d'un bruit propre à chaque matière
    def relief(p):
        h = np.zeros(len(p))
        def add(n, f):
            z = M[n]; h[z] += f(p[z]) if z.any() else 0
        rid = lambda a: 1-np.abs(2*a-1)
        for n in ('chair', 'creux'): add(n, lambda q: .10*rid(fbm(q*[1.3, 3.2, 1.3], 2))+.045*fbm(q*7, 5))
        for n in ('os', 'dent'): add(n, lambda q: .06*fbm(q*3, 6)-.10*np.clip((rid(fbm(q*.9, 14))-.965)*40, 0, 1)); 
        add('corne', lambda q: .07*fbm(q*[5, 5, 5], 3)); add('pierre', lambda q: .16*fbm(q*2.2, 4)); add('terre', lambda q: .22*fbm(q*3, 4))
        add('linceul', lambda q: .05*fbm(q*[5, 1.5, 5], 8)); add('sang', lambda q: .05*fbm(q*[5, 1.5, 5], 8))
        add('or', lambda q: .04*fbm(q*3, 9)); add('corde', lambda q: .06*fbm(q*6, 9)); return h
    e = .05; h0 = relief(p); G = np.stack([relief(p+d)-h0 for d in np.eye(3)*e], -1)/e; G -= N*(G*N).sum(-1, keepdims=True)
    n = N-G*.75; n /= np.linalg.norm(n, axis=-1, keepdims=True)
    # occlusion : distance au vide mesurée le long de la normale ; ombre portée : marche vers la lumière
    if not hasattr(v, 'ext'): v.ext = nd.distance_transform_edt(v.d > 0).astype(np.float32)*v.pas
    ext = v.ext
    ao = np.zeros(len(p))
    for h, w in ((.35, .30), (.8, .30), (1.7, .28), (3.4, .22)): ao += w*np.clip((v.lit(ext, p+N*h)+.05)/h, 0, 1)
    def ombre(L, dur=7):
        r = np.ones(len(p)); t = .35
        while t < 16: r = np.minimum(r, np.clip(.12+dur*v.lit(ext, p+N*.22+L*t)/t, 0, 1)); t += .4
        return r
    u = lambda *a: np.array(a)/np.linalg.norm(a)
    K, F, B = u(.55, .85, -.75), u(-.8, .3, -.55), u(-.3, .5, .9); V = u(.1, .25, -1)
    dif = lambda L, w=.12: np.clip(((n@L)+w)/(1+w), 0, 1)
    ciel = (.55+.45*n[:, 1])*ao**1.25
    lum = ciel[:, None]*[.60, .66, .80]+(dif(K)*ombre(K))[:, None]*np.array([1.22, 1.08, .88])+(dif(F)*ao)[:, None]*[.20, .25, .36]+(dif(B)*ao)[:, None]*[.34, .38, .52]
    spec = lambda L, k: np.clip(n@((L+V)/np.linalg.norm(L+V)), 0, 1)**k
    # couleurs
    a = np.zeros((len(p), 3)); br = np.zeros(len(p))
    g1, g2 = fbm(p*.8, 31), fbm(p*3.5, 37); cav = np.clip((h0-.03)*3, -.1, .3)
    tot = np.zeros(len(p))
    for nom, k in v.noms.items():                 # passage doux d'une matière à l'autre
        w = v.lit(nd.gaussian_filter((v.m == k).astype(np.float32), .9 if nom != 'lueur' else .5), q)**1.5
        lo, hi = map(np.array, PAL[nom]); t = np.clip(.5+1.3*(g1-.5)+.9*(g2-.5)+cav, 0, 1); a += (lo+(hi-lo)*t[:, None])*w[:, None]; tot += w
    a /= np.maximum(tot, 1e-4)[:, None]
    for nom, z in M.items():
        if not z.any(): continue
        br[z] = {'or': 1.1, 'email': .55, 'os': .16, 'dent': .4, 'griffe': .5, 'corne': .3, 'chair': .13, 'pierre': .05}.get(nom, 0)
    mix = lambda z, c, t: a.__setitem__(z, a[z]*(1-t[z, None])+np.array(c)*t[z, None])
    cr = 1-ao; mix(M['os'] | M['dent'], (.20, .115, .06), np.clip(cr*1.15-.12, 0, .8)); mix(M['chair'], (.22, .075, .08), np.clip(cr*1.2-.15, 0, .75))
    mix(M['chair'], (.25, .24, .29), np.clip((fbm(p*1.1, 51)-.56)*3.5, 0, .5)); mix(M['chair'], (.34, .06, .06), np.clip((fbm(p*2.1, 57)-.63)*6, 0, .6))      # veines et plaies
    mix(M['corne'], (.05, .03, .03), np.clip((p[:, 1]-28.6)/3.2, 0, .9)); mix(M['linceul'], (.20, .15, .11), np.clip((8.5-p[:, 1])/7+(g1-.5), 0, .65)); mix(M['sang'], (.09, .05, .04), np.clip((8.5-p[:, 1])/5+(g1-.5), 0, .6))
    dedans = M['linceul'] & (np.einsum('ij,ij->i', N, np.stack([p[:, 0], 0*p[:, 0], p[:, 2]-.2], -1)) < -.8) & (p[:, 1] < 20); mix(dedans, (.27, .03, .04), np.full(len(p), .8))
    mix(M['pierre'] | M['terre'], (.13, .19, .07), np.clip((fbm(p*.7, 71)-.5)*5+n[:, 1]*.4-.2, 0, .75)*(p[:, 1] > 2.9))
    prox = np.zeros(len(p))
    for s in (1, -1): prox += np.exp(-np.linalg.norm(p-[.98*s, 25.3, -5.1], axis=1)**2/.4)
    c = a*lum*.86+(br*(spec(K, 26)*ombre(K)*1.0+.35*spec(F, 14)+.3*spec(B, 10)*ao))[:, None]*np.where(M['or'][:, None], [1, .78, .4], [1, .95, .88])
    c += a*np.where(M['or'], .35*np.clip(n[:, 1]*.5+.5, 0, 1), 0)[:, None]+(prox*1.0)[:, None]*[1, .16, .04]*(a+.08)
    c = c/(1+.12*c); c = np.clip(c, 0, 1)**(1/1.75); c[M['lueur']] = (1, .42, .12)
    return c
