package com.rachk02.pilulier.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

/*
 * Les valeurs de géométrie de l'ancien Pilulier (theme.css), en un seul endroit : les écrans les
 * lisent ici et n'écrivent aucune valeur en dur. C'est ce qui permet de rhabiller l'application
 * sans la refaire. Seule différence voulue : le rayon. L'ancien n'avait aucun arrondi ; sur Android,
 * l'utilisateur a choisi les formes arrondies (2026-10-15). Le mettre à 0 rend la planche carrée.
 */
object Planche {
    val rayon = 6.dp
    /** Filet standard. */
    val filet = 1.dp
    /** Filet appuyé : cadre de panneau, case à cocher, prise à l'heure. */
    val filetAppuye = 2.dp
    /** Barre de repérage à gauche d'une ligne. */
    val barre = 5.dp
    val cible = 48.dp
    val case = 52.dp
    val boiteIcone = 44.dp
    val barreOnglets = 62.dp
    /** Longueur des repères de coupe du panneau du jour. */
    val repere = 10.dp
    val marge = 16.dp
    val espace = 12.dp
    /** Interlettrage des capitales. */
    val interlettrage = 0.16.em
    /** Pour les capitales longues (détails d'une prise, date) : assez pour le registre, sans tout couper. */
    val interlettrageLeger = 0.06.em
}
