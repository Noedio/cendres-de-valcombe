# Figurines des rôles

## Statuettes, jetons et logos : style Minecraft

    python3 -B cubes.py <maillages> [rôle…]       les 30 statuettes, tirées des personnages de pixels.py et posées sur un socle
    node photos.js <maillages> <photos>           les photographie (cadrages dans cadres.json ; <maillages> contient aussi three-lib.js)
    python3 -B medaillons.py <photos>             les jetons, les images de l'Atelier web et les logos (logos.py)
    python3 -B ../make_models.py                  les modèles des jetons

Dans le jeu, un `item_display` dont l'objet porte `minecraft:item_model` = `valcombe:figurine_<rôle>` (avec `Rotation:[180f,0f]` pour être vu de face depuis le nord). `Statuettes.java` les pose : étagères du hub et de la salle d'attente, révélation finale. Avec les effets réduits, les jetons restent.

## Ancien style sculpté : objets de la partie et portraits du livre

`python3 faire.py <dossier> [rôle…]` sculpte (environ 30 s par rôle), pour les portraits du livre. Ne pas passer ces statuettes à `integrer.py` : elles remplaceraient celles en cubes.
Demande : numpy, scipy, scikit-image, xatlas, pymeshlab (et le paquet système `libopengl0`), pillow.

- `lisse.py` : sculpture par champ de distance, maillage, texture où l'ombre est déjà peinte.
- `corps.py` : corps, vêtements, visages, mains, matières et peinture communs.
- `roles.py`, `goule.py` : un rôle par fonction.
- `objets.py` : les objets de jeu (horloge, gibet, cloche, mains, trône, objets de nuit, cercueil, table du hub) ; `python3 objets.py <dossier> [objet…]`, puis `python3 integrer.py <dossier> --objets`. Dans le jeu : `valcombe:objet_<nom>`, et `valcombe:trone` pour le trône.
- `portraits.js` puis `portraits.py` : les portraits gravés du livre (menu J), tirés des statuettes. `node portraits.js <maillages> <photos>`, puis `python3 portraits.py <photos>`.

`Figurines.java` lit tous ces maillages.

## Personnages joueurs

    python3 -B pixels.py ../../src/client/resources/assets/valcombe [rôle…]      (quelques secondes pour les 30)

En style Minecraft, à part des statuettes : `pixels.py` dessine un skin ordinaire de 64 px, et taille la coiffe et les objets tenus en cubes d'un pixel. Ce sont des modèles d'objets ordinaires, sans code. Dans le jeu : une entité `minecraft:mannequin` avec `profile:{texture:"valcombe:entity/role/<rôle>",model:"wide"}`, l'objet `valcombe:personnage_<rôle>_tete` dans la case du casque, et `_droite` et `_gauche` dans les mains quand ils existent.
