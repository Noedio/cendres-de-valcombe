# Launcher Valcombe

Un seul `ValcombeLauncher.exe`, portable : il range tout dans le dossier `ValcombeData` à côté de lui, et fonctionne sans installation.

## Ce qu'il fait

1. **La connexion** se fait dans le navigateur, sur la page de Microsoft, qui revient toute seule au launcher (`MicrosoftAuth`, `BrowserReturn` : retour sur `http://localhost`, avec PKCE). Si Microsoft refuse ce retour, ou au choix du joueur, un code à saisir la remplace. Le compte et la session du jour sont gardés chiffrés sur le PC (DPAPI). L'application Azure est « Valcombe Launcher », validée par Microsoft : voir [CONNEXION-MICROSOFT.md](CONNEXION-MICROSOFT.md).
2. **Le jeu se prépare en arrière-plan** dès l'ouverture : Minecraft, ses ressources, le Java officiel de Mojang et Fabric dans `ValcombeData/jeu`, chaque fichier vérifié par son empreinte. Les fiches de version sont gardées (`jeu/fiches`), ainsi que le dernier manifeste signé : un jeu installé se lance même quand GitHub, Fabric ou Mojang ne répond pas.
3. Il lit la dernière version publiée sur GitHub (Réglages › Le launcher › Avancé), puis installe ou met à jour l'instance : Minecraft, Fabric et les mods. Chaque fichier est vérifié par son empreinte.
4. Il applique les options choisies (distance d'affichage, champ de vision, images par seconde, volume, interface, langue, plein écran) et lance le jeu directement sur le serveur.

5. **Héberger** : il installe et démarre le serveur de Valcombe sur le PC de l'hôte (`ValcombeData/serveur` : Java de Mojang, lanceur du serveur Fabric, mods du serveur), suit son journal, donne les adresses à transmettre, tient la liste des invités et l'arrête proprement. L'hôte accepte lui-même le contrat de Minecraft dans la page.
6. **L'Atelier** : un bouton démarre ce serveur si besoin et ouvre l'Atelier dans le navigateur. Le launcher dépose pour cela un lien secret (`config/valcombe-hote.json`), que le mod lit puis efface au démarrage ; ce lien ne vaut que tant que le serveur tourne.
7. **Serveur** : pilote le serveur de ce PC ou un serveur distant enregistré, par l'API d'administration du mod ([docs/ADMIN-API.md](../docs/ADMIN-API.md)). État (version, durée, TPS, mémoire, joueurs), démarrer, arrêter, redémarrer, joueurs connectés (opérateur, expulser), mondes, console en direct avec envoi de commandes, réglages (liste blanche, opérateurs, message d'accueil, prochaine soirée, joueurs max ; port et mémoire pour ce PC). Un serveur distant en accès direct est enregistré avec son adresse, le port de son API et sa clé, gardée chiffrée (DPAPI). Le code est dans `Services/Admin` : la page ne parle qu'à `IServerConnection`, par accès direct (`DirectConnection`) ou par le tunnel SSH d'un serveur loué (`SshConnection`, fiche avec `Access` à `ssh`), qui sait en plus démarrer le serveur et le mettre à jour (`IManagedServer`).
   - **Onglet Parties** (`MainWindow.Parties.cs`) : le tableau des parties du serveur (état, phase, places, Conteur, joueurs dans son monde, spectateurs), « Suspendre » et « Reprendre », la suppression d'une partie d'essai après confirmation, et « Nouvelle partie d'essai » (`GET/POST /admin/parties`, `/admin/parties/suspendre|reprendre|supprimer`).
   - **Onglet Sauvegardes** (`MainWindow.Backups.cs`) : la liste des archives (date, sorte, taille, mondes ; archive abîmée signalée), « Sauvegarder maintenant » suivi phase par phase, le téléchargement d'une archive (dialogue d'enregistrement, réception au fil de l'eau par `IServerConnection.DownloadAsync`, contrôle du zip et de sa fiche par `BackupArchive`), la restauration avec une confirmation qui dit ce qui sera perdu, gardé et inchangé, son suivi à travers le redémarrage jusqu'au compte rendu (et « Revenir à l'état d'avant »), la restauration prévue (redémarrer ou annuler), l'effacement, et les réglages des sauvegardes automatiques. Serveur de ce PC arrêté : les archives de son dossier `backups/`.
8. **Serveur loué (VPS)** : `Services/Ssh` le pilote par SSH (bibliothèque SSH.NET) : connexion par mot de passe ou clé (gardés chiffrés avec DPAPI), empreinte de la clé du serveur confirmée au premier contact puis exigée, détection du système, installation et mise à jour par `Services/Ssh/install-valcombe.sh` (envoyé par SFTP, idempotent, mêmes mods et même Java que le serveur local), service systemd (démarrer, arrêter, redémarrer, journal), et tunnel vers l'API d'administration (`IAdminTunnel`, que `SshConnection` présente à la page Serveur).
   - **Le parcours d'enregistrement** (page Serveur, « Ajouter un serveur », `MainWindow.Vps.cs`) suit `VpsSetup`, une logique sans interface : adresse et port SSH, compte et secret (mot de passe, ou clé privée choisie dans un dialogue, avec sa phrase de passe), première connexion avec l'empreinte SHA256 montrée et expliquée (une clé changée est refusée net, l'ancienne empreinte ne s'oublie qu'après confirmation), examen du système (sudo refusé : le mot de passe sudo se donne sur place), installation (mémoire, ports, options avancées, contrat de Minecraft à cocher, progression et journal en direct), démarrage jusqu'à ce que l'API réponde, premier opérateur et liste blanche (`POST /admin/reglages`), puis la fiche. Modifier une fiche rouvre le même parcours, secrets gardés s'ils restent vides ; la retirer efface son profil, ses secrets et son empreinte. Tout le réseau est attendu hors du fil de l'interface, « Arrêter » interrompt.
   - Un serveur loué fictif (`DemoVpsConnector`, `DemoManagedConnection`) sert aux captures et à `--verifier-vps`, qui joue le parcours de bout en bout, pannes comprises.

   Marche à suivre : [HEBERGEMENT.md](../HEBERGEMENT.md).

Menu à trois entrées : **Jouer** (accueil, comment jouer, les rôles, mon carnet), **Héberger** (ma soirée, l'Atelier, serveurs) et **Réglages** (le jeu, le launcher). Le grand bouton rouge du bas dit toujours l'étape suivante : se connecter, choisir le serveur, rejoindre (`MainWindow.Play.cs`). Tant qu'il manque quelque chose, l'accueil ne montre que ces étapes.

Invitations (`Services/Invitation.cs`) : l'hôte copie un message qui contient `valcombe://rejoindre/adresse/nom` ; le launcher de son ami le propose dès qu'il est copié, ou par « Autre serveur » (« Choisir le serveur » tant qu'il n'y en a pas), qui accepte aussi une adresse tapée à la main et un nom, ou par le lien lui-même, que Windows confie au launcher (`--inviter`). L'adresse est vérifiée et le joueur donne toujours son accord.

**Réglé d'office** : l'hôte n'a ni port, ni pare-feu, ni box à régler (`MainWindow.Host.cs`, `Services/Upnp.cs` : ports libres, règles du pare-feu après l'accord de Windows, box ouverte par UPnP le temps de la soirée), et accepte d'un clic l'ami refusé à l'entrée. Avant de lancer le jeu, `Services/Microphone.cs` vérifie que Windows laisse Minecraft entendre le micro. La qualité de départ suit la mémoire et la carte graphique (`Services/GraphicsCard.cs`). Côté mod, `PremierDepart` règle le vocal et passe les écrans de première fois avant que Minecraft ne lise ses réglages ; ce que le joueur a choisi n'est jamais changé.

**La partie d'essai** (`MainWindow.Trial.cs`) apprend les règles sans ouvrir Minecraft : une carte de rôle, une nuit, un débat, un vote à l'horloge, la révélation. Elle s'ouvre seule au tout premier lancement, pendant que le jeu s'installe, puis se retrouve sous « Apprendre en jouant ». **Les rôles** (`MainWindow.Roles.cs`) sont lus dans `Assets/roles.json` : mettre ce fichier à jour quand un rôle change dans TUTORIEL.md.

Les images (la place du village au coin du feu, de nuit et de jour, et les personnages des 30 rôles) sont des rendus 3D originaux, sans texture de Mojang : voir `tools/scene/LISEZMOI.md`. Les polices Alegreya Sans et Cinzel sont sous licence libre SIL OFL, jointe dans `Fonts/`.

Vérifications sans fenêtre à manipuler : `ValcombeLauncher.exe --capture <dossier>` (une capture par page ; pour la page Serveur, une par onglet, les sauvegardes en cours, téléchargée, à restaurer et restaurée, le serveur loué en ligne, arrêté et qui démarre, et chaque étape du parcours de serveur loué, pannes comprises, avec des serveurs fictifs), `--verifier-serveur <rapport.txt>` (installe le serveur local sans le démarrer) et `--verifier-admin <rapport.txt>` (essaie le client de l'API d'administration contre un serveur HTTP fictif, sur un port libre de ce PC, sauvegardes comprises : liste, réglages, sauvegarde suivie, téléchargement contrôlé, restauration). Pour le serveur loué : `--verifier-vps <rapport.txt> [--sans-telechargement]` joue le parcours d'enregistrement contre un serveur loué fictif, puis l'installation, la mise à jour et le pilotage du service à blanc avec le vrai script (bash de Git pour Windows, dans un dossier temporaire), et `--essai-vps <rapport.txt> --hote ...` essaie un vrai VPS (voir HEBERGEMENT.md).

## Premier lancement

L'exe n'est pas signé : Windows SmartScreen affiche « Windows a protégé votre ordinateur ». Cliquez sur « Informations complémentaires », puis « Exécuter quand même » (voir INSTALLATION.md).

## Compiler

Il faut le SDK .NET 9.

```bash
dotnet publish -c Release -o publish
```

L'exe est dans `publish/ValcombeLauncher.exe` (environ 60 Mo, .NET inclus).

Pour vérifier l'interface sans rien télécharger, `ValcombeLauncher.exe --capture <dossier>` enregistre une capture de chaque page, puis se ferme.

## Publier une version

Une seule commande, depuis la racine du dépôt :

```bash
python tools/publier.py X.Y.Z            # fabrique, vérifie, puis demande « oui » avant de publier
python tools/publier.py X.Y.Z --essai    # fabrique et vérifie seulement, rien ne part
python tools/publier.py X.Y.Z --tests    # lance aussi les tests du mod
```

Il faut d'abord écrire les notes `NOTES-X.Y.Z.md` à la racine (titre « # Valcombe X.Y.Z : ... », puis un paragraphe). Le script pose les numéros (`version` du mod, `<Version>` du launcher seulement si `launcher/` a changé depuis la version précédente), ajoute la nouvelle en tête de `minecraft/news.json`, compile le launcher et le mod, fabrique le modpack, **signe** le manifeste, puis commite, étiquette, pousse et crée la version GitHub avec tous ses fichiers. L'adresse du serveur officiel annoncée aux joueurs est `server_address` dans `minecraft/gradle.properties`.

### La clé de signature

Le launcher n'accepte une mise à jour que si son manifeste est signé par votre clé privée. Elle se crée une seule fois :

```bash
dotnet run --project tools/signer -- cle
```

Elle est rangée dans `%USERPROFILE%\.valcombe\cle-privee.pem` (ou là où pointe la variable `VALCOMBE_CLE_PUBLICATION`), jamais dans le dépôt. **Gardez-en une copie** hors de ce PC (clé USB, coffre de mots de passe) : sans elle, plus aucune mise à jour ne peut être publiée pour les launchers déjà installés. La clé publique correspondante est dans `Services/UpdateSignature.cs`.

### Liens permanents

- Modpack : https://github.com/Noedio/cendres-de-valcombe/releases/latest/download/Valcombe.mrpack
- Launcher : https://github.com/Noedio/cendres-de-valcombe/releases/latest/download/ValcombeLauncher.exe

Les launchers de vos amis voient la nouvelle version au démarrage : ils se mettent à jour eux-mêmes si le launcher annoncé est plus récent, et mettent le jeu à jour aussitôt.

## Connexion intégrée

Voir [CONNEXION-MICROSOFT.md](CONNEXION-MICROSOFT.md).
