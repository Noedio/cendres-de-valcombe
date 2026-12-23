# Figurines des rôles

Tout est en cubes, à partir des couleurs et des personnages de `pixels.py`. `<maillages>` est un dossier de travail ; il contient aussi `three-lib.js` (three.js). Demande numpy, scipy, pillow et Playwright.

## Statuettes, jetons, portraits du livre et logos

    python3 -B cubes.py <maillages> [rôle…]       les 30 statuettes, tirées des personnages de pixels.py et posées sur un socle
    node photos.js <maillages> <photos>           les photographie (cadrages dans cadres.json)
    python3 -B medaillons.py <photos>             les jetons, les portraits du livre (menu J), les images de l'Atelier web et les logos (logos.py)
    python3 -B ../make_models.py                  les modèles des jetons

Dans le jeu, un `item_display` dont l'objet porte `minecraft:item_model` = `valcombe:figurine_<rôle>` (avec `Rotation:[180f,0f]` pour être vu de face depuis le nord). `Statuettes.java` les pose : étagères du hub et de la salle d'attente, révélation finale. Avec les effets réduits, les jetons restent.

## Objets de la partie

    python3 -B objets.py <maillages> [objet…]     horloge, gibet, cloche, mains, trône, objets de nuit, cercueil, table du hub

Dans le jeu : `valcombe:objet_<nom>`, et `valcombe:trone` pour le trône.

`Figurines.java` lit tous ces maillages. Les icônes plates (lune, marqueurs, outils) viennent de `../make_assets.py`, `../make_tools.py` et `../make_models.py`, réduites en gros pixels par `Toile.en_pixels`.

## Personnages joueurs

    python3 -B pixels.py ../../src/client/resources/assets/valcombe [rôle…]      (quelques secondes pour les 30)

`pixels.py` dessine un skin ordinaire de 64 px, et taille la coiffe et les objets tenus en cubes d'un pixel. Ce sont des modèles d'objets ordinaires, sans code. Dans le jeu : une entité `minecraft:mannequin` avec `profile:{texture:"valcombe:entity/role/<rôle>",model:"wide"}`, l'objet `valcombe:personnage_<rôle>_tete` dans la case du casque, et `_droite` et `_gauche` dans les mains quand ils existent.
