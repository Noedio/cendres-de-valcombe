# Atelier carte

Un monde de Valcombe par carte en cours de travail (sorte `atelier-carte`) : plat, paisible, midi fixe. On y bâtit avec WorldEdit, on y pose les repères avec les outils de Valcombe, et la carte s'enregistre dans la bibliothèque, avec des versions pour revenir en arrière. Le code est dans `fr.valcombe.mc.MapWorkshop`.

## Le lien atelier et carte

- La fiche du monde dans le registre (`config/valcombe/mondes.json`) porte l'identifiant de la carte de la bibliothèque (champ `carte`). Il est réservé dès l'ouverture, même pour une carte vierge pas encore enregistrée.
- **Un seul atelier par carte** (`AtelierLinks.atelierOf`) : ouvrir une carte déjà en atelier mène à cet atelier.
- Un atelier créé à la main (`/vc monde creer atelier-carte <nom>`) reçoit une carte neuve à son nom à la première visite.
- « Enregistrer sous » change la carte que porte l'atelier (et son nom) : l'atelier continue sur la copie.

## Ouvrir

| Depuis | Bibliothèque | Carte vierge | Village généré | Fichier importé |
| --- | --- | --- | --- | --- |
| Menu J › Mondes › « Ouvrir une carte… » | onglet Bibliothèque | onglet Carte vierge | onglet Village généré | |
| Commande (opérateurs) | `/vc atelier carte ouvrir <carte>` | `/vc atelier carte nouvelle <nom>` | `/vc atelier carte village <trônes> [<taille> <thème> <oui\|non> <nom>]` | `/vc atelier carte importer <fichier> [nom]` |
| Atelier en jeu | Cartes › fiche de la carte › « Ouvrir dans un atelier » | Cartes › Nouvelle carte › Carte vierge | Cartes › Nouvelle carte › Village généré | Cartes › Nouvelle carte › Importer un fichier |
| Atelier web | « Ouvrir dans un atelier » sur la fiche de chaque carte (route `carte/atelier`) ; « Nouvelle carte » : vierge (`carte/atelier/nouvelle`) ou village généré (`carte/atelier/village`) ; « Y aller dans le jeu » (`carte/atelier/aller`) | | | |

Un fichier importé est un `.schem`, `.litematic` ou `.nbt` déjà déposé dans le dossier d'import du serveur (`config/valcombe/creations/import`, entre guillemets dans la commande s'il contient des espaces) : il est lu et contrôlé avant que le monde ne soit créé, puis posé au centre par petits lots, sans repères ; la carte est à enregistrer. Une pose coupée par un arrêt reprend au démarrage (le nom du fichier est gardé dans l'état de l'atelier).

D'où que l'on soit, un opérateur enregistre ou ferme un atelier désigné : `/vc atelier carte enregistrer <atelier>` et `/vc atelier carte fermer <atelier> [confirmer]` (identifiant de l'atelier ou de sa carte) ; c'est ce que font « Enregistrer » et « Fermer l'atelier » dans Atelier › Cartes › Ateliers ouverts.

La carte de la bibliothèque est posée au centre d'un monde neuf (`MapPlacer.place`) ; le village est bâti par petits lots (`MapPlacer.build`), puis sa salle de convocation et sa salle d'attente. Une barre suit l'avancement ; celui qui a ouvert l'atelier y est conduit à la fin (depuis l'Atelier web : un lien « [Y aller] » dans le chat).

## Dans l'atelier

- **Entrée** : au bord de la place, mode créatif, baguette (WorldEdit, voir `WorldEditGate`) et l'outil « Carte : main », déjà tenu. Un joueur sans le mod reçoit à la place les sept outils « Carte : … ». Ils sont repris en sortant (sauf en mode construction).
- **Vue du ciel** (`screen/SkyScreen`, avec le mod) : elle s'ouvre à l'arrivée. C'est le vrai village, la caméra au-dessus (`CameraMixin`). Glisser un objet le déplace, un clic le choisit et montre ses boutons (Tourner, Changer, Modifier, Retirer). En bas, le trône et les structures à glisser sur le sol ; en haut, le nombre de joueurs, le style, Annuler et Terminé (enregistre). Glisser le sol, molette, bouton droit : bouger la vue. **Retour arrière** ou Ctrl+Z annule, **Maj + Retour arrière** ou Ctrl+Y rétablit, Échap redescend.
- **Au sol** : clic droit avec l'outil « Carte : main » sur un objet, les mêmes boutons sans quitter le sol ; dans le vide, la vue du ciel. `client/MapHand` porte ce qu'on vise et ce qu'on tient pour les deux.
- **Modifier** : le bâtiment passe sur l'Établi ([ETABLI.md](ETABLI.md)), où l'on ajoute, déplace, change et retire ses éléments à la souris. « À pied » descend devant lui pour casser et poser à la main ; clic droit avec la main ramène à l'Établi. À « Terminé », le jeu demande pour qui garder les changements : ce bâtiment, tous ceux de sa sorte dans le village, ou un nouveau modèle du catalogue (opérateurs). « Annuler », de retour dans le ciel, défait toute la retouche d'un coup.
- **Joueurs et style** d'un village généré : le village est rebâti (`/vc main village`, opérateurs). Les retouches à la main n'y sont plus ; l'état d'avant est gardé en version, et « Annuler » le remet, une reconstruction à la fois, tant qu'on n'a rien changé depuis. Sur une carte faite à la main, le nombre de joueurs range les trônes en cercle (`SeatCircle`).
- **Bâtiments** : les structures posées et les maisons d'un village généré se déplacent telles qu'elles sont, retouches à la main comprises ; la maison garde son numéro. Le terrain d'avant revient. Pour un bâtiment dont on n'a pas vu la pose (village généré, carte rouverte), ce terrain est deviné : à chaque hauteur, le bloc le plus courant autour de lui. La liste (`Village.Batiment`) est enregistrée avec la carte.
- **Commandes** : la main envoie `/vc main …` (voir `MapWorkshop.hand`), vérifié par le serveur. Le menu `/vc objet`, `/vc carte trone|maison|centre|retirer|annuler|ordonner|infos` et l'outil « Carte : structure » marchent toujours. `/vc annuler` et `/vc retablir` valent aussi pour les repères de l'atelier (pile « repères » de `SharedUndo`, une pile par atelier).
- **Ce qu'on voit** : une étiquette flottante par repère (tag `vc_ac`), un contour au sol, le bord de la zone de la carte, un panneau au-dessus de la place (compte, verdict, état d'enregistrement) et le compte au-dessus de la barre d'objets (`MapTally`).
- **Invités** : ils bâtissent et posent les repères ; ouvrir, enregistrer, envoyer et fermer sont pour les opérateurs.

## Enregistrer, versions

- **Capture** : `MapPlacer.shoot` prépare la carte (zone bâtie autour de la place, repères, réglages) sans l'écrire ; `MapPlacer.signature` en donne l'empreinte ; `MapPlacer.keep` la range dans la bibliothèque et note que le monde la porte. Rien n'est écrit quand l'empreinte n'a pas changé.
- **Zone cherchée** : l'emprise de la carte plus 48 blocs, et aussi loin que les constructeurs sont allés (au plus 200 blocs du centre).
- **Automatique** : toutes les 5 minutes après un changement vu (blocs posés ou cassés, WorldEdit, repères, structures), à l'arrêt du serveur, à la fermeture, et avant qu'un atelier ne soit supprimé ou remis à neuf autrement (`/vc monde supprimer`, API d'administration : garde `WorldManager.Guard`).
- **Versions** (`MapVersions`) : `config/valcombe/creations/cartes/versions/<carte>/<date>/` (fiche, blocs, aperçu, `version.json`). 10 versions automatiques et 20 versions demandées par carte au plus, comptées à part. « Revenir à la version du … » garde d'abord l'état présent, remet la version dans la bibliothèque et la repose dans l'atelier. Une carte supprimée de la bibliothèque emporte ses versions ; une carte ouverte dans un atelier ne se supprime pas (on ferme d'abord l'atelier, qui l'enregistre).

## Envoyer, fermer

- **Envoyer à la partie** : la carte doit être jouable (5 trônes au moins) ; elle est enregistrée, puis envoyée (`MapSender.sendMap`) au monde de partie choisi (la partie principale ou une partie d'essai). L'atelier reste ouvert.
- **Fermer l'atelier** : enregistrement, puis suppression du monde (`WorldManager.delete`) ; ceux qui s'y trouvent vont au hub.

## Fichiers du monde de l'atelier

| Fichier | Contenu |
| --- | --- |
| `valcombe-atelier.json` | les repères et réglages de la carte en travail (fiche de village) |
| `valcombe-atelier-etat.json` | empreinte du dernier enregistrement, date, portée des constructeurs, pose en cours |
| `valcombe-carte.json` | la carte posée ou capturée en dernier (`MapPlacer`) |

Une pose coupée par un arrêt du serveur reprend au démarrage (champ `pose`).

## Vues pour les écrans

- `ateliersCarte` (opérateurs) : ateliers ouverts, cartes de la bibliothèque (avec l'atelier qui les porte), thèmes et bornes d'un village.
- `atelierCarte` (dans un atelier carte) : nom, carte, compte, verdict, ce qui manque, état, versions, mondes de partie, dernier message.

## Poser suit la règle de casser

`BuildAccess.mayModify` décide pour les deux gestes : la casse (événement de Fabric), la pose (`PlaceGuardMixin` sur `ItemStack.useOn`) et les seaux (`BucketGuardMixin` sur `Player.mayUseItemAt`). Un opérateur en survie au hub ou dans une partie ne pose plus rien, comme il ne cassait rien.
