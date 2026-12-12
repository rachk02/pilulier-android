# Pilulier

Application Android native et gratuite pour ne plus oublier un médicament : elle sonne à l'heure de chaque prise, même téléphone verrouillé, note ce qui a été pris, suit les constantes et prévient quand une boîte est périmée. Pensée pour une personne âgée qui suit plusieurs traitements par jour, sa famille et les soignants qui passent.

Sans compte, sans publicité, sans mesure d'audience. Site, guides et téléchargement : https://pilulier-inky.vercel.app/

English summary below.

## Fonctionnalités

- **Rappels** : de vraies alarmes (`setAlarmClock` et écran plein écran), qu'Android ne retarde pas ; l'écran de rappel montre la photo de la boîte et peut annoncer le médicament à voix haute ; report de 10 minutes, bouton pour tester l'alarme.
- **Mode simple** : une prise à la fois, l'heure en très grand, deux boutons (« J'ai pris », « Pas encore ») ; grand texte par défaut, contraste renforcé au choix.
- **Saisie** : trois lettres suffisent, la fiche se remplit depuis les bases publiques des médicaments embarquées dans l'application, consultées sans connexion ; le code-barres de la boîte donne la péremption et le lot.
- **Constantes** : tension, pouls, saturation, température, respiration, glycémie, douleur, poids et taille, avec des seuils d'alerte propres à chaque personne, des courbes et un export en tableau.
- **Suivi** : la part des prises validées, oubliées et sautées, et la ponctualité ; suivi à distance par un proche, chiffré avant de quitter le téléphone.
- **Protection** : verrouillage de l'application, sauvegarde chiffrée, rien ne sort du téléphone sans un geste explicite.

## Prudence médicale

L'application ne dit jamais « arrête », elle dit « demande ». Aucun schéma de prise n'est appliqué automatiquement : il est proposé, l'utilisateur confirme, et toute information reste à vérifier avec l'ordonnance, le médecin ou le pharmacien.

## Bases de médicaments

Les noms, dosages, formes et boîtes proposés à la saisie viennent de bases publiques officielles, chacune sous sa propre licence : France (base de données publique des médicaments, Licence ouverte Etalab 2.0), Belgique (SAMv2, contrat de licence réutilisateur SAM), Suisse (Swissmedic, Opendata OPEN), Espagne (AEMPS, CIMA), Canada (Santé Canada, Licence du gouvernement ouvert - Canada), États-Unis (FDA, openFDA, domaine public). Aucun de ces organismes n'a approuvé le Pilulier. Détail, dates et empreintes : https://pilulier-inky.vercel.app/sources ; scripts de préparation dans `outils/`.

## Technique

- Kotlin, Jetpack Compose (Material 3), Room sur SQLite, kotlinx.serialization, ZXing core ; aucune bibliothèque de publicité, de mesure d'audience ni de rapport de plantage.
- Android 8.0 (API 26) au minimum ; identifiant `com.rachk02.pilulier`.
- Construire : ouvrir le dossier dans Android Studio, ou `./gradlew assembleDebug`.
- Tests : `./gradlew test` (tests unitaires), `./gradlew connectedAndroidTest` (sur un appareil ou un émulateur).
- Le site (`site/`) est construit par `outils/construire_site.py`.
- Fiche technique complète : https://pilulier-inky.vercel.app/technique

## Licence

Le code est publié sous licence Apache 2.0 (fichier `LICENSE`). Les bases de médicaments embarquées restent sous les licences de leurs éditeurs, citées plus haut.

## English summary

Pilulier is a free, native Android medication reminder for older adults who take several treatments a day, and for the family members and caregivers who help them.

- Real alarms that Android does not delay, even on a locked phone, with the photo of the box and an optional spoken announcement.
- A simple mode: one dose at a time, very large text, two buttons.
- Fast entry from official public drug databases embedded in the app and searched offline (France, Belgium, Switzerland, Spain, Canada, United States), and barcode reading for expiry date and batch.
- Vital signs with per-person alert thresholds, adherence tracking, end-to-end encrypted remote follow-up by a relative, encrypted backups.
- No account, no ads, no analytics. The app never tells anyone to stop a treatment: every suggestion must be checked with the prescription, the doctor or the pharmacist.

Built with Kotlin and Jetpack Compose. Code under the Apache License 2.0; embedded drug data under the licences of their publishers. The interface is in French.
