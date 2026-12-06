# Valcombe 0.15.0 : des filets de sécurité et des mises à jour signées

Rien ne change dans la façon de jouer : cette version rend le serveur, l'Atelier et le launcher plus solides, et les mises à jour plus sûres. Le serveur et les joueurs passent à la 0.15.0 ensemble ; le launcher se met à jour tout seul.

## Les parties

- **Sauvegarde abîmée** : une partie dont la fiche ne se relit plus reprend depuis la copie précédente (`.bak`). S'il n'y en a pas, la fiche est mise de côté (`.illisible`) et l'hôte est prévenu à sa connexion, au lieu d'une partie qui repart de zéro sans un mot.
- Une fiche écrite par une version plus récente de Valcombe est refusée sans être touchée.
- **Fiche d'un siège** (Conteur) : Tuer, Ressusciter et Empoisonner demandent un second clic (« Confirmer ? »).
- **Incident pendant une partie** : une erreur dans un décor ou un effet n'empêche plus les votes, les aubes et les minuteurs d'arriver. Le Conteur est prévenu (une fois, puis au plus toutes les cinq minutes) et le journal du serveur garde le détail.
- **Mode automatique** : si la nuit ne peut pas tomber d'elle-même, le village sait pourquoi et qu'un meneur peut la lancer avec `/vc nuit`.

## L'Atelier

- Cartes, structures, versions, corbeille et paquets s'enregistrent d'un coup : une coupure en plein enregistrement laisse l'ancien fichier entier.
- **Paquet abîmé** : l'import prend ce qui est lisible et dit ce qu'il a laissé.
- **Nom déjà pris** : une carte ou une structure importée sous l'identifiant d'une autre arrive à côté (« village-2 ») au lieu de la remplacer.

## Le serveur

- **WorldEdit** : un invité ne peut plus changer plus de 200 000 blocs d'un coup (les opérateurs gardent leur liberté, et une limite choisie par l'hôte dans `worldedit.properties` est respectée).
- Une requête de l'Atelier web, de la tablette ou de l'API d'administration abandonnée parce que le serveur était occupé n'est plus jouée plus tard en double.
- La tablette distingue « serveur occupé », « action refusée » et « erreur », et l'erreur est journalisée.

## Le launcher (0.15.0)

- **Mises à jour signées** : le launcher n'installe une version que si elle est signée par l'auteur de Valcombe. Une version modifiée par quelqu'un d'autre est refusée, et rien n'est installé.
- **Moins de « limite GitHub atteinte »** : la dernière version se lit par les liens directs de GitHub, qui ne comptent pas dans la limite de 60 demandes par heure, même pour une soirée entière derrière la même box.
- **Serveur de ce PC à jour d'un clic** : quand une nouvelle version paraît, la page Serveur propose « Mettre à jour et redémarrer ». La partie en cours est enregistrée et reprend après.

- **Mise à jour ratée** : l'ancien launcher reprend sa place et le dit ; une version publiée qui ne s'installe pas n'est pas retéléchargée en boucle.
- **Réglages** : enregistrés d'un coup, avec une copie de secours ; un fichier abîmé est mis de côté et la copie reprend le relais.
- **Journal** : `launcher.log`, à côté des réglages, est joint au rapport de plantage. Une erreur imprévue s'affiche au lieu de fermer le launcher.

## Pour l'hôte qui publie

- **Une seule commande** : `python tools/publier.py 0.15.0` pose les numéros, écrit la nouvelle de l'accueil, fabrique le launcher, le mod et le modpack, signe le tout, puis publie la version GitHub après un « oui ». `--essai` prépare tout sans rien publier.
- **Liens permanents** : `releases/latest/download/Valcombe.mrpack` et `releases/latest/download/ValcombeLauncher.exe` donnent toujours la dernière version (voir INSTALLATION.md).
- L'adresse du serveur officiel, annoncée aux joueurs, se règle une fois pour toutes dans `minecraft/gradle.properties` (`server_address`).
- `make_modpack.py` refuse une version si l'exe du launcher publié n'a pas le numéro du csproj : relancer la publication du launcher d'abord.
