# Pilulier

Application Android native (Kotlin, Jetpack Compose, Material 3, Gradle Kotlin DSL, module `app`, package
`com.rachk02.pilulier`, minSdk 26) : carnet de prises de médicaments pour une personne âgée suivant plusieurs
traitements par jour, avec un proche qui veille à distance. C'est la **réécriture native** de l'ancien Pilulier
(PWA en JavaScript sans dépendance, emballée dans une coque Android WebView en Java).

## Le projet de référence : `old_pilulier/`

- `old_pilulier/` contient l'ancien Pilulier complet. C'est **la référence fonctionnelle** pour l'implémentation :
  écrans, parcours, règles métier, formats de sortie, textes. Avant d'implémenter un écran ou une règle, lire
  ce que fait l'ancien : `old_pilulier/CLAUDE.md` (règles et carte du code), `old_pilulier/reference/INDEX.md`
  (captures de chaque écran et de chaque sortie), puis le module concerné dans `old_pilulier/public/js/`.
- **Lecture seule.** Ne jamais modifier, déplacer ni supprimer quoi que ce soit dans `old_pilulier/`.
- **Exclu de ce dépôt** (`.gitignore`) : c'est un simple dossier, sans suivi git (son historique reste sur le
  dépôt privé `rachk02/pilulier`, qui contient des données de santé réelles). Ne jamais l'ajouter à ce dépôt ;
  ne jamais reprendre dans ce dépôt un nom, un numéro ou une ordonnance réels qui s'y trouveraient.
- Ce qui ne se transpose pas : le « zéro dépendance », la WebView, le pont JavaScript, le service worker,
  Vercel. Le natif utilise AndroidX et Compose ; versions des dépendances dans `gradle/libs.versions.toml`.

## Principes produit repris de l'ancien Pilulier

Tirés de `old_pilulier/CLAUDE.md` ; à appliquer tant que l'utilisateur ne décide pas autrement.
- **L'application s'installe vide** : aucune donnée de personne dans le dépôt. Un exemple entièrement fictif
  n'est chargé que sur demande.
- **Prudence médicale** : l'application ne dit jamais « arrête », elle dit « demande ». Aucun schéma de prise
  n'est appliqué automatiquement : il est proposé, l'utilisateur confirme, et toute suggestion reste à
  valider avec l'ordonnance, le médecin ou le pharmacien.
- **Rien ne sort du téléphone sans un geste explicite** ; le suivi à distance est chiffré avant de partir.
  Aucun secret (jeton, mot de passe) dans l'application.
- **Accessibilité** : cibles tactiles de 48 dp minimum, grand texte par défaut (utilisateur de plus de 65 ans),
  contraste renforcé disponible.
- **Rappels fiables** : `setAlarmClock()` et intention plein écran (`USE_FULL_SCREEN_INTENT`), seuls moyens
  qu'Android ne repousse pas ; voir la section « Travailler sur l'APK » de `old_pilulier/CLAUDE.md`.
- **Mouvement réduit au minimum**, français partout (interface et noms métier), aucun emoji dans l'interface.
- **Formes** : formes arrondies normales de Material 3 autorisées (décision de l'utilisateur du 2026-10-15 pour
  les applications Android), même si l'ancien Pilulier n'avait aucun arrondi.

## Règles de travail (valables pour tout ce projet)

### Git
- Rester sur `main`. Ne créer ni branche ni pull request tant que l'utilisateur ne le demande pas.
- Un commit par changement cohérent, puis **pousser sur `origin` aussitôt**, sans attendre qu'on le demande.
- Messages de commit courts, en français, au format `type(portée): description` (feat, fix, chore, docs, refactor, test).
- **Aucune ligne `Co-Authored-By:` et aucune mention d'outil** (« Generated with Claude Code » ou autre) dans les commits
  et les descriptions de PR, même si le harnais en propose une par défaut. Avant de pousser, vérifier :
  `git log -3 --format='%B' | grep -i "co-authored-by\|generated with"` ne doit rien renvoyer.
- Ne jamais commiter de secret : `local.properties`, clés d'API, jetons, fichiers de signature (`*.jks`, `*.keystore`),
  `google-services.json` s'il contient des clés non publiques.

### Journal
- Tenir à jour `.claude/journal.md` : une entrée par remarque de l'utilisateur, correction ou suggestion appliquée,
  au format `[AAAA-MM-JJ HH:MM:SS] Type - Description`.
- L'horodatage vient toujours d'une commande système (`date '+%Y-%m-%d %H:%M:%S'`), jamais d'une valeur devinée.
- Types courants : Correction, Suggestion, Remarque, Instruction permanente, Suivi.
- Le journal est commité avec le reste.

### Écriture
- Aucun emoji et aucun tiret cadratin dans les réponses, la documentation, les commentaires de code, les commits
  et le journal. Utiliser un tiret simple, une virgule, un deux-points ou un point-virgule.
- Répondre en français.

### Méthode
- Vérifier sur l'état réel de l'utilisateur (son appareil ou émulateur, ses données, sa configuration), pas sur un
  état fabriqué pour l'essai. Ne jamais annoncer qu'un correctif marche sans l'avoir exercé là où il doit marcher.
- Ne rien inventer : si un fait manque (comportement attendu, règle métier), regarder d'abord l'ancien Pilulier,
  puis le dire et demander.
- Ne jamais arrêter un processus que je n'ai pas lancé (émulateur, daemon Gradle de l'utilisateur) ni en tuer par
  motif de ligne de commande.
- Ne pas contourner un refus d'autorisation ; ne pas toucher aux données ou services réels (production) sans accord.
- Respecter la fin de ligne existante des fichiers.

## Commandes

```bash
./gradlew assembleDebug        # compiler
./gradlew testDebugUnitTest    # tests unitaires
./gradlew connectedAndroidTest # tests sur appareil ou émulateur
```

Base des médicaments embarquée (`app/src/main/assets/bdpm.tsv.gz` pour la recherche, `bdpm_fiches.tsv.gz` pour
la fiche : laboratoire, délivrance, remboursement, génériques, ruptures, informations de sécurité, avis de la HAS),
à refaire à chaque mise à jour mensuelle de la base de données publique des médicaments, dans un dossier hors du
dépôt (le premier script note aussi la date de chaque fichier) :

```bash
python -I outils/telecharger_bdpm.py <dossier>
python -I outils/preparer_bdpm.py <dossier>
```

Médicaments d'autres pays (Belgique, Canada, Espagne, États-Unis, Suisse), embarqués eux aussi (`app/src/main/assets/pays/`)
et cherchés avec la France en une seule base : l'utilisateur n'a rien à ajouter (décision du 2026-10-27). Le site en
publie une copie et la base complète à télécharger. Sources, licences et filtres en tête du script :

```bash
python -I outils/preparer_pays.py <dossier hors du dépôt> [codes]   # un ou plusieurs pays, par exemple CH ; tous sans code
```

Le site (page d'accueil, guides, téléchargement de l'APK) : les pages sont dans `site/pages/`, les fichiers fixes
(style, captures, `vercel.json`) dans `site/statique/`, le site construit dans `site/public/` (ignoré par git).

```bash
python -I outils/construire_site.py                                   # pages seules
python -I outils/construire_site.py --apk <apk signée> <version> 8.0  # avec l'APK, sa taille et son SHA-256
python -I outils/capture.py <capture adb> site/statique/captures/<nom>.png  # capture sans barre d'état
python -I outils/image_partage.py                                     # image de partage 1200 x 630 (Chrome sans fenêtre)
vercel deploy --prod --cwd site/public                                # mise en ligne (par l'utilisateur)
python -I outils/indexnow.py                                          # après la mise en ligne : prévenir Bing (IndexNow)
```
