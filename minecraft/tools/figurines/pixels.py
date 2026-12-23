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
    bois='7b5230', cuir='6a4329', oeil='f4f4f0', iris='3a6fb0', jaune='e8c94a', serpent='4fc23a',
    pale='f0d6c4', pale_f='d9ab97', joue='e0907a', levre='c2514a', roux='c4622a', rousse='b23a1e', blond='e3b955', brun='6b4426', brun_f='3d2a20', creme='e6d9b4', creme_f='cdb98a', rouille='a04a2a', cuir_f='46301f',
    sarcelle='2b7d7c', moutarde='c9922e', azur='4d8fd1', azur_f='2f609e', encre='2a2933', papier='e9dcb2', sable='b89a6a', bure='7d5532', bure_g='6b5d4c', corde='c7a66a', vert_b='2f7a3d', parme='a58bd0', rose_v='e0568a',
    prune='6a2a44', prune_r='8c2436', osier='a9763a', paille='e6c768', orange='c8662a', kaki='6f6b3c', turquoise='35b0ae', nuit='34304a', iris_b='3464b8', verre='bfe6ea', braise_r='ff2a1e')
RGB = {k: np.array([int(v[i:i+2], 16) for i in (0, 2, 4)], float) for k, v in C.items()}
FIXES = {'noir', 'braise', 'braise_c', 'oeil', 'iris', 'etoile', 'braise_r'}         # sans grain : yeux, fentes, étoiles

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
def modele(R, role, piece, cubes, bascule=0, pose=None, plus=None):
    """Une face par rectangle visible, toutes les couleurs dans une texture d'un pixel par cube.
    pose, plus : pour les objets de mains.py, la place des cubes dans le modèle et le reste du fichier (parent, display)."""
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
    im = np.zeros((cote, cote, 3), np.uint8); E = []; pose = pose or POSES['tete' if piece == 'tete' else 'main']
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
    for e in E: F = next(iter(e['faces'].values())); F['uv'] = [round(float(q), 5) for q in F['uv']]
    M = {'textures': {'t': f'valcombe:item/personnage/{role}_{piece}', 'particle': f'valcombe:item/personnage/{role}_{piece}'}, 'elements': E}
    if bascule:                                             # l'objet pivote autour de la main
        t = np.radians(bascule); w = np.array([0, -1.5, 1.]); r = np.array([w[0], w[1]*np.cos(t)-w[2]*np.sin(t), w[1]*np.sin(t)+w[2]*np.cos(t)]); M['display'] = {k: {'rotation': [bascule, 0, 0], 'translation': (w-r).round(3).tolist()} for k in ('thirdperson_righthand', 'thirdperson_lefthand')}
    if plus is not None: return M | plus, im
    ecrit = lambda f, o: json.dump(o, open(f'{R}/{f}', 'w'), separators=(',', ':'))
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

# ---------------------------------------------------------------------------
# Morceaux communs : visages, vêtements, coiffures, objets
# ---------------------------------------------------------------------------
def visage(k, ch, so=None, iris='iris', barbe=None, mous=None, bouche='peau_f', femme=False, ferme=False, peau='peau', chauve=False):
    """Cheveux, sourcils, yeux, nez, bouche. Yeux à la cinquième ligne, comme le joueur ordinaire."""
    so = so or ch; k.habille('tete', ch, plis=2)
    if chauve: k.pan('tete', 'haut', peau, ombre=0)
    k.pan('tete', 'avant', peau, ombre=.5); k.pan('tete', 'bas', peau+'_f' if peau+'_f' in RGB else peau)
    L = [list('........' if chauve else 'cccccccc'), list('........' if chauve else 'cccccccc' if femme else 'cc.cc.cc'), list('c......c'), list('css..ssc') if not femme else list('c.s..s.c'), list('cwi..iwc'), list('c..nn..c'), list('...bb...'), list('........')]
    if femme: L[5][1] = L[5][6] = 'j'; [L[i].__setitem__(j, 'c') for i in (5, 6) for j in (0, 7)]
    if ferme: L[4] = list('cff..ffc')
    if mous: L[6] = list('.mmmmmm.'); L[5][2] = L[5][5] = '.'
    if barbe: L[6] = list('BBmbbmBB') if mous else list('BBBbbBBB'); L[7] = list('BBBBBBBB'); L[5][0] = L[5][7] = 'B'
    k.dessin('tete', 'avant', [''.join(q) for q in L], {'c': ch, 's': (so, -1), 'w': 'oeil', 'i': iris, 'n': (peau, -1), 'b': bouche, 'm': (mous or ch, .5), 'B': barbe or ch, 'f': ('peau_f', -1.5), 'j': 'joue'})

def mains(k, c='peau', y=10):
    for m in ('bd', 'bg'): k.habille(m, c, y)
def robe(k, c, plis=3, manches=None):
    k.habille('corps', c, plis=plis)
    for m in ('bd', 'bg'): k.habille(m, manches or c, plis=plis)
    for m in ('jd', 'jg'): k.habille(m, c, plis=plis)
    mains(k)
def jambes(k, c, bottes=None, y=6, plis=0):
    for m in ('jd', 'jg'):
        k.habille(m, c, plis=plis)
        if bottes: k.habille(m, bottes, y); k.habille(m, bottes, y, y+2, True, ombre=0); k.bandeau(m, bottes, 11, n=-2)
def jupe(k, c, y=6, plis=3):
    for m in ('jd', 'jg'): k.habille(m, c, 0, y, True, plis=plis)
def ceinture(k, c, y=8, boucle='or_'):
    k.bandeau('corps', c, y)
    if boucle: k.dessin('corps', 'avant', ['...gg...'], {'g': boucle}, y)
def poignets(k, c, y0=8, y1=10):
    for m in ('bd', 'bg'): k.habille(m, c, y0, y1, True, ombre=0)
def col(k, c, h=3, dents=True):
    """Une pèlerine sur les épaules, au bord découpé."""
    for m in ('corps', 'bd', 'bg'):
        q = h if m == 'corps' else max(1, h-1); k.habille(m, c, 0, q, True, ombre=.4)
        if dents:
            for f in TOUR: z = k.zone(m, f, True); [k.met(z, q, j, c, -1) for j in range(z.shape[1]) if j % 3 != 1]
def cape(k, c, doublure=None, devant=1):
    k.pan('corps', 'arriere', c, sur=True, plis=3)
    for f in ('droite', 'gauche'): k.pan('corps', f, c, sur=True)
    z = k.zone('corps', 'avant', True)
    for i in range(12):
        for j in range(devant): k.met(z, i, j, doublure or c, -.05*i); k.met(z, i, 7-j, doublure or c, -.05*i)
    for m in ('jd', 'jg'):
        k.pan(m, 'arriere', c, 0, 11, True, plis=3); k.pan(m, 'droite' if m == 'jd' else 'gauche', c, 0, 11, True)
        z = k.zone(m, 'avant', True)
        for i in range(11): k.met(z, i, 0 if m == 'jd' else 3, doublure or c, -.8-.05*i)
def tablier(k, c, y=4, bas=9, l=1):
    k.dessin('corps', 'avant', ['.'*l+'a'*(8-2*l)+'.'*l]*(12-y), {'a': c}, y, True)
    for m in ('jd', 'jg'): k.dessin(m, 'avant', [('.'*l+'a'*(4-l)) if m == 'jd' else ('a'*(4-l)+'.'*l)]*bas, {'a': (c, -.5)}, 0, True)

def chapeau(c, ruban, r=7, h=4, y=7, boucle=None):
    t = Cubes().boite(-r, r, y, y+1, -r+1, r-1, c, -1).boite(-r+1, r-1, y, y+1, -r, r, c, -1).boite(-4, 4, y, y+1, -4, 4, None)
    t.boite(-5, 5, y+1, y+2, -5, 5, ruban).boite(-5, 5, y+2, y+h-1, -5, 5, c).boite(-4, 4, y+h-1, y+h, -4, 4, c, .5)
    if boucle: t.boite(-1, 1, y+1, y+2, -6, -5, boucle)
    return t
def plume(t, c, x, y, z=1, h=5):
    for i in range(h): t.boite(x if x > 0 else x-1, x+1 if x > 0 else x, y+i, y+i+1, z+i//2, z+2+i//2, c, (i % 2)-.3)
def capuche(c, bas=-1, fond=None):
    t = Cubes().boite(-5, 5, bas, 9, -5, 5, c, creux=True).boite(-4, 4, 0, 7, -5, -4, None).boite(-4, 4, bas, 0, -4, 4, None); t.boite(-3, 3, 9, 10, -4, 4, c, .5); t.boite(-3, 3, 1, 7, 5, 6, c, -.5)
    [t.__setitem__(q, (c, -1)) for q in ((-4, 6, -5), (3, 6, -5), (-4, 0, -5), (3, 0, -5))]; return t
def longs(t, c, bas=-4, z=-2, haut=8):
    for a in ((4, 5), (-5, -4)): t.boite(*a, bas+1, haut, z, 4, c)
    return t.boite(-4, 4, bas, haut, 4, 5, c, -.7)
def meches(t, c, h=9):
    """Un casque de cheveux d'un pixel d'épaisseur, frange comprise."""
    t.boite(-4, 4, 8, h, -4, 4, c, .5).boite(-4, 4, 6, 8, -5, -4, c); [t.pop((x, 6, -5)) for x in (-2, 1)]; return t
def barbiche(t, c, l=3, large=4):
    t.boite(-large, large, 0, 2, -5, -4, c)
    for i in range(l): w = max(1, large-1-i); t.boite(-w, w, -i-1, -i, -5, -3, c, -.3*i)
    return t
def nez(t, c='peau', n=-.5): return t.boite(-1, 1, 2, 4, -5, -4, c, n)
def baton(c='bois', bas=-10, haut=12, z=-3): return Cubes().boite(0, 1, bas, haut, z, z+1, c)
def panier(dedans):
    s = Cubes().boite(-3, 3, -8, -4, -4, 2, 'osier', creux=False).boite(-2, 2, -7, -4, -3, 1, None); s.boite(-3, 3, -5, -4, -4, 2, 'osier', 1).boite(-2, 2, -5, -4, -3, 1, None)
    for i, x in enumerate(range(-2, 2)):
        for j, z in enumerate(range(-3, 1)): s[x, -4 if (i+j) % 3 == 0 else -5, z] = (dedans[(i+2*j) % len(dedans)], 0)
    for y in range(-4, 0): s[-3, y, -1] = s[2, y, -1] = ('osier', -1)
    return s.boite(-2, 2, -1, 0, -1, 0, 'osier', -1)
def livre(c, orne='or_'): return Cubes().boite(-3, 3, -4, 4, -3, -2, c).boite(-2, 3, -3, 3, -4, -3, 'papier').boite(-3, 3, -4, 4, -5, -4, c, .5).boite(-1, 1, -1, 2, -6, -5, orne)
def ecrit(l, h, z=-4):
    """Un papier couvert de lignes d'écriture."""
    s = Cubes().boite(-(l//2), l-l//2, -h//2, h-h//2, z, z+1, 'papier')
    for y in range(-h//2+2, h-h//2-1, 2):
        for x in range(-(l//2)+1, l-l//2-1-(y % 3 == 0)): s[x, y, z] = ('cuir', 0)
    return s
def rouleau(): return ecrit(6, 10).boite(-4, 4, 4, 6, -5, -3, 'papier', 1).boite(-4, 4, -6, -4, -5, -3, 'papier', -1).boite(-5, -4, 4, 6, -5, -3, 'or_').boite(4, 5, 4, 6, -5, -3, 'or_').boite(-5, -4, -6, -4, -5, -3, 'or_').boite(4, 5, -6, -4, -5, -3, 'or_')
def cloche(y=0, r=3, z=-3):
    """Une cloche dont le haut est à la hauteur y."""
    return Cubes().boite(-1, 1, y-1, y, z-1, z+1, 'or_', 1).boite(-r+1, r-1, y-4, y-1, z-r+1, z+r-1, 'or_').boite(-r, r, y-6, y-4, z-r, z+r, 'or_', -.5).boite(-1, 1, y-7, y-6, z-1, z+1, 'cuir', -1)
def fiole(c):
    return Cubes().boite(-2, 2, 1, 4, -5, -1, c).boite(-1, 1, 4, 5, -4, -2, c, 1).boite(-1, 1, 5, 7, -4, -2, 'verre').boite(-1, 1, 7, 8, -4, -2, 'cuir').boite(-1, 0, 3, 4, -6, -5, 'verre', 1)
def plume_main(c): return Cubes().boite(0, 1, -2, 2, -3, -2, 'os').boite(0, 1, 2, 9, -3, -2, c).boite(0, 1, 3, 8, -4, -3, c, .5).boite(0, 1, 4, 10, -2, -1, c, -.5)
def dit(**p): return {n: q if isinstance(q, tuple) else (q, 0) for n, q in p.items()}

# ---------------------------------------------------------------------------
# Citadins
# ---------------------------------------------------------------------------
def aubergiste(k):
    visage(k, 'roux', mous='roux', chauve=True); robe(k, 'creme', 0); jambes(k, 'cuir', 'cuir_f', 8)
    k.habille('corps', 'rouille', sur=True); z = k.zone('corps', 'avant', True); z[:, 2:6] = 0
    tablier(k, 'creme_f', 5, 9, 0); k.bandeau('corps', 'cuir', 8, True); mains(k, y=7); poignets(k, 'creme', 5, 7)
    t = Cubes(); [t.boite(*a, 3, 7, -3, 4, 'roux') for a in ((4, 5), (-5, -4))]; t.boite(-4, 4, 2, 7, 4, 5, 'roux', -.5); nez(t).boite(-3, 3, 1, 2, -5, -4, 'roux', .5).boite(-4, -2, 0, 1, -5, -4, 'roux').boite(2, 4, 0, 1, -5, -4, 'roux')
    c = Cubes().boite(-2, 2, -2, 4, -6, -2, 'bois', .5).boite(-2, 2, -1, 0, -6, -2, 'acier_f').boite(-2, 2, 2, 3, -6, -2, 'acier_f').boite(-2, 2, 4, 5, -6, -2, 'blanc', 1).boite(-1, 2, 5, 6, -5, -3, 'blanc', 1).boite(-3, -2, 3, 4, -5, -3, 'blanc', 1).boite(2, 3, -1, 3, -4, -3, 'bois').boite(-1, 1, 0, 2, -2, -1, 'bois')
    return dit(tete=t, droite=c, gauche=Cubes().boite(-1, 2, -8, 1, -3, -2, 'blanc').boite(-1, 2, -7, -6, -3, -2, 'rouille').boite(-1, 2, 0, 1, -3, 1, 'blanc'))
def commere(k):
    visage(k, 'gris', 'cuir', bouche='rouge_f', femme=True); k.dessin('tete', 'avant', ['...bb...', '...bb...'], {'b': 'rouge_f'}, 6)
    robe(k, 'sarcelle'); jambes(k, 'rouille', plis=3); k.bandeau('jd', 'cuir_f', 11); k.bandeau('jg', 'cuir_f', 11); col(k, 'moutarde', 4); tablier(k, 'blanc', 8, 8, 1); ceinture(k, 'cuir', 8, None); poignets(k, 'blanc')
    return dit(tete=nez(capuche('blanc')), gauche=panier(('rouge', 'rouge', 'vert')))
def veilleuse(k):
    visage(k, 'roux', femme=True, bouche='levre'); robe(k, 'blanc'); cape(k, 'azur', 'azur_f'); col(k, 'azur', 3, False); ceinture(k, 'azur_f', 7, 'or_'); k.dessin('corps', 'avant', ['...gg...'], {'g': 'or_'}, 2, True)
    c = Cubes().boite(-3, 3, 1, 2, -6, 0, 'or_').boite(-1, 1, -2, 1, -4, -2, 'or_', -.5).boite(-1, 1, 2, 7, -4, -2, 'blanc', 1); c.boite(0, 1, 7, 8, -3, -2, 'noir'); c.boite(-1, 1, 8, 10, -4, -2, 'braise_c').boite(0, 1, 10, 11, -3, -2, 'braise_c')
    return dit(tete=capuche('azur').boite(-3, 3, 6, 7, -5, -4, 'roux'), droite=c)
def greffier(k):
    visage(k, 'gris', barbe='gris', mous='gris'); robe(k, 'encre'); col(k, 'blanc', 2, False); poignets(k, 'blanc', 9, 10); ceinture(k, 'cuir', 8)
    t = meches(Cubes(), 'gris'); longs(t, 'gris', 1, -3); nez(t).boite(-4, 4, 0, 2, -5, -4, 'gris').boite(-3, 3, -2, 0, -5, -3, 'gris', -.5)
    for a in ((1, 4), (-4, -1)): t.boite(*a, 2, 5, -6, -5, 'or_').boite(a[0]+1, a[1]-1, 3, 4, -6, -5, None)
    t.boite(-1, 1, 4, 5, -6, -5, 'or_')
    b = Cubes().boite(-5, 5, 0, 1, -8, -1, 'rouge_f').boite(-4, 4, 1, 2, -7, -2, 'papier', .5).boite(0, 1, 1, 2, -7, -2, 'papier', -2); [b.__setitem__((x, 1, z), ('cuir', 0)) for z in (-6, -4) for x in (-4, -3, -2, 1, 2, 3)]
    return dit(tete=t, droite=plume_main('blanc'), gauche=b)
def inquisiteur(k):
    visage(k, 'brun_f', barbe='brun_f', mous='brun_f'); robe(k, 'rouge', 3, 'encre'); jambes(k, 'rouge_f', 'noir', 8); k.habille('corps', 'encre', 0, 7); cape(k, 'encre', 'rouge_f', 2); col(k, 'encre', 2, False); ceinture(k, 'noir', 7, 'acier'); poignets(k, 'rouge_f')
    k.dessin('corps', 'avant', ['..gggg..', '..gAAg..', '..gggg..'], {'g': 'or_', 'A': 'iris'}, 2)
    t = chapeau('encre', 'rouge', 8, 6, 7, 'or_'); nez(t); longs(t, 'brun_f', 1, -1, 7); t.boite(-2, 2, 0, 1, -5, -4, 'brun_f').boite(-1, 1, -3, 0, -5, -4, 'brun_f')
    l = Cubes().boite(-2, 2, -8, -7, -4, 0, 'suie').boite(-1, 1, -7, -3, -3, -1, 'braise_c').boite(-2, 2, -3, -2, -4, 0, 'suie').boite(-1, 1, -2, -1, -3, -1, 'suie'); [l.boite(x, x+1, -7, -3, z, z+1, 'suie') for x in (-2, 1) for z in (-4, -1)]
    return dit(tete=t, droite=l, gauche=baton('cuir_f', -10, 2).boite(-1, 2, 2, 4, -4, -1, 'acier', 1))
def embaumeur(k):
    visage(k, 'encre'); k.habille('tete', 'encre'); k.pan('tete', 'avant', 'sable', ombre=.5); k.dessin('tete', 'avant', ['eeeeeeee', 'eeeeeeee', '........', '.NN..NN.', '.Nr..rN.', '........'], {'e': 'encre', 'N': 'noir', 'r': 'rouge'})
    robe(k, 'brun'); col(k, 'cuir_f', 3, False); tablier(k, 'sable', 4, 10); ceinture(k, 'cuir_f', 8, 'acier'); mains(k, 'cuir_f', 8); poignets(k, 'cuir', 7, 9)
    t = chapeau('encre', 'cuir_f', 7, 5); t.boite(-2, 2, 1, 4, -6, -4, 'sable').boite(-1, 1, 1, 3, -8, -6, 'sable').boite(-1, 1, 0, 2, -10, -8, 'sable', -.5).boite(-1, 1, -1, 1, -11, -10, 'sable', -1)
    for a in ((1, 4), (-4, -1)): t.boite(*a, 3, 6, -5, -4, 'or_', -.5).boite(a[0]+1, a[1]-1, 4, 5, -5, -4, 'rouge')
    p = baton('bois', -5, 12).boite(-2, 3, 11, 12, -3, -2, 'bois', -1).boite(-2, 3, -10, -4, -3, -2, 'acier').boite(-1, 2, -11, -10, -3, -2, 'acier', 1)
    c = Cubes().boite(-3, 3, 2, 6, -6, -1, 'os').boite(-2, 2, 0, 2, -6, -2, 'os', -.5)
    for x in (-2, 1): c[x, 3, -6] = ('noir', 0); c[x, 4, -6] = ('noir', 0)
    c[0, 2, -6] = c[-1, 0, -6] = c[1, 0, -6] = ('noir', 0)
    return dit(tete=t, droite=p, gauche=c)
def chapelain(k):
    visage(k, 'brun', chauve=True); robe(k, 'bure'); col(k, 'bure', 3, False); poignets(k, 'bure'); ceinture(k, 'corde', 8, None); k.dessin('corps', 'avant', ['.....c..']*3, {'c': 'corde'}, 9, True); k.dessin('jg', 'avant', ['.c..', '.c..', '.cc.', '.c..'], {'c': 'corde'}, 0, True); k.bandeau('jd', 'peau', 11); k.bandeau('jg', 'peau', 11)
    t = Cubes(); [t.boite(*a, 3, 7, -4, 4, 'brun') for a in ((4, 5), (-5, -4))]; t.boite(-5, 5, 3, 7, 4, 5, 'brun', -.5).boite(-4, 4, 6, 7, -5, -4, 'brun').boite(-2, 2, -1, 0, -4, -3, 'peau'); nez(t)
    c = baton('or_', -7, 14, -4).boite(-3, 4, 9, 10, -4, -3, 'or_', 1).boite(-3, -2, 8, 11, -4, -3, 'or_').boite(3, 4, 8, 11, -4, -3, 'or_').boite(-1, 2, 13, 14, -4, -3, 'or_'); c.boite(0, 1, 9, 10, -5, -3, 'rouge')
    return dit(tete=t, droite=c, gauche=livre('violet'))
def fauconnier(k):
    visage(k, 'brun'); robe(k, 'vert_b', 0, 'creme'); jambes(k, 'brun', 'cuir', 5); jupe(k, 'vert_b', 3); col(k, 'cuir', 3); ceinture(k, 'cuir_f', 8); k.habille('bd', 'cuir', 6, 12, True, ombre=.5); poignets(k, 'cuir', 9, 10)
    t = chapeau('vert_b', 'cuir', 6, 5); plume(t, 'rouge', -5, 9, 0, 7); nez(t); longs(t, 'brun', 3, 0, 7)
    o = Cubes().boite(-2, 2, 1, 6, -6, -2, 'cuir').boite(-1, 1, 1, 5, -7, -6, 'blanc').boite(-2, 2, 6, 9, -6, -3, 'cuir', .5).boite(-1, 1, 7, 8, -8, -6, 'or_').boite(-1, 1, 6, 7, -7, -6, 'or_', -1).boite(-3, -2, 1, 6, -5, -1, 'cuir_f').boite(2, 3, 1, 6, -5, -1, 'cuir_f').boite(-1, 1, -2, 2, -2, -1, 'cuir_f').boite(-2, -1, 0, 1, -5, -3, 'or_').boite(1, 2, 0, 1, -5, -3, 'or_')
    o[-2, 7, -6] = o[1, 7, -6] = ('noir', 0)
    return dit(tete=t, droite=o)
def pelerine(k):
    visage(k, 'blond', 'brun', femme=True, bouche='levre'); robe(k, 'blanc'); cape(k, 'parme', 'parme'); col(k, 'parme', 4, False); k.bandeau('corps', 'or_', 4, True); ceinture(k, 'cuir', 8); poignets(k, 'parme', 7, 9)
    b = baton('bois', -10, 9, -4).boite(-3, 4, 9, 16, -4, -3, 'or_').boite(-2, 3, 10, 15, -4, -3, None).boite(-1, 2, 11, 13, -4, -3, 'rose_v').boite(-1, 0, 13, 14, -4, -3, 'rose_v', 1).boite(1, 2, 13, 14, -4, -3, 'rose_v', 1).boite(0, 1, 13, 15, -4, -3, 'rose_v', .5).boite(0, 1, 9, 11, -4, -3, 'or_'); [b.pop((x, y, -4), 0) for x in (-3, 3) for y in (9, 15)]
    return dit(tete=nez(capuche('blanc')).boite(-3, 3, 6, 7, -5, -4, 'blond'), droite=b)
def arbaletrier(k):
    visage(k, 'acier_f', 'brun'); robe(k, 'azur_f', 0); jambes(k, 'azur_f', 'cuir', 6); jupe(k, 'azur_f', 4, 0)
    for m in ('corps', 'bd', 'bg', 'jd', 'jg'):
        for f in TOUR: z = k.zone(m, f); h, l = z.shape[:2]; [k.met(z, i, j, 'azur') for i in range(h if m[0] != 'j' else 4) for j in range(l) if ((i+j) % 4 == 0 or (i-j) % 4 == 0) and not (m[0] == 'b' and i > 9)]
    col(k, 'acier', 3, False); ceinture(k, 'cuir', 8); poignets(k, 'cuir', 7, 10)
    t = Cubes().boite(-7, 7, 6, 7, -6, 6, 'acier', -.5).boite(-6, 6, 6, 7, -7, 7, 'acier', -.5).boite(-4, 4, 6, 7, -4, 4, None).boite(-5, 5, 7, 9, -5, 5, 'acier').boite(-4, 4, 9, 10, -4, 4, 'acier', .5).boite(-1, 1, 7, 11, -5, 5, 'acier', 1); nez(t); [t.boite(*a, 0, 6, -3, 4, 'acier_f') for a in ((4, 5), (-5, -4))]
    a = Cubes().boite(0, 1, -7, 9, -4, -2, 'bois').boite(0, 1, -8, -4, -4, -1, 'cuir').boite(0, 1, 9, 10, -4, -2, 'acier_f').boite(0, 1, -1, 12, -5, -4, 'acier', 1)
    for x, y in ((1, 8), (2, 8), (3, 7), (4, 7), (5, 6), (6, 5), (7, 3)): a[x, y, -4] = a[-x, y, -4] = ('acier', .5)
    for x in range(1, 7): a[x, 1+x//3, -4] = a[-x, 1+x//3, -4] = ('blanc', 1)
    return dit(tete=t, droite=a)
def chatelain(k):
    visage(k, 'blanc', barbe='blanc', mous='blanc'); robe(k, 'rouge'); cape(k, 'bleu', 'or_'); col(k, 'blanc', 3, False)
    for m in ('corps', 'bd', 'bg'):
        for f in TOUR: z = k.zone(m, f, True); [k.met(z, 1, j, 'noir') for j in range(z.shape[1]) if j % 3 == 1]
    k.dessin('corps', 'avant', ['...gg...']*8, {'g': 'or_'}, 4); k.dessin('jd', 'avant', ['...g']*12, {'g': 'or_'}); k.dessin('jg', 'avant', ['g...']*12, {'g': 'or_'}); poignets(k, 'blanc')
    t = barbiche(longs(Cubes(), 'blanc', -3), 'blanc', 5); nez(t).boite(-5, 5, 7, 9, -5, 5, 'or_', creux=True).boite(-4, 4, 8, 9, -4, 4, 'rouge_f')
    for x in (-5, -2, 1, 4):
        for z in (-5, -2, 1, 4):
            if x in (-5, 4) or z in (-5, 4): t.boite(x, x+1, 9, 11, z, z+1, 'or_', 1)
    for x, c in ((-1, 'rouge'), (0, 'rouge'), (-4, 'iris'), (3, 'iris')): t[x, 8, -5] = (c, 0)
    s = baton('or_', -6, 7, -4).boite(-1, 2, 7, 10, -5, -2, 'or_', .5).boite(-1, 2, 8, 9, -5, -2, 'rouge').boite(0, 1, 10, 13, -4, -3, 'or_').boite(-1, 2, 11, 12, -4, -3, 'or_')
    o = Cubes().boite(-2, 2, 1, 5, -5, -1, 'or_').boite(-2, 2, 3, 4, -5, -1, 'rouge').boite(0, 1, 5, 8, -3, -2, 'or_', 1).boite(-1, 2, 6, 7, -3, -2, 'or_', 1)
    return dit(tete=t, droite=s, gauche=o)
def sonneur(k):
    visage(k, 'roux', barbe='roux', mous='roux'); robe(k, 'moutarde', 0); jambes(k, 'brun', 'cuir', 6); jupe(k, 'moutarde', 4); col(k, 'prune', 4); ceinture(k, 'corde', 8, None); k.dessin('jg', 'avant', ['.c..']*5, {'c': 'corde'}, 0, True)
    t = barbiche(longs(meches(Cubes(), 'roux'), 'roux', 1, -3), 'roux', 3); nez(t)
    g = cloche(-3, 3, -1).boite(0, 1, -3, 1, -1, 0, 'corde')
    d = cloche(0, 3, -3); return dit(tete=t, droite=Cubes({(x, y+8, z): q for (x, y, z), q in d.items()}).boite(-1, 1, -2, 8, -4, -2, 'bois').boite(-1, 1, 7, 9, -4, -2, 'or_', 1), gauche=g)
def cartographe(k):
    visage(k, 'brun', barbe='brun', mous='brun'); robe(k, 'sarcelle', 0); jambes(k, 'cuir_f', 'cuir', 5); jupe(k, 'sarcelle', 4); ceinture(k, 'cuir', 8); poignets(k, 'blanc', 9, 10); k.dessin('corps', 'avant', ['..wwww..', '...ww...', '..cww...', '...cw...', '....c...', '.....c..'], {'w': 'blanc', 'c': 'cuir'})
    t = chapeau('cuir', 'sarcelle', 7, 4); plume(t, 'blanc', 5, 8, 0, 6); longs(t, 'brun', -3, -1, 7); nez(t).boite(-2, 2, -1, 1, -5, -4, 'brun')
    c = Cubes().boite(-6, 6, -4, 5, -6, -5, 'papier'); [c.__setitem__(q, (n, 0)) for q, n in {(-4, 2, -6): 'rouge', (-3, 1, -6): 'rouge', (-3, 3, -6): 'rouge', (-5, 1, -6): 'rouge', (-5, 3, -6): 'rouge', (-1, 0, -6): 'cuir', (0, 0, -6): 'cuir', (1, 1, -6): 'cuir', (2, 1, -6): 'cuir', (3, 2, -6): 'cuir', (2, -2, -6): 'azur', (3, -2, -6): 'azur', (4, -2, -6): 'azur', (3, -1, -6): 'azur', (-4, -2, -6): 'vert_b', (-3, -2, -6): 'vert_b', (-3, -1, -6): 'vert_b'}.items()]
    c.boite(-7, -6, -5, 6, -7, -5, 'papier', -1).boite(6, 7, -5, 6, -7, -5, 'papier', -1).boite(-1, 1, -1, 1, -5, -1, 'papier', -2)
    return dit(tete=t, droite=c)
def fleuriste(k):
    visage(k, 'blond', 'brun', femme=True, bouche='levre'); robe(k, 'vert', 3, 'blanc'); k.habille('corps', 'blanc', 0, 2); k.dessin('corps', 'avant', ['.v....v.', '.v....v.'], {'v': 'vert'}); tablier(k, 'blanc', 8, 9, 2); ceinture(k, 'vert_f', 7, None); mains(k, y=8); poignets(k, 'blanc', 6, 8)
    t = chapeau('paille', 'vert_b', 8, 3); nez(t)
    for x, c in ((-4, 'rose_v'), (-1, 'jaune'), (2, 'rose_v')): t.boite(x, x+2, 8, 10, -6, -5, c, .5)
    for c in (-1, 1):
        a = (3, 5) if c > 0 else (-5, -3)
        for i, y in enumerate(range(6, -8, -2)): t.boite(*a, y-2, y, -5 if y < 3 else -4, -3, 'blond', (i % 2)-.4)
        t.boite(*a, -7, -6, -5, -3, 'rose_v')
    t.boite(-4, 4, 1, 7, 4, 5, 'blond', -.7)
    r = Cubes().boite(0, 1, -4, 5, -3, -2, 'vert_b').boite(1, 3, 1, 2, -3, -2, 'vert').boite(-1, 2, 5, 8, -4, -1, 'rouge').boite(0, 1, 8, 9, -3, -2, 'rouge', 1); r[0, 6, -5] = ('rouge', -1)
    return dit(tete=t, droite=r, gauche=panier(('rose_v', 'jaune', 'blanc', 'rouge')))
def jongleur(k):
    visage(k, 'jaune', 'brun', bouche='levre')
    k.dessin('tete', 'avant', ['jjjjrrrr', 'jj....rr', 'j......r', '........', '........', '........', 'j.b..b.r', 'jj.bb.rr'], {'j': 'jaune', 'r': 'rouge', 'b': 'levre'})
    for m, a, b in (('bd', 'rouge', 'jaune'), ('bg', 'jaune', 'rouge'), ('jd', 'jaune', 'rouge'), ('jg', 'rouge', 'jaune')): k.habille(m, a, 0, 6); k.habille(m, b, 6)
    for f in ('avant', 'arriere'):
        z = k.zone('corps', f); g = f == 'avant'; [k.met(z, i, j, 'rouge' if ((j < 4) == g) == (i < 6) else 'jaune', -.08*i) for i in range(12) for j in range(8)]
    k.pan('corps', 'droite', 'rouge', 0, 6); k.pan('corps', 'droite', 'jaune', 6); k.pan('corps', 'gauche', 'jaune', 0, 6); k.pan('corps', 'gauche', 'rouge', 6); mains(k); poignets(k, 'blanc', 9, 10); ceinture(k, 'or_', 8)
    k.dessin('corps', 'avant', ['jrjrjrjr', 'jrjrjrjr', '.r.r.r.r', '.g.g.g.g'], {'j': 'jaune', 'r': 'rouge', 'g': 'or_'}, 0, True); k.bandeau('jd', 'cuir', 11); k.bandeau('jg', 'cuir', 11)
    t = capuche('jaune'); [t.__setitem__(q, ('rouge', n)) for q, (c, n) in list(t.items()) if q[0] < 0]
    for c in (-1, 1):
        q = 'jaune' if c > 0 else 'rouge'
        for x0, x1, y0, y1 in ((2, 6, 9, 12), (5, 8, 10, 13), (7, 10, 8, 12), (8, 10, 5, 8)): t.boite(*((x0, x1) if c > 0 else (-x1, -x0)), y0, y1, -2, 2, q, .3)
        t.boite(*((8, 10) if c > 0 else (-10, -8)), 3, 5, -1, 1, 'or_', 1)
    nez(t); b = lambda c: Cubes().boite(-2, 2, 0, 4, -7, -3, c).boite(-2, 2, 2, 4, -7, -3, c, 1)
    return dit(tete=t, droite=b('iris_b').boite(-2, 2, 2, 3, -7, -3, 'blanc'), gauche=b('rouge').boite(-2, 2, 2, 3, -7, -3, 'blanc'))

# ---------------------------------------------------------------------------
# Étrangers et Voyageur
# ---------------------------------------------------------------------------
def ecuyer(k):
    visage(k, 'blond', 'brun', bouche='levre'); robe(k, 'jaune', 0, 'blanc')
    for f, d in (('avant', 0), ('arriere', 4)): z = k.zone('corps', f); [k.met(z, i, j, 'iris_b' if (j < 4) == (d == 0) else 'jaune', .3-.1*i) for i in range(12) for j in range(8)]
    k.pan('corps', 'droite', 'iris_b'); jambes(k, 'cuir_f', 'cuir', 6); k.habille('jd', 'jaune', 0, 4, True); k.habille('jg', 'iris_b', 0, 4, True); ceinture(k, 'cuir', 8); col(k, 'blanc', 1, False); k.habille('bd', 'jaune', 0, 5, True); k.habille('bg', 'iris_b', 0, 5, True)
    t = nez(longs(meches(Cubes(), 'blond'), 'blond', 0, -4))
    c = baton('or_', -9, 8, -4).boite(-2, 3, 8, 13, -4, -3, 'or_').boite(-1, 2, 9, 12, -4, -3, None).boite(1, 4, -9, -8, -4, -3, 'or_').boite(1, 4, -6, -5, -4, -3, 'or_').boite(3, 4, -8, -7, -4, -3, 'or_')
    b = Cubes(); F = ['oooooooooo', 'obbbjjbbbo', 'obbbjjbbbo', 'ojjjjjjjjo', 'obbbjjbbbo', 'obbbjjbbbo', 'obbbjjbbbo', '.obbjjbbo.', '..objjbo..', '...oooo...']; b.face(F, {'o': 'acier', 'b': 'iris_b', 'j': 'jaune'}, 4, 4, -5); b.face(F, {q: 'bois' for q in 'objr'}, 4, 4, -4)
    return dit(tete=t, droite=c, gauche=b)
def somnambule(k):
    visage(k, 'brun', ferme=True); robe(k, 'blanc'); jambes(k, 'blanc', plis=3); poignets(k, 'azur', 9, 10); [k.bandeau(m, 'azur', 9) for m in ('jd', 'jg')]
    for m in ('jd', 'jg'): k.habille(m, 'peau', 10)
    k.dessin('corps', 'avant', ['..aaaa..', '...aa...', '........', '...b....', '........', '...b....', '........', '...b....'], {'a': 'azur', 'b': 'cuir'})
    t = nez(Cubes()).boite(-5, 5, 6, 8, -5, 5, 'blanc', 1)
    for y in range(8, 14):
        w = (5, 5, 4, 4, 3, 2)[y-8]; dx = max(0, y-11); t.boite(-w-dx, w-dx, y, y+1, -w, w, 'azur' if y % 2 == 0 else 'blanc')
    for i, (x, y) in enumerate(((-6, 12), (-7, 11), (-8, 9), (-8, 7))): t.boite(x-1, x+1, y, y+2, -1, 1, 'blanc' if i % 2 else 'azur')
    return dit(tete=t.boite(-10, -7, 4, 7, -2, 1, 'blanc', 1))
def excommunie(k):
    k.habille('tete', 'noir'); k.dessin('tete', 'avant', ['.rr..rr.'], {'r': 'braise_r'}, 4); robe(k, 'bure_g'); col(k, 'bure_g', 4); cape(k, 'bure_g'); mains(k, 'chair'); poignets(k, 'bure_g'); ceinture(k, 'corde', 8, None)
    k.dessin('corps', 'avant', ['...c....']*3, {'c': 'corde'}, 9, True)
    for m in ('jd', 'jg'): k.habille(m, 'chair', 11)
    c = Cubes()
    for i in range(6): c.boite(-1 if i % 2 else 0, 1 if i % 2 else 2-1, -2*i-1, -2*i+1, -3 if i % 2 else -4, -2 if i % 2 else -2, 'acier_f' if i % 2 else 'acier')
    b = baton('bois', -10, 11, -4).boite(-1, 1, 10, 13, -4, -3, 'bois').boite(-3, 0, 12, 14, -4, -3, 'bois', .5).boite(-4, -2, 11, 13, -4, -3, 'bois')
    return dit(tete=capuche('bure_g', -2), droite=c.boite(-2, 2, -1, 1, -3, 2, 'acier_f').boite(-1, 1, -1, 1, -2, 1, None), gauche=b)
def martyr(k):
    visage(k, 'brun', barbe='brun', mous='brun', ferme=True); robe(k, 'blanc'); ceinture(k, 'corde', 8, None)
    k.dessin('corps', 'avant', ['........', '.rr.....', '.rR.....', '..r...r.', '.....rR.', '......r.'], {'r': 'rouge', 'R': 'rouge_f'}); k.dessin('jg', 'avant', ['..r.', '.rR.', '..r.', '..r.'], {'r': 'rouge', 'R': 'rouge_f'}, 2)
    for m in ('jd', 'jg'): k.habille(m, 'peau', 11)
    t = nez(longs(meches(Cubes(), 'brun'), 'brun', -4, -3)).boite(-3, 3, -2, 1, -5, -3, 'brun')
    A = ['....oo....', '..oooooo..', '.oo....oo.', '.o......o.', 'oo......oo', 'oo......oo', '.o......o.', '.oo....oo.', '..oooooo..', '....oo....']
    H = Cubes()
    for x in range(-9, 9):
        for y in range(-3, 15):
            r = np.hypot(x+.5, y-5.5)
            if 6.6 < r < 8 or (8 <= r < 9.6 and (abs(x+.5) < 1 or abs(y-5.5) < 1 or abs(abs(x+.5)-abs(y-5.5)) < .5)): H[x, y, 5] = ('etoile' if r < 8 else 'or_', 0)
    return dit(tete=Cubes({**H, **t}))
def bavard(k):
    visage(k, 'blanc', 'gris', bouche='rouge_f'); k.dessin('tete', 'avant', ['...bb...', '...bb...'], {'b': 'rouge_f'}, 6); robe(k, 'rouge', 0); jambes(k, 'blanc', 'noir', 8); cape(k, 'rouge', 'or_', 1); k.dessin('corps', 'avant', ['.cwwwwc.', '.ccwwcc.', '.ccwwcc.', '.cccgcc.', '.cccccc.', '.cccgcc.', '.cccccc.', '.cccgcc.', '.cccccc.', '.cccgcc.', '.cccccc.', '.cccccc.'], {'c': 'creme', 'w': 'blanc', 'g': 'or_'}); poignets(k, 'or_', 8, 9); k.habille('bd', 'blanc', 9, 10); k.habille('bg', 'blanc', 9, 10)
    t = nez(longs(Cubes(), 'blanc', -2, -2, 7)); [t.boite(*a, y, y+2, -4, -2, 'blanc', 1) for a in ((4, 6), (-6, -4)) for y in (0, 3)]
    t.boite(-5, 5, 7, 10, -5, 5, 'encre').boite(-7, 7, 8, 11, 4, 6, 'encre', .5)
    for i in range(7): t.boite(-7+i, -5+i, 8, 11, 4-i*2+(i > 5), 6-i*2+(i > 5), 'encre', .5).boite(5-i, 7-i, 8, 11, 4-i*2+(i > 5), 6-i*2+(i > 5), 'encre', .5)
    for q in list(t):
        if q[1] == 10 and t[q] == ('encre', .5): t[q] = ('or_', 0)
    d = cloche(8, 3, -3).boite(-1, 1, -2, 8, -4, -2, 'bois'); return dit(tete=t, droite=d, gauche=rouleau())
def voyageur(k):
    visage(k, 'brun', barbe='brun', mous='brun'); robe(k, 'orange', 0); jambes(k, 'brun', 'cuir', 6); jupe(k, 'orange', 3); cape(k, 'kaki', 'kaki'); col(k, 'cuir', 3, False); ceinture(k, 'cuir_f', 8); k.bandeau('corps', 'turquoise', 0, True); k.dessin('corps', 'avant', ['.tttttt.', '..ttt...', '..tt....', '..tt....', '..t.....'], {'t': 'turquoise'}, 0, True); poignets(k, 'kaki', 7, 9)
    t = chapeau('cuir', 'cuir_f', 8, 4); plume(t, 'turquoise', 5, 8, 0, 6); longs(t, 'brun', -2, -1, 7); nez(t); barbiche(t, 'brun', 2)
    b = baton('bois', -6, 10, -4).boite(-3, 4, 8, 13, -6, -1, 'rouge').boite(-2, 3, 13, 14, -5, -2, 'rouge', 1).boite(-1, 2, 14, 16, -4, -3, 'rouge', 1); [b.__setitem__(q, ('blanc', 1)) for q in ((-2, 9, -6), (1, 10, -6), (-1, 12, -6), (3, 11, -6), (-3, 10, -3), (3, 9, -3))]
    return dit(tete=t, droite=b, gauche=baton('cuir', -10, 8, -4).boite(-1, 2, 7, 9, -5, -2, 'cuir', -.5))

# ---------------------------------------------------------------------------
# Sbires
# ---------------------------------------------------------------------------
def alchimiste(k):
    visage(k, 'blanc', iris='vert_b', barbe='blanc', mous='blanc', chauve=True); robe(k, 'prune_r'); tablier(k, 'cuir', 2, 9); ceinture(k, 'cuir_f', 8); mains(k, 'cuir_f', 9); k.dessin('corps', 'avant', ['v.pv..pv', 'v.pv..pv'], {'v': 'serpent', 'p': 'lilas'}, 9, True); poignets(k, 'prune_r', 7, 9)
    t = nez(barbiche(Cubes(), 'blanc', 3)).boite(-5, 5, 5, 7, -5, 5, 'cuir_f', creux=True)
    for a in ((1, 4), (-4, -1)): t.boite(*a, 5, 8, -6, -5, 'or_').boite(a[0]+1, a[1]-1, 6, 7, -6, -5, 'verre')
    for x0, x1, y0, y1 in ((4, 6, 3, 8), (6, 8, 5, 9), (8, 9, 7, 10)): t.boite(x0, x1, y0, y1, -1, 3, 'blanc', .5).boite(-x1, -x0, y0, y1, -1, 3, 'blanc', .5)
    return dit(tete=t.boite(-4, 4, 2, 7, 4, 6, 'blanc', -.5), droite=fiole('serpent'), gauche=fiole('lilas'))
def mouchard(k):
    visage(k, 'encre', iris='vert_b', bouche='peau_f'); k.dessin('tete', 'avant', ['eeeeeeee', 'eeeeeeee', 'NNNNNNNN', 'NNNNNNNN', 'Nwi..iwN'.replace('.', 'N'), '.NN..NN.'], {'e': 'encre', 'N': 'noir', 'w': 'oeil', 'i': 'vert_b'})
    robe(k, 'nuit', 0); jambes(k, 'nuit', 'cuir_f', 6); jupe(k, 'cuir_f', 3); k.habille('corps', 'cuir_f', 3); cape(k, 'nuit', 'rouge_f', 1); col(k, 'nuit', 3, False); ceinture(k, 'noir', 8, 'acier'); mains(k, 'noir', 9)
    return dit(tete=capuche('nuit'), gauche=livre('rouge'))
def heritiere(k):
    visage(k, 'encre', iris='vert_b', bouche='rouge', femme=True, peau='pale'); robe(k, 'rouge', 0); jambes(k, 'rouge')
    for m in ('jd', 'jg'):
        for f in TOUR: z = k.zone(m, f); [k.met(z, i, j, 'creme', -.06*i) for i in range(12) for j in (1, 2)]
    k.dessin('corps', 'avant', ['.pppppp.', '..pppp..', 'gggppggg', '...gg...', '........', '...c....', '........', '...c....'], {'p': 'pale', 'g': 'creme', 'c': 'or_'}); ceinture(k, 'or_', 8); mains(k, 'pale', 9); poignets(k, 'creme', 7, 9)
    t = meches(Cubes(), 'encre'); longs(t, 'encre', 1, -2).boite(-3, 3, 7, 12, 1, 6, 'encre', .7).boite(-5, 5, 7, 8, -5, 5, 'or_', creux=True).boite(-3, 3, 8, 9, -5, -4, 'or_').boite(-1, 1, 9, 11, -5, -4, 'or_', 1).boite(-1, 1, 8, 9, -6, -5, 'rouge')
    nez(t, 'pale').boite(-4, 4, 7, 8, -4, 4, None)
    r = Cubes().boite(-2, 3, 1, 6, -4, -3, 'or_').boite(-1, 2, 2, 5, -4, -3, None).boite(-1, 2, 6, 9, -5, -2, 'rouge', .5)
    e = Cubes()
    for x in range(-6, 7):
        for y in range(0, 9):
            d = np.hypot(x, y)
            if d < 8 and y >= abs(x)*.6: e[x, y, -4] = ('or_' if d > 7 else 'rouge' if int(np.degrees(np.arctan2(x, y+.1))+90+13)//26 % 2 else 'creme', 0)
    return dit(tete=t, droite=r, gauche=e.boite(0, 1, -2, 1, -4, -3, 'or_'))
def margrave(k):
    visage(k, 'brun_f', mous='brun_f'); robe(k, 'violet', 0); jambes(k, 'suie', 'cuir_f', 6); jupe(k, 'violet', 4); cape(k, 'prune', 'rouge_f'); col(k, 'cuir', 3); ceinture(k, 'cuir_f', 8); poignets(k, 'cuir')
    k.dessin('corps', 'avant', ['.g....g.', '.g....g.', '..g..g..', '...gg...', '...gg...', '...oo...'], {'g': 'or_', 'o': 'rouge'}, 1, True); k.dessin('corps', 'avant', ['...gg...']*12, {'g': 'jaune'})
    t = longs(Cubes(), 'brun_f', -3, -2, 7); nez(t).boite(-3, 3, 1, 2, -5, -4, 'brun_f').boite(-1, 1, -3, 0, -5, -4, 'brun_f').boite(-5, 5, 7, 8, -5, 5, 'or_').boite(-4, 4, 7, 8, -4, 4, None).boite(-6, 7, 8, 10, -6, 6, 'violet').boite(-4, 6, 10, 11, -4, 5, 'violet', .7); plume(t, 'blanc', -4, 9, -2, 7)
    b = Cubes().boite(0, 1, -3, 9, -4, -3, 'or_').boite(-5, 6, 8, 9, -4, -3, 'or_', 1)
    for x in (-5, 5): b.boite(x, x+1, 4, 8, -4, -3, 'or_', -1).boite(x-1, x+2, 3, 4, -5, -2, 'or_')
    return dit(tete=t, droite=b, gauche=baton('cuir_f', -10, 2, -4).boite(-1, 2, 2, 4, -5, -2, 'or_'))
def faussaire(k):
    visage(k, 'rousse', iris='vert_b', bouche='rouge', femme=True); robe(k, 'violet', 3, 'blanc'); k.habille('corps', 'suie', 3); k.habille('corps', 'blanc', 0, 3); k.dessin('corps', 'avant', ['..pppp..', '...pp...', '.s....s.', '..l..l..', '...ll...', '..l..l..', '...ll...'], {'p': 'peau', 's': 'suie', 'l': 'gris'}); poignets(k, 'blanc'); [k.bandeau(m, 'suie', 11) for m in ('jd', 'jg')]
    t = nez(longs(meches(Cubes(), 'rousse'), 'rousse', -5, -4)).boite(-5, 5, 7, 8, -5, 5, 'violet').boite(-4, 4, 7, 8, -4, 4, None).boite(4, 6, 5, 8, 1, 3, 'violet', 1)
    return dit(tete=t, droite=plume_main('encre'), gauche=rouleau())

ROLES = {f.__name__: f for f in (templier, sorciere, goule, astrologue, aubergiste, commere, veilleuse, greffier, inquisiteur, embaumeur, chapelain, fauconnier, pelerine, arbaletrier, chatelain, sonneur, cartographe, fleuriste, jongleur,
                                  ecuyer, somnambule, excommunie, martyr, bavard, voyageur, alchimiste, mouchard, heritiere, margrave, faussaire)}
if __name__ == '__main__':
    R = sys.argv[1]
    for d in ('textures/entity/role', 'textures/item/personnage', 'models/item', 'items'): os.makedirs(f'{R}/{d}', exist_ok=True)
    for r in sys.argv[2:] or ROLES:
        k = Skin(r); pieces = ROLES[r](k); Image.fromarray(k.im).save(f'{R}/textures/entity/role/{r}.png', optimize=True)
        print(r, {n: modele(R, r, n, *p) for n, p in pieces.items()})
