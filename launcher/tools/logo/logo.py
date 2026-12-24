"""Le logo du launcher : le crâne cornu de Valcombe devant la lune-horloge, dessiné au pixel.

    python launcher/tools/logo/logo.py          écrit launcher/Assets/valcombe.ico et tete.png

Demande numpy, scipy et pillow. Chaque dessin est une moitié gauche : l'autre en est le miroir. Les petites tailles ont
leur propre dessin, posé pixel pour pixel : une grande image réduite n'y serait qu'une bouillie.
"""
import io
import math
import struct
import sys
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage as nd

ASSETS = Path(__file__).resolve().parents[2] / "Assets"

COULEURS = {  # couleur, épaisseur du relief
    "h": ((92, 20, 26), 2), "H": ((138, 28, 32), 3), "R": ((190, 40, 40), 4), "r": ((226, 72, 56), 4),
    "W": ((248, 238, 212), 6), "B": ((224, 206, 170), 5), "D": ((170, 144, 112), 4), "d": ((112, 86, 72), 3),
    "K": ((34, 16, 24), 1), "E": ((255, 122, 24), 1), "Y": ((255, 222, 96), 1),
}

GRAND = """
..h...........
.hH...........
.hH...........
hHR...........
hHR...........
hHRR..........
hHRRr.....BWWW
hHRRRr..BBWWWW
.hHRRRrrBWWWWW
.hHHRRRRBWWWWW
..hHHRRRBWWWWB
...hhHHHBBWWWB
......hhDBBWWB
........DDDBWW
........DKKDDB
........DKEKKD
........DKYEKB
........BDKKDB
........dBBBBK
.........DBBKK
.........dDBBK
..........DBBB
..........KDKD
..........KBKB
..........KBKB
..........KdKd
"""

MOYEN = """
.h.........
hH.........
hH.........
hR.........
hRR........
hRRr...BWWW
hRRRr.BWWWW
.hRRRrBWWWW
.hHRRRBWWWW
..hHHHBBWWB
.....hDBBWW
......DKDDB
......KKEKB
......DKYKB
......BDKDB
.......DBBK
.......DBBK
........DBB
........BKB
........BKB
........dKd
"""

PETIT = """
.h......
hH......
hR......
hRr..BWW
hRRrBWWW
.hRRBWWW
..hhBWWB
....DDWW
....KKDB
....KYKB
....DKKB
.....DBK
.....DBB
.....KBK
.....dDd
"""


def grille(dessin):
    return [ligne + ligne[::-1] for ligne in dessin.split()]


def fond(n, rayon):
    """La nuit, et la lune qui porte les douze heures de l'horloge."""
    a = np.zeros((n, n, 4))
    c = (n - 1) / 2
    for y in range(n):
        for x in range(n):
            coin = (min(x, n - 1 - x), min(y, n - 1 - y))
            if sum(coin) < (n // 10):
                continue
            t = y / (n - 1)
            col = np.array((30, 44, 84)) * (1 - t) + np.array((13, 18, 38)) * t
            d = math.hypot(x - c, y - c)
            if d <= rayon:
                u = (x - c + y - c) / (2 * rayon)
                col = np.array((255, 214, 120)) * (.5 - u / 2) + np.array((222, 150, 62)) * (.5 + u / 2)
                if d > rayon - 1:
                    col = np.array((150, 82, 36))
            a[y, x] = (*col, 255)
    if n >= 24:
        for h in range(12):  # des traits tenus au bord : détachés, ils font des taches
            s, k = math.sin(math.radians(30 * h)), math.cos(math.radians(30 * h))
            for r in np.arange(rayon - (3.6 if h % 3 == 0 else 1.6), rayon, .5):
                a[int(round(c - r * k)), int(round(c + r * s)), :3] = (150, 82, 36)
    return a


def composer(dessin, n, rayon, haut):
    """La grille de couleurs, et le relief de chaque pixel."""
    a = fond(n, rayon) if rayon else np.zeros((n, n, 4))
    z = np.zeros((n, n))
    g = grille(dessin)
    gauche = (n - len(g[0])) // 2
    pleins = np.zeros((n, n), bool)
    for j, ligne in enumerate(g):
        for i, ch in enumerate(ligne):
            if ch != ".":
                y, x = j + haut, i + gauche
                a[y, x] = (*COULEURS[ch][0], 255)
                z[y, x] = COULEURS[ch][1]
                pleins[y, x] = True
    if rayon:  # un trait sombre détache le crâne de la lune
        bord = nd.binary_dilation(pleins) & ~pleins & (a[..., 3] > 0)
        a[bord, :3] = a[bord, :3] * .25 + np.array((34, 12, 22)) * .75
    return a, z


def rendre(a, z, pas):
    """Chaque pixel devient un petit bloc éclairé d'en haut à gauche ; les yeux brillent."""
    n = a.shape[0]
    grand = lambda m: np.repeat(np.repeat(m, pas, 0), pas, 1).astype(float)
    rgb, alpha, h = grand(a[..., :3]), grand(a[..., 3]) / 255, grand(z)
    b = max(1, pas // 8)
    for dy, dx, force in ((b, 0, 1), (0, b, .6)):
        avant, apres = np.roll(h, (dy, dx), (0, 1)), np.roll(h, (-dy, -dx), (0, 1))
        rgb *= (1 + .10 * force * np.clip(h - avant, 0, 3))[..., None]
        rgb *= (1 - .13 * force * np.clip(h - apres, 0, 3))[..., None]
    ombre = np.zeros_like(h)
    for k in range(1, int(pas * 1.1)):  # l'ombre portée d'un bloc sur les plus bas
        ombre = np.maximum(ombre, np.roll(h, (k, k // 2), (0, 1)) - k * 3 / pas > h)
    rgb *= (1 - .34 * nd.gaussian_filter(ombre.astype(float), pas / 10))[..., None]
    yeux = grand(((a[..., 0] == 255) & (z == 1)).astype(float))
    lueur = nd.gaussian_filter(yeux, pas * .9) * 1.0 + nd.gaussian_filter(yeux, pas * 2.4) * .8
    rgb += lueur[..., None] * np.array((255, 96, 20)) * .55 * (1 - yeux[..., None])
    return Image.fromarray(np.dstack([rgb.clip(0, 255), alpha * 255]).round().astype(np.uint8), "RGBA")


def exact(a):
    return Image.fromarray(a.round().astype(np.uint8), "RGBA")


def ico(images, chemin):
    """Écrit l'icône à la main : Pillow remplace sinon les dessins des petites tailles par des réductions."""
    donnees = []
    for im in images:
        f = io.BytesIO(); im.save(f, "PNG", optimize=True); donnees.append(f.getvalue())
    pos = 6 + 16 * len(images)
    tete = struct.pack("<HHH", 0, 1, len(images))
    for im, d in zip(images, donnees):
        tete += struct.pack("<BBBBHHII", im.width % 256, im.height % 256, 0, 0, 1, 32, len(d), pos)
        pos += len(d)
    chemin.write_bytes(tete + b"".join(donnees))


def main(sortie):
    g, zg = composer(GRAND, 32, 14.6, 3)
    m, zm = composer(MOYEN, 24, 11.4, 2)
    p, zp = composer(PETIT, 16, 7.4, 0)
    maitre = rendre(g, zg, 32)
    images = [exact(p), exact(m).resize((20, 20), Image.LANCZOS), exact(m), exact(g),
              maitre.resize((40, 40), Image.LANCZOS), rendre(m, zm, 16).resize((48, 48), Image.LANCZOS),
              *(maitre.resize((t, t), Image.LANCZOS) for t in (64, 128, 256))]
    ico(images, sortie / "valcombe.ico")
    t, zt = composer(GRAND, 28, 0, 1)
    rendre(t, zt, 16).resize((224, 224), Image.LANCZOS).save(sortie / "tete.png", optimize=True)
    return images


if __name__ == "__main__":
    main(Path(sys.argv[1]) if len(sys.argv) > 1 else ASSETS)
