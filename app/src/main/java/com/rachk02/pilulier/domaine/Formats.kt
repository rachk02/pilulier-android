package com.rachk02.pilulier.domaine

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToLong

/** « de Paul », « d’Exemple » : « de » s’élide devant une voyelle ou un h, comme en français écrit. */
fun de(nom: String): String {
    val n = nom.trim()
    return if (n.firstOrNull()?.lowercaseChar()?.let { it in "aàâäeéèêëiîïoôöuùûüyœæh" } == true) "d’$n" else "de $n"
}

/** 0,5 donne « 1/2 », 1,5 donne « 1 1/2 », 2 donne « 2 » (util.js, fmtDose). */
fun formatDose(n: Double): String {
    val entier = floor(n).toLong()
    val fraction = ((n - entier) * 100).roundToLong() / 100.0
    val f = mapOf(0.25 to "1/4", 0.5 to "1/2", 0.75 to "3/4", 0.33 to "1/3", 0.67 to "2/3")[fraction]
    if (f == null) {
        val arrondi = (n * 100).roundToLong() / 100.0
        return if (arrondi == floor(arrondi)) arrondi.toLong().toString()
        else arrondi.toString().replace('.', ',')
    }
    return if (entier > 0) "$entier $f" else f
}

/** Une quantité saisie : « 1,5 », « 1.5 » ou « 1/2 ». Nulle si illisible. */
fun lireQuantite(s: String): Double? {
    val t = s.trim().replace(',', '.')
    if (t.isEmpty()) return null
    val morceaux = t.split(' ').filter { it.isNotEmpty() }
    var total = 0.0
    for (m in morceaux) {
        total += if ('/' in m) {
            val (a, b) = m.split('/').map { it.toDoubleOrNull() ?: return null }
            if (b == 0.0) return null else a / b
        } else m.toDoubleOrNull() ?: return null
    }
    return total
}

/*
 * L'interface n'existe qu'en français : les dates aussi, sinon un téléphone réglé en anglais
 * afficherait « Sunday 18 October » au milieu de phrases françaises. À relier à la langue de
 * l'application le jour où une traduction arrive.
 */
val LANGUE: Locale = Locale.FRENCH

/** « Samedi 18 octobre », majuscule initiale comprise. */
fun dateLongue(d: LocalDate, locale: Locale = LANGUE): String =
    d.format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale))
        .replaceFirstChar { it.titlecase(locale) }

fun dateCourte(d: LocalDate, locale: Locale = LANGUE): String =
    d.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))
