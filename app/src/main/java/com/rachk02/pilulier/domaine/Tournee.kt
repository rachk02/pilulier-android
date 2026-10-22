package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Profil
import java.time.LocalDateTime

/*
 * La tournée : pour un aidant ou un soignant qui suit plusieurs personnes, ce qui reste à donner,
 * toutes personnes confondues. D'abord ce qui est en retard, puis ce qui est à l'heure, puis ce qui
 * vient dans les heures suivantes. Une personne sans rien à faire n'y figure pas.
 */

/** Ce qu'on regarde devant soi : au-delà, ce n'est plus la tournée en cours. */
const val HORIZON_TOURNEE_H = 3L

/** Jusqu'où une prise sans réponse compte encore comme à rattraper. */
const val RETARD_TOURNEE_H = 12L

data class Passage(val profil: Profil, val doses: List<Dose>) {
    val retard: Int get() = doses.count { it.statut == Statut.EN_RETARD }
}

fun tournee(c: Carnets, maintenant: LocalDateTime, horizonHeures: Long = HORIZON_TOURNEE_H): List<Passage> {
    val limite = maintenant.plusHours(horizonHeures)
    val ordre = mapOf(Statut.EN_RETARD to 0, Statut.A_PRENDRE to 1, Statut.A_VENIR to 2)
    return c.profils.filter { !it.archive }.mapNotNull { p ->
        /* La veille aussi, mais seulement ses dernières heures : une prise de 23 h 30 encore en retard à
           minuit dix reste à donner ; celle de la veille au matin est passée, pas en retard. */
        val depuis = maintenant.minusHours(RETARD_TOURNEE_H)
        val doses = listOf(maintenant.toLocalDate().minusDays(1), maintenant.toLocalDate())
            .flatMap { c.dosesDe(p.id, it, maintenant) }
            .filter { d ->
                d.prise == null && !d.prevu.isBefore(depuis) && when (d.statut) {
                    Statut.EN_RETARD, Statut.A_PRENDRE -> true
                    Statut.A_VENIR -> !d.prevu.isAfter(limite)
                    else -> false
                }
            }
            .sortedWith(compareBy<Dose> { ordre[it.statut] ?: 3 }.thenBy { it.prevu })
        if (doses.isEmpty()) null else Passage(p, doses)
    }.sortedWith(compareByDescending<Passage> { it.retard }.thenBy { it.doses.first().prevu })
}
