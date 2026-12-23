"""Génère les modèles des jetons (sièges, rôles, emblèmes) et leurs textures.

Lancer depuis le dossier minecraft :  python tools/make_models.py
(après tools/make_assets.py et tools/figurines/medaillons.py, qui peint les jetons des rôles).

Sortie dans src/client/resources/assets/valcombe :
  items/<nom>.json           définitions d'objets (composant minecraft:item_model)
  models/item/<nom>.json     modèles 3D
  textures/item/scene/*.png  textures des jetons
Les autres objets sont en cubes : voir figurines/objets.py et figurines/mains.py.
Les entités d'affichage du serveur portent ces modèles : rien à installer en plus du mod.
"""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import dessin as D  # noqa: E402  (moteur haute résolution)
import make_assets as A  # noqa: E402  (palette et emblèmes)
sys.path.insert(0, str(Path(__file__).resolve().parent / "figurines"))
import medaillons  # noqa: E402  (fond des jetons)

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/client/resources/assets/valcombe"
TEX = ASSETS / "textures/item/scene"
# Les emblèmes des rôles sont dans les ressources communes : le serveur les sert aussi à la page web de l'Atelier.
ROLE_ICONS = ROOT / "src/main/resources/assets/valcombe/textures/gui/roles"

TAILLE = 128  # côté des textures, en pixels


def save(img, path, cases=32):
    img.en_pixels(cases).enregistrer(path)


def lit(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3])


# ---------------------------------------------------------------------------
# Textures des jetons (32 unités, rendues en 128 px)
# ---------------------------------------------------------------------------
S = TAILLE / 32  # pixels par unité


def toile_jeton():
    return D.Toile(32, 32, S, relief=1.0, biseau=1.0, degrade=0.8, creux=(A.INK,))


def token_base(camp):
    """Le médaillon des jetons (figurines/medaillons.py) sur une toile, pour y dessiner."""
    img = toile_jeton()
    fond = medaillons.image(medaillons.medaillon(camp), TAILLE)
    for i, (r, g, b, a) in enumerate(fond.get_flattened_data()):
        a /= 255
        img.R[i], img.G[i], img.B[i], img.A[i] = r * a, g * a, b * a, a
    return img


def token_drawing(lignes, couleurs):
    """Un dessin au pixel, une lettre par couleur, centré sur le médaillon d'un jeton."""
    img = token_base("neutral" if lignes is TOUR else "gris")
    k = TAILLE // 32
    x0, y0 = (32 - max(map(len, lignes))) // 2, (32 - len(lignes)) // 2
    for y, ligne in enumerate(lignes):
        for x, lettre in enumerate(ligne):
            if lettre in couleurs:
                for q in range(k * k):
                    img.pixel((x0 + x) * k + q % k, (y0 + y) * k + q // k, couleurs[lettre])
    return img


# Dos des jetons : la tour de Valcombe, en or, les fenêtres allumées
TOUR = """
.kkkk.kkkk.kkkk.
.klgk.kggk.kgdk.
.klgkkkggkkkgdk.
.klgggggggggddk.
.kklgggggggddkk.
..kkkkkkkkkkkk..
...klggggggdk...
...klggkkggdk...
...klgkyykgdk...
...klgkyykgdk...
...klggkkggdk...
...klggggggdk...
...kldddddddk...
...klggggggdk...
...klggkkggdk...
...klgkookgdk...
..kklgkookgdkk..
.klggdkookdggdk.
.kkkkkkkkkkkkkk.
""".split()
COULEURS_TOUR = {"k": (38, 24, 20), "l": (255, 222, 126), "g": (236, 178, 62), "d": (178, 118, 38), "y": (255, 240, 170), "o": (112, 60, 34)}

# Jeton d'un mort qui a dépensé son dernier vote
CRANE = """
....kkkkkkkk....
..kkhhhhhhwwkk..
.khhhwwwwwwwwsk.
.khwwwwwwwwwwsk.
khwwwwwwwwwwwssk
khwwwwwwwwwwwssk
khwkkkwwwwkkkssk
kwkkkkkwwkkkkksk
kwkkrkkwwkkrkksk
kwkkkkkwwkkkkksk
kwwkkkwkkwkkkssk
.kwwwwwkkwwwssk.
..kkwwwwwwsskk..
...khkwkwkwsk...
...khkwkwkwsk...
...kskskskssk...
....kkkkkkkk....
""".split()
COULEURS_CRANE = {"k": (24, 20, 28), "h": (252, 248, 232), "w": (226, 217, 194), "s": (172, 158, 136), "r": (150, 40, 44)}

# Jeton d'un mort qui a encore son dernier vote : la bougie brûle
BOUGIE = """
......kk......
.....koyk.....
.....kyyk.....
....koyyok....
....kywwyk....
....kywwyk....
....koyyok....
.....kkkk.....
...kkhkkwkk...
...khhwwwsk...
...khwhwwsk...
..khhwhwssk...
..khhwwwssk...
..kkhwwwssk...
...khwwwssk...
.kkkhwwwsskkk.
klgkkkkkkkkgdk
kgggggggggggdk
.kkddddddddkk.
...kkkkkkkk...
""".split()
COULEURS_BOUGIE = {"k": (30, 22, 26), "o": (246, 122, 34), "y": (255, 204, 70), "w": (238, 228, 204), "h": (255, 252, 238), "s": (190, 172, 142),
                   "l": (255, 222, 126), "g": (222, 164, 58), "d": (160, 104, 36)}


def edge():
    """Tranche du jeton : bronze moleté (stries régulières), plus clair au centre."""
    img = D.Toile(16, 16, TAILLE / 16)

    def f(x, y):
        strie = math.sin(x * math.pi)  # une strie toutes les deux unités
        v = 0.85 + 0.25 * (1 - abs(y - 8) / 8.5) + 0.09 * strie + (0.06 if strie > 0.8 else 0)
        return lit(A.BRONZE, v) + (1.0,)
    img.peindre(f)
    return img


def emblem_face(nom):
    """Emblème de la bibliothèque (cloche, lune, ancre…) sur un médaillon de papier, pour les fiches du hub et les menus."""
    img = token_base("papier")
    taille = TAILLE * 38 // 64
    off = (TAILLE - taille) // 2
    img.coller(A.dessiner_icone(nom, taille), off, off)
    return img


# ---------------------------------------------------------------------------
# Modèles
# ---------------------------------------------------------------------------
def face(tex, uv=(0, 0, 16, 16)):
    return {"texture": tex, "uv": list(uv)}


def token_edge():
    """La tranche du disque : un petit pan par marche de son bord en gros pixels (32 cases)."""
    plein = medaillons.medaillon("good")[16::32, 16::32, 3] > 0.5
    el = []
    for axe in (0, 1):  # pans du dessus et du dessous, puis des côtés
        m = plein if axe == 0 else plein.T
        bords = []
        for k in range(32):
            c = [i for i in range(32) if m[i, k]]
            bords.append((c[0], c[-1] + 1))
        for bout in (0, 1):
            k = 0
            while k < 32:
                n = k
                while n < 32 and bords[n][bout] == bords[k][bout]:
                    n += 1
                p, a, b = bords[k][bout] / 2, k / 2, n / 2
                if axe == 0:  # la première ligne de l'image est en haut
                    el.append({"from": [a, 16 - p, 7.5], "to": [b, 16 - p, 8.5],
                               "faces": {("up", "down")[bout]: face("#edge", (a, 0, b, 1.5))}})
                else:
                    el.append({"from": [p, 16 - b, 7.5], "to": [p, 16 - a, 8.5],
                               "faces": {("west", "east")[bout]: face("#edge", (0, a, 1.5, b))}})
                k = n
    return el


def token_disc():
    """Disque plat, commun à tous les jetons : face avant, dos à la tour, tranche bronze."""
    return {
        "textures": {"edge": "valcombe:item/scene/tranche"},
        "elements": [{
            "from": [0, 0, 7.5], "to": [16, 16, 8.5],
            # Une entité d'affichage tournée vers le joueur lui montre sa face nord.
            "faces": {"north": face("#front"), "south": face("#back")},
        }] + token_edge(),
    }


def token_model(front, back):
    return {"parent": "valcombe:item/jeton_disque", "textures": {"front": front, "back": back, "particle": back}}


def write_item(name, model):
    model_path = ASSETS / "models/item" / f"{name}.json"
    model_path.parent.mkdir(parents=True, exist_ok=True)
    model_path.write_text(json.dumps(model, indent=1), encoding="utf-8")
    item_path = ASSETS / "items" / f"{name}.json"
    item_path.parent.mkdir(parents=True, exist_ok=True)
    item_path.write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"valcombe:item/{name}"}}, indent=1),
                         encoding="utf-8")


def flat_item(texture):
    return {"parent": "minecraft:item/generated", "textures": {"layer0": texture}}


def main():
    save(token_drawing(TOUR, COULEURS_TOUR), TEX / "dos.png")
    save(token_drawing(CRANE, COULEURS_CRANE), TEX / "mort.png")
    save(token_drawing(BOUGIE, COULEURS_BOUGIE), TEX / "fantome.png")
    save(edge(), TEX / "tranche.png")
    back = "valcombe:item/scene/dos"
    (ASSETS / "models/item/jeton_disque.json").write_text(json.dumps(token_disc(), indent=1), encoding="utf-8")
    write_item("jeton_vivant", token_model(back, back))
    write_item("jeton_mort", token_model("valcombe:item/scene/mort", back))
    write_item("jeton_fantome", token_model("valcombe:item/scene/fantome", back))
    # Les rôles : le buste de leur statuette, déjà peint par figurines/medaillons.py, dans l'un ou l'autre camp
    roles = sorted(p.stem for p in ROLE_ICONS.glob("*.png") if not p.stem.startswith("e_"))
    faces = [r + camp for r in roles for camp in ("", "_bien", "_mal")]
    for nom in A.EMBLEMS:
        save(emblem_face(nom), TEX / f"role_{nom}.png")
        faces.append(nom)
    for nom in faces:
        write_item(f"jeton_{nom}", token_model(f"valcombe:item/scene/role_{nom}", back))
        # Icône plate, pour les menus en coffre (le jeton 3D se lit mal de face dans un inventaire)
        write_item(f"icone_{nom}", flat_item(f"valcombe:item/scene/role_{nom}"))
    print(f"{len(roles)} rôles, modèles écrits dans {ASSETS}")


if __name__ == "__main__":
    main()
