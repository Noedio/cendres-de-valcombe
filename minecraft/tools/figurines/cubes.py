"""Statuettes des rôles en style Minecraft : le personnage joueur de pixels.py, posé sur un petit socle de blocs.

    python3 -B cubes.py <maillages> [rôle…]        (une seconde par rôle ; numpy et pillow)

Écrit dans le mod items/figurine_<rôle>.json, models/item/figurine_<rôle>.json et textures/item/figurine/<rôle>.png, et dans
<maillages> une copie que photos.js photographie. Même repère que pixels.py : +x = main droite, y vers le haut, regard vers -z.
La lumière du jeu (dessus clair, côtés plus sombres) est peinte dans la texture : elle ne bouge pas quand la statuette tourne.
"""
import base64
import io
import json
import re
import sys
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

import pixels as px

RACINE = Path(__file__).resolve().parents[2] / "src"
MOD = RACINE / "client/resources/assets/valcombe"
ECHELLE = .74                 # un pixel de skin, en seizièmes de bloc
SOCLE = 5                     # épaisseur du socle, en pixels de skin
LUMIERE = {"haut": 1.04, "avant": .97, "arriere": .9, "cote": .78, "bas": .55}


class Statuette:
    def __init__(self, role):
        self.role = role
        self.faces = []       # (coins 4×3 : haut gauche, haut droite, bas droite, bas gauche ; image h×l×3)

    def face(self, coins, image, lumiere, pose):
        self.faces.append((pose(np.array(coins, float)), np.clip(image * LUMIERE[lumiere], 0, 255).astype(np.uint8)))


def rectangles(vu):
    """Découpe un ensemble de cases (ligne, colonne) en rectangles."""
    vu = set(vu)
    while vu:
        i, j = min(vu); l = h = 1
        while (i, j + l) in vu: l += 1
        while all((i + h, j + q) in vu for q in range(l)): h += 1
        vu -= {(i + a, j + b) for a in range(h) for b in range(l)}
        yield i, j, h, l


# Chaque boîte du joueur : son centre, vu depuis les pieds.
CENTRES = {'tete': (0, 28, 0), 'corps': (0, 18, 0), 'bd': (6, 18, 0), 'bg': (-6, 18, 0), 'jd': (2, 6, 0), 'jg': (-2, 6, 0)}


def membre(st, skin, m, pose):
    _, _, l, h, p = px.BOITES[m]
    c = np.array(CENTRES[m], float)
    for sur in (False, True):
        g = (.5 if m == 'tete' else .3) if sur else 0
        X, Y, Z = l / 2 + g, h / 2 + g, p / 2 + g
        # origine (coin haut gauche de l'image), puis les deux bords, pour chaque face
        cadres = {'avant': ((X, Y, -Z), (-X, Y, -Z), (X, -Y, -Z)), 'arriere': ((-X, Y, Z), (X, Y, Z), (-X, -Y, Z)),
                  'droite': ((X, Y, Z), (X, Y, -Z), (X, -Y, Z)), 'gauche': ((-X, Y, -Z), (-X, Y, Z), (-X, -Y, -Z)),
                  'haut': ((X, Y, Z), (-X, Y, Z), (X, Y, -Z)), 'bas': ((X, -Y, Z), (-X, -Y, Z), (X, -Y, -Z))}
        for f, (o, a, b) in cadres.items():
            z = skin.zone(m, f, sur); H, L = z.shape[:2]
            o = np.array(o) + c; u, v = (np.array(a) + c - o) / L, (np.array(b) + c - o) / H
            for i, j, hh, ll in rectangles(zip(*np.nonzero(z[..., 3]))):
                q = o + u * j + v * i
                st.face([q, q + u * ll, q + u * ll + v * hh, q + v * hh], z[i:i + hh, j:j + ll, :3],
                        f if f in LUMIERE else 'cote', pose)


def cubes(st, piece, blocs, pose):
    """Les faces visibles d'une pièce en cubes d'un pixel."""
    h = np.random.default_rng(zlib.crc32((st.role + piece).encode()))
    teinte = {k: px.ton(c, n + (0 if c in px.FIXES else h.choice((-.5, 0, 0, .5)))) for k, (c, n) in blocs.items()}
    # axe, sens, (axe des colonnes, son sens), (axe des lignes, son sens) : l'image se lit face à la face
    for a, s, (cu, su), (cv, sv), lum in ((2, -1, (0, -1), (1, -1), 'avant'), (2, 1, (0, 1), (1, -1), 'arriere'), (0, 1, (2, -1), (1, -1), 'cote'),
                                          (0, -1, (2, 1), (1, -1), 'cote'), (1, 1, (0, -1), (2, -1), 'haut'), (1, -1, (0, -1), (2, 1), 'bas')):
        plans = {}
        for k in blocs:
            voisin = tuple(k[i] + (s if i == a else 0) for i in range(3))
            if voisin not in blocs: plans.setdefault(k[a], set()).add((k[cv] * sv, k[cu] * su))
        for p, vu in plans.items():
            for i, j, hh, ll in rectangles(vu):
                im = np.zeros((hh, ll, 3))
                for y in range(hh):
                    for x in range(ll):
                        k = [0] * 3; k[a], k[cv], k[cu] = p, (i + y) * sv, (j + x) * su; im[y, x] = teinte[tuple(k)]
                def coin(y, x):
                    q = [0.] * 3; q[a] = p + (s > 0)
                    q[cv] = (i + y) * sv + (sv < 0); q[cu] = (j + x) * su + (su < 0)
                    return q
                st.face([coin(0, 0), coin(0, ll), coin(hh, ll), coin(hh, 0)], im, lum, pose)


def tourne(angle, pivot):
    """Rotation autour de l'axe des épaules : angle positif = vers l'avant et le haut."""
    t = np.radians(angle); c, s = np.cos(t), np.sin(t); w = np.array(pivot, float)
    return lambda q: (q - w) @ np.array([[1, 0, 0], [0, c, -s], [0, s, c]]).T + w


def socle(camp, role):
    """Un petit tertre de blocs : pierre, bande à la couleur du camp, puis de l'herbe, de la roche rouge ou un chemin."""
    s = px.Cubes(); h = np.random.default_rng(zlib.crc32(role.encode()) + 1)
    bande = {'bien': 'azur_f', 'mal': 'rouge', 'neutre': 'moutarde'}[camp]
    sol = {'bien': ('vert_b', 'cuir'), 'mal': ('prune', 'prune'), 'neutre': ('sable', 'bure')}[camp]
    for x in range(-10, 10):
        for z in range(-10, 10):
            r = np.hypot(x + .5, z + .5)
            if r < 10: s[x, 0, z] = ('gris', h.choice((-3, -2.4, -2)))
            if r < 9.3:
                for y in (1, 2): s[x, y, z] = ('or_', 0) if (x - z) % 6 == 0 else (bande, 1 - y)
            if r < 8.7:
                s[x, 3, z] = (sol[1], h.choice((-1, 0)))
                s[x, 4, z] = (sol[0], h.choice((-1, -.5, 0, .6)))
    fleurs = {'bien': ('jaune', 'blanc', 'rouge'), 'mal': ('braise', 'braise_c', 'os'), 'neutre': ('gris', 'gris', 'vert')}[camp]
    for c in fleurs:
        a = h.uniform(.3, np.pi - .3) + np.pi; r = h.uniform(6.6, 7.8)
        s[int(np.floor(r * np.cos(a))), 5, int(np.floor(r * np.sin(a)))] = (c, 0)
    return s


def camp_de(java, role):
    m = re.search(r'^\s*' + role.upper() + r'\("[^"]*",\s*RoleType\.([A-Z]+)', java, re.M)
    return 'neutre' if role == 'voyageur' else 'mal' if m and m[1] in ('SBIRE', 'DEMON') else 'bien'


def assemble(role, camp, tete=False):
    k = px.Skin(role); pieces = px.ROLES[role](k); st = Statuette(role)
    monte = lambda q: (q + (0, SOCLE, 0)) * ECHELLE
    for m in ('tete',) if tete else ('tete', 'corps', 'jd', 'jg'): membre(st, k, m, monte)
    if 'tete' in pieces: cubes(st, 'tete', pieces['tete'][0], lambda q: monte(q + (0, 24, 0)))
    if tete: return st
    for m, piece, x in (('bd', 'droite', 6), ('bg', 'gauche', -6)):
        bras = tourne(20 if piece in pieces else 0, (x, 22, 0))
        membre(st, k, m, lambda q, b=bras: monte(b(q)))
        if piece in pieces:
            blocs, bascule = pieces[piece]
            main = tourne(bascule, (0, -1.5, 1))
            cubes(st, piece, blocs, lambda q, b=bras, n=main: monte(b(n(q) + (x, 13, 0))))
    cubes(st, 'socle', socle(camp, role), lambda q: q * ECHELLE)
    return st


def range_texture(faces):
    """Une image carrée où chaque face a sa place, entourée d'un pixel de sa propre couleur ; les faces pareilles se partagent la leur."""
    uniques = {}
    for n, (_, im) in enumerate(faces): uniques.setdefault((im.shape, im.tobytes()), []).append(n)
    lots = sorted(uniques.values(), key=lambda v: (-faces[v[0]][1].shape[0], -faces[v[0]][1].shape[1]))
    cote = 64
    while True:
        x = y = ligne = 0; places = {}
        for lot in lots:
            h, l = faces[lot[0]][1].shape[:2]
            if x + l + 2 > cote: x, y, ligne = 0, y + ligne, 0
            for n in lot: places[n] = (x + 1, y + 1)
            x += l + 2; ligne = max(ligne, h + 2)
        if y + ligne <= cote: break
        cote *= 2
    im = np.zeros((cote, cote, 3), np.uint8)
    for lot in lots:
        a = np.pad(faces[lot[0]][1], ((1, 1), (1, 1), (0, 0)), mode='edge'); x, y = places[lot[0]]
        im[y - 1:y - 1 + a.shape[0], x - 1:x - 1 + a.shape[1]] = a
    return im, places


def fichier(st):
    im, places = range_texture(st.faces); cote = im.shape[0]; P, U, T = [], [], []
    for n, (coins, a) in enumerate(st.faces):
        x, y = places[n]; h, l = a.shape[:2]; k = len(P) // 3
        P += np.round(coins * 100).astype(int).ravel().tolist()
        U += [round(v * 10000 / cote) for q in ((x, y), (x + l, y), (x + l, y + h), (x, y + h)) for v in q]
        T += [k, k + 2, k + 1, k, k + 3, k + 2]
    image = Image.fromarray(im).quantize(256, dither=Image.Dither.NONE); f = io.BytesIO(); image.save(f, 'PNG', optimize=True)
    return P, U, T, f.getvalue()


def copie(sortie, nom, P, U, T, png):
    (sortie / f'{nom}.json').write_text(json.dumps({'p': P, 'u': U, 'i': T, 't': 'data:image/png;base64,' + base64.b64encode(png).decode()}, separators=(',', ':')))


def range_modele(texture, objet, P, U, T, png, modele=None):
    """Dans le mod : la texture, le modèle et l'objet qui le montre."""
    modele = modele or texture; nom = f'valcombe:item/figurine/{texture}'
    (MOD / f'textures/item/figurine/{texture}.png').write_bytes(png)
    (MOD / f'models/item/{modele}.json').write_text(json.dumps({'fabric:type': 'valcombe:maillage', 'textures': {'t': nom, 'particle': nom}, 'points': P, 'uv': U, 'triangles': T}, separators=(',', ':')))
    (MOD / f'items/{objet}.json').write_text(json.dumps({'model': {'type': 'minecraft:model', 'model': f'valcombe:item/{modele}'}}, indent=1))


def ecrit(st, sortie):
    role = st.role; P, U, T, png = fichier(st); copie(sortie, role, P, U, T, png)
    if role == 'goule':       # la tête seule, pour les toutes petites icônes
        copie(sortie, 'goule_tete', *fichier(assemble(role, 'mal', tete=True)))
    range_modele(role, f'figurine_{role}', P, U, T, png, f'figurine_{role}')
    q = np.array(P).reshape(-1, 3) / 100
    return len(T) // 3, q.min(0).round(1).tolist(), q.max(0).round(1).tolist()


if __name__ == '__main__':
    sortie = Path(sys.argv[1]); sortie.mkdir(parents=True, exist_ok=True)
    java = (RACINE / 'main/java/fr/valcombe/rules/Role.java').read_text(encoding='utf-8')
    for r in sys.argv[2:] or px.ROLES: print(r, *ecrit(assemble(r, camp_de(java, r)), sortie))
