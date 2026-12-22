"""Génère le personnage joueur des rôles : un skin et une coiffe en relief. Les statuettes sont dans tools/figurines/.

Lancer depuis le dossier minecraft :  python tools/make_figurines.py [role…]     (demande numpy et pillow)

Sortie dans src/client/resources/assets/valcombe :
  textures/entity/role/<role>.png                      skin du personnage (128 px, disposition des skins de Minecraft)
  items/coiffe_<role>.json et ses modèle et texture     relief porté sur la tête (cornes, chapeau…)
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
    "linceul_pli": ((16, 12, 18), (46, 36, 46), 0.45),
    "linceul_int": ((44, 10, 16), (112, 26, 32), 0.45),
    "sang": ((74, 8, 12), (142, 22, 24), 0.7),
    "corde": ((84, 62, 38), (156, 122, 78), 1.2),
    "lueur_rouge": ((255, 60, 30), (255, 74, 40), 1),
    "lueur_jaune": ((255, 190, 80), (255, 214, 120), 1),
}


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
    "OOOOOOOOOOOOOOOO",
    "OOOOOOOOOOOOOOOO",
    "OOOOOOOSSOOOOOOO",
    "ONOOOOOSSOOOOONO",
    "ONNNOOOSSOOONNNO",
    "ONNNNNOOOONNNNNO",
    "ONNNRRNOONRRNNNO",
    "ONNRRRNOONRRRNNO",
    "OONNNNOOOONNNNOO",
    "OOONNOONNOONNOOO",
    "SOOOOONNNNOOOOOS",
    "OSDNDDNDDNDDNDSO",
    "OSDNNDNNNNDNNDSO",
    "OSDNNNNNNNNNNDSO",
    "OSNDNDDNNDDNDNSO",
    "OOOOOOOOOOOOOOOO",
]


def goule_skin(k):
    """Toutes les coordonnées sont en pixels fins : deux par pixel de skin ordinaire."""
    k.piece("tete", "os")
    k.dessin("tete", "avant", VISAGE_GOULE_SKIN,
             {"N": "noir", "R": "lueur_rouge", "D": "dent", "O": "os", "S": "chair"})
    for f in ("droite", "gauche"):                      # tempe creuse et joue
        k.zone("tete", f, "chair", lambda x, y, w, h: (x - 8) ** 2 / 20 + (y - 7) ** 2 / 6 < 1)
        k.zone("tete", f, "chair_creux", lambda x, y, w, h: (x - 8) ** 2 / 14 + (y - 12) ** 2 / 3 < 1)
    # Corps : clavicules, côtes courbes, sternum, ventre creux, corde nouée, pagne
    k.piece("corps", "chair")
    creux = lambda x, w: np.abs(x - (w - 1) / 2)
    k.zone("corps", "avant", "noir", lambda x, y, w, h: (y > 1) & (y < 13) & (creux(x, w) > 0.9))
    k.zone("corps", "avant", "os", lambda x, y, w, h: (y > 1) & (y < 13) & (creux(x, w) > 0.9)
           & (np.mod(y + np.floor(creux(x, w) / 3), 3) < 1.9))
    k.zone("corps", "avant", "os", lambda x, y, w, h: (creux(x, w) < 1) & (y < 12))
    k.zone("corps", "avant", "chair_creux", lambda x, y, w, h: (y >= 13) & (y < 18) & (creux(x, w) > 4 - (y - 13) * 0.3)
           | (y == 13) | (y == 16) & (creux(x, w) < 1))
    for f in ("droite", "gauche"):
        k.zone("corps", f, "chair_creux", lambda x, y, w, h: (y < 12) & (y % 3 == 0))
    k.zone("corps", "arriere", "os", lambda x, y, w, h: (creux(x, w) < 1) & (y % 3 > 0))
    k.zone("corps", None, "corde", lambda x, y, w, h: (y == 18) | (y == 19))
    k.zone("corps", None, "terre", lambda x, y, w, h: (y == 19) & (x % 3 == 0))
    k.zone("corps", "avant", "sang", lambda x, y, w, h: (y > 19) & (creux(x, w) < 4))
    k.zone("corps", "avant", "corde", lambda x, y, w, h: (x == 10) & (y > 17))
    for m in ("bras_droit", "bras_gauche"):
        k.piece(m, "chair")
        k.zone(m, None, "chair_creux", lambda x, y, w, h: ((x == 3) | (x == 4)) & (y > 11) & (y < 18) | (y == 10) & (x % 4 > 1))
        k.zone(m, None, "griffe", lambda x, y, w, h: (y >= 18) & (x % 3 == 2) | (y >= 22))
        k.zone(m, "bas", "griffe", lambda x, y, w, h: x >= 0)
    for m, dedans in (("jambe_droite", True), ("jambe_gauche", False)):
        k.piece(m, "chair")
        k.zone(m, "avant", "os", lambda x, y, w, h: (x - 3.5) ** 2 + (y - 10) ** 2 < 6)
        k.zone(m, None, "chair_creux", lambda x, y, w, h: (y == 13) & (x > 0) & (x < 7) | ((x == 2) | (x == 5)) & (y > 14) & (y < 21))
        k.zone(m, "avant", "sang", lambda x, y, w, h: ((x > 3) if dedans else (x < 4)) & (y < 9 + (x * 5) % 4))
        k.zone(m, None, "griffe", lambda x, y, w, h: (y >= 22) & (x % 3 < 2))
    # Linceul en seconde couche : plis verticaux, ouvert devant, déchiqueté en bas
    def linceul(partie, face, ou):
        k.zone(partie, face, "linceul", ou)
        k.zone(partie, face, "linceul_pli", lambda x, y, w, h: ou(x, y, w, h) & ((x * 7 + y // 9) % 5 == 0))
    dents = lambda x, y, fond: y < fond - (x * 7 + 3) % 5 - (x * 3) % 2
    linceul("tete2", "arriere", lambda x, y, w, h: y > 12 - (creux(x, w) > 5))
    linceul("tete2", "droite", lambda x, y, w, h: (y > 12) & (x < 10))
    linceul("tete2", "gauche", lambda x, y, w, h: (y > 12) & (x > 5))
    for f in ("arriere", "droite", "gauche"):
        linceul("corps2", f, lambda x, y, w, h: x >= 0)
    linceul("corps2", "haut", lambda x, y, w, h: (creux(x, w) > 3) | (y < 5))
    k.zone("corps2", "avant", "linceul_int", lambda x, y, w, h: creux(x, w) > 4 + (y % 7 == 0))
    linceul("corps2", "avant", lambda x, y, w, h: creux(x, w) > 5 - 1.5 * (y < 5) + (y % 9 > 6))
    for m in ("bras_droit2", "bras_gauche2"):
        linceul(m, None, lambda x, y, w, h: dents(x, y, 13))
        linceul(m, "haut", lambda x, y, w, h: x >= 0)
    for m, dehors in (("jambe_droite2", "droite"), ("jambe_gauche2", "gauche")):
        for f in ("arriere", dehors):
            linceul(m, f, lambda x, y, w, h: dents(x, y, 24))
        linceul(m, "avant", lambda x, y, w, h: ((x < 2) if dehors == "droite" else (x > 5)) & dents(x, y, 21))


def goule_coiffe(v):
    """Cornes ; repère : pixels du joueur, 0 au bas et au centre de la tête (8 pixels de haut)."""
    for s in (1, -1):
        v.ajoute(v.courbe([(p[0] * s, p[1], p[2]) for p in CORNE_GOULE], [1.25, 1.1, 0.9, 0.7, 0.6]), "corne")
    v.peint((v.m == v._id("corne")) & (v.y > 10), "corne_pointe")


# rôle -> (statuette, skin, coiffe)
ROLES = {"goule": (goule_skin, goule_coiffe)}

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
    skin, coiffe = ROLES[role]
    k = S.Skin(MATIERES)
    skin(k)
    chemin = ASSETS / "textures/entity/role" / f"{role}.png"
    chemin.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(k.image, "RGBA").save(chemin)

    v = S.Volume(pas=0.5, demi=10, haut=18)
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
