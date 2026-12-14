# Télécommande et volet de réglages TCL

Audit du 14 décembre 2026 sur `2224632` (1.11-safe). Les numéros de ligne désignent le code avant réorganisation. Aucun accès à la TV. Les constats sur les événements réels viennent des essais antérieurs de [TRIAL.md](TRIAL.md#L79).

## Report sur `main` (14 décembre 2026, branche `fix/telecommande`)

Codex a mené cet audit et ses correctifs sur une copie restée en 1.11-safe, sans les versions
1.12 à 1.14 de `main` (architecture en couches, langues, ville, veille, minuterie, écran
d'état). Son travail est conservé tel quel sur la branche `codex/telecommande`. Les correctifs
ont été reportés dans l'architecture de `main` :

Quand `main` et Codex avaient corrigé le même défaut, la version de Codex a été retenue
(décision du propriétaire).

| Constat | Sur `main` |
|---|---|
| Un appui bref déplace le focus de deux cases (P1) | **Reporté** : `core/DirectionPress` filtre les flèches de tous les écrans dans `ui/HestiaActivity` (un pas par appui, répétition seulement après le seuil de maintien d'Android, 90 ms entre deux pas). Test `DirectionPressTest`. |
| Bas sur la dernière rangée d'une grille saute au dernier élément | **Reporté** : `core/Grid.down` dans la grille des réglages. Test `GridTest`. |
| La TV s'endort pendant la musique | **Version de Codex** : `core/PlaybackPolicy` et `core/PlaybackMonitor` suivent les sessions en direct ; l'audio sans session (ou sans accès aux notifications) est vérifié toutes les 5 s. Écran allumé seulement au premier plan, libéré à la pause. Test `PlaybackPolicyTest`. |
| Une touche lance une autre action (OK, TV, Réglages relâchés sans leur appui) | **Version de Codex** : un relâchement n'appartient qu'à son appui (touche, télécommande, instant d'appui), dans `ui/Press` et `remote/KeyRouter`. |
| Volet natif : panneau fermé à l'ouverture d'un réglage | **Version de Codex** : le panneau rapide reste dessous, masqué (pas de second voile), revient sur la rubrique quittée avec Retour, même après recréation ; repli vers les paramètres généraux si la rubrique manque ; un appui long sur Accueil ne le ferme que s'il était visible. |
| Reprise après échec du chargement (B6) | **Version de Codex** : 1, 2, 4, 8 puis 15 min (au lieu de 30 min au plus). |
| Lancement compté avant d'être accepté par Android (P2) | **Reporté** : `apps/Launcher` compte après `startActivity` réussi. |
| La carte Play Store de la rangée TV partage l'identité de l'application | **Reporté** : clé propre (`tv:com.android.vending`). |
| L'aperçu de l'économiseur se ferme sur un relâchement dont l'appui a eu lieu avant | **Reporté** : il ne se ferme que sur une touche enfoncée pendant l'aperçu. |
| Minuteur de progression du lecteur empilé ; navigateur factice (B7) | Même correctif des deux côtés, déjà sur `main`. |
| Panneau : un OK en cours commande le nouveau lecteur (B5) | **Reporté** : un changement d'appli, de morceau ou de lecture annule l'OK en cours. |
| Favoris indisponibles qui prennent une place (B2) | **Reporté** : seuls les favoris encore ouvrables comptent ; la liste enregistrée ne change qu'à la prochaine modification. |
| Photos en cache tronquées ou démesurées (B3) | **Reporté** : taille et dimensions vérifiées en cache et après téléchargement. |
| Résultats périmés des rangées et de la grille (A1, A2) | **Reporté** : un chargement plus ancien qui finit après un plus récent est ignoré (accueil, grille des réglages). |
| Cache des cartes sans limite (A2) | **Reporté** : 4 à 16 Mio selon la mémoire, vidé quand Android manque de mémoire. |
| Écrans Canvas muets pour un lecteur d'écran (A3) | **Reporté** : la sélection est décrite sur l'accueil, les panneaux, les réglages et les actualités. Les cartes n'ont pas encore chacune un nœud d'accessibilité. |
| Menu des touches qui reconstruit le catalogue avec les images (P2) | Déjà sur `main` : une seule liste, sans les images. |

Vérifié : tests Python et JVM (dont `DirectionPressTest` et `GridTest`), compilation Android 34
de toute l'application. **Pas encore essayé sur la TV.**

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
