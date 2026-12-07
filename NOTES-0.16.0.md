# Valcombe 0.16.0 : plusieurs parties sans à-coups

Plusieurs parties peuvent se jouer en même temps sans que l'une fasse ramer l'autre : une partie qui finit, une carte qu'on envoie ou un import dans l'Atelier ne figent plus tout le serveur. Le serveur et les joueurs passent à la 0.16.0 ensemble ; le launcher se met à jour tout seul.

## Les parties

- **Chantiers partagés** : la remise en état d'une carte, un village qu'on bâtit et l'éditeur se partagent le temps du serveur à tour de rôle, au lieu de le prendre chacun pour soi. Trois parties qui finissent ensemble ne font plus tomber les autres sous la barre des 20 images par seconde.
- **Début et fin de partie plus doux** : l'instantané de la carte (pris au début, remis à la fin) s'écrit et se relit en fond, sans figer les autres parties.
- **Minuteur du Conteur** décompté sur son écran : la vue de la partie ne repart plus chaque seconde.

## Les mondes

- **Les mondes vides se ferment** au bout de cinq minutes (parties d'essai, ateliers carte, parties autres que la principale) et se rouvrent dès qu'on y va. Une partie en cours ou en suspens, un chantier, un envoi de carte ou un atelier qui a des changements à enregistrer gardent leur monde ouvert.
- **Huit parties d'essai au plus** sur un serveur : au-delà, la création est refusée avec un message qui dit comment en supprimer une.
- **Supprimer ou remettre à neuf un monde** est instantané : ses fichiers s'effacent en fond.

## L'Atelier, la tablette et les sauvegardes

- **L'Atelier en jeu** des opérateurs arrive dans son propre envoi, seulement quand il change. Une bibliothèque très chargée ne déconnecte plus l'opérateur : il est prévenu.
- **Imports** (paquets de créations, constructions .schem, .litematic, .nbt) et envois de carte depuis l'Atelier web : le fichier est lu avant de passer la main au serveur, qui n'est plus figé pendant le décodage.
- **Tablette, Atelier web et API d'administration** ont chacun leurs fils : trois imports en cours ne laissent plus la tablette du Conteur sur « Serveur occupé ». Une requête ordinaire est limitée à 256 Ko (les imports gardent 40 Mo), et un lien de tablette ne vaut que pour la soirée (douze heures).
- **Sauvegarde automatique** : elle attend la fin d'un vote en cours (dix minutes au plus) avant d'enregistrer les mondes.

## Le launcher (0.16.0)

- **JOUER sans fenêtre figée** : la vérification des fichiers du jeu se fait en fond, et un fichier déjà vérifié n'est relu que si sa taille ou sa date a changé.

## Pour l'hôte

- **Compatibilité** : le serveur et le mod des joueurs annoncent un numéro de protocole. Deux versions voisines qui ont le même (0.16.0 et 0.16.1, par exemple) jouent ensemble sans bandeau rouge.
