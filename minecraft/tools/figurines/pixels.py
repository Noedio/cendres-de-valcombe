"""Personnages joueurs en vrai style Minecraft : un skin de 64 px dessiné au pixel, et des pièces en cubes d'un pixel.

    python3 -B pixels.py <dossier assets/valcombe> [rôle…]        (moins d'une seconde par rôle ; numpy et pillow)

Sortie : textures/entity/role/<rôle>.png, puis pour la tête et chaque main items/, models/item/ et textures/item/personnage/.
Repère : +x = main droite du personnage, y vers le haut, il regarde vers -z. L'unité est le pixel du skin.
"""
import json, os, sys, zlib
import numpy as np
from PIL import Image

# ---------------------------------------------------------------------------
# Couleurs : une teinte, et des tons plus sombres et froids ou plus clairs et chauds
# ---------------------------------------------------------------------------
C = dict(
    acier='a9b2bd', acier_f='707a88', or_='f0b93a', noir='17141c', blanc='ece7da', rouge='b5222b', rouge_f='6f1420', peau='dca27c', peau_f='b97a59',
    bleu='2c3f9e', bleu_f='1d2a70', etoile='ffd95a', violet='54307a', violet_f='361d54', lilas='9a5bc4', vert='5e9a2f', vert_f='3f6d22', peau_v='86a94c', peau_vf='5f8035',
    gris='b9b7b4', os='e2d8bd', os_f='b7a785', chair='8f867b', suie='2b2530', braise='ff6a1e', braise_c='ffd23c', corne='9c2a24', corne_f='3b1518',
    bois='7b5230', cuir='6a4329', oeil='f4f4f0', iris='3a6fb0', jaune='e8c94a', serpent='4fc23a')
RGB = {k: np.array([int(v[i:i+2], 16) for i in (0, 2, 4)], float) for k, v in C.items()}
FIXES = {'noir', 'braise', 'braise_c', 'oeil', 'iris', 'etoile'}         # sans grain : yeux, fentes, étoiles

def ton(c, n):
    """n = -2…2. Sombre vers le bleu, clair vers le jaune, comme les textures de Minecraft."""
    q = RGB[c]*(1+.115*n)+np.array([2., 0, -4.])*n
    return q.clip(0, 255)

# ---------------------------------------------------------------------------
# Skin
# ---------------------------------------------------------------------------
BOITES = {'tete': (0, 0, 8, 8, 8), 'corps': (16, 16, 8, 12, 4), 'bd': (40, 16, 4, 12, 4), 'bg': (32, 48, 4, 12, 4), 'jd': (0, 16, 4, 12, 4), 'jg': (16, 48, 4, 12, 4)}
DESSUS = {'tete': (32, 0), 'corps': (16, 32), 'bd': (40, 32), 'bg': (48, 48), 'jd': (0, 32), 'jg': (0, 48)}
TOUR = ('droite', 'avant', 'gauche', 'arriere')
class Skin:
    def __init__(s, role):
        s.im = np.zeros((64, 64, 4), np.uint8); s.h = np.random.default_rng(zlib.crc32(role.encode()))
    def zone(s, m, f, sur=False):
        u, v, l, h, p = BOITES[m]
        if sur: u, v = DESSUS[m]
        x, y, a, b = {'droite': (0, p, p, h), 'avant': (p, p, l, h), 'gauche': (p+l, p, p, h), 'arriere': (2*p+l, p, l, h), 'haut': (p, 0, l, p), 'bas': (p+l, 0, l, p)}[f]
        return s.im[v+y:v+y+b, u+x:u+x+a]
    def met(s, z, i, j, c, n=0):
        if c not in FIXES: n += s.h.choice((-.5, 0, 0, .5))
        z[i, j] = (*np.round(ton(c, n)).astype(int), 255)
    def pan(s, m, f, c, y0=0, y1=99, sur=False, plis=0, ombre=1.):
        """Un pan de tissu : plis verticaux, plus sombre sur les bords et vers le bas."""
        z = s.zone(m, f, sur); h, l = z.shape[:2]
        for i in range(max(0, y0), min(h, y1)):
            for j in range(l):
                n = .5-ombre*1.3*i/max(h-1, 1)
                if j in (0, l-1): n -= .5
                if plis and (j+(i > 7)) % plis == 0: n -= 1
                s.met(z, i, j, c, n)
    def habille(s, m, c, y0=0, y1=99, sur=False, plis=0, faces=TOUR, ombre=1.):
        for f in faces: s.pan(m, f, c, y0, y1, sur, plis, ombre)
        if y0 <= 0: s.pan(m, 'haut', c, sur=sur, ombre=.3)
        if y1 >= 12: s.pan(m, 'bas', c, sur=sur, ombre=1.6)
    def dessin(s, m, f, lignes, P, y0=0, sur=False):
        z = s.zone(m, f, sur)
        for i, L in enumerate(lignes):
            for j, c in enumerate(L):
                if c in P:
                    q = P[c]; q, n = q if isinstance(q, tuple) else (q, 0); s.met(z, y0+i, j, q, n)
    def bandeau(s, m, c, y, sur=False, n=0):
        for f in TOUR:
            z = s.zone(m, f, sur)
            for j in range(z.shape[1]): s.met(z, y, j, c, n)

# ---------------------------------------------------------------------------
# Pièces en cubes
# ---------------------------------------------------------------------------
class Cubes(dict):
    """(x, y, z) entiers -> (couleur, ton). Le cube (x, y, z) va de x à x+1, etc."""
    def boite(s, x0, x1, y0, y1, z0, z1, c, n=0, creux=False):
        for x in range(x0, x1):
            for y in range(y0, y1):
                for z in range(z0, z1):
                    if creux and x0 < x < x1-1 and z0 < z < z1-1 and y < y1-1: continue
                    if c is None: s.pop((x, y, z), None)
                    else: s[x, y, z] = (c, n)
        return s
    def face(s, lignes, P, x0, y1, z):
        """Un dessin vu de face : la colonne de gauche est à la droite du personnage."""
        for i, L in enumerate(lignes):
            for j, c in enumerate(L):
                if c in P: q = P[c]; s[x0-j, y1-i, z] = q if isinstance(q, tuple) else (q, 0)
        return s

POSES = {'tete': (lambda P: np.stack([P[..., 0]*1.6+8, (P[..., 1]+1)*1.6, P[..., 2]*1.6+8], -1)),
         'main': (lambda P: np.stack([P[..., 0]+8, 6.5-P[..., 2], P[..., 1]+9], -1))}
def modele(R, role, piece, cubes, bascule=0):
    """Une face par rectangle visible, toutes les couleurs dans une texture d'un pixel par cube."""
    h = np.random.default_rng(zlib.crc32((role+piece).encode())); K = np.array(list(cubes)); bas, haut = K.min(0), K.max(0)
    teinte = {}
    for k, (c, n) in cubes.items():
        n += 0 if c in FIXES else h.choice((-.5, 0, 0, .5)); teinte[k] = np.round(ton(c, n)).astype(np.uint8)
    rects = []
    for a in range(3):
        b, c = [i for i in range(3) if i != a]
        for sens in (-1, 1):
            for p in range(bas[a], haut[a]+1):
                vu = set()
                for k in cubes:
                    if k[a] == p and tuple(k[i]+(sens if i == a else 0) for i in range(3)) not in cubes: vu.add((k[b], k[c]))
                while vu:
                    u, v = min(vu); l = 1
                    while (u, v+l) in vu: l += 1
                    H = 1
                    while all((u+H, v+q) in vu for q in range(l)): H += 1
                    vu -= {(u+i, v+j) for i in range(H) for j in range(l)}; rects.append((a, sens, p, b, c, u, v, H, l))
    rects.sort(key=lambda r: (-r[7], -r[8])); cote = 32
    while True:                                             # rangement en étagères
        x = y = ligne = 0; places = []
        for r in rects:
            if x+r[8] > cote: x, y, ligne = 0, y+ligne, 0
            places.append((x, y)); x += r[8]; ligne = max(ligne, r[7])
        if y+ligne <= cote: break
        cote *= 2
    im = np.zeros((cote, cote, 3), np.uint8); E = []; pose = POSES['tete' if piece == 'tete' else 'main']
    axes = pose(np.eye(3))-pose(np.zeros((1, 3)))
    for (a, sens, p, b, c, u, v, H, l), (tx, ty) in zip(rects, places):
        for i in range(H):
            for j in range(l):
                k = [0]*3; k[a], k[b], k[c] = p, u+i, v+j; im[ty+i, tx+j] = teinte[tuple(k)]
        d, f = np.zeros(3), np.zeros(3); d[a] = f[a] = p+(sens > 0); d[b], d[c], f[b], f[c] = u, v, u+H, v+l
        N = axes[a]*sens; m = int(np.abs(N).argmax()); nom = (('west', 'east'), ('down', 'up'), ('north', 'south'))[m][int(N[m] > 0)]
        q = np.array([pose(d), pose(f)]); q0, q1 = q.min(0), q.max(0)
        # coins de la face dans l'ordre de Minecraft : haut gauche puis bas droite de la texture, et leur place dans la nôtre
        X0, Y0, Z0, X1, Y1, Z1 = *q0, *q1
        coins = dict(north=((X1, Y1, Z0), (X0, Y1, Z0), (X1, Y0, Z0)), south=((X0, Y1, Z1), (X1, Y1, Z1), (X0, Y0, Z1)), west=((X0, Y1, Z0), (X0, Y1, Z1), (X0, Y0, Z0)),
                     east=((X1, Y1, Z1), (X1, Y1, Z0), (X1, Y0, Z1)), up=((X0, Y1, Z0), (X1, Y1, Z0), (X0, Y1, Z1)), down=((X0, Y0, Z1), (X1, Y0, Z1), (X0, Y0, Z0)))[nom]
        inv = lambda w: ((np.array(w)-pose(np.zeros(3)))@np.linalg.inv(axes))
        uv = [(tx+w[c]-v, ty+w[b]-u) for w in map(inv, coins)]; k = 16/cote
        F = {'texture': '#t'}
        if abs(uv[1][1]-uv[0][1]) > .5:                   # texture couchée : on la redresse dans l'image plutôt que d'user de rotation
            bloc = im[ty:ty+H, tx:tx+l].copy(); F['_t'] = bloc.transpose(1, 0, 2)
            uv = [(q[1]-ty, q[0]-tx) for q in uv]; F['_uv'] = uv
        else: F['uv'] = [uv[0][0]*k, uv[0][1]*k, uv[1][0]*k, uv[2][1]*k]
        E.append({'from': q0.round(3).tolist(), 'to': q1.round(3).tolist(), 'faces': {nom: F}})
    couches = [e for e in E if '_t' in next(iter(e['faces'].values()))]
    if couches:                                             # seconde moitié de l'image pour les faces redressées
        B = sorted(couches, key=lambda e: -next(iter(e['faces'].values()))['_t'].shape[0]); x = y = ligne = 0; g = np.zeros((cote*4, cote, 3), np.uint8)
        for e in B:
            F = next(iter(e['faces'].values())); t = F.pop('_t'); hh, ll = t.shape[:2]
            if x+ll > cote: x, y, ligne = 0, y+ligne, 0
            g[y:y+hh, x:x+ll] = t; uv = F.pop('_uv'); F['uv'] = [x+uv[0][0], y+uv[0][1]+cote, x+uv[1][0], y+uv[2][1]+cote]; x += ll; ligne = max(ligne, hh)
        n = cote*2
        while n < cote+y+ligne: n *= 2
        t = np.zeros((n, n, 3), np.uint8); t[:cote, :cote] = im; t[cote:, :cote] = g[:n-cote]
        for e in E:
            F = next(iter(e['faces'].values())); r = 16/n if e in couches else cote/n; F['uv'] = [q*r for q in F['uv']]
        im = t
    M = {'textures': {'t': f'valcombe:item/personnage/{role}_{piece}', 'particle': f'valcombe:item/personnage/{role}_{piece}'}, 'elements': E}
    if bascule:                                             # l'objet pivote autour de la main
        t = np.radians(bascule); w = np.array([0, -1.5, 1.]); r = np.array([w[0], w[1]*np.cos(t)-w[2]*np.sin(t), w[1]*np.sin(t)+w[2]*np.cos(t)]); M['display'] = {k: {'rotation': [bascule, 0, 0], 'translation': (w-r).round(3).tolist()} for k in ('thirdperson_righthand', 'thirdperson_lefthand')}
    ecrit = lambda f, o: json.dump(o, open(f'{R}/{f}', 'w'), separators=(',', ':'))
    for e in E: F = next(iter(e['faces'].values())); F['uv'] = [round(float(q), 5) for q in F['uv']]
    ecrit(f'models/item/personnage_{role}_{piece}.json', M); ecrit(f'items/personnage_{role}_{piece}.json', {'model': {'type': 'minecraft:model', 'model': f'valcombe:item/personnage_{role}_{piece}'}})
    Image.fromarray(im).save(f'{R}/textures/item/personnage/{role}_{piece}.png', optimize=True); return len(E)

# ---------------------------------------------------------------------------
# Les rôles
# ---------------------------------------------------------------------------
def templier(k):
    k.habille('tete', 'acier')
    k.habille('corps', 'blanc', plis=0); k.habille('corps', 'acier', 0, 1)
    k.dessin('corps', 'avant', ['...rr...', '...rr...', '.rrrrrr.', '.rrrrrr.', '...rr...', '...rr...', '...rr...'], {'r': 'rouge'}, 1)
    k.bandeau('corps', 'cuir', 9); k.dessin('corps', 'avant', ['gg'.center(8, '.')], {'g': 'or_'}, 9)
    k.pan('corps', 'arriere', 'blanc', sur=True, plis=3); k.dessin('corps', 'arriere', ['...rr...', '...rr...', '.rrrrrr.', '...rr...', '...rr...', '...rr...'], {'r': 'rouge'}, 2, True)
    for m in ('bd', 'bg'):
        k.habille(m, 'acier_f'); [k.met(k.zone(m, f), i, j, 'acier_f', 1) for f in TOUR for i in range(4, 9) for j in range(4) if (i+j) % 2]
        k.habille(m, 'acier', 0, 4, True, ombre=2.); k.habille(m, 'acier', 8, 12, True); k.bandeau(m, 'or_', 8, True)
    for m in ('jd', 'jg'):
        k.habille(m, 'acier_f'); k.habille(m, 'acier', 7); k.habille(m, 'blanc', 0, 7, True, plis=3); k.bandeau(m, 'rouge', 6, True); k.bandeau(m, 'acier', 7, n=1)
    t = Cubes().boite(-5, 5, 0, 9, -5, 5, 'acier', creux=True).boite(-4, 4, 9, 10, -4, 4, 'acier', 1)
    for y in (0, 8): t.boite(-5, 5, y, y+1, -5, 5, 'acier_f', creux=True)
    t.boite(-5, 5, 6, 7, -5, 5, 'or_', creux=True)
    t.face(['....gg....']*2+['gggggggggg', 'NNNNggNNNN', '....gg....', '..N.gg.N..', '....gg....', '..N.gg.N..', '....gg....'], {'g': 'or_', 'N': 'noir'}, 4, 8, -5)
    t.boite(-1, 1, 0, 9, -6, -5, 'or_', 1)
    e = Cubes().boite(0, 1, 0, 1, -2, 2, 'cuir').boite(0, 1, 0, 1, 2, 3, 'or_', 1).boite(0, 1, -3, 4, -3, -2, 'or_').boite(0, 1, 0, 1, -17, -3, 'acier', 1).boite(0, 1, -1, 0, -16, -3, 'acier', -1).boite(0, 1, 1, 2, -16, -3, 'acier', 0)
    b = Cubes(); F = ['oooooooooo', 'obbbrrbbbo', 'obbbrrbbbo', 'orrrrrrrro', 'orrrrrrrro', 'obbbrrbbbo', 'obbbrrbbbo', 'obbbrrbbbo', '.obbrrbbo.', '.obbrrbbo.', '..obrrbo..', '...oooo...']
    b.face(F, {'o': 'or_', 'b': 'blanc', 'r': 'rouge'}, 4, 6, -5); b.face(F, {'o': 'bois', 'b': 'bois', 'r': 'bois'}, 4, 6, -4)
    return dict(tete=(t, 0), droite=(e, 40), gauche=(b, 0))

def sorciere(k):
    P = {'v': 'peau_v', 'f': 'peau_vf', 'N': 'noir', 'j': 'jaune', 'g': 'gris', 'l': ('peau_vf', 1), 'n': ('peau_v', 1), 'r': ('peau_vf', -2)}
    k.habille('tete', 'gris', plis=2); k.pan('tete', 'avant', 'peau_v', ombre=.5); k.pan('tete', 'bas', 'peau_vf')
    k.dessin('tete', 'avant', ['gggggggg', 'gvvvvvvg', 'gNNvvNNg', 'gjNvvNjg', 'gvvnnvvg', 'gfvnnvfg', 'grrrrrrg', '.vvffvv.'], P)
    k.habille('corps', 'violet', plis=3); k.habille('corps', 'vert', 0, 4, True, ombre=.5)
    for f in TOUR: z = k.zone('corps', f, True); [k.met(z, 4, j, 'vert_f') for j in range(z.shape[1]) if j % 3 != 1]; [k.met(z, 5, j, 'vert_f', -1) for j in range(z.shape[1]) if j % 3 == 0]
    k.bandeau('corps', 'cuir', 8); k.dessin('corps', 'avant', ['gg'.center(8, '.')], {'g': 'or_'}, 8)
    for m in ('bd', 'bg'):
        k.habille(m, 'violet', plis=3); k.habille(m, 'peau_v', 10); k.habille(m, 'violet_f', 7, 10, True); k.bandeau(m, 'lilas', 9, True); k.habille(m, 'vert', 0, 2, True, ombre=.3)
        for f in TOUR: z = k.zone(m, f); [k.met(z, 11, j, 'noir') for j in (0, 2)]
    for m in ('jd', 'jg'): k.habille(m, 'violet', plis=3); k.habille(m, 'violet_f', 9, 11); k.bandeau(m, 'lilas', 10); k.habille(m, 'noir', 11)
    t = Cubes()
    for x0, x1, z0, z1 in ((-8, 8, -6, 6), (-6, 6, -8, 8), (-7, 7, -7, 7)): t.boite(x0, x1, 8, 9, z0, z1, 'violet_f')
    t.boite(-5, 5, 9, 11, -5, 5, 'lilas').boite(-2, 2, 9, 12, -6, -5, 'or_').boite(-1, 1, 10, 11, -6, -5, 'violet_f', -1).boite(-4, 4, 11, 13, -4, 4, 'violet').boite(-3, 3, 13, 15, -3, 4, 'violet').boite(-2, 2, 15, 17, -1, 4, 'violet', 1).boite(-3, 0, 17, 18, 1, 4, 'violet', 1).boite(-5, -2, 17, 18, 2, 4, 'violet', 1).boite(-6, -5, 16, 17, 2, 4, 'violet')
    t.boite(-1, 1, 3, 5, -6, -4, 'peau_v', .5).boite(-1, 1, 2, 3, -7, -5, 'peau_v', 1)
    for c in (-1, 1):
        a = (4, 5) if c > 0 else (-5, -4)
        t.boite(*a, -4, 8, -3, 4, 'gris').boite(*a, -4, -2, -3, -1, None).boite(*a, -4, -3, 2, 4, None)
    t.boite(-4, 4, -5, 8, 4, 5, 'gris', -1); [t.pop((x, -5, 4)) for x in (-4, -1, 2)]
    s = Cubes()
    for i, (x, y) in enumerate(((0, -5), (0, -4), (1, -3), (1, -2), (0, -1), (0, 0), (-1, 1), (-1, 2), (0, 3), (0, 4))): s.boite(x-1, x+1, y, y+1, -2, 0, 'serpent', (i % 3)-1)
    s.boite(-1, 1, 4, 6, -5, 0, 'serpent', 1); s[0, 5, -4] = s[-1, 5, -4] = ('noir', 0); s[0, 4, -6] = s[0, 4, -7] = ('rouge', 1)
    return dict(tete=(t, 0), droite=(s, 0))

def goule(k):
    P = {'o': 'os', 'f': 'os_f', 'N': 'noir', 'r': 'braise', 'j': 'braise_c', 'd': ('os', 1.5)}
    k.habille('tete', 'os', ombre=1.4)
    k.dessin('tete', 'avant', ['oooooooo', 'offooffo', 'oNNooNNo', 'NrjNNjrN', 'oNNooNNo', 'foofNoof', 'NdNdNdNN', 'NNdNdNdN'], P)
    for f in ('droite', 'gauche'): k.dessin('tete', f, ['..NN....', '..NNf...', '...ff...'], {'N': 'os_f', 'f': ('os_f', -1)}, 3)
    k.habille('corps', 'chair'); k.dessin('corps', 'avant', ['oooooooo', 'NNNooNNN', 'oooooooo', 'NNNooNNN', '.oooooo.', '.NNooNN.', '..oooo..', 'NNNooNNN', 'NNNffNNN'], {'o': 'os', 'f': 'os_f', 'N': 'suie'})
    k.bandeau('corps', 'cuir', 9); k.habille('corps', 'rouge_f', 10)
    k.pan('corps', 'arriere', 'suie', sur=True, plis=3); k.habille('corps', 'suie', 0, 1, True)
    for f in ('droite', 'gauche'): k.pan('corps', f, 'suie', 0, 12, True)
    k.dessin('corps', 'avant', ['s......s', 's......s', 's......s', 'r......r', 'r......r', 'r......r', 's......s', 's......s'], {'s': 'suie', 'r': 'rouge_f'}, 1, True)
    for m in ('bd', 'bg'):
        k.habille(m, 'chair', ombre=.8); k.habille(m, 'suie', 0, 4, True); k.bandeau(m, 'os', 6); k.bandeau(m, 'os_f', 7)
        for f in TOUR:
            z = k.zone(m, f, True); [k.met(z, 4+q, j, 'suie', -1) for j, q in ((0, 0), (2, 0), (2, 1))]
            z = k.zone(m, f); [k.met(z, i, j, 'suie') for i in (9, 10) for j in (0, 3)]
        k.habille(m, 'noir', 11)
    for m in ('jd', 'jg'):
        k.habille(m, 'chair'); k.habille(m, 'rouge_f', 0, 5, True, plis=2); k.bandeau(m, 'os', 6); k.bandeau(m, 'os_f', 7); k.habille(m, 'os_f', 11)
        for f in TOUR: z = k.zone(m, f, True); [k.met(z, 5, j, 'rouge_f', -1) for j in (0, 2)]
        z = k.zone(m, 'avant'); [k.met(z, i, j, 'os') for i in (8, 9, 10) for j in (1, 2)]
    t = Cubes().boite(-4, 4, 5, 7, -5, -4, 'os', .5).boite(-1, 1, 3, 5, -5, -4, 'os'); t.boite(-1, 1, 5, 6, -5, -4, 'os_f')
    t.boite(-3, 3, -2, 0, -5, -3, 'os_f'); [t.__setitem__((x, 0, -5), ('os', 1.5)) for x in (-3, -1, 0, 2)]
    for c in (-1, 1):
        for x0, x1, y0, y1, z0, z1, q in ((4, 6, 5, 8, -2, 1, 'corne'), (6, 8, 6, 9, -2, 1, 'corne'), (7, 9, 9, 12, -2, 0, 'corne'), (6, 8, 12, 14, -2, 0, 'corne_f'), (5, 7, 14, 15, -2, -1, 'corne_f'), (5, 6, 15, 16, -2, -1, 'corne_f')):
            t.boite(*((x0, x1) if c > 0 else (-x1, -x0)), y0, y1, z0, z1, q, y0 % 2-.5)
    g = Cubes()
    for x in (-2, 0, 1): g.boite(x, x+1, -4, -1, -2, -1, 'corne_f', -1).boite(x, x+1, -5, -4, -3, -2, 'os_f')
    return dict(tete=(t, 0), droite=(g, 0), gauche=(Cubes(g), 0))

def astrologue(k):
    k.habille('tete', 'blanc', plis=2); k.pan('tete', 'avant', 'peau', ombre=.6)
    k.dessin('tete', 'avant', ['bbbbbbbb', 'bppppppb', 'bbbppbbb', 'bwippiwb', 'bppffppb', 'bbbffbbb', 'bbbbbbbb', 'bbbbbbbb'], {'b': 'blanc', 'p': 'peau', 'f': 'peau_f', 'w': 'oeil', 'i': 'iris'})
    def etoiles(m, n):
        for f in TOUR:
            z = k.zone(m, f); h, l = z.shape[:2]
            for i in range(1, h-1, 3): k.met(z, i, int(i*5/3+n+len(f)) % l, 'etoile')
    k.habille('corps', 'bleu', plis=3); etoiles('corps', 1); k.bandeau('corps', 'or_', 8); k.habille('corps', 'violet', 0, 2, True, ombre=.3); k.bandeau('corps', 'or_', 2, True)
    k.pan('corps', 'arriere', 'violet', sur=True, plis=3); k.bandeau('corps', 'or_', 11)
    for m in ('bd', 'bg'): k.habille(m, 'bleu', plis=3); etoiles(m, 2); k.habille(m, 'peau', 10); k.habille(m, 'violet', 7, 10, True); k.bandeau(m, 'or_', 9, True); k.habille(m, 'violet', 0, 2, True, ombre=.3)
    for m in ('jd', 'jg'): k.habille(m, 'bleu', plis=3); etoiles(m, 0); k.bandeau(m, 'or_', 10); k.habille(m, 'bleu_f', 11)
    t = Cubes().boite(-6, 6, 7, 8, -6, 6, 'bleu_f', creux=False).boite(-4, 4, 7, 8, -4, 4, None).boite(-5, 5, 8, 10, -5, 5, 'or_').boite(-4, 4, 10, 13, -4, 4, 'bleu').boite(-3, 3, 13, 16, -3, 3, 'bleu').boite(-2, 2, 16, 18, -2, 2, 'bleu').boite(-1, 1, 18, 19, -1, 1, 'bleu', 1)
    for q in ((2, 11, -4), (-3, 12, -4), (0, 14, -3), (-2, 15, -3), (1, 17, -2), (3, 12, 0), (-4, 11, 1), (2, 14, 0), (-3, 15, -1), (0, 12, 3), (-2, 14, 2)): t[q] = ('etoile', 0)
    t.boite(-4, 4, 0, 3, -5, -4, 'blanc').boite(-2, 2, 2, 3, -6, -5, 'blanc', 1).boite(-3, 3, -3, 0, -5, -3, 'blanc').boite(-2, 2, -6, -3, -5, -3, 'blanc', -.5).boite(-1, 1, -8, -6, -5, -3, 'blanc', -1).boite(-1, 1, 3, 5, -5, -4, 'peau_f', .5)
    for a in ((4, 5), (-5, -4)): t.boite(*a, -3, 7, -2, 4, 'blanc')
    t.boite(-4, 4, -4, 7, 4, 5, 'blanc', -1)
    b = Cubes().boite(-1, 1, -10, 12, -4, -2, 'bois'); b.boite(-1, 1, 11, 12, -4, -2, 'or_')
    b.face(['...ee...', '...ee...', 'eeeeeeee', '.eeeeee.', '..eeee..', '.eee.eee', '.e....e.'][:5]+['.ee..ee.', '.e....e.'], {'e': 'etoile'}, 3, 18, -4); b.face(['...ee...', '...ee...', 'eeeeeeee', '.eeeeee.', '..eeee..', '.ee..ee.', '.e....e.'], {'e': 'or_'}, 3, 18, -3)
    s = Cubes(); A = ['..ooo..', '.o...o.', 'o.....o', 'o.....o', 'o.....o', '.o...o.', '..ooo..']
    s.face(A, {'o': 'or_'}, 3, 8, -3)
    for i, L in enumerate(A):
        for j, c in enumerate(L):
            if c == 'o': s[0, 8-i, j-6] = ('or_', -.5)
    s.boite(-1, 2, 4, 7, -4, -1, 'bleu', 1); s[0, 1, -3] = ('or_', 0); s.boite(0, 1, 0, 2, -3, -2, 'or_')
    return dict(tete=(t, 0), droite=(s, 0), gauche=(b, 0))

ROLES = {f.__name__: f for f in (templier, sorciere, goule, astrologue)}
if __name__ == '__main__':
    R = sys.argv[1]
    for d in ('textures/entity/role', 'textures/item/personnage', 'models/item', 'items'): os.makedirs(f'{R}/{d}', exist_ok=True)
    for r in sys.argv[2:] or ROLES:
        k = Skin(r); pieces = ROLES[r](k); Image.fromarray(k.im).save(f'{R}/textures/entity/role/{r}.png', optimize=True)
        print(r, {n: modele(R, r, n, *p) for n, p in pieces.items()})
