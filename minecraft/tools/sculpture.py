"""Sculpture de figurines en petits cubes, pour les modèles 3D du mod (utilisé par make_figurines.py).

Une figurine est une somme de formes simples (capsules, ellipsoïdes, cônes…) fondues entre elles, chacune avec sa
matière. Le volume est ensuite découpé en petits cubes, peint (grain, creux assombris, arêtes éclaircies) et réduit
au plus petit nombre de rectangles, dans le format de modèle JSON de Minecraft avec une texture par figurine.

Repère : x vers la gauche du personnage vu de face, y vers le haut, z vers l'arrière ; le personnage regarde
vers -z (la face « north », celle qu'une entité d'affichage montre au joueur). Unités : seizièmes de bloc,
0 au centre du socle. Demande numpy.
"""
import numpy as np


# ---------------------------------------------------------------------------
# Bruit
# ---------------------------------------------------------------------------
def bruit(p, graine=0):
    """Bruit de valeur lissé en 3D, entre 0 et 1."""
    i = np.floor(p).astype(np.int64)
    f = p - i
    f = f * f * (3 - 2 * f)

    def h(dx, dy, dz):
        n = (i[..., 0] + dx) * 374761393 + (i[..., 1] + dy) * 668265263 + (i[..., 2] + dz) * 2147483647 + graine * 974711
        n = (n ^ (n >> 13)) * 1274126177
        return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0

    def mix(a, b, t):
        return a + (b - a) * t
    x, y, z = f[..., 0], f[..., 1], f[..., 2]
    return mix(mix(mix(h(0, 0, 0), h(1, 0, 0), x), mix(h(0, 1, 0), h(1, 1, 0), x), y),
               mix(mix(h(0, 0, 1), h(1, 0, 1), x), mix(h(0, 1, 1), h(1, 1, 1), x), y), z)


def fbm(p, graine=0, n=3):
    s, a, t = 0.0, 0.5, 0.0
    for k in range(n):
        s = s + a * bruit(p * 2 ** k, graine + k)
        t += a
        a /= 2
    return s / t


# ---------------------------------------------------------------------------
# Volume
# ---------------------------------------------------------------------------
class Volume:
    """Champ de distance sur une grille, et matière de chaque point."""

    def __init__(self, pas=0.8, demi=12.0, haut=32.0):
        n = int(round(2 * demi / pas))
        m = int(round(haut / pas))
        self.pas, self.demi, self.haut = pas, demi, haut
        a = (np.arange(n) + 0.5) * pas - demi
        b = (np.arange(m) + 0.5) * pas
        self.x, self.y, self.z = np.meshgrid(a, b, a, indexing="ij")
        self.p = np.stack([self.x, self.y, self.z], -1)
        self.d = np.full(self.x.shape, 1e3)
        self.m = np.zeros(self.x.shape, np.int16)
        self.noms = {}

    def _id(self, matiere):
        return self.noms.setdefault(matiere, len(self.noms) + 1)

    # Formes : chacune rend sa distance
    def capsule(self, a, b, ra, rb=None):
        rb = ra if rb is None else rb
        a, b = np.array(a, float), np.array(b, float)
        ab = b - a
        t = np.clip(((self.p - a) @ ab) / max(ab @ ab, 1e-9), 0, 1)
        return np.linalg.norm(self.p - a - t[..., None] * ab, axis=-1) - (ra + (rb - ra) * t)

    def courbe(self, pts, rayons):
        d = None
        for k in range(len(pts) - 1):
            e = self.capsule(pts[k], pts[k + 1], rayons[k], rayons[k + 1])
            d = e if d is None else np.minimum(d, e)
        return d

    def ellipsoide(self, c, r):
        q = (self.p - np.array(c, float)) / np.array(r, float)
        k = np.linalg.norm(q, axis=-1)
        g = np.linalg.norm(q / np.array(r, float), axis=-1)
        return k * (k - 1) / np.maximum(g, 1e-6)

    def boite(self, c, r, rond=0.0, tour=(0, 0, 0)):
        """tour : rotation en degrés autour de x, y, z."""
        q = (self.p - np.array(c, float)) @ rotation(tour)
        q = np.abs(q) - (np.array(r, float) - rond)
        return np.linalg.norm(np.maximum(q, 0), axis=-1) + np.minimum(q.max(-1), 0) - rond

    def disque(self, y0, y1, r):
        return np.maximum(np.hypot(self.x, self.z) - r, np.abs(self.y - (y0 + y1) / 2) - (y1 - y0) / 2)

    # Assemblage
    def ajoute(self, d, matiere, fondu=0.0):
        self.m = np.where(d < self.d, self._id(matiere), self.m)
        if fondu > 0:
            h = np.maximum(fondu - np.abs(self.d - d), 0) / fondu
            self.d = np.minimum(self.d, d) - h * h * fondu / 4
        else:
            self.d = np.minimum(self.d, d)

    def creuse(self, d, matiere=None, bord=0.6):
        if matiere:
            self.m = np.where((d < bord) & (self.d < 0), self._id(matiere), self.m)
        self.d = np.maximum(self.d, -d)

    def visage(self, carte, haut, legende):
        """Peint un visage pixel par pixel sur les cubes les plus en avant. carte : lignes de haut en bas ;
        legende : lettre -> (matière, creusé d'un cube ou non). Les autres lettres ne changent rien."""
        n = self.d.shape[0]
        for j, ligne in enumerate(carte):
            y = int(round(haut / self.pas)) - 1 - j
            for i, l in enumerate(ligne):
                x = n // 2 + len(ligne) // 2 - 1 - i     # la gauche de l'image est du côté des x positifs
                pleins = np.where(self.d[x, y] < 0)[0]
                if l not in legende or not len(pleins):
                    continue
                matiere, creux = legende[l]
                z = pleins[0]
                if creux:
                    self.d[x, y, z] = 1.0
                    z += 1
                self.d[x, y, z] = -1.0
                self.m[x, y, z] = self._id(matiere)

    def peint(self, masque, matiere):
        self.m = np.where(masque, self._id(matiere), self.m)


def rotation(tour):
    ax, ay, az = np.radians(tour)
    cx, sx, cy, sy, cz, sz = np.cos(ax), np.sin(ax), np.cos(ay), np.sin(ay), np.cos(az), np.sin(az)
    return (np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
            @ np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]))


# ---------------------------------------------------------------------------
# Peinture
# ---------------------------------------------------------------------------
TONS = 7


def _flou(a, r):
    """Moyenne glissante de rayon r (en cubes) sur les trois axes."""
    for ax in range(3):
        c = np.cumsum(np.pad(a, [(r + 1, r) if k == ax else (0, 0) for k in range(3)], mode="edge"), axis=ax)
        n = a.shape[ax]
        a = (np.take(c, np.arange(2 * r + 1, n + 2 * r + 1), ax) - np.take(c, np.arange(0, n), ax)) / (2 * r + 1)
    return a


def couleurs(v, plein, matieres):
    """Couleur (0 à 255) de chaque cube : matière, grain, creux assombris et arêtes éclaircies.
    matieres : nom -> (couleur sombre, couleur claire, taille du grain) ; « lueur » reste pure."""
    sortie = np.zeros(plein.shape + (3,))
    occ = plein.astype(float)
    pres, loin = _flou(occ, 1), _flou(occ, max(2, int(round(1.6 / v.pas))))
    fin = bruit(v.p * 7.3, 91) - 0.5
    for nom, k in v.noms.items():
        s = plein & (v.m == k)
        if not s.any():
            continue
        bas, clair, grain = matieres[nom][:3]
        if nom.startswith("lueur"):
            sortie[s] = clair
            continue
        t = np.clip(0.5 + 1.5 * (fbm(v.p[s] * grain, k * 7) - 0.5) + 0.3 * fin[s], 0, 1)
        # Arêtes : peu de voisins pleins. Creux : beaucoup.
        t = np.clip(t + 1.1 * (0.6 - pres[s]), 0, 1)
        t = np.round(t * TONS) / TONS          # peu de tons par matière, comme une texture du jeu
        c = np.array(bas) + (np.array(clair) - np.array(bas)) * t[:, None]
        sortie[s] = c * (np.round(np.clip(1.42 - 0.95 * loin[s], 0.45, 1.1) * 8) / 8)[:, None]
    return np.clip(sortie, 0, 255)


# ---------------------------------------------------------------------------
# Modèle Minecraft
# ---------------------------------------------------------------------------
FACES = [("east", 0, 1), ("west", 0, -1), ("up", 1, 1), ("down", 1, -1), ("south", 2, 1), ("north", 2, -1)]


def _rectangles(visible, libre):
    """Couvre les cases visibles par des rectangles ; « libre » : cases cachées, qu'un rectangle peut recouvrir."""
    reste = visible.copy()
    ok = visible | libre
    n, m = ok.shape
    while True:
        idx = np.argwhere(reste)
        if not len(idx):
            return
        i, j = idx[0]
        meilleur = None
        jmax, i1 = m, i
        while i1 < n and ok[i1, j]:
            ligne = ok[i1, j:jmax]
            stop = np.argmin(ligne) if not ligne.all() else len(ligne)
            jmax = j + stop
            gain = reste[i:i1 + 1, j:jmax].sum()
            if meilleur is None or gain > meilleur[0]:
                meilleur = (gain, i1 + 1, jmax)
            i1 += 1
        _, i1, j1 = meilleur
        r = reste[i:i1, j:j1]
        li, co = np.where(r.any(1))[0], np.where(r.any(0))[0]
        yield i + li[0], i + li[-1] + 1, j + co[0], j + co[-1] + 1
        reste[i:i1, j:j1] = False


def _range(tailles, cote):
    """Range des rectangles (largeur, hauteur) sur des étagères, avec un pixel de marge."""
    ordre = sorted(range(len(tailles)), key=lambda k: (-tailles[k][1], -tailles[k][0]))
    x = y = h = 0
    place = [None] * len(tailles)
    for k in ordre:
        w, t = tailles[k][0] + 2, tailles[k][1] + 2
        if x + w > cote:
            x, y, h = 0, y + h, 0
        if y + t > cote or w > cote:
            return None
        place[k] = (x + 1, y + 1)
        x += w
        h = max(h, t)
    return place


def modele(v, matieres, texture):
    """Rend (modèle JSON, image RGB numpy)."""
    plein = v.d < 0.12 * v.pas
    rgb = couleurs(v, plein, matieres)
    lueurs = [k for n, k in v.noms.items() if n.startswith("lueur")]
    brille = plein & np.isin(v.m, lueurs)
    bord = np.pad(plein, 1)
    quads = []
    for nom, ax, sens in FACES:
        vois = np.roll(bord, -sens, ax)[1:-1, 1:-1, 1:-1]
        vis = plein & ~vois
        cache = plein & vois
        for k in range(plein.shape[ax]):
            a, c, b = (np.take(q, k, ax) for q in (vis, cache, brille))
            if not a.any():
                continue
            coul = np.take(rgb, k, ax)
            for lum in (False, True):
                for r in _rectangles(a & (b == lum), c):
                    quads.append((nom, ax, sens, k, r, coul[r[0]:r[1], r[2]:r[3]], lum))
    # Orientation de chaque face dans la texture (convention du jeu)
    tuiles = []
    for nom, ax, sens, k, r, c, lum in quads:
        if ax == 0:      # axes (y, z)
            c = c[::-1]                       # haut de l'image = y grand
            c = c[:, ::-1] if sens > 0 else c   # east : z décroît vers la droite
        elif ax == 1:    # axes (x, z)
            c = c.transpose(1, 0, 2)
            c = c if sens > 0 else c[::-1]
        else:            # axes (x, y)
            c = c.transpose(1, 0, 2)[::-1]
            c = c if sens > 0 else c[:, ::-1]   # north : x décroît vers la droite
        tuiles.append(c)
    cote = 64
    while (place := _range([(t.shape[1], t.shape[0]) for t in tuiles], cote)) is None:
        cote *= 2
    img = np.zeros((cote, cote, 3)) + rgb[plein].mean(0)
    el = []
    for (nom, ax, sens, k, r, _, lum), t, (px, py) in zip(quads, tuiles, place):
        h, w = t.shape[:2]
        img[py - 1:py + h + 1, px - 1:px + w + 1] = np.pad(t, ((1, 1), (1, 1), (0, 0)), mode="edge")
        plan = (k + (sens > 0)) * v.pas
        de, a = [0.0] * 3, [0.0] * 3
        autres = [q for q in range(3) if q != ax]
        de[ax] = a[ax] = plan
        for q, (u0, u1) in zip(autres, (r[:2], r[2:])):
            de[q], a[q] = u0 * v.pas, u1 * v.pas
        for q in (0, 2):
            de[q] += 8 - v.demi
            a[q] += 8 - v.demi
        e = {"from": [round(q, 3) for q in de], "to": [round(q, 3) for q in a],
             "faces": {nom: {"texture": "#t", "uv": [round(q * 16 / cote, 4) for q in (px, py, px + w, py + h)]}}}
        if lum:
            e["light_emission"] = 15
        el.append(e)
    return {"textures": {"t": texture, "particle": texture}, "elements": el}, img.round().astype(np.uint8)


# ---------------------------------------------------------------------------
# Skin de joueur (disposition 64 x 64, en 128 px)
# ---------------------------------------------------------------------------
class Skin:
    """Skin au format de Minecraft, peint par parties. Chaque partie a une seconde couche (nom suivi de 2).
    Les coordonnées d'une face vont de gauche à droite et de haut en bas, vues de l'extérieur."""

    PARTIES = {  # nom : (u, v, largeur, hauteur, profondeur)
        "tete": (0, 0, 8, 8, 8), "tete2": (32, 0, 8, 8, 8),
        "corps": (16, 16, 8, 12, 4), "corps2": (16, 32, 8, 12, 4),
        "bras_droit": (40, 16, 4, 12, 4), "bras_droit2": (40, 32, 4, 12, 4),
        "bras_gauche": (32, 48, 4, 12, 4), "bras_gauche2": (48, 48, 4, 12, 4),
        "jambe_droite": (0, 16, 4, 12, 4), "jambe_droite2": (0, 32, 4, 12, 4),
        "jambe_gauche": (16, 48, 4, 12, 4), "jambe_gauche2": (0, 48, 4, 12, 4),
    }
    FACES = ("haut", "bas", "droite", "avant", "gauche", "arriere")

    def __init__(self, matieres, finesse=2):
        self.matieres, self.finesse = matieres, finesse
        self.image = np.zeros((64 * finesse, 64 * finesse, 4), np.uint8)

    def _face(self, partie, face):
        u, v, l, h, p = (q * self.finesse for q in self.PARTIES[partie])
        return {"haut": (u + p, v, l, p), "bas": (u + p + l, v, l, p), "droite": (u, v + p, p, h), "avant": (u + p, v + p, l, h),
                "gauche": (u + p + l, v + p, p, h), "arriere": (u + 2 * p + l, v + p, l, h)}[face]

    def zone(self, partie, face, matiere, ou):
        """Peint les pixels où ou(x, y, largeur, hauteur) est vrai. face None : les quatre côtés."""
        for f in (face,) if face else self.FACES[2:]:
            u, v, l, h = self._face(partie, f)
            y, x = np.mgrid[0:h, 0:l]
            m = np.broadcast_to(ou(x, y, l, h), (h, l))
            bas, clair, grain = self.matieres[matiere][:3]
            if matiere.startswith("lueur"):
                t = np.ones((h, l))
            else:
                # Tons par plaques, plus sombre vers le bas et sur les bords
                p = np.stack([(x + u) * 0.5, (y + v) * 0.5, np.full((h, l), 3.0)], -1)
                t = 0.5 + 1.1 * (fbm(p * max(grain, 0.6), len(matiere) * 7) - 0.5) + 0.25 * (bruit(p * 3.7, 5) - 0.5)
                t = t + (0.2 - 0.35 * y / max(h - 1, 1)) * (f not in ("haut", "bas")) - 0.3 * (f == "bas")
                t = np.round(np.clip(t, 0, 1) * TONS) / TONS
            c = np.array(bas) + (np.array(clair) - np.array(bas)) * t[..., None]
            cible = self.image[v:v + h, u:u + l]
            cible[m] = np.concatenate([c, np.full((h, l, 1), 255.0)], -1)[m].round().astype(np.uint8)

    def piece(self, partie, matiere, faces=FACES):
        for f in faces:
            self.zone(partie, f, matiere, lambda x, y, l, h: x >= 0)

    def dessin(self, partie, face, lignes, legende):
        a = np.array([list(q) for q in lignes])
        for lettre, matiere in legende.items():
            self.zone(partie, face, matiere, lambda x, y, l, h: a == lettre)
