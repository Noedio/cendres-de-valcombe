"""Génère les modèles 3D des rôles, en deux versions : la statuette en petits cubes et le personnage joueur.

Lancer depuis le dossier minecraft :  python tools/make_figurines.py [role…]     (demande numpy et pillow)

Sortie dans src/client/resources/assets/valcombe :
  items/figurine_<role>.json, models/item/figurine_<role>.json, textures/item/figurine/<role>.png
  textures/entity/role/<role>.png                      skin du personnage (64 px, format des skins de Minecraft)
  items/coiffe_<role>.json et ses modèle et texture     relief porté sur la tête (cornes, chapeau…)
Statuette : un item_display dont l'objet porte minecraft:item_model = valcombe:figurine_<role>.
Personnage : une entité minecraft:mannequin, profile:{texture:"valcombe:entity/role/<role>"}, la coiffe sur la tête.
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
    v.ajoute(v.disque(0, 1, 8.8), "pierre")
    v.ajoute(v.disque(1, 2, 8.4), "email_" + camp)
    v.ajoute(v.disque(2, 3, 8.4), "or")
    a = np.degrees(np.arctan2(v.z, v.x))
    v.peint((v.y > 1) & (v.y < 2) & (np.abs(np.mod(a, 30) - 15) < 3.6) & (np.hypot(v.x, v.z) > 7), "or")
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
    v.ajoute(v.ellipsoide((0, 17.6, -0.9), (3.7, 3.2, 2.6)), "chair", 0.8)
    devant = v.z < -0.4
    torse = (v.d < 0.5) & devant & (np.abs(v.x) < 3.6) & (v.y > 14.6) & (v.y < 20) & (np.hypot(v.x, v.z) < 4)
    cote = np.mod(np.floor(v.y / v.pas), 2) == 0
    v.peint(torse & cote & (np.abs(v.x) > 1), "chair_creux")
    v.creuse(np.where(torse & cote & (np.abs(v.x) > 1) & (v.d > -0.4), -1.0, 1.0))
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
        ((8.5, 21.0, -8.5), (8.5, 21.0, -10.5), (8.5, 18.6, -11.0)),
        ((6.5, 21.5, -8.5), (6.5, 21.5, -11.0), (6.5, 19.0, -11.5)),
        ((4.5, 20.5, -8.5), (4.5, 20.5, -10.5), (4.5, 18.0, -11.0))], 0.6)
    ep, co, po = (-4.0, 20.0, -1.0), (-6.8, 15.6, -0.6), (-7.0, 11.0, -3.0)
    v.ajoute(v.courbe([ep, co], [1.15, 0.85]), "chair", 0.4)
    v.ajoute(v.courbe([co, po], [0.85, 0.62]), "chair", 0.3)
    v.ajoute(v.ellipsoide((-7.0, 10.3, -3.3), (0.8, 1.2, 1.1)), "chair", 0.4)
    main_griffue(v, (-7.0, 10.3, -3.3), [
        ((-7.5, 9.0, -4.5), (-7.5, 7.5, -4.5), (-7.5, 5.5, -4.5)),
        ((-7.5, 9.0, -2.5), (-7.5, 7.5, -2.5), (-7.5, 5.5, -2.5)),
        ((-5.5, 9.0, -4.5), (-5.5, 8.5, -4.5), (-5.5, 6.5, -4.5))], 0.6)
    # Manches en lambeaux
    for s, b in ((1, (6.0, 18.0, -2.0)), (-1, (-5.7, 17.2, -0.8))):
        v.ajoute(v.capsule((3.8 * s, 20.3, -0.9), b, 1.7, 1.55) + 0.5 * (S.bruit(v.p * 0.6, 30) - 0.3), "linceul")

    # Cou et crâne penché en avant, grand comme une tête de Minecraft ; visage peint pixel par pixel
    v.ajoute(v.capsule((0, 19.6, -0.6), (0, 22, -2.4), 1.6, 1.6), "chair", 0.5)
    v.ajoute(v.boite((0, 24.6, -3), (4, 3.4, 4), 1.4), "os")
    v.ajoute(v.boite((0, 21.5, -3.8), (3.9, 1.6, 3.2), 0.8), "os")
    v.visage(VISAGE_GOULE, 28, {"N": ("noir", True), "R": ("lueur_rouge", True), "D": ("dent", False), "O": ("os", False)})
    for s in (1, -1):
        v.ajoute(v.courbe([(p[0] * s, 20 + p[1], p[2] - 3) for p in CORNE_GOULE], [1.25, 1.1, 0.85, 0.6, 0.5]), "corne")
    v.peint((v.m == v._id("corne")) & (v.y > 30), "corne_pointe")


# Visage de la Goule : O os, N creux noir, R braise, D dent
VISAGE_GOULE = [
    "OOOOOOOOOO",
    "ONOOOOOONO",
    "ONNNOONNNO",
    "ONRROORRNO",
    "OONNOONNOO",
    "OOOONNOOOO",
    "ODNDNNDNDO",
    "ODNNNNNNDO",
    " ODNDDNDO ",
    "  OOOOOO  ",
]
# Corne gauche, en pixels depuis le bas et le centre de la tête
CORNE_GOULE = [(3.0, 7.2, 0.4), (5.0, 7.7, 0.4), (6.4, 9.0, 0.2), (6.5, 10.5, -0.6), (5.7, 11.6, -1.6)]


# ---------------------------------------------------------------------------
# Personnages joueurs
# ---------------------------------------------------------------------------
VISAGE_GOULE_SKIN = [
    "OOOOOOOO",
    "NOOOOOON",
    "NNNOONNN",
    "NRROORRN",
    "OOONNOOO",
    "DNDNNDND",
    "DNNNNNND",
    "ODNDDNDO",
]


def goule_skin(k):
    os_, chair = "os", "chair"
    k.piece("tete", os_)
    k.dessin("tete", "avant", VISAGE_GOULE_SKIN, {"N": "noir", "R": "lueur_rouge", "D": "dent", "O": "os"})
    for f in ("droite", "gauche"):
        k.zone("tete", f, "chair_creux", lambda x, y, w, h: (y == 5) & (x > 1) & (x < 6))
    # Corps : côtes, ventre creux, corde
    k.piece("corps", chair)
    k.dessin("corps", "avant", ["CCCCCCCC", "OOOCCOOO", "NNNOONNN", "OOOCCOOO", "NNNOONNN", "OOOCCOOO", "NNNNNNNN",
                                "VVCCCCVV", "VVCCCCVV", "KKKKKKKK", "CKSSSSKC", "CCSSSSCC"],
             {"V": "chair_creux", "N": "noir", "O": "os", "C": "chair", "K": "corde", "S": "sang"})
    for f in ("arriere", "droite", "gauche"):
        k.zone("corps", f, "corde", lambda x, y, w, h: y == 9)
    for m in ("bras_droit", "bras_gauche"):
        k.piece(m, chair)
        k.zone(m, None, "chair_creux", lambda x, y, w, h: (y == 5) & (x % 2 == 0))
        k.zone(m, None, "griffe", lambda x, y, w, h: (y >= 10) & (x % 2 == 0) | (y == 11))
    for m, dedans in (("jambe_droite", 1), ("jambe_gauche", 0)):
        k.piece(m, chair)
        k.zone(m, "avant", "os", lambda x, y, w, h: (y >= 4) & (y <= 5) & (x > 0) & (x < 3))
        k.zone(m, None, "chair_creux", lambda x, y, w, h: (y == 6) | (y == 8) & (x % 2 == 1))
        k.zone(m, "avant", "sang", lambda x, y, w, h: ((x >= 2) if dedans else (x < 2)) & (y < 5 + (x % 2)))
        k.zone(m, None, "griffe", lambda x, y, w, h: (y == 11) & (x % 2 == 0))
    # Linceul en seconde couche : ouvert devant, déchiqueté en bas
    col = lambda x, y, w, h: y >= 7
    for f in ("arriere", "droite", "gauche"):
        k.zone("tete2", f, "linceul", col if f == "arriere" else lambda x, y, w, h: (y >= 7) & ((x < 4) if f == "droite" else (x > 3)))
    k.piece("corps2", "linceul", ("arriere", "droite", "gauche"))
    k.zone("corps2", "haut", "linceul", lambda x, y, w, h: (x < 2) | (x > 5) | (y < 2))
    k.zone("corps2", "avant", "linceul", lambda x, y, w, h: (x < 1 + (y < 4)) | (x > 6 - (y < 4)))
    k.zone("corps2", "avant", "linceul_int", lambda x, y, w, h: (y > 3) & ((x == 1) | (x == 6)))
    for m in ("bras_droit2", "bras_gauche2"):
        k.zone(m, None, "linceul", lambda x, y, w, h: y < 5 + (x * 7 + 3) % 4 % 3)
        k.zone(m, "haut", "linceul", lambda x, y, w, h: y >= 0)
    for m, dehors in (("jambe_droite2", "droite"), ("jambe_gauche2", "gauche")):
        for f in ("arriere", dehors):
            k.zone(m, f, "linceul", lambda x, y, w, h: y < 9 + (x * 5 + 1) % 4)
        k.zone(m, "avant", "linceul", lambda x, y, w, h: ((x == 0) if dehors == "droite" else (x == 3)) & (y < 10))


def goule_coiffe(v):
    """Cornes ; repère : pixels du joueur, 0 au bas et au centre de la tête (8 pixels de haut)."""
    for s in (1, -1):
        v.ajoute(v.courbe([(p[0] * s, p[1], p[2]) for p in CORNE_GOULE], [1.25, 1.1, 0.9, 0.7, 0.6]), "corne")
    v.peint((v.m == v._id("corne")) & (v.y > 10), "corne_pointe")


# rôle -> (statuette, skin, coiffe)
ROLES = {"goule": (goule, goule_skin, goule_coiffe)}

# Sur la tête, le jeu réduit l'objet à 0,625 : un pixel de joueur vaut 1,6 unité, le bas de la tête est à 1,6.
PIXEL_TETE = 1.6


def objet(nom, modele, image, texture):
    for chemin in (ASSETS / "models/item", ASSETS / "items", (ASSETS / "textures" / texture).parent):
        chemin.mkdir(parents=True, exist_ok=True)
    (ASSETS / "models/item" / f"{nom}.json").write_text(json.dumps(modele, separators=(",", ":")), encoding="utf-8")
    (ASSETS / "items" / f"{nom}.json").write_text(
        json.dumps({"model": {"type": "minecraft:model", "model": f"valcombe:item/{nom}"}}, indent=1), encoding="utf-8")
    Image.fromarray(image).save(ASSETS / "textures" / f"{texture}.png")
    print(f"{nom} : {len(modele['elements'])} rectangles, texture {image.shape[0]} px")


def ecrit(role):
    statuette, skin, coiffe = ROLES[role]
    v = S.Volume()
    statuette(v)
    m, img = S.modele(v, MATIERES, f"valcombe:item/figurine/{role}")
    m["display"] = {"gui": {"rotation": [15, 200, 0], "translation": [0, -4, 0], "scale": [0.5, 0.5, 0.5]}}
    objet(f"figurine_{role}", m, img, f"item/figurine/{role}")

    k = S.Skin(MATIERES)
    skin(k)
    chemin = ASSETS / "textures/entity/role" / f"{role}.png"
    chemin.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(k.image, "RGBA").save(chemin)

    v = S.Volume(pas=1.0, demi=10, haut=18)
    coiffe(v)
    m, img = S.modele(v, MATIERES, f"valcombe:item/coiffe/{role}")
    for e in m["elements"]:
        for bout in ("from", "to"):
            x, y, z = e[bout]
            e[bout] = [round((x - 8) * PIXEL_TETE + 8, 3), round((y + 1) * PIXEL_TETE, 3), round((z - 8) * PIXEL_TETE + 8, 3)]
    objet(f"coiffe_{role}", m, img, f"item/coiffe/{role}")


if __name__ == "__main__":
    for r in sys.argv[1:] or ROLES:
        ecrit(r)
