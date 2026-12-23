# L'Établi

Retoucher un seul bâtiment, élément par élément, à la souris. Le même écran sert une maison d'un village (atelier carte) et une structure du catalogue (atelier structures).

## Ouvrir

- Vue du ciel, ou clic droit au sol avec la main : une maison › « Modifier ».
- Atelier en jeu › Structures › fiche › « Modifier », ou « Modifier » au pupitre d'une parcelle. On est conduit à la parcelle ; si elle est en train d'être posée, l'Établi s'ouvre dès qu'elle est prête.

## Gestes

| Geste | Effet |
| --- | --- |
| Glisser depuis la rangée du bas (ou cliquer, puis cliquer) | ajoute l'élément là où l'aperçu le montre |
| Cliquer un toit, ou « Maison nue » sur une parcelle vide | le pose tout de suite ; l'aperçu paraît au survol |
| Cliquer un élément | « Changer » (les matières en bas), « Tourner » (un meuble), « Retirer » |
| Glisser une porte, une fenêtre, un meuble | le déplace ; le mur se referme derrière lui |
| Glisser à côté, ou bouton droit | tourne autour du bâtiment |
| Molette | rapproche, ou tourne ce qu'on tient |
| « Voir dedans » | soulève le toit, puis descend d'un étage à chaque clic |
| Largeur, Profondeur, Étages | agrandit ou réduit ; murs, toit et meubles suivent |
| Retour arrière ou Ctrl+Z, Maj + Retour arrière ou Ctrl+Y | annuler, rétablir |

Échap referme. Une parcelle garde alors ses changements, sans les enregistrer ; une maison de village pose la question de « Terminé ».

## Comment ça marche

- `mc/etabli/Batisse` lit les blocs d'une zone, retire le terrain nu, et en déduit un plan (`Plan` : murs, étages, départ du toit) et des éléments (porte, fenêtre, toit, mur, poutre, sol, objet). Rien n'est enregistré à côté : ce qu'on bâtit à la main est reconnu pareil.
- `mc/etabli/Piece` sait où va chaque pièce. Le même calcul fait l'aperçu chez le joueur et la pose sur le serveur.
- `mc/etabli/Matieres` : par quoi un bloc peut être remplacé en gardant sa forme (escalier, dalle, muret…).
- `mc/Etabli` : les gestes `/vc etabli …`, vérifiés, avec leur propre pile d'annulation (100 gestes). Un coffre déplacé garde son contenu.
- `client/screen/EtabliScreen` : l'écran. `client/Calque` montre l'aperçu et le toit soulevé en vrais blocs, chez ce joueur seulement ; un bloc que le serveur change dessous attend que l'aperçu s'en aille (`ClientLevelMixin`).

## Limites

- Les murs reconnus forment un rectangle. Une maison en L garde ses portes, ses fenêtres et ses objets, mais la taille et le toit suivent le rectangle trouvé.
- Un puits, un arbre, un étal n'ont pas de murs : seuls leurs objets et leurs matières se retouchent.
- Dans un village, on agrandit d'au plus 9 blocs de chaque côté et 20 en hauteur ; sur une parcelle, jusqu'à sa bordure.
- Il faut le mod sur son jeu.
