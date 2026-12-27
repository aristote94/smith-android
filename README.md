# SMITH Android

Pack d'icônes Android au style industriel sobre, accompagné d'un widget d'accueil.
La branche V2 ajoute un launcher autonome, sans réseau ni root. Les préférences sont locales ;
l'accès aux sessions médias et celui aux données d'utilisation sont facultatifs et nécessitent
le consentement Android.

| | |
|---|---|
| Langage | Kotlin 2.0.21 |
| Interface | Jetpack Compose (Material 3) |
| Widget | Jetpack Glance |
| Android | minSdk 26 · targetSdk 35 |
| Build | Gradle 8.11.1 (wrapper) · AGP 8.7.3 · JDK 17 |

## SMITH Launcher V2 — chantier de développement

**État : navigation par gestes implémentée et testée sur téléphone virtuel. La CI #21 correspond à une ancienne interface. Essais sur téléphone physique et intégration Home Assistant réelle restent à faire.** La branche de travail est
`feature/smith-launcher-gestures`, dérivée de `feature/smith-launcher-v2` ;
la vue batterie est sur `feature/smith-launcher-battery`, dérivée de la précédente. La branche `main` reste le pack d'icônes et widget V1 ;
la V2 déclare le rôle HOME sans supprimer le point d'entrée historique.

### Objectif produit

Transformer SMITH en launcher Android autonome, open source, sans root ni dépendance à
Nova/KWGT/KLWP. Direction artistique originale : noir AMOLED ou graphite, typographie
monochrome, contraste lisible, composition épurée, textures minérales optionnelles,
menu latéral animé et identité industrielle SMITH. Les références Dark Rock décrivent
l'ambiance et les interactions souhaitées, pas une interface à reproduire à l'identique.
Créer des assets originaux ou sous licence compatible, documenter leur provenance.

### Backlog ordonné et critères d'acceptation

| ID | État | Périmètre | Critères d'acceptation |
|---|---|---|---|
| V2-00 | Validé (audit + première CI) | Audit du code et baseline | Inventaire des écrans, manifest, CI, tests, build V1 ; consigner les résultats et les obstacles réels. |
| V2-01 | Implémenté, CI verte ; appareil à tester | Rôle HOME | Activité d'accueil avec MAIN/HOME/DEFAULT, sélection via le mécanisme Android, retour Home fonctionnel ; préserver le pack d'icônes et son activité. |
| V2-02 | Implémenté, CI verte ; appareil à tester | Catalogue d'applications | Détecter les activités lançables via les API Android et la visibilité minimale nécessaire ; recherche, ouverture, rafraîchissement installation/désinstallation ; gérer les cas vides et erreurs. |
| V2-03 | Implémenté, CI verte ; appareil à tester | Design dark original | Accueil Compose noir/graphite, heure et date dynamiques, état batterie, typographie lisible ; thème, fond et contraste configurables. Ne pas copier le placement exact des références. |
| V2-04 | Implémenté, CI verte ; appareil à tester | Menu latéral | Raccourcis favoris configurable, tiroir ouvrable par geste et bouton accessible, animations réversibles, fermeture par Back, pas de conflit majeur avec gestes système ; état sauvegardé. |
| V2-05 | Implémenté, CI verte ; appareil à tester | Média | Afficher la session média active et commandes usuelles lorsque l'accès Android est autorisé ; état vide, permission refusée et application absente gérés ; consentement explicite. |
| V2-06 | Implémenté, CI verte ; appareil à tester | Personnalisation | Choix du fond, placement des éléments selon options, icônes SMITH, favoris et préférences persistantes ; aucune collecte ni réseau requis pour le launcher. |
| V2-07 | À faire | Home Assistant (optionnel) | Conserver HomeRepository, mode démo clairement identifié ; intégration réelle séparée, URL configurable, secrets hors dépôt et stockés de façon sûre, états offline et erreurs. Aucune connexion par défaut. |
| V2-08 | En cours (APK contrôlé, essais physiques à faire) | Qualité et distribution | Tests JVM/UI ciblés, lint et build debug, revue de permissions, profilage sur téléphone, APK via CI ; documenter les limites et la procédure de retour au launcher précédent. |
| V2-09 | Implémenté/non validé ; téléphone à tester | Batterie et temps d'écran | État de la batterie, applications les plus présentes à l'écran sur 24 h si l'accès est accordé, liens vers les réglages Android ; refus géré, aucune donnée conservée, aucune consommation par application annoncée. |

### Gestes

Une seule surface : l'accueil, la liste et la recherche se succèdent sous le pouce. Chaque
geste a un équivalent sans geste (bouton, menu ou action TalkBack).

| Geste | Effet | Sans geste |
|---|---|---|
| Glisser sur l'alphabet (moitié basse de l'écran) | L'index se creuse en vague, la liste suit la lettre ; ★ ramène à l'accueil | Actions TalkBack par lettre |
| Tirer l'accueil vers le haut, ou glisser une zone vide vers la gauche | Toutes les applications | Bouton de la barre basse |
| Tirer l'accueil vers le bas | Recherche, clavier ouvert ; Entrée ouvre l'application visée, sinon cherche sur Google | Barre Google en bas |
| Tirer la liste ou la recherche vers le bas | Retour à l'accueil | Bouton Fermer, Retour, Home |
| Glisser un favori vers la droite, ou le maintenir | Vue rapide : nom, raccourcis, options | Action TalkBack |
| Glisser une application de la liste vers la droite, ou la maintenir | Options : raccourcis, favori, infos | Action TalkBack |
| Glisser une application vers la gauche dans la liste | Ajoute ou retire le favori | Menu d'options |
| Maintenir un favori puis le déplacer | Change l'ordre | Actions TalkBack Monter/Descendre |
| Glisser l'afficheur de lecture | Piste précédente ou suivante | Bouton Suivant, action TalkBack Précédent |
| Maintenir une zone vide | Personnaliser | Bouton en haut de l'accueil |
| Toucher la batterie | Batterie et temps d'écran | Personnaliser → Batterie |

Les raccourcis d'applications ne sont fournis par Android qu'au launcher par défaut. Double
appui pour verrouiller et volet de notifications sont exclus : ils exigeraient un service
d'accessibilité ou une API non publique. Aucun geste ne demande de permission ni de dépendance.

### Contraintes techniques

- Garder Kotlin/Compose/Glance et les versions Gradle actuelles jusqu'à nécessité démontrée.
- Séparer l'activité HOME, l'état UI, les données système et les adaptateurs Android ;
  réutiliser le thème et le catalogue d'icônes sans casser les contrats V1.
- Préférer les API publiques et permissions minimales : pas de root, service d'accessibilité
  ou overlay système requis pour le menu interne au launcher. Les permissions média sont
  opt-in ; les fonctions essentielles restent utilisables si elles sont refusées.
- Prévoir Android 8+ selon minSdk existant ; protéger les appels récents par version.
  Tester notamment la navigation gestuelle et les insets Android modernes.
- Animations fluides avec cadence adaptée au matériel (120 Hz si disponible), sans
  promesse de performance non mesurée ; respecter la réduction d'animations.
- Préserver les générateurs d'icônes, tests existants, widget, workflow et signature de release.
  Ne pas modifier les secrets ni publier de release sans validation.
- Garder les préférences locales. Aucune télémétrie, aucune publicité.

### Reprise par un agent

Lire [AGENTS.md](AGENTS.md), puis les sections existantes de ce README. Prendre le premier
item non traité dont les dépendances sont prêtes ; limiter chaque commit à un périmètre,
actualiser le statut du tableau et indiquer les tests réellement lancés, les résultats
et les limites restantes. Ne pas déclarer une fonctionnalité validée uniquement parce
que le code compile. Ne pas fusionner dans `main` sans revue.

### Journal de reprise

- 2026-12-26 — cadrage V2 ; branche créée depuis main ; README et instructions agents
  ajoutés. État de compilation V2 et essais sur téléphone non vérifiés.
- 2026-12-26 — audit par GitHub : manifeste V1 sans HOME, activité pack, widget,
  catalogue statique, thème Compose, CI JDK 17 / Gradle / SDK 35. Clone local échoué
  (certificat SSL auto-signé), JDK disponible 21 seulement, SDK Android/adb absents :
  baseline Gradle non exécutée localement. CI existante déclenchée par pull_request.
- 2026-12-26 — V2-01/02 implémentation initiale (commits bd2a8d9 à a270da2) :
  nouvelle activité HOME séparée, recherche et lancement par composant, rafraîchissement
  au retour/événements d'installation, accès aux réglages HOME pour revenir à l'ancien
  launcher, visibilité limitée MAIN/LAUNCHER régénérée, traductions FR/EN et test JVM.
  Le catalogue est limité au profil courant. Tests et APK non encore vérifiés ;
  essais de choix HOME, installation/désinstallation et gestes requis sur téléphone.
- 2026-12-26 — PR brouillon #1 créée ; [CI #4](../../actions/runs/51962992521)
  sur a3262c4 : génération des icônes, assembleDebug, upload de l'APK, lintDebug,
  testDebugUnitTest et assembleDebugAndroidTest réussis. Aucun test instrumenté exécuté
  sur téléphone. V2-01/02 compilés ; vérification fonctionnelle physique toujours nécessaire.
- 2026-12-26 — V2-03/04/06 (caf4b75 à 46a3424) : accueil noir/graphite original,
  horloge et date locales, batterie, menu latéral avec ouverture par bouton ou glissement,
  recherche, favoris ordonnés sauvegardés, choix icônes SMITH/originales, horloge compacte
  ou grande, sélection photo via sélecteur Android et autorisation URI persistante.
  Aucun accès général au stockage. Repli visuel si document inaccessible. Tests JVM des
  favoris ajoutés. Nouvelle CI en attente ; aucun test sur téléphone ni profilage 120 Hz.
- 2026-12-26 — V2-03/08 depuis ae0b269. LauncherPreferences, HomeVisuals,
  SmithLauncherScreen et strings.xml FR/EN ajoutent un contraste renforcé persistant
  pour les photos. LauncherPreferencesTest couvre sa conservation. LauncherDrawerTest
  vérifie la réinitialisation de la recherche au signal HOME et le lancement d’un favori.
  XML FR/EN vérifiés. `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`
  bloqué au téléchargement de Gradle 8.11.1 (`java.net.ConnectException: Connection refused`).
  JDK 21 seul, SDK 35 et adb absents. Tests instrumentés et essais physiques non exécutés.
- 2026-12-26 — V2-05 (edbbd94 à fd2334c) : LauncherMedia, SmithMediaListener,
  MediaReadout, actions HOME, manifeste et traductions FR/EN. Service lié par Android
  après consentement ; aucune lecture des notifications ni conservation des métadonnées,
  commandes seulement si la session annonce les actions supportées. Tests JVM des drapeaux
  de lecture/pause/précédent/suivant ajoutés. Le run #9 précédent a été annulé après le
  commit 50d1dd7 (contraste/tests UI) ; le run du lot complet est à vérifier.
- 2026-12-26 — contrôle statique Python sur f92e714 : XML, clés FR/EN, références
  R.string, manifeste HOME et V1, service média protégé, absence de uses-permission
  et bloc queries généré conformes. CI #16 sur f92e714 : génération réussie mais
  compileDebugKotlin échoue (SmithHomeActivity.clearWallpaper masque la méthode
  ContextWrapper). Tests JVM et compilation instrumentée bloqués en conséquence ;
  lint et upload APK ignorés. Correctif 129dc1b : renommer en clearSelectedWallpaper
  et actualiser la référence de callback. Nouvelle validation CI en attente.
- 2026-12-26 — [CI #18](../../actions/runs/51964483345) sur 9f503ad :
  assembleDebug, artefact APK (smith-debug-apk, 10,8 Mo, ID 17917914138),
  testDebugUnitTest et assembleDebugAndroidTest réussis. Lint échoue sur trois
  ProduceStateDoesNotAssignValue de HomeVisuals.kt (horloge, photo, icônes).
  Correctif 150849c : état explicite remember/mutableStateOf + LaunchedEffect
  avec clés de cycle de vie, aucun contrôle lint désactivé. Revalidation CI en attente.
- 2026-12-26 — **[CI #20](../../actions/runs/51965396491) intégralement réussie**
  sur 2af44d339e807aba614ba58711827a50c780755b : génération, assembleDebug,
  upload APK, lintDebug, testDebugUnitTest et assembleDebugAndroidTest. Artefact
  smith-debug-apk ID 17918796561 (10 799 755 octets, archive SHA-256
  fa31ea07bac6bc43c74ddd867d4e259d734ed13aa3b6589f62c950ff4761919d,
  expiration GitHub 2027-01-09). Les tests instrumentés ont seulement été compilés.
  Cette mise à jour documentaire ne modifie aucun fichier d'application.
- 2026-12-26 — V2-08 sur 6c2bc74, mise à jour de README.md uniquement.
  [CI #21](https://github.com/aristote94/smith-android/actions/runs/51966145537) réussie
  (génération, APK debug, lint, tests JVM, compilation des tests instrumentés).
  [Archive debug](https://github.com/aristote94/smith-android/actions/runs/51966145537/artifacts/17918888697)
  disponible jusqu’au 9 janvier 2027. Empreinte de l’archive vérifiée avec `sha256sum`
  contre celle de GitHub. `unzip -tq` sans erreur et signature v2 vérifiée avec
  Android apksig 8.7.3 (certificat Android Debug). SHA-256 de `app-debug.apk` extrait
  (11 328 481 octets) pour cette exécution uniquement
  `bceca77f75e4f1cdc272a18754e4580ed6c22c9f9dffb8ade70cdf601f6f9444`.
  Aucun appareil ni émulateur disponible pour exécuter les tests instrumentés.
- Revue du manifeste binaire de cet APK avec Python. Les catégories HOME et LAUNCHER
  sont présentes. Le manifeste source ne demande aucune permission, mais le manifeste
  fusionné demande `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`,
  `FOREGROUND_SERVICE` et la permission interne
  `fr.smith.android.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
  `ACCESS_NETWORK_STATE` permet de connaître l’état de la connexion. L’APK ne demande
  ni `INTERNET` ni accès général au stockage.
- 2026-12-26 — V2-04/08 depuis 9ce8cee. SmithLauncherScreen affiche tous les
  favoris en colonne dans l’ordre choisi. Depuis l’accueil, toucher ou parcourir
  l’index de droite ouvre directement la section choisie. Le bouton Applications
  et le glissement vers la gauche conservent l’accès à la recherche.
  AppIndex expose les lettres disponibles à TalkBack. Ressources FR/EN vérifiées,
  LauncherCatalogTest et LauncherDrawerTest complétés. CI à vérifier sur la PR nº 1.
  Sur téléphone, tester le glissement continu, les gestes système, les petites hauteurs
  et le lancement du septième favori. L’APK nº 21 ne contient pas cette modification.
- 2026-12-26 — [CI sur 22f3040](https://github.com/aristote94/smith-android/actions/runs/51969248455). APK debug, tests JVM et compilation des tests instrumentés réussis. Lint a détecté le libellé launcher_favourites inutilisé. Suppression dans strings.xml FR et EN. Essais sur téléphone toujours à faire.
- 2026-12-26 — V2-02/04/05/06 depuis 63d2242, branche `feature/smith-launcher-gestures`,
  commit « Rebuild launcher around thumb gestures ». Le tiroir est remplacé par une surface unique pilotée par
  gestes (voir « Gestes »). SmithLauncherScreen est découpé en HomePane, AppsPane, AppRows,
  LauncherBar, LauncherSheets et LauncherGestures ; AppIndex devient une vague ; AppShortcuts
  lit les raccourcis Android ; recherche classée et insensible aux accents ; index à gauche
  ou à droite et retour tactile réglables. `tools/vm.sh` ajoute un téléphone virtuel.
  assembleDebug, lintDebug et testDebugUnitTest (47 tests) réussis en local. Sur émulateur
  Pixel 6 / Android 14 : 17 tests instrumentés réussis, en anglais puis en français ;
  paysage, police à 160 % et index à gauche contrôlés par captures. Non vérifiés :
  téléphone physique, ressenti du retour tactile, fluidité, TalkBack réel, session média
  réelle, photo de fond, APK release (R8). CI non exécutée sur ce lot.
- 2026-12-26 — fluidité, après b04ea9d. Parcourir l'alphabet ne recompose plus l'écran ni
  les lignes, les pictogrammes de glissement ne sont composés que pendant le geste et les
  icônes sont préchargées. Type de build `preview` (R8, signature debug, non distribuable).
  Émulateur, images en retard avant (debug) → après (preview), deux passages chacun :
  défilement 12–15 % → 6–7 %, alphabet 9–12 % → 2–3 %. Un à-coup subsiste à l'ouverture de la
  liste. Lint, 47 tests JVM et 17 tests instrumentés (debug) réussis. Installé sur Nothing
  A059 / Android 17 : affichage, liste, favoris et réglages vus en debug ; fluidité du
  preview sur ce téléphone à mesurer.
- 2026-12-26 — nouvel accueil (V2-03/04/05/06) : message du jour typographique, texture d'écume
  originale (`tools/gen_texture.py`, bruit procédural, aucune image source), favoris réduits
  à de petites icônes au trait sans nom, vue rapide des raccourcis, alphabet sur la moitié
  basse, barre Google (l'application Google ou le navigateur fait la requête : toujours aucun
  accès réseau). PlaybackWatcher signale toute lecture en arrière-plan sans autorisation, via
  AudioPlaybackCallback ; le titre et la pochette demandent l'accès multimédia.
  Fluidité du preview précédent sur Nothing A059 en usage réel : 2,2 % d'images en retard sur
  9 310, 99e centile 27 ms (debug : 8,6 % et 150 ms). Tests : lint, 48 tests JVM, 20 tests
  instrumentés sur émulateur, dont une lecture audio réelle. Non vérifié : pochette et titre
  d'une vraie session, TalkBack réel, recherche Google de bout en bout.
- 2026-12-27 — V2-06 depuis 9c96c72. Fond Android par défaut sur HOME uniquement
  (manifeste, thème, SmithLauncherScreen et HomeVisuals). Dans Apparence, choisir une
  photo ou désactiver le fond Android pour un aplat AMOLED/graphite avec texture facultative.
  Retirer la photo restaure le choix précédent. LauncherPreferences et LauncherSheets
  conservent les photos et anciens fonds unis. L’ancienne texture active par défaut
  est réinitialisée. XML FR/EN vérifiés, LauncherPreferencesTest complété. Vérifier la CI,
  puis les fonds fixes et animés, la lisibilité et la persistance sur téléphone.
- 2026-12-27 — PR brouillon [#2](../../pull/2) (gestes → V2) ouverte ;
  [CI verte sur 9c96c72](https://github.com/aristote94/smith-android/actions/runs/52095984284).
- 2026-12-27 — V2-09, branche `feature/smith-launcher-battery` depuis 9c96c72. BatteryUsage lit
  l'état de la batterie et calcule le temps d'écran des dernières 24 h ; BatterySheet l'affiche
  depuis la batterie de l'accueil ou Personnaliser. Le manifeste déclare PACKAGE_USAGE_STATS,
  première permission du projet, qu'Android n'accorde que depuis ses réglages. La consommation
  par application est réservée au système : elle n'est ni estimée ni affichée. assembleDebug,
  assemblePreview, lintDebug, 54 tests JVM et 24 tests instrumentés (émulateur Android 14)
  réussis ; affichage du preview contrôlé par captures, avec et sans accès. Non vérifiés :
  téléphone physique, temps de charge restant, TalkBack réel, CI de ce lot (pas encore de PR).
- 2026-12-27 — Branche de test uniquement. Assemblage de 34f7333 et 7145cf9 avec identifiant fr.smith.android.testbattery et libellé SMITH Test pour cohabiter avec le debug. Vérifier la CI et le fonctionnement sur téléphone. Ne pas fusionner cet identifiant de test.
- 2026-12-27 — Depuis da386ee, SMITH Notifs (fr.smith.android.testbadges) cohabite
  avec SMITH Test. FavouriteBadges, SmithMediaListener, HomePane et réglages FR/EN
  ajoutent les compteurs. XML vérifiés, tests JVM ajoutés. Vérifier la CI et sur
  téléphone la réception, le retrait, les groupes, le refus et la révocation.
- Prochaine action : tester l'APK sur le téléphone cible selon la checklist ci-dessous,
  puis corriger les éventuels défauts observés. V2-07 reste optionnel (démo uniquement).
  Avant diffusion, choisir explicitement une licence open source : aucun fichier
  LICENSE/COPYING n'a été trouvé lors de la vérification. Pas de fusion ni publication
  de release sans revue.

### Essai du launcher V2 (APK debug)

Depuis la [PR brouillon #1](../../pull/1), ouvrir la [CI #21 verte](https://github.com/aristote94/smith-android/actions/runs/51966145537)
et télécharger l'artefact `smith-debug-apk`. Installer le fichier APK debug, puis choisir SMITH dans
Paramètres Android → Applications par défaut → Application d'accueil.
Pour revenir à l'ancien launcher : Personnaliser → Écran d'accueil, puis sélectionner
l'application précédente. Le pack V1 reste accessible depuis le menu Personnaliser.
Le debug (`fr.smith.android.debug`) peut cohabiter avec le release (`fr.smith.android`).
Ne pas confondre compilation réussie et validation des interactions sur téléphone.

#### Notifications et médias (facultatif)

Dans Personnaliser, activer « Pastilles sur les favoris », puis « Gérer l’accès aux
notifications » et autoriser SMITH Notifs dans Android. Le nombre indique les
notifications actives effaçables du profil courant dont Android autorise la pastille.
Les résumés de groupe sont exclus. Ce nombre peut différer des messages non lus.
Les compteurs restent en mémoire pendant l’affichage de l’accueil. Les textes des
notifications ne sont ni exploités ni sauvegardés. Le même accès permet les commandes
des sessions multimédias. Désactiver les pastilles conserve les commandes média.
L'utilisateur peut refuser ou révoquer cet accès : les autres fonctions restent disponibles.
Les commandes ne sont activées que si la session les expose. Certaines apps ou appareils
peuvent ne pas fournir de session ou d'accès compatible.

#### Batterie et temps d'écran (facultatif)

Toucher le pourcentage sur l'accueil. Niveau, charge et température s'affichent sans
autorisation. Le classement des applications demande l'accès aux données d'utilisation :
Android ouvre alors un accès étendu à l'historique d'usage. SMITH n'en lit que les passages
à l'écran des dernières 24 h, page ouverte, sans les conserver ni les envoyer. L'accès se
retire dans les mêmes réglages et le reste de l'accueil n'en dépend pas.

#### Vérifications physiques avant une release (à faire)

- Installer le debug en parallèle de V1 ; sélectionner SMITH dans les réglages HOME,
  utiliser Home/Back, remettre le launcher précédent et vérifier le pack et le widget V1.
- Installer/désinstaller une app ; vérifier le catalogue, la recherche, la sélection des favoris.
- Tiroir : ouverture par bouton et glissement, fermeture par Back, rotation, clavier,
  grandes polices et TalkBack ; vérifier l'absence de conflit avec les gestes système.
- Thème : redémarrage, palettes, icônes, fond photo, révocation du document, contraste.
- Média : refuser l'accès, l'activer volontairement, lire une session locale autorisée,
  tester les boutons supportés, changer de session, fermer le lecteur puis révoquer l'accès.
- Batterie : comparer le classement au temps d'écran d'Android, refuser puis révoquer l'accès.
- Mesurer fluidité et mémoire sur le téléphone cible ; ne pas annoncer 120 Hz sans mesure.

## Installer

### Depuis une release

Les APK signés sont publiés dans [Releases](../../releases). Télécharger le `.apk`,
l'installer, puis dans le launcher : **Paramètres → Apparence → Pack d'icônes → SMITH**.

### Depuis la CI

Chaque build de `main` publie un APK de debug dans l'onglet **Actions** (artefact
`smith-debug-apk`). Il porte l'identifiant `fr.smith.android.debug` et cohabite donc avec
une version installée depuis une release.

## Launchers compatibles

Le pack utilise le format ADW/Nova (`appfilter.xml` + `drawable.xml`), lu par :

**Lawnchair** (cible principale — libre, Android 8+, icônes thématiques), **Nova**,
**Niagara**, **Smart Launcher**, **Action Launcher**, **Apex**.

Les applications absentes du catalogue reçoivent tout de même le fond et le masque SMITH
(`iconback` / `iconmask` / `scale`), pour que l'écran d'accueil reste homogène.

## Développer

```bash
./gradlew :app:assembleDebug          # APK de debug
./gradlew :app:assemblePreview        # optimisé, installable par-dessus le debug : juger la fluidité
./gradlew :app:testDebugUnitTest      # tests JVM
./gradlew :app:lintDebug              # lint (warningsAsErrors)
./gradlew :app:connectedDebugAndroidTest   # tests d'interface, appareil requis
```

Prérequis : JDK 17 et un SDK Android 35 (`ANDROID_HOME`, ou `sdk.dir` dans
`local.properties`). Gradle est fourni par le wrapper, rien d'autre à installer.

### Tester sur un téléphone virtuel

```bash
tools/vm.sh setup    # une fois : JDK, SDK et image Android 14 (plusieurs Go)
tools/vm.sh start
tools/vm.sh test     # tests instrumentés, dont tous les gestes
tools/vm.sh run      # installe SMITH et en fait l'accueil de la VM
tools/vm.sh stop
```

Nécessite Linux, `/dev/kvm` et Docker. Tout est rangé dans `~/.cache/smith-vm`
(ou `SMITH_VM_DIR`) ; supprimer ce dossier désinstalle l'ensemble.

### Structure

```
app/src/main/kotlin/fr/smith/android/
├── domain/        modèle et contrat de données — aucun import Android
├── data/demo/     source de démonstration, déterministe (horloge injectée)
├── core/format/   mise en forme des nombres et des dates, testable sur JVM
├── iconpack/      catalogue du pack, lancement d'applications
├── di/            graphe de dépendances (injection manuelle)
├── ui/            Compose : thème, écran d'accueil, composants
└── widget/        widget Glance, alimenté par le même dépôt que l'écran
```

L'écran et le widget consomment le **même** `HomeRepository` : une seule définition des
données, donc pas de valeurs divergentes entre les deux surfaces.

### Modifier le pack d'icônes

`tools/iconpack.json` est la source unique. Après édition :

```bash
python3 tools/gen_icons.py       # vecteurs des icônes
python3 tools/gen_iconpack.py    # appfilter.xml, drawable.xml, IconPackCatalog.kt, <queries>
```

Ne jamais éditer les fichiers générés à la main : la CI régénère et échoue sur tout écart,
et `IconPackConsistencyTest` verrouille la cohérence des trois représentations.

Pour ajouter une icône : ajouter le glyphe dans `ICONS` (`tools/gen_icons.py`), l'entrée
correspondante dans `tools/iconpack.json`, régénérer.

## Publier une release

1. Créer un keystore (une fois) :
   ```bash
   keytool -genkeypair -v -keystore smith.jks -keyalg RSA -keysize 4096 \
     -validity 10000 -alias smith
   ```
2. Dépôt → **Settings → Secrets and variables → Actions**, ajouter :
   `SMITH_KEYSTORE_BASE64` (`base64 -w0 smith.jks`), `SMITH_KEYSTORE_PASSWORD`,
   `SMITH_KEY_ALIAS`, `SMITH_KEY_PASSWORD`.
3. Incrémenter `versionCode` et `versionName` dans `app/build.gradle.kts`.
4. `git tag v0.2.0 && git push --tags`

Le workflow `Release` construit un APK signé (R8 + rétrécissement des ressources), vérifie
la signature, et l'attache à la release GitHub. Il échoue avant de construire si un secret
manque, pour ne jamais publier un APK non signé.

En local, créer `keystore.properties` à la racine (jamais versionné) :

```properties
storeFile=/chemin/vers/smith.jks
storePassword=…
keyAlias=smith
keyPassword=…
```

Sans ce fichier ni les variables d'environnement, `assembleRelease` fonctionne quand même
mais produit un APK **non signé** : pratique pour vérifier R8, inutilisable pour distribuer.

## Données

Les valeurs affichées (température, énergie, caméras) sont produites par
`DemoHomeRepository` à partir de l'horloge du téléphone. Elles sont **déterministes** : deux
lectures au même instant donnent le même résultat, ce qui rend les tests exacts.

Une intégration Home Assistant se branchera en ajoutant une implémentation de
`HomeRepository` dans `di/AppContainer.kt` — l'interface, l'écran et le widget ne bougent pas.
