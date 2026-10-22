package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Profil
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.max

/*
 * Le traitement en calendrier (.ics, RFC 5545 ; ics.js de l'ancien) : une série d'événements par heure
 * de prise, avec une alerte à l'heure, à importer dans l'agenda du téléphone. C'est un filet de
 * sécurité en plus des rappels du Pilulier, géré par l'agenda lui-même.
 *
 * Les heures sont « flottantes » (sans fuseau) : 8 h reste 8 h là où se trouve le téléphone. Un cycle
 * (21 jours de prise, 7 de pause) n'a pas d'équivalent direct : chaque jour de prise du cycle devient
 * sa propre série, répétée tous les « prise + pause » jours. L'ancien l'approchait par tous les jours.
 */

private val JOUR_ICS = listOf("SU", "MO", "TU", "WE", "TH", "FR", "SA")
private val AAAAMMJJ: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")

/** Une ligne d'au plus 75 octets, les suivantes commençant par une espace (RFC 5545, 3.1). */
private fun plier(ligne: String): String {
    val b = StringBuilder()
    var octets = 0
    for (c in ligne) {
        val n = c.toString().toByteArray(Charsets.UTF_8).size
        if (octets + n > 74) { b.append("\r\n "); octets = 1 }
        b.append(c); octets += n
    }
    return b.toString()
}

private fun echapper(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\r\n", "\\n").replace("\n", "\\n")

data class Agenda(val texte: String, val evenements: Int)

fun agendaIcs(
    profil: Profil, meds: List<Medicament>, plansDe: (Long) -> List<Plan>, unite: (Forme) -> String,
    aujourdhui: LocalDate = LocalDate.now(), maintenant: ZonedDateTime = ZonedDateTime.now(ZoneOffset.UTC),
): Agenda {
    val l = mutableListOf(
        "BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//Pilulier//Traitement//FR", "CALSCALE:GREGORIAN", "METHOD:PUBLISH",
        plier("X-WR-CALNAME:" + echapper("Traitement de ${profil.nom}")),
    )
    val horodatage = maintenant.withZoneSameInstant(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"))
    var n = 0
    for (m in meds.filter { !it.archive }) {
        for (p in plansDe(m.id).filter { it.actif && it.type != TypePlan.SI_BESOIN }) {
            val debut = m.debut ?: aujourdhui
            val ancre = p.ancre ?: debut
            val fin = m.fin?.let { ";UNTIL=" + it.format(AAAAMMJJ) + "T235959" } ?: ""
            /* Chaque série : son premier jour et sa règle. */
            val series: List<Pair<LocalDate, String>> = when (p.type) {
                TypePlan.QUOTIDIEN -> listOf(debut to "FREQ=DAILY")
                TypePlan.CERTAINS_JOURS -> {
                    val jours = p.joursSemaine.sorted().map { JOUR_ICS[it] }
                    if (jours.isEmpty()) emptyList() else listOf(debut to "FREQ=WEEKLY;BYDAY=" + jours.joinToString(","))
                }
                TypePlan.INTERVALLE -> {
                    val pas = max(1, p.intervalleJours)
                    /* Le premier jour de prise à partir du début, sur la cadence de l'ancre. */
                    val ecart = java.time.temporal.ChronoUnit.DAYS.between(ancre, debut).let { ((it % pas) + pas) % pas }
                    listOf(debut.plusDays(if (ecart == 0L) 0 else pas - ecart) to "FREQ=DAILY;INTERVAL=$pas")
                }
                TypePlan.CYCLE -> {
                    val on = if (p.cycleOn > 0) p.cycleOn else 1
                    val periode = on + max(0, p.cycleOff)
                    (0 until on).map { k -> ancre.plusDays(k.toLong()) to "FREQ=DAILY;INTERVAL=$periode" }
                }
                TypePlan.SI_BESOIN -> emptyList()
            }
            for (h in p.horaires) {
                val titre = listOf(m.nom, m.dosage).filter { it.isNotBlank() }.joinToString(" ") +
                    " · ${formatDose(h.dose)} ${unite(m.forme)}"
                val description = listOfNotNull(
                    "Pour : ${profil.nom}", m.consignes.takeIf { it.isNotBlank() }, m.dci.takeIf { it.isNotBlank() }?.let { "Substance : $it" },
                    m.notes.takeIf { it.isNotBlank() }, "", "Rappel du Pilulier.",
                ).joinToString("\n")
                series.forEachIndexed { i, (jour, regle) ->
                    l += "BEGIN:VEVENT"
                    l += "UID:pilulier-${profil.id}-${m.id}-${p.id}-${h.texte.replace(":", "")}-$i@pilulier"
                    l += "DTSTAMP:$horodatage"
                    l += "DTSTART:${jour.format(AAAAMMJJ)}T${h.texte.replace(":", "")}00"
                    l += "DURATION:PT15M"
                    l += "RRULE:$regle$fin"
                    l += plier("SUMMARY:" + echapper(titre))
                    l += plier("DESCRIPTION:" + echapper(description))
                    l += "CATEGORIES:SANTE,MEDICAMENT"
                    l += listOf("BEGIN:VALARM", "ACTION:DISPLAY", "TRIGGER:PT0M", plier("DESCRIPTION:" + echapper(titre)), "END:VALARM")
                    l += "END:VEVENT"
                    n++
                }
            }
        }
    }
    l += "END:VCALENDAR"
    return Agenda(l.joinToString("\r\n") + "\r\n", n)
}
