"""Génère les figurines 3D des rôles (statuettes en petits cubes, une par rôle).

Lancer depuis le dossier minecraft :  python tools/make_figurines.py [role…]     (demande numpy et pillow)

Sortie dans src/client/resources/assets/valcombe :
  items/figurine_<role>.json, models/item/figurine_<role>.json, textures/item/figurine/<role>.png
À afficher comme les jetons : un item_display dont l'objet porte minecraft:item_model = valcombe:figurine_<role>.
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sculpture as S  # noqa: E402

ASSETS = Path(__file__).resolve().parent.parent / "src/client/resources/assets/valcombe"

# nom -> (sombre, clair, taille du grain)
MATIERES = {
    "pierre": ((58, 56, 62), (122, 118, 120), 0.7),
    "terre": ((38, 30, 28), (84, 68, 56), 0.9),
    "mousse": ((40, 52, 34), (88, 104, 60), 1.2),
    "or": ((150, 104, 36), (246, 206, 108), 0.5),
    "email_mal": ((112, 20, 26), (184, 44, 46), 0.5),
    "email_bien": ((28, 62, 120), (66, 118, 190), 0.5),
    "os": ((150, 138, 112), (238, 230, 204), 0.6),
    "dent": ((190, 176, 140), (246, 238, 210), 1.0),
    "chair": ((92, 88, 84), (172, 164, 146), 0.5),
    "chair_creux": ((52, 38, 42), (92, 66, 66), 0.6),
    "corne": ((70, 14, 16), (176, 42, 36), 0.6),
    "corne_pointe": ((26, 12, 14), (70, 26, 26), 0.6),
    "griffe": ((22, 18, 20), (74, 62, 58), 0.8),
    "noir": ((10, 7, 10), (24, 16, 20), 0.8),
    "linceul": ((28, 22, 30), (78, 62, 76), 0.45),
    "linceul_int": ((44, 10, 16), (112, 26, 32), 0.45),
    "sang": ((74, 8, 12), (142, 22, 24), 0.7),
    "corde": ((84, 62, 38), (156, 122, 78), 1.2),
    "lueur_rouge": ((255, 60, 30), (255, 74, 40), 1),
    "lueur_jaune": ((255, 190, 80), (255, 214, 120), 1),
}


def socle(v, camp):
    """Socle commun : pierre, bague d'émail à la couleur du camp et douze rivets d'or, comme les jetons."""
    v.ajoute(v.disque(0, 1.2, 8.8), "pierre")
    v.ajoute(v.disque(1.2, 2.4, 8.2), "email_" + camp)
    v.ajoute(v.disque(2.4, 2.8, 8.6), "or")
    for k in range(12):
        a = 2 * np.pi * (k + 0.5) / 12
        v.ajoute(v.ellipsoide((8.2 * np.cos(a), 1.8, 8.2 * np.sin(a)), (0.6, 0.6, 0.6)), "or")
    relief = 2.9 + 0.7 * S.fbm(v.p * [0.5, 0, 0.5], 3)
    v.ajoute(np.maximum(np.hypot(v.x, v.z) - 8.0, np.abs(v.y - relief / 2) - relief / 2), "terre")


def main_griffue(v, poignet, doigts, r=0.62):
    """Paume et doigts : chaque doigt est une courbe de trois points, terminée par une griffe."""
    for d in doigts:
        v.ajoute(v.courbe([poignet, d[0], d[1]], [r, r * 0.8, r * 0.68]), "chair", 0.3)
        v.ajoute(v.capsule(d[1], d[2], r * 0.72, 0.18), "griffe")


def goule(v):
    socle(v, "mal")
    # Terre retournée, dalle brisée et vieux crâne
    for x, z, a, h in ((5.4, 3.6, 20, 2.4), (-5.6, 3.0, -30, 1.6), (3.6, -5.6, 50, 0.9), (-3.2, -6.0, 10, 0.8)):
        v.ajoute(v.boite((x, 3 + h / 2, z), (1.5, h / 2 + 0.5, 0.8), 0.3, (8, a, 9)), "pierre")
    v.peint((v.d < 0.3) & (v.y > 3.3) & (S.fbm(v.p * 0.5, 12) > 0.56), "mousse")
    v.ajoute(v.ellipsoide((-5.3, 4.5, -3.6), (1.6, 1.5, 1.7)), "os")
    v.creuse(v.ellipsoide((-5.9, 4.5, -5.1), (0.4, 0.4, 0.8)), "noir", 0.1)
    v.creuse(v.ellipsoide((-4.7, 4.5, -5.1), (0.4, 0.4, 0.8)), "noir", 0.1)

    # Linceul : une coque ouverte devant, plissée, au bas déchiqueté
    ang = np.arctan2(v.x, v.z)                     # 0 vers l'arrière
    h = np.clip((v.y - 3) / 19, 0, 1)
    pli = 0.55 * np.sign(np.sin(ang * 9)) * np.abs(np.sin(ang * 9)) ** 0.5 * (1 - h * 0.6)   # grands plis nets
    rayon = 3.6 + 3.5 * (1 - h) ** 1.5 + pli
    axe_z = 0.4 - 1.6 * h
    r = np.hypot(v.x * (0.92 - 0.1 * h), v.z - axe_z)
    ouvert = 1.95 + 0.2 * np.sin(v.y * 0.8)
    bas = 3.4 + 3.4 * S.bruit(np.stack([ang * 3.2, 0 * ang, 0 * ang], -1), 8) ** 1.4
    coque = np.maximum.reduce([np.abs(r - rayon) - 0.6, (np.abs(ang) - ouvert) * r, bas - v.y, v.y - 21.5])
    v.ajoute(coque * 0.8, "linceul")
    v.peint((v.m == v._id("linceul")) & (r < rayon - 0.3), "linceul_int")
    trous = S.fbm(v.p * [0.6, 0.3, 0.6], 21)
    v.creuse(np.where((trous > 0.71) & (v.y < 14) & (v.y > 4.5) & (r > 3.8), -1.0, 1.0))

    # Jambes maigres, genoux en avant, pieds griffus
    for s in (1, -1):
        hanche, genou, chev, pied = (1.5 * s, 12.2, 0.4), (2.5 * s, 8.4, -2.7), (2.3 * s, 4.9, 0.2), (2.6 * s, 3.8, -2.6)
        v.ajoute(v.courbe([hanche, genou], [1.35, 0.95]), "chair", 0.5)
        v.ajoute(v.courbe([genou, chev], [0.95, 0.65]), "chair", 0.3)
        v.ajoute(v.ellipsoide(genou, (1.1, 1.1, 1.1)), "chair", 0.3)
        v.ajoute(v.capsule(chev, pied, 0.75, 0.85), "chair", 0.3)
        for o in (-0.85, 0, 0.85):
            v.ajoute(v.capsule((pied[0] + o, 3.9, pied[2] - 0.4), (pied[0] + o * 1.5, 3.5, pied[2] - 2.0), 0.45, 0.2), "griffe")

    # Bassin, taille creusée, cage thoracique
    v.ajoute(v.ellipsoide((0, 12.4, 0.2), (2.4, 1.6, 1.7)), "chair", 0.5)
    v.ajoute(v.capsule((0, 12.5, 0.4), (0, 16, 0.1), 1.35, 1.6), "chair", 0.8)
    v.ajoute(v.ellipsoide((0, 18.2, -0.6), (3.3, 3.0, 2.3)), "chair", 0.8)
    devant = v.z < -0.4
    torse = (v.d < 0.5) & devant & (np.abs(v.x) < 3.2) & (v.y > 15.6) & (v.y < 20) & (np.hypot(v.x, v.z) < 4)
    cote = np.mod(v.y + 0.16 * v.x ** 2 * 0.9, 1.6) < 0.8
    v.peint(torse & cote & (np.abs(v.x) > 0.5), "chair_creux")
    v.creuse(np.where(torse & cote & (np.abs(v.x) > 0.5) & (v.d > -0.45), -1.0, 1.0))
    # Pagne, corde et clé de tombeau
    bas_p = 6.4 + 2.2 * S.bruit(np.stack([v.x * 1.3, 0 * v.x, 0 * v.x], -1), 4)
    v.ajoute(np.maximum(v.boite((0, 9.6, -1.75 - 0), (1.7, 3.5, 0.45), 0.1, (6, 0, 0)), bas_p - v.y), "sang")
    t = np.hypot(np.hypot(v.x / 2.55, (v.z - 0.1) / 1.95) * 2.2 - 2.2, v.y - 12.9 - 0.12 * v.x)
    v.ajoute(t - 0.5, "corde")
    v.ajoute(v.capsule((1.5, 12.6, -1.9), (1.9, 10.2, -2.3), 0.35), "corde")

    # Épaules et col du linceul
    for s in (1, -1):
        v.ajoute(v.ellipsoide((3.5 * s, 20.4, -0.6), (1.9, 1.7, 1.9)), "linceul", 0.8)
    v.ajoute(v.courbe([(-3.6, 20.8, -1.4), (-2.6, 21.9, 1.0), (0, 22.6, 1.7), (2.6, 21.9, 1.0), (3.6, 20.8, -1.4)],
                      [0.8, 1.2, 1.3, 1.2, 0.8]), "linceul", 0.6)

    # Bras droit tendu, griffes ouvertes ; bras gauche qui pend
    ep, co, po = (4.0, 20.0, -1.0), (6.9, 17.2, -2.6), (6.6, 19.6, -7.0)
    v.ajoute(v.courbe([ep, co], [1.15, 0.85]), "chair", 0.4)
    v.ajoute(v.courbe([co, po], [0.85, 0.62]), "chair", 0.3)
    v.ajoute(v.ellipsoide((6.6, 20.0, -7.6), (1.2, 1.1, 0.8)), "chair", 0.4)
    main_griffue(v, (6.6, 20.0, -7.6), [
        ((8.3, 21.2, -8.6), (9.2, 20.8, -10.3), (9.0, 19.0, -11.4)),
        ((7.2, 21.8, -8.9), (7.5, 21.6, -10.8), (7.3, 19.8, -11.9)),
        ((5.9, 21.6, -8.9), (5.7, 21.4, -10.7), (5.6, 19.6, -11.8)),
        ((5.0, 19.4, -8.2), (4.2, 18.7, -9.3), (4.4, 17.4, -10.4))], 0.6)
    ep, co, po = (-4.0, 20.0, -1.0), (-6.8, 15.6, -0.6), (-7.0, 11.0, -3.0)
    v.ajoute(v.courbe([ep, co], [1.15, 0.85]), "chair", 0.4)
    v.ajoute(v.courbe([co, po], [0.85, 0.62]), "chair", 0.3)
    v.ajoute(v.ellipsoide((-7.0, 10.3, -3.3), (0.8, 1.2, 1.1)), "chair", 0.4)
    main_griffue(v, (-7.0, 10.3, -3.3), [
        ((-7.2, 9.0, -4.4), (-7.2, 7.8, -5.0), (-6.9, 6.3, -5.0)),
        ((-7.4, 8.6, -3.4), (-7.5, 7.3, -3.7), (-7.2, 5.7, -3.7)),
        ((-7.2, 8.7, -2.4), (-7.3, 7.5, -2.4), (-7.0, 6.1, -2.5)),
        ((-6.2, 9.6, -4.4), (-5.6, 8.8, -5.1), (-5.2, 7.6, -5.4))], 0.55)
    # Manches en lambeaux
    for s, b in ((1, (6.0, 18.0, -2.0)), (-1, (-5.7, 17.2, -0.8))):
        v.ajoute(v.capsule((3.8 * s, 20.3, -0.9), b, 1.7, 1.55) + 0.5 * (S.bruit(v.p * 0.6, 30) - 0.3), "linceul")

    # Cou et crâne penché en avant
    v.ajoute(v.capsule((0, 20.6, -0.6), (0, 23, -2.4), 1.2, 1.1), "chair", 0.5)
    v.ajoute(v.ellipsoide((0, 25.6, -2.9), (2.9, 2.6, 3.0)), "os", 0.3)
    v.ajoute(v.ellipsoide((0, 24.0, -4.4), (2.1, 1.7, 1.7)), "os", 0.7)
    for s in (1, -1):                              # pommettes et arcades
        v.ajoute(v.capsule((1.1 * s, 23.9, -5.4), (2.5 * s, 24.4, -3.6), 0.5, 0.6), "os", 0.3)
        v.ajoute(v.capsule((0.4 * s, 25.6, -5.7), (2.3 * s, 26.6, -4.7), 0.45, 0.55), "os", 0.2)
    # Orbites, nez, puis mâchoire ouverte
    for s in (1, -1):
        v.creuse(v.ellipsoide((1.35 * s, 25.0, -5.9), (0.95, 0.85, 1.5)), "noir", 0.2)
        v.ajoute(v.boite((1.25 * s, 24.75, -5.0), (0.5, 0.26, 0.45)), "lueur_rouge")
    v.creuse(np.maximum(v.boite((0, 23.55, -6.2), (0.55, 0.7, 0.8)), np.abs(v.x) - (24.4 - v.y) * 0.6), "noir", 0.15)
    v.ajoute(v.boite((0, 20.9, -4.9), (1.7, 0.6, 1.6), 0.4, (-12, 0, 0)), "os")
    for s in (1, -1):
        v.ajoute(v.capsule((1.8 * s, 21.2, -3.8), (2.2 * s, 23.8, -2.8), 0.5, 0.55), "os", 0.2)
    v.creuse(v.boite((0, 22.1, -5.2), (1.5, 0.75, 2.2)), "noir", 0.4)
    # Dents : une colonne de cubes sur deux, crocs plus longs
    i = np.floor(np.abs(v.x) / v.pas)
    croc = i == 2
    rang = (v.z > -6.1) & (v.z < -5.5) & (np.abs(v.x) < 1.6) & (np.mod(i, 2) == 0)
    dents = rang & (((v.y < 23.2) & (v.y > np.where(croc, 21.7, 22.5))) | (croc == False) & (v.y > 21.2) & (v.y < 21.9))
    v.d = np.where(dents, -0.2, v.d)
    v.peint(dents, "dent")
    # Cornes : elles s'écartent, puis reviennent vers l'avant, avec des anneaux
    for s in (1, -1):
        pts = [(1.8 * s, 26.8, -3.0), (3.6 * s, 27.7, -2.4), (5.0 * s, 28.9, -2.6), (5.3 * s, 30.3, -3.6), (4.6 * s, 31.5, -5.0)]
        v.ajoute(v.courbe(pts, [1.15, 1.0, 0.8, 0.55, 0.25]), "corne")
        for k, (a, b) in enumerate(((0.75, 1.0), (1.5, 0.9), (2.2, 0.65))):
            n = int(a)
            c = np.array(pts[n]) + (np.array(pts[n + 1]) - np.array(pts[n])) * (a - n)
            v.ajoute(v.ellipsoide(c, (0.36, b + 0.15, b + 0.15)), "corne_pointe")
        v.peint((v.m == v._id("corne")) & (v.y > 30.2), "corne_pointe")


ROLES = {"goule": goule}


def ecrit(role):
    v = S.Volume()
    ROLES[role](v)
    nom = f"figurine_{role}"
    m, img = S.modele(v, MATIERES, f"valcombe:item/figurine/{role}")
    m["display"] = {"gui": {"rotation": [15, 200, 0], "translation": [0, -4, 0], "scale": [0.5, 0.5, 0.5]}}
    for dossier in ("models/item", "items", "textures/item/figurine"):
        (ASSETS / dossier).mkdir(parents=True, exist_ok=True)
    (ASSETS / "models/item" / f"{nom}.json").write_text(json.dumps(m, separators=(",", ":")), encoding="utf-8")
    (ASSETS / "items" / f"{nom}.json").write_text(
        json.dumps({"model": {"type": "minecraft:model", "model": f"valcombe:item/{nom}"}}, indent=1), encoding="utf-8")
    Image.fromarray(img).save(ASSETS / "textures/item/figurine" / f"{role}.png")
    print(f"{nom} : {len(m['elements'])} rectangles, texture {img.shape[0]} px")


if __name__ == "__main__":
    for r in sys.argv[1:] or ROLES:
        ecrit(r)
