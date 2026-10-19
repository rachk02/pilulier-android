package com.rachk02.pilulier.domaine

import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

/*
 * Les devises, et le piège qu'elles tendent (money.js de l'ancien). Un prix enregistré est un nombre ;
 * changer l'étiquette sans toucher au nombre ferait de « 21 000 FCFA » « 21 000 € ». Au changement de
 * devise, l'application propose donc de convertir, montre le calcul et laisse corriger le taux : un taux
 * embarqué est forcément daté, et on ne convertit pas l'argent de quelqu'un dans son dos.
 */

/** [decimales] : le franc CFA n'a pas de centimes, l'euro si. */
data class Devise(val code: String, val libelle: String, val nom: String, val decimales: Int)

val DEVISES = listOf(
    Devise("XOF", "FCFA", "Franc CFA (UEMOA)", 0),
    Devise("XAF", "FCFA", "Franc CFA (CEMAC)", 0),
    Devise("EUR", "€", "Euro", 2),
    Devise("USD", "$", "Dollar américain", 2),
    Devise("MAD", "DH", "Dirham marocain", 2),
    Devise("CAD", "$ CA", "Dollar canadien", 2),
    Devise("CHF", "CHF", "Franc suisse", 2),
    Devise("GBP", "£", "Livre sterling", 2),
    Devise("NGN", "₦", "Naira nigérian", 0),
    Devise("GHS", "GH₵", "Cedi ghanéen", 2),
)

/**
 * Taux indicatifs, en unités pour un euro, embarqués : l'application ne consulte aucun serveur. Seule la
 * parité du franc CFA est exacte, fixée par traité.
 */
private val TAUX_PAR_EURO = mapOf(
    "EUR" to 1.0, "XOF" to 655.957, "XAF" to 655.957, "USD" to 1.08, "MAD" to 10.8,
    "CAD" to 1.47, "CHF" to 0.95, "GBP" to 0.85, "NGN" to 1650.0, "GHS" to 14.5,
)

/** La date des taux non fixes, pour la dire au lieu de la taire. */
const val TAUX_DATE = "2026-08"

private val FIXES = setOf("XOF", "XAF", "EUR")

/** Un code (« XOF ») ou une ancienne étiquette (« FCFA », « € ») : les anciens réglages gardaient l'étiquette. */
fun normaliserDevise(valeur: String?): String {
    val v = valeur?.trim().orEmpty()
    if (v.isEmpty()) return "XOF"
    DEVISES.firstOrNull { it.code == v.uppercase(Locale.ROOT) }?.let { return it.code }
    return when (v.uppercase(Locale.ROOT)) {
        "FCFA", "CFA" -> "XOF"
        "€", "EURO" -> "EUR"
        "$" -> "USD"
        "DH" -> "MAD"
        "£" -> "GBP"
        else -> "XOF"
    }
}

fun devise(valeur: String?): Devise = normaliserDevise(valeur).let { c -> DEVISES.first { it.code == c } }

/** Le taux de [de] vers [vers], en passant par l'euro. */
fun taux(de: String?, vers: String?): Double? {
    val a = TAUX_PAR_EURO[normaliserDevise(de)] ?: return null
    val b = TAUX_PAR_EURO[normaliserDevise(vers)] ?: return null
    return b / a
}

fun tauxExact(de: String?, vers: String?) = normaliserDevise(de) in FIXES && normaliserDevise(vers) in FIXES

/** Arrondi à la précision de la devise d'arrivée : un prix en FCFA n'a pas de centimes. */
fun arrondiDevise(v: Double, decimales: Int): Double {
    val f = 10.0.pow(decimales)
    return (v * f).roundToLong() / f
}

fun convertir(montant: Double, facteur: Double, vers: String?): Double = arrondiDevise(montant * facteur, devise(vers).decimales)

/** Le montant écrit comme on l'écrit dans cette devise : « 21 000 FCFA », « 32,02 € ». */
fun montant(v: Double, valeur: String?): String {
    val d = devise(valeur)
    return String.format(Locale.FRENCH, "%,.${d.decimales}f", v) + " " + d.libelle
}

/** Le taux tel qu'on le propose à corriger : huit chiffres significatifs, sans zéros inutiles. */
fun tauxLisible(t: Double): String =
    java.math.BigDecimal(t).round(java.math.MathContext(8)).stripTrailingZeros().toPlainString().replace('.', ',')
