# Journal du projet - Pilulier

Chaque remarque de l'utilisateur, chaque correction ou suggestion appliquée avec Claude Code
est consignée ici, datée et horodatée (à la seconde).

[2026-10-18 06:57:49] Instruction permanente - Mise en place des règles de travail (git sur main, commit puis push, journal horodaté, aucune attribution d'outil, aucun emoji ni tiret cadratin, vérifier sur l'état réel) consignées dans CLAUDE.md
[2026-10-18 06:57:49] Instruction permanente - old_pilulier est le projet de référence pour l'implémentation native en Kotlin : lecture seule, exclu du dépôt git (.gitignore), son historique contenant des données de santé réelles
[2026-10-18 07:00:56] Remarque - Demande de retirer le suivi git de old_pilulier (dossier .git) pour en faire un simple dossier ; dossier vérifié à jour avec origin/main, aucun commit non poussé ; suppression refusée par l'environnement, à faire par l'utilisateur
[2026-10-18 07:01:22] Suivi - Dossier .git de old_pilulier supprimé par l'utilisateur : old_pilulier est désormais un simple dossier, toujours exclu du dépôt
[2026-10-18 07:03:23] Remarque - Dépôt privé rachk02/pilulier-android créé et poussé ; old_pilulier vérifié absent de GitHub ; .gitignore complété (.idea, APK et AAB, .env, google-services.json, relais.properties)
[2026-10-18 07:30:24] Suivi - Début de l'implémentation native en s'appuyant sur old_pilulier : première tranche livrée (premier lancement, carnet Room, moteur d'occurrences porté de store.js, écran du jour, liste et formulaire du traitement, exemple fictif sur demande) ; rappels, scan, suivi, calendrier, bulletins et synchronisation restent à faire
[2026-10-18 07:30:24] Correction - Sauvegarde automatique dans le nuage désactivée (allowBackup=false, règles d'extraction) : rien ne sort du téléphone sans un geste explicite
[2026-10-18 07:30:24] Correction - Dates forcées en français (l'émulateur en anglais affichait « Sunday 18 October »), barre de navigation sans le lavande par défaut de Material, onglet conservé à la fermeture du formulaire ; vérifié sur l'émulateur Medium_Phone_API_37.0
[2026-10-18 07:39:33] Correction - Accueil : retrait de la promesse de rappels (« il prévient », « il rappelle les prises »), qui n'existent pas encore ; le texte dit ce que fait l'application aujourd'hui
[2026-10-18 07:39:33] Correction - Grand texte vérifié à 1,5 et 2,0 sur l'émulateur : « Tout valider » passe sous l'en-tête du créneau, les trois champs de stock s'empilent (libellés coupés côte à côte) ; parcours « Saisir un médicament » du premier lancement vérifié ; taille de police remise à 1,0
[2026-10-18 08:06:10] Suivi - Émulateur relancé à la demande de l'utilisateur, limité à 2 Go de RAM (-memory 2048) après son arrêt pour manque de mémoire ; application réinstallée et vérifiée
[2026-10-18 08:25:21] Remarque - Demande d'implémenter les interfaces comme dans old_pilulier et de fermer l'émulateur : émulateur fermé ; planche reprise (monospace partout, filets, panneau du jour à repères de coupe, réglette de cases, lignes de prise jointes à case carrée, barre d'onglets en négatif, barre du haut avec le « + », boutons en capitales, aucune ombre ni ondulation) ; formes arrondies conservées selon la décision du 2026-10-15, rayon réglable en un seul endroit (Planche.rayon)
[2026-10-18 08:27:48] Suivi - Onglet MOIS (calendrier.js) : observance sur 30 jours portée avec son test, grille du mois à un point par prise, légende et règle des couleurs, prises du jour choisi
[2026-10-18 08:30:04] Correction - Avant vérification à l'écran : noms sur deux lignes, cases du calendrier extensibles en grand texte, calculs hors du fil de l'écran avec mémoire par jour, série affichée seulement pour aujourd'hui, bouton Enregistrer remis en tête du formulaire
