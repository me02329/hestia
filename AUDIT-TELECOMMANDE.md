# Télécommande et volet de réglages TCL

Audit du 14 décembre 2026 sur `2224632` (1.11-safe). Les numéros de ligne désignent le code avant réorganisation. Aucun accès à la TV. Les constats sur les événements réels viennent des essais antérieurs de [TRIAL.md](TRIAL.md#L79).

## Correctifs locaux après l’audit

Les constats ci-dessous décrivent la version initiale. La copie de travail intègre désormais les changements suivants.

- Les quatre écrans partagent le filtre de direction. Le premier pas est immédiat, le maintien utilise le seuil Android, puis les pas sont espacés d’au moins 90 ms. Deux pressions séparées par un relâchement restent possibles.
- Dans les grilles, Bas sur la dernière rangée conserve la colonne. Dans les réglages, Retour annule la validation en cours. Les panneaux, les actualités, les réglages et l’aperçu vérifient la touche, le périphérique et l’heure de début du geste avant d’agir au relâchement.
- La carte Play Store de la rangée TV possède sa propre identité pour éviter un saut vers les favoris après actualisation.
- Les raccourcis TV et Réglages vérifient le geste. Le panneau annule OK lors de la disparition du lecteur. En rejouant la simulation après correction, les deux raccourcis parasites et le lancement TV ont disparu. Le lecteur revenu sélectionne Lecture (1).
- Les réglages natifs ouverts depuis le panneau conservent la ligne à restaurer et masquent le panneau pendant la pause. La rubrique générale sert de repli. La gestion spécifique du paquet TCL et le comportement de la pile des fenêtres restent à valider sur appareil.
- Les lancements sont comptés après acceptation de la demande par Android. Le lecteur supprime son rappel de progression à la pause.
- Les activités Hestia suivent les sessions locales en temps réel et vérifient toutes les cinq secondes si Android signale de la musique active. Les sessions nécessitent l’accès aux notifications déjà utilisé par le lecteur. À la pause de l’activité, Hestia libère le maintien de l’écran. Aucun changement des minuteries système.

Essai TV à prévoir avec Spotify en lecture puis en pause au-delà du délai habituel, passage par Accueil et le panneau, arrêt du morceau, mise en veille manuelle et essai sans accès aux notifications. Vérifier également la veille programmée propre à TCL. La compilation de contrôle utilise la configuration d’exemple, sans signature ni déploiement.

## P1 · Un appui bref déplace parfois le focus de deux cases

Les quatre écrans déplacent le focus à chaque `ACTION_DOWN`, répétitions comprises. Voir `HomeView:653`, `PanelActivity:263`, `NewsActivity:216` et `SettingsActivity:447`. Quand la vue consomme la touche, l'activité s'arrête là. Le service d'accessibilité laisse passer les flèches. Je n'ai trouvé aucun deuxième appel systématique au déplacement pour un seul événement sur ces chemins.

Simulation Java du panneau, trois lignes, départ à l'indice 0, flèche Bas. Les nombres entre parenthèses indiquent le compteur de répétitions.

| Événements fournis | Indice final | Interprétation |
|---|---:|---|
| DOWN(0), DOWN(1), UP | 2 | La première répétition déplace déjà le focus |
| DOWN(0), DOWN(0), UP | 2 | Un second enfoncement sans relâchement est aussi accepté |

Cela reproduit le résultat sous deux hypothèses. Aucune mesure ne permet encore de choisir entre elles, deux cycles complets, ou un changement de sélection après une seule commande. Si le défaut survient aussi dans les menus natifs, comparer d'abord les événements hors Hestia.

### Correction proposée

1. Centraliser les flèches dans un gestionnaire commun aux quatre vues. Déplacer immédiatement au premier enfoncement. Identifier le geste par périphérique, code et `downTime`. Ignorer un doublon du même geste et les répétitions sans geste initial dans cette fenêtre.
2. Autoriser le défilement continu après le seuil de maintien du système, puis régler sa cadence sur la TV. Utiliser les horodatages des événements. Éviter de rejouer en rafale un retard de rendu. Terminer le geste au relâchement, à l'annulation ou à la perte de focus.
3. Préserver deux cycles complets rapides et les changements de direction. Un délai bloquant arbitraire après chaque touche avalerait des doubles appuis volontaires. Si la télécommande produit deux cycles complets, ce premier correctif ne suffit pas. Comparer les sources et les temps avant de choisir un filtre spécifique.

### Mesure qui départage les causes

Prévoir un journal local temporaire désactivé par défaut, limité aux commandes de navigation Hestia. Une ligne par événement avec écran, action, code, périphérique, source, scanCode, downTime, eventTime, repeatCount, flags, sélection stable avant/après, ainsi que les changements de liste et de focus. Ne pas enregistrer les saisies des autres applications.

Avec la télécommande physique, faire 20 pressions isolées au milieu d'une liste, puis 10 doubles pressions volontaires, un maintien, une inversion rapide et Droite puis Bas pendant le défilement. Comparer accueil, panneau, réglages Hestia et volet natif. Attendre un déplacement par pression isolée, deux par double pression et aucun mouvement résiduel après relâchement. Les essais historiques indiquent que les touches injectées par `input` ne traversent pas le filtre d'accessibilité sur cette TCL.

Si une seule commande est acceptée, vérifier la position logique et le rendu séparément. `HomeView.move:739` choisit la carte de la rangée suivante avec `scroll.value`, qui varie pendant l'animation. La même succession Droite puis Bas peut aboutir à deux colonnes différentes selon le moment. Comparer avec `scroll.target` sur les deux rangées. Cela n'explique pas à lui seul un double pas horizontal.

## P1 · Une touche peut lancer une autre action

| Geste ou transition | Comportement établi | Correction |
|---|---|---|
| Maintenir OK sur Lecture, puis perdre la session avant de relâcher | `QuickPanelActivity.onSessionDestroyed` reconstruit la liste. `PanelActivity.setEntries` ramène le focus de −1 à 0. Le relâchement exécute la première ligne, TV en direct dans la simulation. | Mémoriser l'identité de la commande et de la session à l'enfoncement. Annuler si la cible disparaît ou change. |
| Relâcher Réglages sans enfoncement local ou annuler TV sur l'accueil | Les deux simulations déclenchent un raccourci. `HomeView:687–698` accepte tout événement autre que DOWN. Dans `PanelActivity:293`, un relâchement isolé suffit à fermer. | Exiger un UP associé et non annulé. Réinitialiser aussi OK et Retour à la perte de focus. |
| Changer de fenêtre entre enfoncement et relâchement de Réglages | `RemoteKeysService:15–31` décide à chaque événement selon le dernier paquet observé. Il peut consommer une moitié et laisser passer l'autre. Le XML indique un délai de notification de 1 000 ms. | Décider qui reçoit le geste au premier DOWN et conserver ce routage jusqu'au UP. Annuler l'action si le contexte a changé. Tester le démarrage du service sans paquet connu. |
| Maintenir OK sur HDMI, une actualité ou un raccourci | `HomeView:677` marque le geste comme traité avant que `menu()` vérifie la présence d'une application. Le relâchement ne fait alors rien. | Consommer le maintien uniquement si un menu a réellement été ouvert. |

Le panneau perd aussi le bouton Lecture par défaut après disparition puis retour du lecteur dans la même instance. Sans lecteur, `setEntries` rabat `headerFocus` à 0. Au retour, OK appelle Précédent (indice 0 confirmé en simulation). Rétablir l'indice 1 quand une nouvelle session prend le focus.

## P1 · Intégration du volet natif

Parcours recommandé pour régler l'image pendant une vidéo ou sur HDMI. Ouvrir le panneau Hestia, choisir Image, laisser le volet natif seul visible. À la sortie du volet, retrouver Image sélectionné. Bas puis OK ouvre Son. Un autre Retour depuis Hestia rend le contenu. Pour un raccourci configuré directement sur les réglages TV, revenir directement au contenu sans ajouter de panneau intermédiaire.

Aujourd'hui, `QuickPanelActivity:275–292` utilise le même chemin pour les sources et les réglages. `PanelActivity.launch:99` ajoute NEW_TASK puis le panneau se termine dès que le lancement réussit. Hestia ne garde donc aucune instance de ce panneau pour restaurer la ligne. Le volet natif peut aussi recevoir Réglages alors que le service considère toute application externe comme éligible au raccourci Hestia.

1. Séparer les destinations. Conserver la fermeture pour TV, HDMI et lancement d'app. Pour les réglages, masquer le panneau et son voile pendant l'ouverture native, conserver l'identifiant de la ligne et le restaurer à la reprise, même après recréation ou changement du lecteur. En cas d'échec, réafficher immédiatement le panneau. Ne pas rouvrir le panneau en réponse à Home ou à un changement d'app.
2. Regrouper les ouvertures de réglages dispersées dans `QuickPanelActivity`, `HomeApps:310`, `RemoteKeys:86` et `HomeMode:43`. Conserver une sortie de secours simple. Les actions actuelles visent Affichage, Son, Wi-Fi, Bluetooth et Paramètres. Wi-Fi et Bluetooth ne garantissent pas les rubriques complètes Réseau et Accessoires. Prévoir un repli vers les paramètres généraux si une rubrique manque.
3. Identifier sur la TCL les activités réellement ouvertes et le paquet du volet. Laisser au volet natif la touche Réglages pendant son utilisation. Ne pas supposer un nom de composant constructeur. Vérifier si l'action Affichage ouvre réellement les réglages d'image de la source active. Le code seul ne garantit ni le format latéral ni la continuité vidéo.
4. Tester depuis accueil, HDMI, TV en direct et une application vidéo. Contrôler le son, la visibilité de l'image, l'absence de double voile, Retour, Réglages deux fois et Home long. `QuickPanelActivity.onNewIntent` ferme aujourd'hui toute instance réutilisée sans examiner l'intention. Distinguer une fermeture volontaire d'une nouvelle demande lorsque le panneau est masqué.

## P2 · Réactivité et cohérence

- `RemoteKeysActivity.entries` appelle trois fois `RemoteKeys.label`, qui reconstruit les choix, les entrées et les tuiles des applications sur le fil d'interface. Construire un seul catalogue en arrière-plan et ne charger que les libellés nécessaires. Mesurer le délai avant le premier déplacement. Un ralentissement peut grouper visuellement les mouvements sans créer de touche supplémentaire.
- `HomeApps.open:296` et `RemoteKeys.run` enregistrent certains lancements avant le succès de `startActivity`. Déplacer l'enregistrement après le lancement pour éviter de modifier le tri des applications à la suite d'un échec.

## Portée des vérifications

Simulation temporaire JDK 17 avec les corps de `HomeView.onKey`, `PanelView.onKey` et `PanelView.setEntries` extraits du dépôt. Événements, sessions et actions simulés. Aucune pile de fenêtres Android réelle. Sous Ubuntu WSL, 38 tests sur 40 passent et deux exigent un JDK absent de cette distribution. Les deux programmes Java correspondants, NetTest et FeedTextTest, passent séparément sous Windows avec JDK 17 et UTF-8. Aucun APK compilé ou déployé. Ce complément décrit les corrections proposées.
