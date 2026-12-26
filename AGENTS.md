# SMITH — instructions pour agents de développement

## Mission et source de vérité

- Lire `README.md` : le backlog V2, ses critères d'acceptation et son journal de reprise
  sont la source de vérité. Actualiser le README à chaque lot.
- Travailler sur `feature/smith-launcher-v2` ou une branche de travail dérivée ; ne jamais
  pousser directement sur `main`, fusionner une PR ou taguer une release sans accord.
- Préserver l'identité SMITH, le pack d'icônes, le widget et leurs consommateurs V1.
  Créer un design dark original ; utiliser les références uniquement comme direction
  artistique générale et ne pas copier d'assets ou d'interface propriétaire.

## Avant toute modification

1. Vérifier `git status`, branche, historique récent, instructions locales et fichiers concernés.
2. Choisir le premier item prêt du backlog et lire son contrat. Vérifier les dépendances.
3. Vérifier JDK 17, SDK Android 35, Gradle wrapper et baseline de tests. En cas de manque,
   rapporter l'erreur exacte et ne pas déclarer de test réussi sans exécution.
4. Signaler les changements non committés qui pourraient entrer en conflit ; ne pas effacer
   le travail d'un autre agent. Ne pas réinitialiser une branche ni forcer un push.

## Architecture et sécurité

- Kotlin + Jetpack Compose, widget Glance ; maintenir `domain/` indépendant d'Android.
- Adapter les composants en place plutôt que réécrire l'application entière ;
  séparer catalogue, préférences, média et UI. Conserver HomeRepository et injection manuelle.
- Utiliser des API Android publiques, vérifier les versions, gérer permissions refusées et
  états hors ligne. Pas de root, publicité, télémétrie ni services privilégiés inutiles.
  Ne jamais committer de tokens Home Assistant ou secrets de signature.
- Les icônes sont générées : éditer `tools/iconpack.json` et, si nécessaire,
  `tools/gen_icons.py`, puis exécuter les deux générateurs. Ne pas éditer les sorties à la main.
- Éviter les nouvelles dépendances sauf justification (licence, compatibilité, taille).
- Tester clavier, accessibilité, gestes, navigation Back, différents écrans et rotation.
  Le réglage Home doit rester réversible via les paramètres Android.

## Vérification avant handoff

Exécuter selon disponibilité, en notant les résultats :
- `./gradlew :app:assembleDebug`
- `./gradlew :app:testDebugUnitTest`
- `./gradlew :app:lintDebug`
- `./gradlew :app:connectedDebugAndroidTest` si appareil/émulateur disponible.
- Si icônes touchées : `python3 tools/gen_icons.py` puis `python3 tools/gen_iconpack.py`,
  vérifier les diffs générés et le test de cohérence.

Tester sur un appareil : sélection du launcher, retour Home, lancement d'apps, recherche,
menu, permissions, retour à l'ancien launcher. Préciser explicitement ce qui n'a pas été
testé matériellement. Ne pas présenter les données de démonstration comme des données réelles.

## Handoff entre agents

- Commits courts et cohérents, descriptive English subject.
- Dans le README : définir chaque item comme À faire, En cours, Implémenté/non validé,
  Validé ou Bloqué ; documenter les preuves et blocages. Ajouter date, SHA/commit,
  fichiers modifiés, tests (commande + résultat), points non vérifiés et prochaine action.
- Ne pas modifier le statut des éléments non concernés ou prétendre qu'un test absent est vert.
- Ne pas commencer média ou Home Assistant tant que le rôle HOME et le catalogue ne sont
  pas fonctionnels. Ne pas publier de release automatiquement.
