"""Jetons du jeu : un médaillon doré et émaillé en gros pixels, et le buste de la statuette de chaque rôle.

    python3 -B cubes.py <maillages>          fabrique les statuettes
    node photos.js <maillages> <photos>      photographie les statuettes (cadres.json)
    python3 -B medaillons.py <photos>        écrit les jetons, les bustes, les statuettes de la page et les logos

Demande numpy, scipy et pillow. Lancer ensuite tools/make_models.py, qui dessine les jetons de siège et écrit les modèles.
"""
import math
import re
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage as nd

N = 1024                      # dessin en grand, réduit à la fin
OR = np.array([214, 164, 78], np.float32) / 255
EMAIL = {"good": (46, 92, 158), "evil": (150, 32, 38), "neutral": (112, 88, 62), "gris": (104, 104, 110), "papier": (112, 74, 44)}
CHAMP = {"good": ((58, 86, 128), (15, 23, 41)), "evil": ((116, 38, 40), (30, 9, 13)),
         "neutral": ((104, 86, 66), (30, 23, 19)), "gris": ((92, 92, 98), (26, 26, 30)), "papier": ((246, 233, 203), (190, 160, 112))}
R_CHAMP = 0.785               # rayon du fond, sur 1


def _grille():
    y, x = np.mgrid[0:N, 0:N].astype(np.float32)
    x, y = (x + 0.5) / N * 2 - 1, (y + 0.5) / N * 2 - 1
    return x, y, np.hypot(x, y)


def bosse(r, a, b, haut):
    """Un boudin de section ronde entre les rayons a et b."""
    t = np.clip((r - a) / (b - a), 0, 1) * 2 - 1
    return haut * np.sqrt(np.clip(1 - t * t, 0, 1))


def eclairer(h, couleur, brillance, dur):
    gy, gx = np.gradient(h * N / 2)
    n = np.dstack([-gx, -gy, np.ones_like(h)])
    n /= np.linalg.norm(n, axis=2, keepdims=True)
    l = np.array([-0.45, -0.62, 0.64]); l /= np.linalg.norm(l)
    v = l + np.array([0, 0, 1.0]); v /= np.linalg.norm(v)
    diff = np.clip(n @ l, 0, 1)[..., None]
    spec = (np.clip(n @ v, 0, 1) ** dur)[..., None]
    return couleur * (0.28 + 0.95 * diff) + brillance * spec


def pixels(a, cases=32, voile=False):
    """Le même dessin en gros pixels, comme un objet du jeu : bord franc, peu de tons."""
    c = N // cases
    p = np.dstack([a[..., :3] * a[..., 3:], a[..., 3]]).reshape(cases, c, cases, c, 4).mean((1, 3))
    rgb = np.round(p[..., :3] / np.maximum(p[..., 3:], 1e-4) * 26) / 26
    franc = np.where(p[..., 3:] > .28, np.where(p[..., 3:] > .77, .97 if voile else 1, .58 if voile else 1), 0)
    return np.dstack([rgb, franc]).astype(np.float32).repeat(c, 0).repeat(c, 1)


def medaillon(camp):
    x, y, r = _grille()
    rng = np.random.default_rng(4)
    grain = nd.gaussian_filter(rng.standard_normal((N, N)).astype(np.float32), 2.2)
    grain /= grain.std()
    # l'or : jonc extérieur, filet intérieur, clous sur la bande
    h = bosse(r, .925, .992, .030) + bosse(r, R_CHAMP, .832, .024)
    ang = np.arctan2(y, x)
    k = 16
    da = (ang + math.pi / k) % (2 * math.pi / k) - math.pi / k
    clou = np.hypot((r - .878), da * .878)
    h = np.maximum(h, .026 * np.sqrt(np.clip(1 - (clou / .021) ** 2, 0, 1)))
    dore = (r > .925) | ((r > R_CHAMP) & (r < .832)) | (clou < .021)
    bande = (r >= .832) & (r <= .925) & ~dore
    h_b = bosse(r, .80, .957, .012) + grain * .00016
    usure = nd.gaussian_filter(rng.standard_normal((N, N)).astype(np.float32), 9); usure /= usure.std()
    email = np.array(EMAIL[camp], np.float32) / 255 * (1 + .07 * usure[..., None])
    img = np.zeros((N, N, 3), np.float32)
    clair, sombre = (np.array(c, np.float32) / 255 for c in CHAMP[camp])
    d = np.clip(np.hypot(x * .95, y + .22) / .98, 0, 1)[..., None]
    champ = clair * (1 - d) ** 1.25 + sombre * (1 - (1 - d) ** 1.25)
    champ = champ * (1 + .035 * grain[..., None])
    champ *= 1 - .62 * np.clip((r - (R_CHAMP - .16)) / .16, 0, 1)[..., None] ** 2 * (.62 - .38 * (x + y))[..., None]
    img[:] = champ
    img = np.where(bande[..., None], eclairer(h_b, email, .22, 26), img)
    img = np.where(dore[..., None], eclairer(h + grain * .00010, OR * (1 + .05 * usure[..., None]), np.array([.9, .78, .5]) * .75, 22), img)
    # creux sombres entre l'or et l'émail
    for a in (.832, .925, R_CHAMP):
        img *= 1 - .55 * np.exp(-((r - a) / .006) ** 2)[..., None]
    clous = np.exp(-((clou - .023) / .005) ** 2)
    img *= 1 - .5 * clous[..., None]
    alpha = np.clip((.994 - r) * N / 2 + .5, 0, 1)
    return pixels(np.dstack([img.clip(0, 1), alpha]))


def au_choix(epais):
    """L'anneau d'or posé sur un jeton choisi (épais) ou survolé (fin)."""
    x, y, r = _grille()
    a = 1 - epais
    h = bosse(r, a, .995, epais * .35)
    img = eclairer(h, np.broadcast_to(np.array([250, 208, 112], np.float32) / 255, (N, N, 3)), np.array([1., .95, .7]) * .8, 14)
    return pixels(np.dstack([img.clip(0, 1), np.clip((.995 - r) * N / 2, 0, 1) * np.clip((r - a) * N / 2, 0, 1)]))


def deuil():
    """Le voile d'un mort : le jeton s'éteint, un crêpe noir le barre."""
    x, y, r = _grille()
    voile = .58 * np.clip((.994 - r) * N / 2, 0, 1)
    t = (x + y * .92) / 1.36 - .40                      # distance au milieu du ruban, en biais, en bas à droite
    pli = .5 + .5 * np.sin((x - y) * 7 + 1.2)
    tissu = np.clip((.115 - np.abs(t)) * N / 2, 0, 1) * np.clip((.994 - r) * N / 2, 0, 1)
    ourlet = np.exp(-((np.abs(t) - .095) / .008) ** 2)
    teinte = (np.array([.085, .07, .08]) * (1 + .7 * pli[..., None]) + np.array([.42, .36, .34]) * ourlet[..., None] * .55)
    A = np.maximum(voile, tissu * .97)
    rgb = np.array([.10, .10, .13]) * (1 - tissu[..., None]) + teinte * tissu[..., None]
    return pixels(np.dstack([rgb.clip(0, 1), np.where(tissu > .5, .97, voile)]), voile=True)


def buste(photo):
    """Le buste, coupé en bas par le bord du fond, libre en haut : chapeaux et cornes passent devant le cadre."""
    a = np.asarray(Image.open(photo).convert("RGBA").resize((N, N), Image.LANCZOS)).astype(np.float32) / 255
    x, y, r = _grille()
    haut = np.clip(.5 - y * 9, 0, 1)
    dans = np.clip((R_CHAMP + .012 - r) * N / 2, 0, 1)
    dehors = np.clip((.985 - r) * N / 2, 0, 1)
    al = a[..., 3] * np.maximum(dans, haut * dehors)
    rgb = a[..., :3]
    # un peu plus de lumière, et l'ombre du cadre sur le bas
    rgb = np.clip(rgb * 1.10 + .02, 0, 1) * (1 - .55 * np.clip((r - .5) / .3, 0, 1) * np.clip(y * 1.6, 0, 1))[..., None]
    # cerne sombre, pour détacher la figure du fond même toute petite
    cerne = np.clip(nd.gaussian_filter(nd.maximum_filter(al, size=9), 3) * 1.0, 0, 1) * np.maximum(dans, haut * dehors)
    ombre = nd.gaussian_filter(np.roll(al, (14, 10), (0, 1)), 16) * .5 * dans
    fond = np.maximum(cerne * .82, ombre)
    A = al + fond * (1 - al)
    out = (rgb * al[..., None] + np.array([.05, .03, .04]) * (fond * (1 - al))[..., None]) / np.maximum(A, 1e-4)[..., None]
    return np.dstack([out.clip(0, 1), A])


def sur(dessous, dessus):
    a = dessus[..., 3:]
    b = dessous[..., 3:]
    A = a + b * (1 - a)
    rgb = (dessus[..., :3] * a + dessous[..., :3] * b * (1 - a)) / np.maximum(A, 1e-4)
    return np.dstack([rgb, A])


def image(a, cote):
    # réduction en couleurs prémultipliées : pas de liseré sombre ou clair au bord
    p = np.dstack([a[..., :3] * a[..., 3:], a[..., 3]])
    f = N // cote
    p = p.reshape(cote, f, cote, f, 4).mean((1, 3))
    rgb = p[..., :3] / np.maximum(p[..., 3:], 1e-4)
    return Image.fromarray((np.dstack([rgb, p[..., 3]]).clip(0, 1) * 255 + .5).astype(np.uint8), "RGBA")


RACINE = Path(__file__).resolve().parents[2] / "src"
CLIENT = RACINE / "client/resources/assets/valcombe/textures"
COMMUN = RACINE / "main/resources/assets/valcombe/textures/gui/roles"
PAGE = RACINE / "main/resources/valcombe/atelier"


def leger(im):
    """Moins de couleurs, mais toute la transparence : le fichier est trois fois plus petit."""
    alpha = im.getchannel("A")
    rgb = im.convert("RGB").quantize(255, dither=Image.Dither.FLOYDSTEINBERG).convert("RGB")
    rgb.paste((0, 0, 0), mask=alpha.point(lambda v: 255 if v == 0 else 0))
    rgb.putalpha(alpha)
    return rgb


def interface(im, chemin):
    im.save(chemin, optimize=True)
    chemin.with_name(chemin.name + ".mcmeta").write_text('{\n "texture": {\n  "blur": true,\n  "clamp": true\n }\n}')


def main(photos):
    import logos
    fonds = {c: medaillon(c) for c in ("good", "evil", "neutral")}
    for camp, a in fonds.items():
        interface(image(a, 256), CLIENT / f"gui/token_{camp}.png")
    interface(image(deuil(), 256), CLIENT / "gui/token_dead.png")
    interface(image(au_choix(.105), 256), CLIENT / "gui/token_selected.png")
    interface(image(au_choix(.06), 256), CLIENT / "gui/token_hover.png")
    mauvais = camps()
    (PAGE / "statuettes").mkdir(parents=True, exist_ok=True)
    with ProcessPoolExecutor() as pool:
        travaux = [pool.submit(logos.main, photos, PAGE)]
        travaux += [pool.submit(un_role, photos, p.stem, fonds["good"], fonds["evil"], p.stem in mauvais)
                    for p in sorted((photos / "bustes").glob("*.png"))]
        for t in travaux:
            t.result()


def un_role(photos, role, fond_bien, fond_mal, mauvais):
    b = buste(photos / f"bustes/{role}.png")
    interface(leger(image(b, 256)), COMMUN / f"{role}.png")
    bien, mal = (image(sur(f, b), 128) for f in (fond_bien, fond_mal))
    bien.save(CLIENT / f"item/scene/role_{role}_bien.png", optimize=True)
    mal.save(CLIENT / f"item/scene/role_{role}_mal.png", optimize=True)
    (mal if mauvais else bien).save(CLIENT / f"item/scene/role_{role}.png", optimize=True)
    Image.open(photos / f"statuettes/{role}.png").resize((420, 720), Image.LANCZOS).save(
        PAGE / f"statuettes/{role}.webp", quality=84, method=6)
    portrait(Image.open(photos / f"statuettes/{role}.png")).save(CLIENT / f"gui/livre/{role}.png", optimize=True)


def portrait(photo):
    """Le portrait du livre (4 de large pour 5 de haut) : la statuette entière, à la même échelle pour tous les rôles."""
    l, h = photo.size
    cadre = Image.new("RGBA", (h * 4 // 5, h))
    cadre.paste(photo, ((h * 4 // 5 - l) // 2, 0))
    return leger(cadre.resize((384, 480), Image.LANCZOS))


def camps():
    """Les rôles du mal, lus dans Role.java."""
    java = (RACINE / "main/java/fr/valcombe/rules/Role.java").read_text(encoding="utf-8")
    return {m[1].lower() for m in re.finditer(r'^\s*([A-Z_]+)\("[^"]*",\s*RoleType\.(?:SBIRE|DEMON)', java, re.M)}


if __name__ == "__main__":
    main(Path(sys.argv[1]))
