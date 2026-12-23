# Connexion Microsoft du launcher

Le launcher connecte lui-même les comptes Microsoft avec l'application Azure « Valcombe Launcher », validée par Microsoft pour les services Minecraft. Son identifiant public est `LauncherConfig.DefaultClientId`.

## Ce que doit dire la fiche Azure

Sur https://portal.azure.com, **Microsoft Entra ID → Inscriptions d'applications → Valcombe Launcher → Authentification** :

- plateforme **Applications mobiles et de bureau**, avec l'URI de redirection `http://localhost` : c'est elle qui permet au navigateur de revenir tout seul au launcher. Le port n'a pas à être précisé ;
- **Autoriser les flux clients publics** : oui (connexion par code, en secours).

Sans `http://localhost`, rien ne casse : le launcher s'en aperçoit avant d'ouvrir le navigateur et affiche un code à saisir. `launcher.log` le note.

## Ce qui est gardé

`ValcombeData/compte.bin` (jeton de renouvellement) et `ValcombeData/session.bin` (session de jeu du jour), chiffrés avec la protection Windows (DPAPI) : illisibles sur un autre PC ou avec un autre compte Windows. Le mot de passe ne passe jamais par le launcher.
