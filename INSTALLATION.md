# Les Cendres de Valcombe : installation

Chaque joueur a besoin d'un compte Minecraft Java officiel (achat du jeu ou Game Pass PC).

## Pour les joueurs

1. Installez un launcher gratuit qui accepte les modpacks Modrinth :
   - **Modrinth App** : https://modrinth.com/app
   - ou **Prism Launcher** : https://prismlauncher.org
2. Connectez votre compte Microsoft dans le launcher.
3. Importez le modpack, toujours à jour à ce lien permanent :
   https://github.com/Noedio/cendres-de-valcombe/releases/latest/download/Valcombe.mrpack
   (ou le fichier `Valcombe-<version>.mrpack` envoyé par l'hôte) :
   - Modrinth App : bouton « + » puis « Importer » ;
   - Prism Launcher : « Ajouter une instance », puis « Importer ».

   Le launcher installe Minecraft 26.3, Fabric, Fabric API, Simple Voice Chat, WorldEdit (la construction dans les
   ateliers, réservée aux opérateurs) et le mod Valcombe, ainsi que les mods graphiques des joueurs (Sodium, Iris,
   Continuity, LambDynamicLights, EntityCulling). Les textures HD (Faithful 64x) et les shaders (Complementary
   Reimagined) sont proposés en option : activez-les dans les packs de ressources et dans les réglages d'Iris
   (touche O). Le launcher Valcombe, lui, les installe et les active tout seul.
   **Avec les mods seuls** : dans n'importe quelle installation Fabric de Minecraft 26.3, il suffit du mod Valcombe,
   de Fabric API et de Simple Voice Chat, dans les mêmes versions que le serveur. Le launcher n'est jamais exigé pour entrer.
4. Lancez l'instance, puis Multijoueur → « Ajouter un serveur », avec l'adresse donnée par l'hôte.
5. En jeu :
   - en vous connectant, vous arrivez au **hub**. Le **tableau des parties** montre chaque partie du serveur : cliquez sur une fiche pour la **rejoindre** ou la **regarder** en spectateur (aussi : menu J › « Parties »). La dalle dorée inscrit à la Partie principale. Menu J › « Mondes » mène aux autres mondes, `/vc hub` ramène au hub ;
   - **J** ou le grimoire « Menu de Valcombe » (clic droit) : menu du jeu ;
   - le **vocal** est prêt sans rien régler : votre micro s'ouvre quand vous parlez. **M** le coupe et le rouvre, **V** ouvre ses réglages (choisir un autre micro) ;
   - **clic droit sur un trône** de la place : s'y asseoir (accroupi pour se lever). En partie, chacun a le sien ; cliquer sur celui d'un autre fait scintiller le vôtre ;
   - **H** : lever ou baisser la main pendant un vote ;
   - **plume d'accusation** (donnée en début de partie) : viser un joueur, même à l'autre bout de la place, et faire un clic droit pour l'accuser. Pendant un vote, la plume lève ou baisse la main. La barre au-dessus de l'inventaire indique qui est visé ;
   - en haut à droite, le **tableau du jour** : qui a accusé qui, avec combien de voix, et qui est sur le billot ; pendant le vote, une rangée de cases montre l'aiguille, les mains comptées et quand elle arrivera à vous ;
   - menu → « S'entraîner » : une partie guidée avec des joueurs fictifs, pour apprendre les règles ;
   - menu → « Regarder » (dans le village d'une partie), ou « Regarder » de l'écran Parties (au hub) : suivre la partie en spectateur, sans voir les rôles ;
   - menu → « Appeler le Conteur » : il est prévenu et peut vous prendre à part (vocal seul à seul) ;
   - menu → « Annoncer un rôle » : le rôle que vous dites être (vrai ou bluff) s'affiche sous votre nom ;
   - menu → « Parler en privé » : invitez un joueur ; une fois accepté, vous ne vous entendez plus qu'à deux, jusqu'à la cloche, la nuit ou un vote ;
   - **G** : faire un signe au-dessus de sa tête (oui, non, question, attention, réflexion, d'accord) ;
   - **K** : revoir sa carte de rôle ;
   - menu → « Préférences… » → « Mode daltonien » : un triangle (mal) ou un rond (bien) s'ajoute aux couleurs des jetons, une flèche aux mains levées ;
   - une fois mort, vous portez une coiffe (chapeau de deuil ou crâne, au choix du Conteur), avec un cierge tant qu'il vous reste votre vote de fantôme.

Le **launcher Valcombe** a aussi une **partie d'essai** de deux minutes pour apprendre en jouant, une page « Comment jouer » (règles et touches), une page « Les rôles » (les 30 personnages et leurs pouvoirs), trois qualités de jeu au choix (petite machine, équilibré, haute qualité), un conseil de mémoire selon votre ordinateur, un voyant d'état du serveur avec la **prochaine soirée** annoncée par l'hôte, une page **« Mon carnet »** (parties, victoires, camps, rôles joués, titre ; elle se remplit à chaque passage au salon) et l'affichage de la vitesse et du temps restant des téléchargements (un téléchargement coupé reprend où il s'était arrêté). Vos touches et réglages (graphismes, son, micro du vocal, serveurs) sont gardés en double dans `%APPDATA%\Valcombe\profil` : ils survivent à une réinstallation ou à un launcher déplacé dans un autre dossier, et ce que vous réglez en jeu n'est plus écrasé au lancement suivant.

### Où ranger le launcher

Le launcher est **portable** : un seul fichier, sans installation, qui range le jeu dans un dossier `ValcombeData` à côté de lui. Mettez-le dans un dossier qui ne bouge pas, par exemple `%LOCALAPPDATA%\Programs\Les Cendres de Valcombe\`, puis lancez-le : à partir de la version 0.5.1, il se range lui-même dans le **menu Démarrer** et pose un raccourci sur le **Bureau** (case « Raccourcis » dans Réglages › Le launcher). S'il est déplacé, le raccourci du menu Démarrer suit au lancement suivant.

### Au premier lancement du launcher : « Windows a protégé votre ordinateur »

Le launcher n'est pas signé numériquement (un certificat de signature coûte plusieurs centaines d'euros par an). Windows SmartScreen affiche donc un écran bleu au premier lancement :

1. cliquez sur **Informations complémentaires** ;
2. vérifiez que l'application s'appelle bien `ValcombeLauncher.exe` ;
3. cliquez sur **Exécuter quand même**.

Windows ne le redemande plus ensuite, et les mises à jour automatiques du launcher ne le redéclenchent pas. Téléchargez le launcher uniquement depuis le dépôt GitHub ; ce lien permanent donne toujours la dernière version :
https://github.com/Noedio/cendres-de-valcombe/releases/latest/download/ValcombeLauncher.exe

## Pour l'hôte (serveur)

Le plus simple : **depuis le launcher**, page « Héberger ».

1. Cochez « J'ai lu et j'accepte le contrat de licence de Minecraft » (le bouton à côté ouvre le contrat).
2. Cliquez sur **Ouvrir ma soirée**. La première fois, le launcher télécharge Java, Fabric et les mods du serveur (environ 250 Mo), puis le serveur télécharge Minecraft et crée le monde : comptez une à deux minutes.
3. Quand la pastille passe au vert, cliquez sur **Copier l'invitation** sous « Inviter vos amis » (même box, même Wi-Fi) et envoyez-la. Vos amis la copient et ouvrent leur launcher, qui la leur propose (sinon : « Autre serveur », ou « Choisir le serveur » la première fois).
4. Un ami n'est pas encore sur la liste ? Quand il essaie d'entrer, « **… est à la porte** » s'affiche dans le launcher et dans votre chat : cliquez sur **Laisser entrer**, puis dites-lui de recommencer. Pas de pseudo à recopier (« Réglages de la soirée » permet de le faire d'avance).
5. **Entrer dans ma soirée** lance le jeu et vous connecte chez vous. Avec votre pseudo, vous êtes opérateur : vous pouvez devenir Conteur, lancer les parties et construire.

Le launcher doit rester ouvert pendant la soirée : le fermer arrête le serveur (les mondes et les parties en cours sont enregistrés, elles reprennent au démarrage suivant). Tout est rangé dans `ValcombeData/serveur`, à côté du launcher. À chaque démarrage, le launcher met le serveur à la dernière version publiée.

Pour des amis qui jouent **de chez eux**, cliquez sur **Inviter des amis à distance** : le launcher règle le pare-feu de Windows (Windows demande votre accord), ouvre la box le temps de la soirée et copie l'invitation. Refaites-en une à chaque soirée : votre adresse peut changer. Si votre box ne se laisse pas régler toute seule (UPnP coupé), le launcher le dit et propose la suite : un réseau privé entre amis avec Tailscale, un tunnel avec playit.gg (un tunnel TCP et un tunnel UDP), ou l'ouverture à la main du port **25565 en TCP** (le jeu) et du port **24454 en UDP** (le vocal) vers ce PC. Le port **25570** (tablette du Conteur, Atelier web, API d'administration) n'a pas besoin d'être ouvert.

La page **Serveur** du launcher, avec « Ce PC (le serveur hébergé ici) », pilote ce serveur : état, joueurs, mondes, console, réglages (liste blanche, opérateurs, message d'accueil, prochaine soirée, joueurs au plus, port, mémoire), **parties** (suspendre, reprendre, créer ou supprimer une partie d'essai) et **sauvegardes** (sauvegarder, télécharger, restaurer). Elle pilote de la même façon un serveur loué : voir [HEBERGEMENT.md](HEBERGEMENT.md).

### À la main, sans le launcher

1. Installez **Java 25** (par exemple Temurin : https://adoptium.net).
2. Sur la machine de développement, fabriquez le modpack et le dossier serveur :

   ```bash
   cd minecraft
   ./gradlew build
   python tools/make_modpack.py
   ```

   Vous obtenez `dist/Valcombe-<version>.mrpack` (à envoyer aux joueurs) et `dist/serveur-valcombe/`, dont le dossier
   `mods/` contient Fabric API, Simple Voice Chat, WorldEdit et le mod Valcombe, chacun vérifié par son empreinte.
3. Téléchargez le lanceur de serveur Fabric pour Minecraft 26.3 (Loader 0.20.1) sur https://fabricmc.net/use/server/ et placez-le dans `serveur-valcombe/` sous le nom `fabric-server-launch.jar`.
4. Lancez `demarrer.bat` une première fois. Le serveur s'arrête et crée `eula.txt` : lisez le contrat https://aka.ms/MinecraftEULA, puis mettez `eula=true` si vous l'acceptez.
5. Relancez `demarrer.bat`. Dans la console du serveur, tapez :

   ```
   whitelist add <pseudo>
   op <pseudo>
   ```

   Ajoutez chaque ami avec `whitelist add`. L'opérateur peut devenir Conteur et lancer les parties.
6. Pour que vos amis vous rejoignent depuis Internet, ouvrez deux ports sur votre box :
   - **25565 en TCP** (Minecraft) ;
   - **25565 en UDP** aussi (vocal : un serveur neuf le fait passer par le port du jeu ; un serveur plus ancien garde 24454, écrit dans `config/voicechat/voicechat-server.properties`).

   Sans accès à la box, utilisez **playit.gg**, avec un tunnel Minecraft (TCP) et un tunnel UDP pour le port du vocal.

Serveur toujours allumé sur un VPS loué, grimoire sur tablette, compte rendu Discord et statistiques : voir [HEBERGEMENT.md](HEBERGEMENT.md).

Le serveur ouvre aussi une **API d'administration**, protégée par une clé et réservée à ce PC : c'est par elle que la page Serveur du launcher pilote le serveur (état, console, joueurs, réglages, parties, sauvegardes, redémarrage). La clé s'affiche dans la console au premier démarrage ; `/vc admin cle` la réaffiche. Détails : [docs/ADMIN-API.md](docs/ADMIN-API.md).

## Pour le Conteur

1. En jeu, allez dans le village de la partie à mener (la porte du hub, ou menu J › « Mondes »), puis ouvrez le menu (**J**) › « Panneau du Conteur » : c'est le Pupitre du Conteur. Il mène toujours la partie du monde où vous êtes : un serveur peut en faire jouer plusieurs à la fois (la Partie principale et des parties d'essai, menu J › « Parties » au hub).
2. Le village de Valcombe est bâti tout seul au premier démarrage du serveur, dans le monde de la Partie principale : rien à faire. Pour un village d'un autre thème, choisissez-le (« Thème ») et cliquez sur « Nouveau village », puis « Confirmer » : le monde de la partie est remis à neuf, puis le nouveau village y est bâti. Les joueurs présents attendent au hub pendant ce temps ; un lien les ramène à la fin. Une carte de la bibliothèque s'envoie depuis l'Atelier (Cartes › fiche › « Envoyer à la partie… »).
3. Les joueurs s'inscrivent au hub (dalle dorée, tableau des parties), dans la salle d'attente du village ou depuis leur menu. Pour tester seul, ajoutez des joueurs fictifs.
4. « Lancer (automatique) » : le jeu mène tout seul. « Lancer (Conteur humain) » : vous relisez chaque information, et vous pouvez retoucher la distribution avant la première nuit en cliquant sur les jetons du grimoire.
5. « Faire tomber la nuit », puis « Clore la journée » après les votes.

6. Pendant le jour, « Discussion libre (5 min) » lance un minuteur visible de tous.
7. Le **bâton du Conteur** (donné en début de partie) : viser un joueur affiche son rôle, son état et ses rappels ; clic droit ouvre sa ligne du grimoire ; accroupi + clic droit le prend à part (vocal seul à seul, accroupi + clic droit dans le vide pour finir). La nuit, un bandeau indique qui est réveillé et ce qu'on attend. Dans les réglages : « Coiffe des morts » (chapeau, crâne ou aucune).
8. Le lutrin au centre de la place ouvre aussi le grimoire. Sur un siège du grimoire, « Rappel » pose un jeton de rappel (« ivre », « a choisi Bot3 »…).
9. Scripts : « Les Cendres de Valcombe » (classique), « Les Brumes de Valcombe » ou « La Table de Valcombe » (nos règles), dans l'éditeur de script (Pupitre › « Éditer le script ») ; « Scénarios… » choisit un scénario de l'Atelier.
10. **Mettre en suspens** : Pupitre › onglet Partie › « Mettre en suspens » (un second clic confirme). La partie est gelée et enregistrée, ses joueurs vont au hub ; « Reprendre la partie en suspens » les rappelle à leur place. Une partie en cours reprend aussi d'elle-même après un redémarrage du serveur.

11. **L'Atelier** (opérateurs) prépare le jeu, en deux versions qui lancent les mêmes opérations :
    - **dans le jeu** : menu J › « Atelier », ou `/vc atelier jeu`. Quatre entrées : **Cartes** (la bibliothèque en vignettes, la fiche de chaque carte, « Nouvelle carte », les ateliers carte ouverts, la corbeille), **Structures** (le catalogue en vignettes, « Nouvelle structure », les gestes de WorldEdit), **Parties** (chaque partie avec sa carte : y aller, lui envoyer une carte, enregistrer la sienne, la suspendre, créer une partie d'essai), **Rôles et scénarios** (choisir un scénario pour une partie, lancer un essai avec des bots, importer un pack `.valcombe`) ;
    - **sur une page web** : `/vc atelier` donne un lien, à ouvrir sur un ordinateur du même réseau (ou depuis le launcher : page « L'Atelier »). C'est là qu'on écrit les **rôles** (camp, statuette, pouvoir parmi 23 modèles, jusqu'à trois effets, réveil, jetons de rappel) et les **scénarios** (rôles, groupes, carte, règles spéciales, figures neutres, répartition des camps, ordre de la nuit, texte d'ouverture ; « Simuler 200 parties », « Lancer une partie d'essai », « Choisir pour la prochaine partie »), et qu'on **partage** un fichier `.valcombe` (rôles, scénarios, cartes, structures, groupes) avec un autre hôte.

    On bâtit dans le jeu, dans les **ateliers** : chaque carte a son **atelier carte** (un monde plat à elle, enregistré tout seul dans la bibliothèque, avec ses versions), et l'**atelier structures** pose chaque structure sur sa parcelle pour la modifier sur place. On y construit avec **WorldEdit**, réservé aux ateliers, pour les opérateurs et les joueurs qu'ils invitent (`/vc atelier inviter <joueur> [atelier|tous]`). Une carte change de partie par « Envoyer à la partie » : le monde de la partie est remis à neuf, plat et vide, puis la carte y est posée (l'ancienne, si elle a été retouchée à la main, est d'abord sauvegardée dans la bibliothèque). Après chaque partie, la carte est remise dans son état d'avant (`/vc reglage remise_en_etat non` pour s'en passer). Le pas à pas est dans le [tutoriel](TUTORIEL.md#11-latelier--cartes-structures-parties-rôles-et-scénarios).

12. **Prochaine soirée** : `/vc soiree vendredi 21 h` l'annonce dans la liste des serveurs de Minecraft et sur l'accueil du launcher, avec le nombre d'inscrits (`/vc soiree effacer` pour la retirer).
13. La salle d'attente montre en 3D les rôles du script choisi et un panneau de la prochaine partie (scénario, inscrits, Conteur). En fin de partie, chaque joueur est révélé à tour de rôle (la veillée). Les joueurs fictifs annoncent un rôle (le mal bluffe), accusent et votent d'eux-mêmes : l'entraînement ressemble davantage à une vraie partie.

14. **Voyageurs** : un joueur arrivé en retard rejoint la partie en cours. Conteur humain : `/vc voyageur <joueur> bien|mal` (ou « Accueillir un voyageur » dans le panneau) ; Conteur automatique : le joueur choisit « Rejoindre en voyageur » dans son menu. Le voyageur s'assoit sur un trône libre, vote et accuse ; un voyageur du mal apprend qui est le Démon. Accuser un voyageur demande son **exil** : tout le monde vote, morts compris, sans dépenser son vote de fantôme. Il peut repartir quand il veut (« Quitter Valcombe »). Les voyageurs ne comptent pas pour la victoire du mal à deux vivants.
15. **Figures neutres** (panneau du Conteur → « Figures neutres… », `/vc figure <id> oui|non`, ou dans un scénario), annoncées à tous au début :
    - **La Sentinelle** : il peut y avoir un Étranger de plus ou de moins ;
    - **Le Doyen** : les deux premières minutes de chaque jour, les joueurs aguerris (3 parties ou plus sur le serveur) se taisent au vocal ;
    - **Le Sablier** : chaque journée dure dix minutes au plus ; la cloche la clôt (après le vote en cours).

Commandes utiles : `/vc discussion <minutes>`, `/vc rappel <joueur> <texte>`, `/vc reglage effets reduits` (petites machines), `/vc reglage spectateurs_grimoire oui`, `/vc carte importer <fichier>`, `/vc partie liste`, `/vc hub`.

Toutes les actions existent aussi en commandes `/vc` (voir `minecraft/README.md` et l'aide-mémoire du [tutoriel](TUTORIEL.md#18-aide-mémoire-des-commandes)).
