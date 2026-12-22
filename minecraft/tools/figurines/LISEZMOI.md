# Statuettes réalistes des 30 rôles

`python3 faire.py <dossier> [rôle…]` sculpte (environ 30 s par rôle), `python3 integrer.py <dossier>` range le résultat dans les ressources du mod.
Demande : numpy, scipy, scikit-image, xatlas, pymeshlab (et le paquet système `libopengl0`), pillow.

- `lisse.py` : sculpture par champ de distance, maillage, texture où l'ombre est déjà peinte.
- `corps.py` : corps, vêtements, visages, mains, matières et peinture communs.
- `roles.py`, `goule.py` : un rôle par fonction.

Dans le jeu, un `item_display` dont l'objet porte `minecraft:item_model` = `valcombe:figurine_<rôle>` (avec `Rotation:[180f,0f]` pour être vu de face depuis le nord).
`Figurines.java` lit ces maillages et choisit le modèle détaillé (8 000 triangles) à moins de 5,5 blocs, allégé (2 500, et 5 000 pour la Goule) au-delà, et minuscule (800, 1 600 pour la Goule) à partir de 14 blocs. `Statuettes.java` les pose : étagères du hub et de la salle d’attente, révélation finale. Avec les effets réduits, les jetons restent.

## Personnages joueurs

    python3 -B personnage.py <dossier> [rôle…]      (environ 40 s par rôle)
    python3 -B integrer.py - <dossier>

Chaque personnage est tiré de la statuette du même rôle : le corps est photographié sur un skin de 256 px, la tête et les objets tenus deviennent des pièces sculptées. Dans le jeu : une entité `minecraft:mannequin` avec `profile:{texture:"valcombe:entity/role/<rôle>_corps",model:"wide"}`, l'objet `valcombe:personnage_<rôle>_tete` dans la case du casque, et `_droite` et `_gauche` dans les mains quand ils existent. Le skin `<rôle>` sans `_corps` a aussi la tête peinte, pour servir seul.
