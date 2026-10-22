package com.rachk02.pilulier.domaine

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/*
 * Ce qu'une boîte de médicament dit d'elle-même (boxscan.js).
 *
 * Depuis 2019 la plupart des boîtes portent un Data Matrix GS1 : le code produit, le numéro de lot et
 * surtout la date de péremption y sont écrits en clair. C'est fiable parce que c'est encodé, pas deviné ;
 * le texte imprimé, lui, n'est pas lu (aucun lecteur de texte embarqué, voir le journal du 2026-10-20) :
 * la photo sert de mémoire et de loupe, le nom reste saisi, aidé par le carnet.
 *
 * Tout ici est du Kotlin pur : l'image est lue ailleurs (lecture/LecteurCode.kt), l'analyse est ici.
 */

/** Ce qu'on tire d'un code lu sur une boîte. [type] dit d'où vient la lecture. */
data class CodeLu(
    val type: TypeCode,
    val gtin: String? = null,
    val peremption: LocalDate? = null,
    val fabrication: LocalDate? = null,
    val lot: String? = null,
    val serie: String? = null,
    val brut: String = "",
)

enum class TypeCode { EAN, GS1, TEXTE }

private const val GS = '\u001D'

/* Les identifiants d'application rencontrés sur une boîte : longueur fixe, ou -1 pour « jusqu'au
   séparateur ». On essaie 4 chiffres, puis 3, puis 2 : sans cela un lot qui commence par un chiffre
   serait avalé par un faux identifiant à 3 chiffres. */
private val AI: Map<String, Int> = buildMap {
    mapOf("00" to 18, "01" to 14, "02" to 14, "11" to 6, "12" to 6, "13" to 6, "15" to 6, "16" to 6,
        "17" to 6, "20" to 2).forEach(::put)
    listOf("10", "21", "22", "30", "37", "240", "241", "242", "250", "251", "253", "254", "400", "401",
        "420", "421", "710", "711", "712", "713", "714", "7004", "8019", "8020").forEach { put(it, -1) }
    listOf("410", "411", "412", "413", "414", "415", "416").forEach { put(it, 13) }
    put("422", 3); put("424", 6); put("7003", 10); put("8017", 18); put("8018", 18)
}

/** Les mesures (3100 à 3699) ont toujours six chiffres. */
private fun estMesure(a: String) = a.length == 4 && a[0] == '3' && a[1] in '1'..'6' && a.all(Char::isDigit)

/**
 * Découpe une chaîne GS1 en identifiant → valeur. S'arrête net sur un identifiant inconnu plutôt que de
 * produire n'importe quoi.
 */
fun decouperGs1(entree: String): Map<String, String> {
    var s = entree
    /* L'identifiant de symbologie (« ]d2 », « ]C1 »…) que certains lecteurs placent en tête. */
    if (s.length >= 3 && s[0] == ']' && s[1].isLetter() && s[2].isDigit()) s = s.substring(3)
    val out = LinkedHashMap<String, String>()
    var i = 0
    while (i < s.length) {
        if (s[i] == GS) { i++; continue }
        var ai: String? = null
        var longueur = 0
        for (taille in intArrayOf(4, 3, 2)) {
            if (i + taille > s.length) continue
            val cand = s.substring(i, i + taille)
            AI[cand]?.let { ai = cand; longueur = it }
            if (ai != null) break
            if (taille == 4 && estMesure(cand)) { ai = cand; longueur = 6; break }
        }
        val id = ai ?: break
        i += id.length
        val fin = if (longueur < 0) s.indexOf(GS, i).let { if (it == -1) s.length else it }
        else minOf(s.length, i + longueur)
        out[id] = s.substring(i, fin)
        i = fin
    }
    return out
}

/** AAMMJJ vers une date. Un jour à « 00 » veut dire « fin du mois ». */
fun dateGs1(v: String): LocalDate? {
    if (v.length != 6 || !v.all(Char::isDigit)) return null
    /* Les boîtes ne sont jamais du siècle passé. */
    val annee = 2000 + v.substring(0, 2).toInt()
    val mois = v.substring(2, 4).toInt()
    val jour = v.substring(4, 6).toInt()
    if (mois !in 1..12) return null
    val ym = YearMonth.of(annee, mois)
    return if (jour == 0) ym.atEndOfMonth() else if (jour <= ym.lengthOfMonth()) ym.atDay(jour) else null
}

/** Ce qu'on peut tirer d'un code lu. [dataMatrix] : un Data Matrix n'est jamais un EAN, même tout en chiffres. */
fun lireCode(brut: String, dataMatrix: Boolean = false): CodeLu? {
    val s = brut.trim()
    if (s.isEmpty()) return null
    val toutChiffres = s.all(Char::isDigit)
    if (toutChiffres && (s.length == 8 || s.length in 12..14) && !dataMatrix) {
        return CodeLu(TypeCode.EAN, gtin = s.padStart(14, '0'), brut = s)
    }
    val ai = decouperGs1(s)
    if (ai.isEmpty()) return CodeLu(TypeCode.TEXTE, brut = s)
    return CodeLu(
        TypeCode.GS1,
        gtin = ai["01"] ?: ai["02"],
        peremption = ai["17"]?.let(::dateGs1),
        fabrication = ai["11"]?.let(::dateGs1),
        lot = ai["10"]?.takeIf { it.isNotBlank() },
        serie = ai["21"]?.takeIf { it.isNotBlank() },
        brut = s,
    )
}

/* --------------------------------------------------- LA DATE ÉCRITE EN CLAIR */

private val MOIS = mapOf(
    "jan" to 1, "fev" to 2, "feb" to 2, "mar" to 3, "avr" to 4, "apr" to 4, "mai" to 5, "may" to 5,
    "jun" to 6, "juin" to 6, "jul" to 7, "juil" to 7, "aou" to 8, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
)

/**
 * Lit une péremption recopiée de la boîte : « 12/2027 », « 12-27 », « 2027-12 », « EXP 12 2027 »,
 * « DEC 2027 », « 31/12/2027 ». Sans jour, c'est le dernier jour du mois : la convention des laboratoires.
 */
fun lirePeremptionEcrite(texte: String): LocalDate? {
    val t = sansAccents(texte.lowercase())
    fun an(v: Int) = if (v < 100) 2000 + v else v
    fun fin(a: Int, m: Int) = runCatching { YearMonth.of(a, m).atEndOfMonth() }.getOrNull()
    fun jour(a: Int, m: Int, j: Int) = runCatching { LocalDate.of(a, m, j) }.getOrNull()

    Regex("(\\d{4})[-/. ](\\d{1,2})[-/. ](\\d{1,2})").find(t)?.let { m ->
        val (a, mo, j) = m.destructured
        return jour(a.toInt(), mo.toInt(), j.toInt())
    }
    Regex("(\\d{1,2})[-/. ](\\d{1,2})[-/. ](\\d{2,4})").find(t)?.let { m ->
        val (j, mo, a) = m.destructured
        return jour(an(a.toInt()), mo.toInt(), j.toInt())
    }
    Regex("(\\d{4})[-/. ](\\d{1,2})(?!\\d)").find(t)?.let { m ->
        val (a, mo) = m.destructured
        if (mo.toInt() in 1..12) return fin(a.toInt(), mo.toInt())
    }
    Regex("(\\d{1,2})[-/. ](\\d{2,4})(?!\\d)").find(t)?.let { m ->
        val (mo, a) = m.destructured
        if (mo.toInt() in 1..12) return fin(an(a.toInt()), mo.toInt())
    }
    Regex("([a-z]{3,4})[a-z]*[-/. ]*(\\d{2,4})").find(t)?.let { m ->
        val (mot, a) = m.destructured
        (MOIS[mot.take(4)] ?: MOIS[mot.take(3)])?.let { return fin(an(a.toInt()), it) }
    }
    return null
}

/* ---------------------------------------------------------- OÙ EN EST LA BOÎTE */

/** À combien de jours une péremption devient à surveiller (expiry_lead_days de l'ancien). */
const val PREAVIS_PEREMPTION = 60

enum class NiveauPeremption { BON, BIENTOT, PERIME }

data class EtatPeremption(val jours: Long, val niveau: NiveauPeremption)

fun etatPeremption(date: LocalDate?, aujourdhui: LocalDate = LocalDate.now(), preavis: Int = PREAVIS_PEREMPTION): EtatPeremption? {
    date ?: return null
    val jours = ChronoUnit.DAYS.between(aujourdhui, date)
    val niveau = when {
        jours < 0 -> NiveauPeremption.PERIME
        jours <= preavis -> NiveauPeremption.BIENTOT
        else -> NiveauPeremption.BON
    }
    return EtatPeremption(jours, niveau)
}

/** La boîte est-elle périmée le jour où cette dose est prévue (isExpired de l'ancien) ? */
val Dose.boitePerimee: Boolean get() = etatPeremption(med.peremption, date)?.niveau == NiveauPeremption.PERIME
