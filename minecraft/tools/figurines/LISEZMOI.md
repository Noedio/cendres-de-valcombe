# Statuettes réalistes des 30 rôles

`python3 faire.py <dossier> [rôle…]` sculpte (environ 30 s par rôle), `python3 integrer.py <dossier>` range le résultat dans les ressources du mod.
Demande : numpy, scipy, scikit-image, xatlas, pymeshlab (et le paquet système `libopengl0`), pillow.

- `lisse.py` : sculpture par champ de distance, maillage, texture où l'ombre est déjà peinte.
- `corps.py` : corps, vêtements, visages, mains, matières et peinture communs.
- `roles.py`, `goule.py` : un rôle par fonction.
- `objets.py` : les objets de jeu (horloge, gibet, cloche, mains, trône, objets de nuit, cercueil, table du hub) ; `python3 objets.py <dossier> [objet…]`, puis `python3 integrer.py <dossier> --objets`. Dans le jeu : `valcombe:objet_<nom>`, et `valcombe:trone` pour le trône.
- `portraits.js` puis `portraits.py` : les portraits gravés du livre (menu J), tirés des statuettes. `node portraits.js <maillages> <photos>`, puis `python3 portraits.py <photos>`.
- `photos.js` puis `medaillons.py` et `logos.py` : les jetons des rôles (buste de la statuette sur émail bleu ou rouge), les images de l'Atelier web et les deux logos. `node photos.js <maillages> <photos>` ; `python3 -B medaillons.py <photos>` (qui appelle `logos.py`), puis `python3 -B tools/make_models.py` depuis `minecraft`. Le cadrage de chaque buste est dans `cadres.json`.

Dans le jeu, un `item_display` dont l'objet porte `minecraft:item_model` = `valcombe:figurine_<rôle>` (avec `Rotation:[180f,0f]` pour être vu de face depuis le nord).
`Figurines.java` lit ces maillages et choisit le modèle détaillé (8 000 triangles) à moins de 5,5 blocs, allégé (2 500, et 5 000 pour la Goule) au-delà, et minuscule (800, 1 600 pour la Goule) à partir de 14 blocs. `Statuettes.java` les pose : étagères du hub et de la salle d’attente, révélation finale. Avec les effets réduits, les jetons restent.

## Personnages joueurs

    python3 -B pixels.py ../../src/client/resources/assets/valcombe [rôle…]      (quelques secondes pour les 30)

En style Minecraft, à part des statuettes : `pixels.py` dessine un skin ordinaire de 64 px, et taille la coiffe et les objets tenus en cubes d'un pixel. Ce sont des modèles d'objets ordinaires, sans code. Dans le jeu : une entité `minecraft:mannequin` avec `profile:{texture:"valcombe:entity/role/<rôle>",model:"wide"}`, l'objet `valcombe:personnage_<rôle>_tete` dans la case du casque, et `_droite` et `_gauche` dans les mains quand ils existent.
