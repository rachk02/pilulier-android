package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Mesure
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Symptome
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/* Les calculs de l'onglet Suivi (suivi.js et store.js de l'ancien), tous purs. */

private fun jugeable(d: Dose) = d.statut != Statut.A_VENIR && d.statut != Statut.A_PRENDRE

/**
 * Les valeurs à écrire le long d'un axe : des pas ronds (1, 2, 2,5, 5 et leurs dizaines), trois à cinq
 * entre [min] et [max]. Un axe sans chiffres ne dit pas de combien on s'écarte.
 */
fun graduations(min: Double, max: Double, voulues: Int = 4): List<Double> {
    if (max <= min) return listOf(min)
    val brut = (max - min) / voulues
    val puissance = Math.pow(10.0, floor(Math.log10(brut)))
    val pas = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * puissance }.first { it >= brut }
    val debut = ceil(min / pas - 1e-9) * pas
    return generateSequence(debut) { it + pas }.takeWhile { it <= max + 1e-9 }.map { (it / pas).roundToInt() * pas }.toList()
}

/** Un nombre d'axe : entier sans virgule, sinon une décimale à la française. */
fun texteAxe(v: Double): String =
    if (abs(v - v.roundToInt()) < 1e-6) v.roundToInt().toString() else String.format(java.util.Locale.FRENCH, "%.1f", v)

/** Un jour de la série : ce qui était prévu, ce qui était jugeable, ce qui a été pris. */
data class JourObservance(val date: LocalDate, val prevues: Int, val jugees: Int, val prises: Int) {
    val taux: Int? get() = if (jugees > 0) (prises * 100f / jugees).roundToInt() else null
}

fun serieObservance(aujourdhui: LocalDate, jours: Int, dosesDe: (LocalDate) -> List<Dose>): List<JourObservance> =
    (jours - 1 downTo 0).map { i ->
        val d = aujourdhui.minusDays(i.toLong())
        val l = dosesDe(d)
        val j = l.filter(::jugeable)
        JourObservance(d, l.size, j.size, j.count { it.statut == Statut.PRIS })
    }

/** Un point de ponctualité : l'heure prévue (en heures décimales) et l'écart en minutes. */
data class Ecart(val heure: Double, val minutes: Int)

/*
 * Deux carnets peuvent afficher 100 % sans se ressembler : l'un prend à l'heure, l'autre trois heures
 * plus tard. Au-delà d'une demi-journée, ce n'est plus un retard mais une saisie après coup : la garder
 * écraserait toute l'échelle.
 */
fun ecartsDePrise(
    aujourdhui: LocalDate, jours: Int, dosesDe: (LocalDate) -> List<Dose>, zone: ZoneId = ZoneId.systemDefault(),
): List<Ecart> = (jours - 1 downTo 0).flatMap { i ->
    dosesDe(aujourdhui.minusDays(i.toLong())).mapNotNull { d ->
        val quand = d.prise?.priseA ?: return@mapNotNull null
        if (d.statut != Statut.PRIS) return@mapNotNull null
        val prevu = d.prevu.atZone(zone).toInstant()
        val ecart = ChronoUnit.MINUTES.between(prevu, Instant.ofEpochMilli(quand))
        if (abs(ecart) > 720) null else Ecart(d.heure.hour + d.heure.minute / 60.0, ecart.toInt())
    }
}

data class ObservanceMedicament(val med: Medicament, val prises: Int, val total: Int) {
    val taux: Int get() = if (total > 0) (prises * 100f / total).roundToInt() else 0
}

/** La fiabilité par médicament, le moins bien suivi en premier. */
fun observanceParMedicament(
    aujourdhui: LocalDate, jours: Int, dosesDe: (LocalDate) -> List<Dose>,
): List<ObservanceMedicament> {
    val parMed = linkedMapOf<Long, Pair<Medicament, IntArray>>()
    for (i in jours - 1 downTo 0) {
        for (d in dosesDe(aujourdhui.minusDays(i.toLong())).filter(::jugeable)) {
            val e = parMed.getOrPut(d.med.id) { d.med to IntArray(2) }
            e.second[1]++
            if (d.statut == Statut.PRIS) e.second[0]++
        }
    }
    return parMed.values.map { (m, c) -> ObservanceMedicament(m, c[0], c[1]) }.sortedBy { it.taux }
}

/* ------------------------------------------------------------ STOCK */

data class EtatStock(
    val med: Medicament,
    val parJour: Double,
    val restants: Int?,
    val rupture: LocalDate?,
    val urgent: Boolean,
)

/** L'approvisionnement de chaque traitement consommé, le plus urgent d'abord (store.js, supplyStatus). */
fun etatsDuStock(
    meds: List<Medicament>, plansDe: (Long) -> List<Plan>, aujourdhui: LocalDate, delaiJours: Int = 7,
): List<EtatStock> = meds.filter { !it.archive }.mapNotNull { m ->
    val parJour = consommationJournaliere(plansDe(m.id))
    if (parJour <= 0.0) return@mapNotNull null
    val restants = floor((m.stock ?: 0.0) / parJour).toInt()
    EtatStock(m, parJour, restants, aujourdhui.plusDays(restants.toLong()), restants <= delaiJours)
}.sortedBy { it.restants ?: Int.MAX_VALUE }

data class ARacheter(val med: Medicament, val besoin: Int, val boites: Int, val cout: Double?)

data class ListePharmacie(val articles: List<ARacheter>, val total: Double, val jours: Int)

/** Ce qu'il faut racheter pour couvrir N jours, boîte de 30 par défaut, arrondi à la boîte supérieure. */
fun listePharmacie(etats: List<EtatStock>, jours: Int): ListePharmacie {
    var total = 0.0
    val articles = etats.mapNotNull { e ->
        val besoin = ceil(e.parJour * jours - (e.med.stock ?: 0.0)).toInt().coerceAtLeast(0)
        if (besoin == 0) return@mapNotNull null
        val boite = (e.med.qteBoite ?: 30.0).takeIf { it > 0 } ?: 30.0
        val boites = ceil(besoin / boite).toInt()
        val cout = e.med.prixBoite?.takeIf { it > 0 }?.let { it * boites }
        if (cout != null) total += cout
        ARacheter(e.med, besoin, boites, cout)
    }
    return ListePharmacie(articles, total, jours)
}

/* ------------------------------------------------------------ RESSENTI */

data class BilanSymptome(val cle: String, val fois: Int, val dernier: Long, val intensiteMax: Int)

fun bilanSymptomes(symptomes: List<Symptome>, depuis: Long): List<BilanSymptome> =
    symptomes.filter { it.le >= depuis }.groupBy { it.cle }.map { (cle, l) ->
        BilanSymptome(cle, l.size, l.maxOf { it.le }, l.maxOf { it.intensite })
    }.sortedByDescending { it.fois }

/* ------------------------------------------------------------ CONSTANTES */

/** « 74,3 » : la précision de l'appareil, et la virgule française. */
fun nombreMesure(v: Double?, decimales: Int): String {
    if (v == null) return ""
    var t = String.format(java.util.Locale.ROOT, "%.${decimales}f", v)
    if (decimales > 0) t = t.trimEnd('0').trimEnd('.')
    return t.replace('.', ',')
}

/** « 130/82 · 77 bpm », « 4/10 », « 1,1 g/L » ou, [mmol] demandé, « 6,1 mmol/L ». */
fun formatMesure(m: Mesure, mmol: Boolean = false): String = when (m.type) {
    TypeMesure.TENSION -> "${nombreMesure(m.v1, 0)}/${nombreMesure(m.v2, 0)}" +
        (m.v3?.let { " · ${nombreMesure(it, 0)} bpm" } ?: "")
    TypeMesure.DOULEUR -> "${nombreMesure(m.v1, 0)}/10"
    else -> "${nombreAffiche(m.type, m.v1, mmol)} ${uniteAffichee(m.type, mmol)}"
}
