"""Les objets de la partie en cubes, dans le même style que les statuettes : trône, gibet, horloge, objets de la nuit, table du hub.

    python3 -B objets.py <maillages> [objet…]        (quelques secondes pour tous ; numpy et pillow)

Écrit dans le mod items/, models/item/objet_<nom>.json et textures/item/figurine/objet_<nom>.png, et dans <maillages> une copie
à photographier. 16 unités pour un bloc, sol en y = 0, face vers -z ; l'échelle dans le monde est donnée par la scène (Stage.java,
NightTable.java, HubTable.java, Village.java). Chaque objet choisit la taille de son cube pour que ses pixels, une fois agrandi,
restent proches de ceux des blocs.
"""
import json
import sys
from pathlib import Path

import numpy as np

import cubes as cu
import pixels as px


class Objet(px.Cubes):
    """Des cubes posés en coordonnées de cubes ; « b » va de lo compris à hi non compris."""
    def b(s, x0, x1, y0, y1, z0, z1, c, n=0): return s.boite(x0, x1, y0, y1, z0, z1, c, n)

    def planches(s, x0, x1, y0, y1, z0, z1, c='bois', sens='x', large=4, n=0):
        """Des planches côte à côte : un joint sombre entre elles, des abouts décalés."""
        for x in range(x0, x1):
            for y in range(y0, y1):
                for z in range(z0, z1):
                    t, l = {'x': (z - z0, x), 'z': (x - x0, z), 'y': (x - x0, y)}[sens]
                    k = t // large
                    s[x, y, z] = (c, n + (-1.6 if t % large == large - 1 or (l + 7 * k) % 16 == 0 else (.5, 0, -.4)[k % 3]))
        return s

    def poutre(s, x0, x1, y0, y1, z0, z1, axe, c='cuir_f', n=.6):
        """Une poutre : fil du bois en longueur, arêtes un peu plus claires."""
        for x in range(x0, x1):
            for y in range(y0, y1):
                for z in range(z0, z1):
                    a, b = {'x': (y - y0, z - z0), 'y': (x - x0, z - z0), 'z': (x - x0, y - y0)}[axe]
                    s[x, y, z] = (c, n + (.9 if (a + 2 * b) % 3 == 0 else -.3))
        return s

    def disque(s, y0, y1, r, c, n=0, cx=0., cz=0., dedans=0.):
        k = int(r + 2)
        for x in range(int(cx) - k, int(cx) + k):
            for z in range(int(cz) - k, int(cz) + k):
                if dedans <= np.hypot(x + .5 - cx, z + .5 - cz) < r:
                    for y in range(y0, y1): s[x, y, z] = (c, n)
        return s

    def dessin(s, lignes, P, z0, z1, x=None, y=None):
        """Un dessin vu de face, en épaisseur, centré ; la dernière ligne est posée en y."""
        l = max(map(len, lignes)); x0 = l // 2 - 1 if x is None else x; y0 = 0 if y is None else y
        for z in range(z0, z1): s.face(lignes, P, x0, y0 + len(lignes) - 1, z)
        return s


# ---------------------------------------------------------------------------
# La place
# ---------------------------------------------------------------------------
def horloge(o):
    """Cadran couché, le même dessus et dessous."""
    o.disque(9, 12, 16, 'gris', -1.6)
    for x in range(-16, 16):
        for z in range(-16, 16):
            r = np.hypot(x + .5, z + .5); a = np.degrees(np.arctan2(x + .5, z + .5)) % 30
            for y in (8, 12):
                if r < 16: o[x, y, z] = ('gris', -.6)
                if r < 14.6: o[x, y, z] = ('or_', 0)
                if r < 13.4: o[x, y, z] = ('bleu_f', .4)
                if 5.6 <= r < 6.6 or r < 2.2: o[x, y, z] = ('or_', -.6)
    for y in (8, 12):
        for i in range(12):
            t = i * np.pi / 6; u, w = np.sin(t), np.cos(t); fort = i % 3 == 0
            if fort:
                for r in np.arange(8.6, 12.8, .4):
                    for d in (-.6, .6): o[int(np.floor(r * u + d * w)), y, int(np.floor(r * w - d * u))] = ('etoile', 0)
            else:
                x, z = int(round(11 * u)), int(round(11 * w)); o.b(x - 1, x + 1, y, y + 1, z - 1, z + 1, 'or_')
    return .75


def aiguille(o):
    """La longueur est étirée par la scène : les cubes sont donc tassés dans ce sens."""
    o.b(-1, 1, 11, 13, -36, 0, 'or_', -.3); o.b(-1, 1, 13, 14, -34, -4, 'rouge')
    for k in range(6): o.b(-1 - (k + 1) // 2, 1 + (k + 1) // 2, 11, 13, -40 + k, -39 + k, 'or_', .6)
    o.b(-3, 3, 11, 13, -34, -31, 'or_', -.6)
    o.b(-3, 3, 11, 13, -4, 4, 'or_'); o.b(-2, 2, 13, 15, -3, 3, 'rouge_f', .8); o.b(-2, 2, 9, 11, -3, 3, 'rouge_f', .8)
    return (.62, .62, .31)


def gibet(o):
    """Estrade de planches, potence, corde, et la sellette de l'accusé."""
    o.planches(-24, 24, 6, 8, -14, 12, 'bois', 'z', 6)
    for x in (-23, -2, 19): o.poutre(x, x + 4, 0, 6, -12, 11, 'z')
    o.planches(-24, 24, 2, 6, -14, -13, 'bois', 'x', 4, -1.2)
    o.planches(-7, 7, 0, 4, -18, -14, 'bois', 'x', 4)
    for x in (-21, 17):
        o.poutre(x, x + 4, 8, 60, 5, 9, 'y'); o.b(x - 1, x + 5, 8, 11, 4, 10, 'cuir_f', -.4)
        for y in (14, 54): o.b(x - 1, x + 5, y, y + 2, 4, 10, 'acier_f', -1.5)
        s = 1 if x < 0 else -1
        for k in range(12): o.poutre(x + s * (k + 3), x + s * (k + 3) + 4, 46 + k, 49 + k, 6, 8, 'x')
    o.poutre(-26, 26, 60, 64, 4, 10, 'x')
    for x in (-23, 21): o.b(x, x + 2, 61, 63, 3, 4, 'acier_f', -1)
    o.b(-2, 2, 59, 65, 3, 11, 'corde', -.6)
    for y in range(46, 60): o.b(-1, 1, y, y + 1, 4, 6, 'corde', .5 if y % 3 else -1)
    for y in (43, 44, 45, 46, 47): o.b(-2, 2, y, y + 1, 3, 7, 'corde', .4 if y % 2 else -1)
    L = ["..cccc..", ".cc..cc.", "cc....cc", "cc....cc", "cc....cc", "cc....cc", ".cc..cc.", "..cccc.."]
    o.dessin(L, {'c': ('corde', 0)}, 4, 6, y=35)
    o.planches(-6, 6, 13, 15, -8, 2, 'osier', 'x', 5)
    for x in (-5, 3):
        for z in (-7, -1): o.poutre(x, x + 2, 8, 13, z, z + 2, 'y')
    return .5


def beffroi(o):
    """Le portique de la cloche du Conseil ; la cloche est à part, pour qu'elle se balance."""
    for x in range(-8, 8):
        for z in range(-6, 6):
            o[x, 0, z] = ('gris', -1.6 if (x + 4 * (z % 2)) % 4 == 0 else -.8)
            if -7 <= x < 7 and -5 <= z < 5: o[x, 1, z] = ('gris', -1.2 if (x + 2 * (z % 2)) % 4 == 0 else -.2)
    for x in (-7, 5):
        o.poutre(x, x + 2, 2, 25, -1, 1, 'y')
        for k in range(4): o.poutre(x, x + 2, 2, 8 - 2 * k, -2 - k, -1 - k, 'y'); o.poutre(x, x + 2, 2, 8 - 2 * k, 1 + k, 2 + k, 'y')
        s = 1 if x < 0 else -1
        for k in range(3): o.poutre(x + s * (k + 1), x + s * (k + 1) + 2, 21 + k, 23 + k, -1, 1, 'x')
    o.poutre(-8, 8, 25, 27, -1, 1, 'x'); o.b(-1, 1, 24, 25, -1, 1, 'acier_f', -1.5)
    for k in range(5):
        for x in range(-9, 9):
            for z in (*range(-6 + k, -4 + k), *range(4 - k, 6 - k)):
                o[x, 27 + k, z] = ('bleu_f', -.9 if (x + 2 * (k % 2)) % 4 == 0 else .2)
    o.b(-9, 9, 31, 33, -1, 1, 'bleu_f', .8)
    for x in (-8, 7):
        for k in range(4): o.b(x, x + 1, 27 + k, 28 + k, -4 + k, 4 - k, 'bois', -.5)
    return 1


def cloche(o):
    """La cloche seule, accrochée par le haut (y = 16) : c'est là qu'elle tourne."""
    o.b(-1, 1, 14, 16, -1, 1, 'acier_f', -1)
    for y, r, n in ((13, 2, .6), *((k, 3, .3) for k in (10, 11, 12)), *((k, 4, 0) for k in (6, 7, 8, 9)), (5, 5, .8), (4, 5, -.6)):
        o.b(-r, r, y, y + 1, -r, r, 'or_', n)
        for x in (-r, r - 1):
            for z in (-r, r - 1): o.pop((x, y, z), None)
    o.b(-5, 5, 8, 9, -5, 5, None); o.disque(8, 9, 4.6, 'or_', -.9)
    o.b(-3, 3, 4, 8, -3, 3, None); o.b(-1, 1, 2, 8, -1, 1, 'acier_f', -1)
    o.b(-1, 0, 0, 2, 0, 1, 'corde')
    return 1


def _main(o, peau, manche, galon):
    L = ["...pp.pp.pp...", "...pp.pp.pp...", "...pp.pp.pp.pp", "...pp.pp.pp.pp", "...pp.pp.pp.pp", "...ppppppppppp", "pp.ppppppppppp", "pp.ppqqqqqqqpp",
         "ppppppqqqqqqpp", ".pppppqqqqqppp", "..ppppppppppp.", "...pppppppppp.", "....pppppppp.."]
    o.dessin(L, {'p': (peau, .3), 'q': (peau, -.9)}, -1, 2, x=6, y=8)
    o.b(-5, 4, 0, 6, -3, 4, manche); o.b(-6, 5, 6, 8, -4, 5, galon); o.b(-5, 4, 0, 1, -3, 4, manche, -1.2)
    return 1


def main_levee(o): return _main(o, 'peau', 'azur_f', 'acier')
def main_comptee(o): return _main(o, 'or_', 'rouge', 'etoile')


def trone(o):
    """Assise à 11, dossier vers +z, hauteur 32."""
    for x in (-7, 5):
        for z in (-7, 5): o.poutre(x, x + 2, 0, 7, z, z + 2, 'y'); o.b(x, x + 2, 0, 1, z, z + 2, 'or_', -.4)
    o.poutre(-5, 5, 2, 3, -7, -6, 'x'); o.poutre(-5, 5, 2, 3, 6, 7, 'x')
    o.planches(-7, 7, 7, 9, -7, 7, 'bois', 'x', 4); o.b(-7, 7, 8, 9, -8, -7, 'or_', -.3)
    o.b(-6, 6, 9, 11, -6, 5, 'rouge')
    for x in (-6, 5): o.b(x, x + 1, 9, 10, -6, 5, 'rouge_f', .6)
    for x in (-8, 6):
        o.poutre(x, x + 2, 7, 28, 5, 7, 'y'); o.b(x, x + 2, 28, 30, 5, 7, 'or_')
        o.poutre(x, x + 2, 9, 15, -6, -4, 'y'); o.poutre(x, x + 2, 15, 17, -7, 5, 'z', 'bois', .4); o.b(x, x + 2, 15, 17, -8, -7, 'or_')
    o.planches(-6, 6, 9, 28, 5, 7, 'bois', 'y', 4)
    o.b(-5, 5, 11, 27, 4, 5, 'or_', -.4); o.b(-4, 4, 12, 26, 4, 5, 'rouge')
    for x in (-3, 0, 2):
        for y in (14, 18, 22): o[x, y, 4] = ('or_', .6)
    o.b(-5, 5, 28, 30, 5, 7, 'cuir_f', .8); o.b(-3, 3, 30, 31, 5, 7, 'cuir_f', .8); o.b(-1, 1, 31, 32, 5, 7, 'or_')
    o.dessin([".oo.", "orro", "orro", ".oo."], {'o': ('or_', .3), 'r': ('rouge', .5)}, 4, 5, y=27)
    return 1


def trone_voile(o):
    """Le voile de deuil jeté sur le dossier d'un mort : mêmes repères que le trône."""
    for x in range(-9, 9):
        haut = 33 if abs(x + .5) < 4 else 32 if abs(x + .5) < 7 else 31
        n = (-.6, .5, 1.3, .2)[x % 4]
        for y in range(15 + (0, 2, 1, 3, 1)[x % 5], haut):
            o[x, y, 3] = ('nuit', n - 1.4)
            o[x, y, 7] = ('nuit', n - 1.4)
            if abs(x + .5) > 8: o.b(x, x + 1, y, y + 1, 3, 8, 'nuit', n - 1.4)
        o.b(x, x + 1, haut - 1, haut, 3, 8, 'nuit', n - .6)
    o.b(-9, 9, 24, 25, 2, 3, 'noir'); o.dessin([".rr.", "rRrr", "rrRr", ".rr."], {'r': ('rouge_f', 0), 'R': ('rouge', 0)}, 1, 3, y=23)
    return 1


# ---------------------------------------------------------------------------
# La nuit : objets posés sur la table de chevet
# ---------------------------------------------------------------------------
def chevet(o):
    """Le dessus est à 13 : NightTable.java y pose l'objet du pouvoir."""
    o.planches(-10, 10, 12, 13, -6, 6, 'bois', 'x', 4); o.b(-9, 9, 9, 12, -5, 5, 'cuir_f', .8)
    o.b(-5, 5, 9, 12, -6, -5, 'bois', -.4); o.b(-1, 1, 10, 11, -7, -6, 'or_')
    for x in (-9, 7):
        for z in (-5, 3): o.poutre(x, x + 2, 0, 9, z, z + 2, 'y')
        o.poutre(x, x + 2, 3, 4, -3, 3, 'z')
    o.b(-9, -5, 13, 14, 0, 4, 'or_', -.4); o.b(-8, -6, 14, 18, 1, 3, 'blanc'); o.b(-8, -7, 17, 18, 1, 2, 'creme'); o[-8, 18, 2] = ('noir', 0)
    o.b(-8, -7, 19, 21, 2, 3, 'braise_c'); o[-8, 18, 2] = ('braise', 0)
    return 1


def fiole(o):
    for y, r in ((0, 4), (1, 5), (2, 5), (3, 5), (4, 5), (5, 5), (6, 4), (7, 3), (8, 2), (9, 2), (10, 2), (11, 3)):
        plein = y < 5; c = 'serpent' if plein else 'verre'
        o.disque(y, y + 1, r + .3, c, (.9 if y == 4 else -.3) if plein else -.9)
    o.disque(8, 9, 2.9, 'corde'); o.b(-1, 1, 12, 14, -1, 1, 'osier')
    o.b(-2, 2, 2, 5, -6, -5, 'papier', .5); o[-1, 3, -6] = ('rouge', 0); o[0, 3, -6] = ('rouge', 0)
    o[3, 4, -4] = ('blanc', 1); o[3, 3, -4] = ('blanc', 1)
    return 1


def lanterne(o):
    """La lanterne du jeu, en plus grand."""
    o.b(-4, 4, 0, 1, -4, 4, 'acier_f', -1.4); o.b(-3, 3, 1, 8, -3, 3, 'braise_c'); o.b(-2, 2, 2, 6, -4, 4, 'etoile'); o.b(-4, 4, 2, 6, -2, 2, 'etoile')
    for x in (-4, 3):
        for z in (-4, 3): o.b(x, x + 1, 1, 8, z, z + 1, 'acier_f', -1.4)
    o.b(-4, 4, 8, 9, -4, 4, 'acier_f', -1); o.b(-3, 3, 9, 10, -3, 3, 'acier_f', -.6); o.b(-1, 1, 10, 11, -1, 1, 'acier_f', -1.4)
    o.dessin([".aa.", "a..a", "a..a"], {'a': ('acier_f', -.8)}, 0, 1, y=11)
    return 1


def longue_vue(o):
    o.planches(-6, 6, 0, 1, -3, 3, 'cuir_f', 'x', 3, .8)
    for x in (-4, 3): o.b(x, x + 1, 1, 4, -2, 2, 'cuir_f', .4)
    for x0, x1, r, c in ((-10, -9, 2, 'or_'), (-9, -3, 1, 'or_'), (-3, -2, 2, 'or_'), (-2, 3, 2, 'bois'), (3, 4, 3, 'or_'), (4, 10, 2, 'bois'), (10, 12, 3, 'or_')):
        o.b(x0, x1, 5 - r, 5 + r, -r, r, c)
        if r == 3:
            for y in (2, 7):
                for z in (-3, 2): o.b(x0, x1, y, y + 1, z, z + 1, None)
    o.b(11, 12, 3, 7, -2, 2, 'verre'); o.b(-10, -9, 4, 6, -1, 1, 'noir')
    return 1


def dague(o):
    o.b(-11, 11, 0, 1, -4, 4, 'rouge_f'); o.b(-11, 11, 0, 1, -4, -3, 'or_', -.8); o.b(-11, 11, 0, 1, 3, 4, 'or_', -.8)
    for x in range(-10, 3):
        r = 1 if x < -8 else 2
        for z in range(-r, r): o[x, 1, z] = ('acier', 1.2 if z < 0 else -.6)
    o.b(-11, -10, 1, 2, -1, 0, 'acier', 1.2)
    o.b(3, 4, 1, 3, -4, 4, 'or_'); o.b(4, 8, 1, 3, -1, 1, 'cuir_f', .6); o.b(5, 6, 1, 3, -1, 1, 'or_', -.8); o.b(8, 10, 1, 3, -1, 1, 'or_'); o[8, 3, -1] = ('rouge', 1)
    return 1


def encensoir(o):
    for y, r, n in ((0, 3, -.8), (1, 1, -.6), (2, 3, 0), (3, 4, 0), (4, 4, .3), (5, 5, .8), (8, 4, 0), (9, 3, .3), (10, 2, .6), (11, 1, .8)): o.disque(y, y + 1, r + .2, 'or_', n)
    o.disque(6, 8, 3.2, 'braise'); o.disque(6, 7, 2.3, 'braise_c')
    for x, z in ((-4, -1), (3, -1), (-1, -4), (-1, 3)): o.b(x, x + (1 if abs(x) > 1 else 2), 6, 8, z, z + (2 if abs(x) > 1 else 1), 'or_', -.3)
    for s in (-1, 1):
        for k, x in enumerate((5, 5, 4, 4, 3, 3, 2, 2, 1, 1)): o[s * x - (s > 0), 6 + k, 0] = ('acier_f', 0 if k % 2 else 1)
    o.dessin([".oo.", "o..o", ".oo."], {'o': ('or_', 0)}, 0, 1, y=16)
    for x, y in ((1, 13), (-2, 14)): o[x, y, -2] = ('blanc', -.5)
    return 1


def lettre(o):
    """Pour les rôles qui reçoivent une information : un pli cacheté et une plume."""
    o.b(-8, 5, 0, 1, -5, 4, 'papier')
    for k in range(6): o[4 - k, 0, -5 + k] = ('papier', -1.8); o[-8 + k, 0, -5 + k] = ('papier', -1.8)
    o.b(-3, 0, 1, 2, -1, 2, 'rouge'); o[-2, 1, 0] = ('rouge', 1.4)
    o.b(6, 10, 0, 3, 0, 4, 'encre', .5); o.b(7, 9, 3, 4, 1, 3, 'encre', 1.5)
    for k in range(10):
        x = 7 + k // 3
        o[x, 4 + k, 2] = ('acier', -.5)
        if k > 2: o.b(x - 1, x + 2, 4 + k, 5 + k, 2, 3, 'blanc', .4 if k % 3 else -.8)
    o[10, 14, 2] = ('blanc', .5)
    return 1


# ---------------------------------------------------------------------------
# L'aube et le hub
# ---------------------------------------------------------------------------
def porte_barree(o):
    """Deux planches clouées en croix et une couronne de deuil, à poser sur une porte."""
    for s, z in ((1, 0), (-1, -1)):
        for x in range(-9, 9):
            m = 15 + int(np.floor((x + .5) * s * .8))
            for y in range(m - 1, m + 3): o[x, y, z] = ('bois', -1.4 if y in (m - 1,) else .4 if y == m + 2 else 0)
        for x in (-8, 7): o[x, 16 + int(np.floor((x + .5) * s * .8)), z - 1] = ('acier', 0)
    h = np.random.default_rng(4)
    for x in range(-6, 6):
        for y in range(10, 22):
            r = np.hypot(x + .5, y - 15.5)
            if 3 <= r < 5.8: o[x, y, -2] = ('vert_f', h.choice((-1.2, -.4, .5)))
            if 3.6 <= r < 5.2: o[x, y, -3] = ('vert_f', h.choice((-.6, .4, 1.2)))
    for x, y in ((-5, 17), (3, 19), (4, 13), (-3, 20)): o[x, y, -4] = ('rouge', .4)
    o.dessin(["nn....nn", "nnnrrnnn", "nnnrrnnn", "nn.nn.nn", "..n..n..", ".n....n."], {'n': ('nuit', -.6), 'r': ('rouge_f', 0)}, -5, -3, y=8)
    return 1


def cercueil(o):
    """Cercueil fermé sur deux tréteaux, une rose sur le couvercle. Longueur 24 (vers z)."""
    for z in (-8, 6):
        o.poutre(-5, 5, 3, 4, z, z + 2, 'x')
        for x in (-5, 4): o.poutre(x, x + 1, 0, 3, z, z + 2, 'y')
    for z in range(-12, 12):
        r = 3 if z < -10 else 4 if z < -8 else 5 if z < 1 else 4 if z < 8 else 3
        for x in range(-r, r):
            for y in range(4, 9): o[x, y, z] = ('cuir_f', .4 if y % 3 else -.8)
            o[x, 9, z] = ('bois', -1.2 if x % 3 == 0 else .4)
            if -r < x < r - 1 and -12 < z < 11: o[x, 10, z] = ('bois', -1 if x % 3 == 0 else .8)
        if z in (-6, 5):
            for x in (-r - 1, r): o.b(x, x + 1, 6, 7, z - 1, z + 2, 'or_')
    o.b(-1, 1, 11, 12, -9, 3, 'or_'); o.b(-3, 3, 11, 12, -7, -5, 'or_')
    o.b(0, 1, 11, 12, 5, 10, 'vert_f', .8); o[1, 11, 7] = ('vert_f', .8); o.b(-1, 2, 11, 13, 3, 6, 'rouge'); o[0, 13, 4] = ('rouge', 1.2)
    return 1


def table_hub(o):
    """La table de la partie : le village en miniature, une maison par place (HubTable.java compte sur leur cercle)."""
    o.disque(0, 2, 13, 'cuir_f', .3); o.disque(2, 4, 8, 'cuir_f', .8); o.disque(4, 18, 5, 'bois', -.6); o.disque(18, 20, 11, 'cuir_f', .5)
    o.disque(20, 24, 24, 'bois'); o.disque(21, 23, 24.3, 'or_', -.2, dedans=23)
    h = np.random.default_rng(5)
    for x in range(-22, 22):
        for z in range(-22, 22):
            r = np.hypot(x + .5, z + .5)
            if r < 21.8: o[x, 24, z] = ('vert_b', h.choice((-1, -.4, .3)))
            if 11.4 <= r < 13 or r < 7.6: o[x, 24, z] = ('gris', h.choice((-1.6, -1, -.5)))
    for i in range(12):
        a = i * np.pi / 6; x, z = (int(round(16.2 * f(a))) for f in (np.sin, np.cos)); t = 3 + i * 7 % 3; toit = ('rouge', 'rouge_f', 'cuir')[i % 3]
        long = abs(np.sin(a)) > .7                      # le faîte suit le cercle
        o.b(x - 2, x + 2, 25, 25 + t, z - 2, z + 2, 'creme')
        for y in range(25, 25 + t):
            for p in (-2, 1):
                for q in (-2, 1): o[x + p, y, z + q] = ('cuir_f', .8)
        for k in range(3):
            if long: o.b(x - 3 + k, x + 3 - k, 25 + t + k, 26 + t + k, z - 3, z + 3, toit, .3 * k)
            else: o.b(x - 3, x + 3, 25 + t + k, 26 + t + k, z - 3 + k, z + 3 - k, toit, .3 * k)
        d = (-int(np.sign(np.sin(a))), 0) if long else (0, -int(np.sign(np.cos(a))))
        f = (x + (2 if d[0] > 0 else -3), z - 1) if long else (x - 1, z + (2 if d[1] > 0 else -3))
        for q in range(2): o[f[0] + (0 if long else q), 26, f[1] + (q if long else 0)] = ('braise_c', 0)
    o.b(-2, 2, 25, 33, -2, 2, 'gris', -.4); o.b(-3, 3, 33, 34, -3, 3, 'gris', -1.2)
    for k in range(3): o.b(-3 + k, 3 - k, 34 + k * 2, 36 + k * 2, -3 + k, 3 - k, 'bleu_f', .4 * k)
    for x, z in ((0, -3), (0, 2), (-3, 0), (2, 0)): o[x, 31, z] = ('blanc', 1)
    for i in range(12):
        a = (i + .5) * np.pi / 6; x, z = (int(round(19.4 * f(a))) for f in (np.sin, np.cos))
        o.b(x, x + 1, 25, 26, z, z + 1, 'cuir'); o.b(x - 1, x + 2, 26, 28, z - 1, z + 2, 'vert_f'); o.b(x, x + 1, 28, 29, z, z + 1, 'vert_f', 1)
    return .5


OBJETS = {f.__name__: f for f in (horloge, aiguille, gibet, beffroi, cloche, main_levee, main_comptee, trone, trone_voile, chevet, fiole,
                                  lanterne, longue_vue, dague, encensoir, lettre, porte_barree, cercueil, table_hub)}


def fait(nom, sortie):
    o = Objet(); taille = np.array(OBJETS[nom](o), float)
    st = cu.Statuette('objet_' + nom); cu.cubes(st, 'objet', o, lambda q: q * taille)
    P, U, T, png = cu.fichier(st); cu.copie(sortie, 'objet_' + nom, P, U, T, png)
    # le trône garde le nom de l'ancien modèle : les villages déjà bâtis le montrent aussi
    cu.range_modele(f'objet_{nom}', 'trone' if nom == 'trone' else f'objet_{nom}', P, U, T, png)
    q = np.array(P).reshape(-1, 3) / 100
    print(nom, len(T) // 3, 'triangles', q.min(0).round(1).tolist(), q.max(0).round(1).tolist())


if __name__ == '__main__':
    sortie = Path(sys.argv[1]); sortie.mkdir(parents=True, exist_ok=True)
    for n in sys.argv[2:] or OBJETS: fait(n, sortie)
