package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Prise
import com.rachk02.pilulier.donnees.Profil
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/*
 * Ce que le téléphone doit faire sonner (native.js, prochainesPrises). Le moteur d'occurrences reste la
 * seule source : rien n'est recalculé à côté, donc les rappels ne peuvent pas diverger de l'écran.
 *
 * Une alarme par créneau (profil, jour, heure), pas une par médicament : trois comprimés à 8 h font un
 * seul réveil qui les nomme tous. L'ancienne coque en posait une par prise, et elles s'écrasaient.
 */
data class Creneau(val profil: Profil, val date: LocalDate, val heure: LocalTime, val doses: List<Dose>) {
    val quand: LocalDateTime get() = LocalDateTime.of(date, heure)
    /** Identifie le créneau partout : alarme, notification, écran de rappel. */
    val cle: String get() = cleDe(profil.id, date, heure)
}

fun cleDe(profilId: Long, date: LocalDate, heure: LocalTime) = "$profilId|$date|${heure.format(HH_MM)}"

/** Ce qu'il faut pour calculer les rappels de tous les carnets à la fois. */
data class Carnets(
    val profils: List<Profil>,
    val meds: List<Medicament>,
    val plans: List<Plan>,
    val prises: List<Prise>,
    val fenetreMinutes: Long = 90,
) {
    fun dosesDe(profilId: Long, date: LocalDate, maintenant: LocalDateTime): List<Dose> =
        dosesDuJour(date, meds.filter { it.profilId == profilId }, plans.filter { it.profilId == profilId },
            prises.filter { it.profilId == profilId }, maintenant, fenetreMinutes)

    /** Le créneau tel qu'il est maintenant, réduit aux prises encore sans réponse ; nul s'il n'en reste aucune. */
    fun creneau(profilId: Long, date: LocalDate, heure: LocalTime, maintenant: LocalDateTime): Creneau? {
        val p = profils.firstOrNull { it.id == profilId } ?: return null
        val doses = dosesDe(profilId, date, maintenant).filter { it.heure == heure && it.prise == null }
        return if (doses.isEmpty()) null else Creneau(p, date, heure, doses)
    }
}

/**
 * Les prochains créneaux à faire sonner, tous profils confondus : le père et la mère peuvent avoir chacun
 * leur traitement, et le rappel doit sonner pour les deux. Trois jours d'avance suffisent : chaque réveil
 * réarme la suite.
 */
fun prochainesAlarmes(c: Carnets, maintenant: LocalDateTime, horizonJours: Int = 3, max: Int = 24): List<Creneau> {
    val limite = maintenant.plusSeconds(30)
    val out = mutableListOf<Creneau>()
    for (p in c.profils.filter { !it.archive }) {
        for (j in 0..horizonJours) {
            val date = maintenant.toLocalDate().plusDays(j.toLong())
            c.dosesDe(p.id, date, maintenant)
                .filter { it.prise == null && it.prevu.isAfter(limite) }
                .groupBy { it.heure }
                .forEach { (h, l) -> out += Creneau(p, date, h, l) }
        }
    }
    return out.sortedWith(compareBy<Creneau> { it.quand }.thenBy { it.profil.id }).take(max)
}

/**
 * Les créneaux dont l'heure est passée mais qui sont encore dans leur fenêtre, sans réponse. Après un
 * redémarrage ou un changement d'heure, ils sonnent tout de suite : un téléphone éteint à 8 h et rallumé
 * à 8 h 20 doit encore rappeler la prise de 8 h.
 */
fun creneauxEnCours(c: Carnets, maintenant: LocalDateTime): List<Creneau> =
    c.profils.filter { !it.archive }.flatMap { p ->
        val aujourdhui = maintenant.toLocalDate()
        /* La veille aussi : une prise de 23 h 30 est encore dans sa fenêtre à minuit dix. */
        listOf(aujourdhui.minusDays(1), aujourdhui).flatMap { date ->
            c.dosesDe(p.id, date, maintenant)
                .filter { it.prise == null && it.statut == Statut.A_PRENDRE }
                .groupBy { it.heure }
                .map { (h, l) -> Creneau(p, date, h, l) }
        }
    }.sortedBy { it.quand }

/** Combien de temps un rappel garde un sens : jusqu'à la fin de sa fenêtre. */
fun dureeRestante(cr: Creneau, maintenant: LocalDateTime, fenetreMinutes: Long): Long =
    (fenetreMinutes * 60_000 - ChronoUnit.MILLIS.between(cr.quand, maintenant)).coerceAtLeast(60_000)
