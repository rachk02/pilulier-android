package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Prise
import java.text.Collator
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToLong

/*
 * Le seul endroit où l'on décide « quelle prise, à quelle heure, pour qui » (store.js de l'ancien).
 * Tout est fonction pure : l'heure courante est un paramètre, pour que les tests de fenêtre
 * (à venir, c'est l'heure, en retard) ne dépendent pas de l'horloge.
 */

enum class Statut { A_VENIR, A_PRENDRE, EN_RETARD, PRIS, SAUTE }

data class Dose(
    val med: Medicament,
    val plan: Plan,
    val prise: Prise?,
    val date: LocalDate,
    val heure: LocalTime,
    val quantite: Double,
    val statut: Statut,
) {
    val creneau: String get() = creneauDe(date, heure)
    val prevu: LocalDateTime get() = LocalDateTime.of(date, heure)
    val cle: String get() = "${med.id}:$creneau"
}

fun creneauDe(date: LocalDate, heure: LocalTime): String = "${date}T${heure.format(HH_MM)}"

private val collator: Collator = Collator.getInstance(Locale.FRENCH).apply { strength = Collator.PRIMARY }
val parNom: Comparator<Medicament> = Comparator { a, b -> collator.compare(a.nom, b.nom) }

/** Le plan donne-t-il lieu à des prises ce jour-là ? Début et fin du traitement sont inclus. */
fun planTourneLe(plan: Plan, med: Medicament, date: LocalDate): Boolean {
    if (med.debut != null && date < med.debut) return false
    if (med.fin != null && date > med.fin) return false
    val ancre = plan.ancre ?: med.debut ?: date
    val n = ChronoUnit.DAYS.between(ancre, date)
    return when (plan.type) {
        TypePlan.QUOTIDIEN -> true
        /* java.time compte lundi = 1 ... dimanche = 7 ; l'ancien, dimanche = 0. */
        TypePlan.CERTAINS_JOURS -> (date.dayOfWeek.value % 7) in plan.joursSemaine
        TypePlan.INTERVALLE -> n >= 0 && n % max(1, plan.intervalleJours) == 0L
        TypePlan.CYCLE -> {
            val on = if (plan.cycleOn > 0) plan.cycleOn else 1
            val off = max(0, plan.cycleOff)
            n >= 0 && n % (on + off) < on
        }
        TypePlan.SI_BESOIN -> false
    }
}

/**
 * Toutes les prises prévues pour une date, fusionnées avec l'historique, triées par heure puis par nom.
 * Une prise sans réponse est « à prendre » pendant [fenetreMinutes] après l'heure, puis « en retard ».
 */
fun dosesDuJour(
    date: LocalDate,
    meds: List<Medicament>,
    plans: List<Plan>,
    prises: List<Prise>,
    maintenant: LocalDateTime,
    fenetreMinutes: Long = 90,
): List<Dose> {
    val prisesParCle = prises.associateBy { "${it.medId}:${it.creneau}" }
    val plansParMed = plans.filter { it.actif }.groupBy { it.medId }
    val out = mutableListOf<Dose>()
    for (med in meds) {
        if (med.archive) continue
        for (plan in plansParMed[med.id].orEmpty()) {
            if (!planTourneLe(plan, med, date)) continue
            for (h in plan.horaires) {
                val prise = prisesParCle["${med.id}:${creneauDe(date, h.heure)}"]
                val prevu = LocalDateTime.of(date, h.heure)
                val statut = when (prise?.statut) {
                    StatutEnregistre.PRIS -> Statut.PRIS
                    StatutEnregistre.SAUTE -> Statut.SAUTE
                    null -> when {
                        prevu.isAfter(maintenant) -> Statut.A_VENIR
                        ChronoUnit.MINUTES.between(prevu, maintenant) <= fenetreMinutes -> Statut.A_PRENDRE
                        else -> Statut.EN_RETARD
                    }
                }
                out += Dose(med, plan, prise, date, h.heure, h.dose, statut)
            }
        }
    }
    /* Une réponse déjà notée reste visible même si le plan a changé depuis (heures déplacées, autre
       rythme, médicament archivé) : l'historique dit ce qui a été fait, pas ce que prévoit le plan actuel. */
    val montrees = out.mapTo(HashSet()) { it.cle }
    val parId = meds.associateBy { it.id }
    val jour = date.toString()
    for (p in prises) {
        if (!p.creneau.startsWith(jour) || "${p.medId}:${p.creneau}" in montrees) continue
        val med = parId[p.medId] ?: continue
        val heure = runCatching { LocalTime.parse(p.creneau.substringAfter('T')) }.getOrNull() ?: continue
        val plan = plansParMed[med.id]?.firstOrNull() ?: Plan(id = p.planId, medId = med.id, profilId = med.profilId)
        val statut = if (p.statut == StatutEnregistre.PRIS) Statut.PRIS else Statut.SAUTE
        out += Dose(med, plan, p, date, heure, p.dose, statut)
    }
    return out.sortedWith(compareBy<Dose> { it.heure }.thenBy(parNom) { it.med })
}

data class Groupe(val heure: LocalTime, val doses: List<Dose>)

fun groupesParHeure(doses: List<Dose>): List<Groupe> =
    doses.groupBy { it.heure }.toSortedMap().map { (h, l) -> Groupe(h, l) }

enum class EtatRepere { MAINTENANT, RETARD, SUIVANT }

data class Repere(val heure: LocalTime, val etat: EtatRepere)

/*
 * Le repère dit quoi faire, pas ce qui est fait (today.js, repereDuJour) : c'est l'heure, sinon le
 * dernier créneau en retard, sinon le prochain. Une journée finie n'en a pas.
 */
fun repereDuJour(groupes: List<Groupe>): Repere? {
    groupes.firstOrNull { g -> g.doses.any { it.statut == Statut.A_PRENDRE } }
        ?.let { return Repere(it.heure, EtatRepere.MAINTENANT) }
    groupes.lastOrNull { g -> g.doses.any { it.statut == Statut.EN_RETARD } }
        ?.let { return Repere(it.heure, EtatRepere.RETARD) }
    groupes.firstOrNull { g -> g.doses.any { it.statut == Statut.A_VENIR } }
        ?.let { return Repere(it.heure, EtatRepere.SUIVANT) }
    return null
}

data class Prochaine(val dose: Dose, val memeHeure: List<Dose>)

/** La prochaine prise sans réponse, cherchée sur les jours fournis (alarm.js, nextDose). */
fun prochaineDose(jours: List<List<Dose>>, maintenant: LocalDateTime): Prochaine? {
    for (doses in jours) {
        val l = doses.filter { it.prevu.isAfter(maintenant) && it.prise == null }.sortedBy { it.prevu }
        if (l.isNotEmpty()) return Prochaine(l.first(), l.filter { it.prevu == l.first().prevu })
    }
    return null
}

/* ------------------------------------------------------------------ STOCK */

/** Consommation moyenne par jour, toutes prises du médicament confondues. */
fun consommationJournaliere(plans: List<Plan>): Double {
    var total = 0.0
    for (p in plans.filter { it.actif }) {
        val parOccurrence = p.horaires.sumOf { it.dose }
        total += when (p.type) {
            TypePlan.QUOTIDIEN -> parOccurrence
            TypePlan.CERTAINS_JOURS -> parOccurrence * p.joursSemaine.size / 7.0
            TypePlan.INTERVALLE -> parOccurrence / max(1, p.intervalleJours)
            TypePlan.CYCLE -> {
                val on = if (p.cycleOn > 0) p.cycleOn else 1
                parOccurrence * on / max(1, on + max(0, p.cycleOff))
            }
            TypePlan.SI_BESOIN -> 0.0
        }
    }
    return (total * 1000).roundToLong() / 1000.0
}

/** Jours de traitement couverts par le stock ; nul si le stock n'est pas suivi ou rien n'est consommé. */
fun joursRestants(med: Medicament, plans: List<Plan>): Int? {
    val parJour = consommationJournaliere(plans)
    if (parJour <= 0.0 || med.stock == null) return null
    return floor(med.stock / parJour).toInt()
}

fun stockBas(med: Medicament, plans: List<Plan>): Boolean {
    val stock = med.stock ?: return false
    val j = joursRestants(med, plans)
    return (med.seuilAlerte != null && stock <= med.seuilAlerte) || (j != null && j <= 5)
}

/** Jamais négatif, arrondi au centième : un demi-comprimé reste un demi-comprimé. */
fun stockApres(stock: Double, delta: Double): Double =
    (max(0.0, stock + delta) * 100).roundToLong() / 100.0

/**
 * Ce qu'un changement de statut fait au stock (markTaken, markSkipped, clearIntake de l'ancien).
 * [apres] nul = la réponse est annulée. Rend nul quand le stock ne bouge pas.
 */
fun deltaStock(
    avant: StatutEnregistre?,
    apres: StatutEnregistre?,
    dose: Double,
    stockAuto: Boolean,
    stockSuivi: Boolean,
): Double? {
    if (!stockAuto || !stockSuivi) return null
    return when {
        apres == StatutEnregistre.PRIS && avant != StatutEnregistre.PRIS -> -dose
        apres != StatutEnregistre.PRIS && avant == StatutEnregistre.PRIS -> dose
        else -> null
    }
}

/* ------------------------------------------------------------ OBSERVANCE */

enum class EtatJour { COMPLET, PARTIEL, MANQUE, VIDE, A_VENIR }

fun etatDuJour(doses: List<Dose>): EtatJour {
    if (doses.isEmpty()) return EtatJour.VIDE
    val prises = doses.count { it.statut == Statut.PRIS }
    val enAttente = doses.count { it.statut == Statut.A_VENIR || it.statut == Statut.A_PRENDRE }
    return when {
        enAttente == doses.size -> EtatJour.A_VENIR
        prises == doses.size -> EtatJour.COMPLET
        prises == 0 -> EtatJour.MANQUE
        else -> EtatJour.PARTIEL
    }
}

/** Série de journées complètes jusqu'à aujourd'hui ; un jour sans prise prévue ne la casse pas. */
fun serieSansOubli(aujourdhui: LocalDate, dosesDe: (LocalDate) -> List<Dose>): Int {
    var n = 0
    for (i in 1..365) {
        when (etatDuJour(dosesDe(aujourdhui.minusDays(i.toLong())))) {
            EtatJour.COMPLET -> n++
            EtatJour.VIDE -> continue
            else -> break
        }
    }
    if (etatDuJour(dosesDe(aujourdhui)) == EtatJour.COMPLET) n++
    return n
}

data class Observance(val prises: Int, val sautees: Int, val oubliees: Int, val total: Int) {
    /** En pour cent ; nul tant que rien n'est jugeable. */
    val taux: Int? get() = if (total > 0) Math.round(prises * 100f / total) else null
}

/**
 * Observance sur N jours, aujourd'hui compris (store.js, adherence). Une prise à venir ou dans sa
 * fenêtre n'est pas encore jugeable : elle ne compte ni pour ni contre.
 */
fun observance(aujourdhui: LocalDate, jours: Int, dosesDe: (LocalDate) -> List<Dose>): Observance {
    var prises = 0; var sautees = 0; var oubliees = 0; var total = 0
    for (i in jours - 1 downTo 0) {
        for (d in dosesDe(aujourdhui.minusDays(i.toLong()))) {
            if (d.statut == Statut.A_VENIR || d.statut == Statut.A_PRENDRE) continue
            total++
            when (d.statut) {
                Statut.PRIS -> prises++
                Statut.SAUTE -> sautees++
                else -> oubliees++
            }
        }
    }
    return Observance(prises, sautees, oubliees, total)
}

/**
 * Le créneau que montre le mode simple (simple.js, currentGroup) : parmi ceux qui ont encore une prise sans
 * réponse, le dernier déjà arrivé, sinon le prochain. Nul quand la journée n'a plus rien à faire.
 */
fun creneauDuMoment(doses: List<Dose>, maintenant: LocalTime): Groupe? {
    val enAttente = groupesParHeure(doses).filter { g -> g.doses.any { it.prise == null } }
    return enAttente.lastOrNull { it.heure <= maintenant } ?: enAttente.firstOrNull()
}
