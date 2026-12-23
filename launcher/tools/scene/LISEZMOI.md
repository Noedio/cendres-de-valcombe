# Les images du launcher

La place du village et les personnages sont rendus avec Blender (`pip install bpy pillow numpy`), à partir de blocs et de textures de 16 pixels dessinés ici, sans rien prendre à Minecraft.

1. Poser `personnages.json` dans ce dossier (ou donner son chemin dans `PERSONNAGES`). C'est la description en cubes des 30 personnages, produite pour la galerie des personnages ; elle est dans les fichiers du projet, sous `figurines/galerie-personnages/`.
2. Rendre les images (environ cinq minutes sur quatre cœurs) :

```bash
mkdir -p fin
python villageois.py                              # les six joueurs de la partie d'essai
python portraits.py                               # les 30 rôles
python accueil.py 1920 1200 64 fin/accueil.png feu
python accueil.py 1600 1000 40 fin/nuit.png nuit
python accueil.py 1600 1000 40 fin/jour.png jour
```

3. `bash poser.sh` les convertit et les range dans `launcher/Assets`.

`monde.py` contient les matières et les cubes, `village.py` les bâtiments, `accueil.py` le cadrage et les lumières. Sur l'image d'accueil, une seule ombre a des cornes : celle de la Commère. C'est voulu.
