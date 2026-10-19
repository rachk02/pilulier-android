package com.rachk02.pilulier.domaine

/*
 * Ce que le téléphone dit à voix haute (speech.js de l'ancien). Une personne de plus de soixante-cinq ans
 * entend mieux qu'elle ne lit un écran à bout de bras : à l'heure de la prise, le téléphone annonce ce qu'il
 * faut avaler. Les phrases sont écrites pour l'oreille : les heures et les doses en toutes lettres, les
 * unités en entier, sinon la synthèse lit « m g ».
 */

private val HEURES = listOf("minuit", "une heure", "deux heures", "trois heures", "quatre heures", "cinq heures",
    "six heures", "sept heures", "huit heures", "neuf heures", "dix heures", "onze heures", "midi",
    "treize heures", "quatorze heures", "quinze heures", "seize heures", "dix-sept heures", "dix-huit heures",
    "dix-neuf heures", "vingt heures", "vingt et une heures", "vingt-deux heures", "vingt-trois heures")

fun heureEnMots(h: java.time.LocalTime): String {
    val base = HEURES[h.hour]
    return when (h.minute) {
        0 -> base
        15 -> "$base et quart"
        30 -> "$base et demie"
        else -> "$base ${h.minute}"
    }
}

/* L'unité dite, au singulier et au pluriel, et son genre : « une gélule », « un comprimé ». */
private data class Mot(val singulier: String, val pluriel: String, val feminin: Boolean)

private fun motDe(f: Forme) = when (f) {
    Forme.COMPRIME -> Mot("comprimé", "comprimés", false)
    Forme.GELULE -> Mot("gélule", "gélules", true)
    Forme.SIROP -> Mot("millilitre", "millilitres", false)
    Forme.GOUTTES -> Mot("goutte", "gouttes", true)
    Forme.INJECTION -> Mot("injection", "injections", true)
    Forme.INHALATEUR -> Mot("bouffée", "bouffées", true)
    Forme.PATCH -> Mot("patch", "patchs", false)
    Forme.SACHET -> Mot("sachet", "sachets", false)
    Forme.SUPPOSITOIRE -> Mot("suppositoire", "suppositoires", false)
    Forme.CREME -> Mot("application", "applications", true)
}

private val NOMBRES = listOf("zéro", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix")

/** « un demi-comprimé », « une gélule », « quatre gouttes », « un comprimé et demi ». */
fun doseEnMots(n: Double, f: Forme): String {
    val m = motDe(f)
    val un = if (m.feminin) "une" else "un"
    val entier = kotlin.math.floor(n).toInt()
    val reste = ((n - entier) * 100).let { kotlin.math.round(it).toInt() }
    fun nombre(k: Int) = if (k == 1) un else NOMBRES.getOrNull(k) ?: k.toString()
    return when {
        entier == 0 && reste == 50 -> "$un demi-${m.singulier}"
        entier == 0 && reste == 25 -> "un quart de ${m.singulier}"
        entier == 0 && reste == 75 -> "trois quarts de ${m.singulier}"
        reste == 0 -> "${nombre(entier)} ${if (entier > 1) m.pluriel else m.singulier}"
        reste == 50 -> "${nombre(entier)} ${if (entier > 1) m.pluriel else m.singulier} et ${if (m.feminin) "demie" else "demi"}"
        else -> "${formatDose(n)} ${m.pluriel}"
    }
}

/** « 500 mg » devient « 500 milligrammes ». */
fun dosageDit(s: String): String = s
    .replace(Regex("(?i)\\bmg\\b"), "milligrammes")
    .replace(Regex("(?i)\\bmcg\\b|µg"), "microgrammes")
    .replace(Regex("(?i)\\bml\\b"), "millilitres")
    .replace(Regex("\\bUI\\b"), "unités")
    .replace(Regex("(?i)\\bg\\b"), "grammes")

private fun repasDit(r: Repas) = when (r) {
    Repas.PEU_IMPORTE -> ""
    Repas.AVANT -> ", avant le repas"
    Repas.PENDANT -> ", pendant le repas"
    Repas.APRES -> ", après le repas"
    Repas.A_JEUN -> ", à jeun"
}

private fun doseDite(d: Dose): String =
    "${doseEnMots(d.quantite, d.med.forme)} de ${d.med.nom}" +
        (if (d.med.dosage.isNotBlank()) ", ${dosageDit(d.med.dosage)}" else "") + repasDit(d.med.repas)

/** L'annonce de l'écran de rappel ; le prénom n'est dit que s'il y a plusieurs carnets. */
fun phraseRappel(cr: Creneau, plusieurs: Boolean): String {
    val l = mutableListOf("Il est ${heureEnMots(cr.heure)}.")
    if (plusieurs) l += "${cr.profil.nom}, c'est l'heure de vos médicaments."
    cr.doses.forEach { l += doseDite(it).replaceFirstChar { c -> c.uppercase() } + "." }
    if (cr.doses.size > 1) l += "En tout, ${NOMBRES.getOrNull(cr.doses.size) ?: cr.doses.size} médicaments."
    return l.joinToString(" ")
}

/** La phrase d'une seule prise, pour « Écouter la consigne ». */
fun phraseDose(d: Dose): String = "À ${heureEnMots(d.heure)} : ${doseDite(d)}."
