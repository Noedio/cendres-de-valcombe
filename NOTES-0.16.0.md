# Valcombe 0.16.0 : tout à l'écran, plus fluide et plus lisible

Tout se fait maintenant par des écrans en français, sans chat ni commande ; plusieurs parties tournent ensemble sans à-coups ; le texte se règle en taille et le launcher s'installe tout seul. Le serveur et les joueurs passent à la 0.16.0 ensemble ; le launcher se met à jour tout seul.

## Tout à l'écran

### Pour les joueurs

- **Boîte de saisie** : écrire au Conteur, chuchoter, prendre une note ou nommer un script se fait dans une fenêtre avec une aide, un compteur, Valider et Annuler. Le texte tapé ne se perd plus quand la partie avance.
- **Révélation de fin** : à la fin d'une partie, un écran montre le camp vainqueur, la raison et le jour, puis le cercle des joueurs avec leur vrai rôle, ce qu'ils croyaient être et qui est mort. « Chronique » ouvre le récit complet.
- **Bandeau de phase** : l'arrivée de la nuit, du jour ou d'un vote s'affiche en grand dans le style de Valcombe, au lieu du titre de Minecraft.
- **Réponses dans l'écran** : une erreur ou une confirmation (« Ce joueur n'est pas dans la partie ») apparaît sous le panneau ouvert, plus dans le chat.

### Pour le Conteur

- **Pupitre de jour regroupé** : le minuteur tient en une ligne avec Passer, +30 s et Arrêter ; les gestes du vote passent en tête, avec une ligne « Vote en cours » (accusé, accusateur, mains levées, mains nécessaires) ; Pause et « Ma voix à tous » restent toujours à la même place.
- **Salon** : un clic sur un inscrit propose de l'exclure, un second l'exclut.
- **Fiche d'un joueur** : « Prendre à part » et « Fin de l'aparté » ; « Montrer… » ouvre une boîte où l'on insère le nom d'un rôle en un clic ; les rappels personnalisés ont des mots tout faits.
- **Accueillir un voyageur** : son nom, puis « Camp du bien » ou « Camp du mal ».
- **Messages du serveur** : ils renvoient aux boutons du pupitre ou du menu J plutôt qu'à des commandes.

### Pour les bâtisseurs

- **Outils de WorldEdit en français** : Remplir, Remplacer, Murs, Étendre, Déplacer et Empiler ouvrent un panneau où l'on cherche un bloc par son nom (« chêne », « laine rouge ») ou donne un nombre et une direction (« Vers le haut »). Vider et Couper demandent un second clic.
- **Invités d'un atelier** : dans Mondes, « Invités… » liste qui peut construire dans l'atelier, avec Inviter et Retirer.

### Joueurs sans le mod

- Un joueur venu sans le mod reçoit les choix de nuit, les votes et les questions du Conteur sous forme de lignes cliquables dans le chat, et la révélation de fin en texte.

## Plusieurs parties sans à-coups

### Les parties

- **Chantiers partagés** : la remise en état d'une carte, un village qu'on bâtit et l'éditeur se partagent le temps du serveur à tour de rôle, au lieu de le prendre chacun pour soi. Trois parties qui finissent ensemble ne font plus tomber les autres sous la barre des 20 images par seconde.
- **Début et fin de partie plus doux** : l'instantané de la carte (pris au début, remis à la fin) s'écrit et se relit en fond, sans figer les autres parties.
- **Minuteur du Conteur** décompté sur son écran : la vue de la partie ne repart plus chaque seconde.

### Les mondes

- **Les mondes vides se ferment** au bout de cinq minutes (parties d'essai, ateliers carte, parties autres que la principale) et se rouvrent dès qu'on y va. Une partie en cours ou en suspens, un chantier, un envoi de carte ou un atelier qui a des changements à enregistrer gardent leur monde ouvert.
- **Huit parties d'essai au plus** sur un serveur : au-delà, la création est refusée avec un message qui dit comment en supprimer une.
- **Supprimer ou remettre à neuf un monde** est instantané : ses fichiers s'effacent en fond.

### L'Atelier, la tablette et les sauvegardes

- **L'Atelier en jeu** des opérateurs arrive dans son propre envoi, seulement quand il change. Une bibliothèque très chargée ne déconnecte plus l'opérateur : il est prévenu.
- **Imports** (paquets de créations, constructions .schem, .litematic, .nbt) et envois de carte depuis l'Atelier web : le fichier est lu avant de passer la main au serveur, qui n'est plus figé pendant le décodage.
- **Tablette, Atelier web et API d'administration** ont chacun leurs fils : trois imports en cours ne laissent plus la tablette du Conteur sur « Serveur occupé ». Une requête ordinaire est limitée à 256 Ko (les imports gardent 40 Mo), et un lien de tablette ne vaut que pour la soirée (douze heures).
- **Sauvegarde automatique** : elle attend la fin d'un vote en cours (dix minutes au plus) avant d'enregistrer les mondes.

### Le launcher

- **JOUER sans fenêtre figée** : la vérification des fichiers du jeu se fait en fond, et un fichier déjà vérifié n'est relu que si sa taille ou sa date a changé.

## Finitions et accessibilité

### En jeu

- **Taille du texte** : Préférences, « Taille du texte » : normale, grande ou très grande, pour tous les écrans de Valcombe. Les petites mentions grandissent le plus.
- **Au-delà des couleurs** : la légende de la carte reprend les formes du dessin (disque pour un trône, carré pour une maison, losange pour la salle, anneau pour le centre), les places libres d'une partie sont plus petites que les prises, et la jauge du vote s'épaissit quand le seuil est atteint.
- **Tes touches** : si tu as changé tes touches, le jeu écrit les tiennes (« touche M » au lieu de « touche J »). Le menu a un écran « Touches » qui les liste avec ce que fait chacune.
- **Textes plus soignés** : plus de « joueur(s) » ni de « trône(s) » ; on te dit « tu » partout en jeu ; l'accueil du hub se lit en entier dans l'encadrement de la porte.
- **Pour le Conteur** : « Rôles trompeurs » remplace « Trompe » ; sur la fiche d'un joueur, « Faire désigner 1 » ou « Faire désigner 2 ».
- **Petits détails** : « Toute la chronique » dans la chronique, plus d'identifiant technique sous le nom d'un atelier carte, et les sortes de mondes prennent une majuscule.

### Le launcher

- **Installation guidée** : lancé depuis Téléchargements, il propose de s'installer sur le PC (sans droits d'administrateur), avec ses raccourcis sur le Bureau et dans le menu Démarrer. S'il est déjà installé, c'est lui qui s'ouvre.
- **Erreurs en clair** : une coupure de connexion, un fichier bloqué par un antivirus ou un disque plein se disent en une phrase, avec quoi faire.
- **Plus lisible** : six tailles de texte en tout, aucune sous 13 points, des textes secondaires plus contrastés, et un bouton Agrandir (ou un double-clic sur le haut de la fenêtre).
- **Héberger chez soi** : « Autoriser dans le pare-feu » ouvre le jeu et le vocal dans le pare-feu de Windows en un clic (Windows demande votre accord), et « Mes amis me voient-ils ? » vérifie que le serveur répond par votre adresse publique.
- **Accords** : plus de « joueur(s) » ni de tirets longs dans les messages.

## Pour l'hôte

- **Compatibilité** : le serveur et le mod des joueurs annoncent un numéro de protocole. Un joueur resté en 0.15 voit le bandeau qui lui demande de mettre à jour ; ensuite, deux versions voisines qui ont le même numéro (0.16.0 et 0.16.1, par exemple) jouent ensemble sans bandeau.
