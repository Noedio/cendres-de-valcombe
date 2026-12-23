"""Logo du jeu (la Goule devant l'horloge du beffroi) et de l'Atelier (une statuette à moitié peinte). Appelé par medaillons.py."""
from PIL import ImageDraw, ImageFont
import math
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage as nd

from medaillons import N, OR, _grille, bosse, eclairer, image, sur

POLICE = Path(__file__).resolve().parents[2] / "src/client/resources/assets/valcombe/font/hd/cinzel.ttf"


def cadran(bande, chiffres, champ, encre):
    """Le médaillon des jetons, avec une bande large ; chiffres : les heures peintes dessus."""
    x, y, r = _grille()
    rng = np.random.default_rng(7)
    grain = nd.gaussian_filter(rng.standard_normal((N, N)).astype(np.float32), 2.2); grain /= grain.std()
    tache = nd.gaussian_filter(rng.standard_normal((N, N)).astype(np.float32), 22); tache /= tache.std()
    ri = .70
    h = bosse(r, .925, .992, .034) + bosse(r, ri - .035, ri + .012, .024)
    dore = (r > .925) | ((r > ri - .035) & (r < ri + .012))
    img = champ(x, y, r)
    b = np.array(bande, np.float32) / 255 * (1 + .05 * tache + .03 * grain)[..., None]
    b = b * (1 - .35 * np.exp(-((r - .925) / .035) ** 2) - .25 * np.exp(-((r - ri) / .03) ** 2))[..., None]
    if chiffres:
        c = Image.new("L", (N, N)); d = ImageDraw.Draw(c); rm = (ri + .925) / 2 * N / 2
        for i, t in enumerate(["XII", "I", "II", "III", "IIII", "V", "VI", "VII", "VIII", "IX", "X", "XI"]):
            f = ImageFont.truetype(POLICE, 92)
            f.set_variation_by_axes([800])
            t_ = Image.new("L", (300, 300)); ImageDraw.Draw(t_).text((150, 150), t, 255, f, anchor="mm")
            t_ = t_.rotate(-30 * i, Image.BICUBIC); a = math.radians(30 * i - 90)
            c.paste(255, (int(N / 2 + rm * math.cos(a)) - 150, int(N / 2 + rm * math.sin(a)) - 150), t_)
        m = np.asarray(c).astype(np.float32)[..., None] / 255
        b = b * (1 - m) + np.array(encre, np.float32) / 255 * m
    img = np.where(((r >= ri) & (r <= .93))[..., None], b, img)
    img = np.where(dore[..., None], eclairer(h + grain * .0001, OR * (1 + .05 * tache[..., None]), np.array([.9, .78, .5]) * .8, 22), img)
    for a in (ri + .012, .925, ri - .035):
        img *= 1 - .6 * np.exp(-((r - a) / .007) ** 2)[..., None]
    img *= 1 - (.45 * np.clip((r - .5) / (ri - .53), 0, 1) ** 2 * (r < ri - .035))[..., None]
    return np.dstack([img.clip(0, 1), np.clip((.994 - r) * N / 2 + .5, 0, 1)])


def braise(x, y, r):
    d = np.clip(np.hypot(x, y - .30) / .95, 0, 1)[..., None]
    a, b, c = (np.array(v, np.float32) / 255 for v in ((226, 108, 38), (112, 26, 24), (22, 9, 13)))
    img = np.where(d < .45, a + (b - a) * (d / .45), b + (c - b) * ((d - .45) / .55))
    rng = np.random.default_rng(12)
    for _ in range(46):                       # cendres qui montent
        cx, cy = rng.uniform(-.62, .62), rng.uniform(-.65, .5); s = rng.uniform(.004, .013)
        img = img + np.array([1., .62, .25]) * (np.exp(-(((x - cx) ** 2 + (y - cy) ** 2) / s ** 2)) * rng.uniform(.4, 1))[..., None]
    return img


def papier(x, y, r):
    d = np.clip(np.hypot(x, y + .15) / .9, 0, 1)[..., None]
    return np.array([244, 230, 196], np.float32) / 255 * (1 - d) + np.array([176, 146, 98], np.float32) / 255 * d


K = .84                       # le médaillon laisse de la place aux cornes et aux grelots, qui en sortent
DY = .15


def pose(m):
    """Le médaillon, réduit et descendu dans l'image."""
    c = int(N * K / 2) * 2
    p = Image.fromarray((m.clip(0, 1) * 255).astype(np.uint8), "RGBA").resize((c, c), Image.LANCZOS)
    f = Image.new("RGBA", (N, N)); f.paste(p, ((N - c) // 2, int((N - c) / 2 + DY * N / 2)))
    return np.asarray(f).astype(np.float32) / 255


def figure(a, bas, r_max=.69):
    x, y, _ = _grille()
    yc = (y - DY) / K; r = np.hypot(x / K, yc)
    dans = np.clip((r_max - r) * N * K / 2, 0, 1); z = np.maximum(dans, np.clip(.5 - (yc - bas) * 9, 0, 1))
    al = a[..., 3] * z
    rgb = np.clip(a[..., :3] * 1.12 + .02, 0, 1)
    rgb = rgb * (1 - .6 * np.clip((r - .42) / .27, 0, 1) * np.clip(yc * 1.8, 0, 1))[..., None]
    f = np.maximum(nd.gaussian_filter(nd.maximum_filter(al, size=11), 3) * .85 * z, nd.gaussian_filter(np.roll(al, (20, 14), (0, 1)), 18) * .6 * np.clip((.99 - r) * N * K / 2, 0, 1))
    A = al + f * (1 - al)
    return np.dstack([(rgb * al[..., None] + np.array([.07, .03, .03]) * (f * (1 - al))[..., None]) / np.maximum(A, 1e-4)[..., None], A])


def lire(p):
    return np.asarray(Image.open(p).convert("RGBA").resize((N, N), Image.LANCZOS)).astype(np.float32) / 255


def main(photos, out):
    """Le logo de l'Atelier et l'icône du mod dans les ressources ; ceux du launcher (logo.png, tete.png, valcombe.ico) à côté des photos."""
    src = photos / "logos"
    jeu = sur(pose(cadran((233, 216, 176), True, braise, (58, 26, 22))), figure(lire(src / "logo_goule.png"), -.05))
    image(jeu, 256).save(out.parents[1] / "assets/valcombe/icon.png", optimize=True)
    image(jeu, 512).save(src / "logo.png", optimize=True)
    # Toutes petites tailles : la tête seule, le cadran n'y serait qu'une bouillie.
    tete = lire(src / "logo_tete.png"); _, y, _ = _grille()
    tete[..., 3] *= np.clip((.72 - y) * 60, 0, 1)
    tete = figure(tete, 9)
    tailles = [image(jeu, 256), image(jeu, 128), image(jeu, 64)] + [image(tete, t) for t in (32, 16)]
    tailles.insert(3, image(jeu, 64).resize((48, 48), Image.LANCZOS)); tailles.insert(5, image(tete, 128).resize((24, 24), Image.LANCZOS))
    tailles[0].save(src / "valcombe.ico", format="ICO", sizes=[i.size for i in tailles], append_images=tailles[1:])
    image(tete, 64).save(src / "tete.png", optimize=True)
    peint, brut = lire(src / "logo_peint.png"), lire(photos / "argile/logo_brut.png")
    for p in (peint, brut):    # sans les balles : la figure seule
        morceaux, _ = nd.label(p[..., 3] > .02)
        p[..., 3] *= morceaux == np.bincount(morceaux.ravel())[1:].argmax() + 1
    x, y, r = _grille()
    m = np.clip((x + y * .10 + .012 * np.sin(y * 23) + .006 * np.sin(y * 61) - .0) * 160 + .5, 0, 1)[..., None]
    mi = peint * m + brut * (1 - m)
    atelier = sur(pose(cadran((92, 58, 36), False, papier, (0, 0, 0))), figure(mi, -.05))
    image(atelier, 256).save(out / "logo.png", optimize=True)
