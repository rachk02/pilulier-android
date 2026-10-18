package com.rachk02.pilulier.donnees

import androidx.room.withTransaction
import com.rachk02.pilulier.domaine.Dose
import com.rachk02.pilulier.domaine.StatutEnregistre
import com.rachk02.pilulier.domaine.deltaStock
import com.rachk02.pilulier.domaine.stockApres
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Les réglages dont cette première tranche a besoin, avec les valeurs par défaut de l'ancien. */
data class Reglages(
    val profilActif: Long? = null,
    val accueilli: Boolean = false,
    /** Au-delà, une prise sans réponse est comptée en retard. */
    val fenetreMinutes: Long = 90,
    /** Décompter le stock à chaque prise. */
    val stockAuto: Boolean = true,
) {
    companion object {
        const val PROFIL_ACTIF = "profil_actif"
        const val ACCUEILLI = "accueilli"
        const val FENETRE = "fenetre_rappel_min"
        const val STOCK_AUTO = "stock_auto"

        fun depuis(lignes: List<Reglage>): Reglages {
            val m = lignes.associate { it.cle to it.valeur }
            val d = Reglages()
            return Reglages(
                profilActif = m[PROFIL_ACTIF]?.toLongOrNull(),
                accueilli = m[ACCUEILLI]?.toBooleanStrictOrNull() ?: d.accueilli,
                fenetreMinutes = m[FENETRE]?.toLongOrNull() ?: d.fenetreMinutes,
                stockAuto = m[STOCK_AUTO]?.toBooleanStrictOrNull() ?: d.stockAuto,
            )
        }
    }
}

/*
 * Le dépôt écrit ; le domaine décide. Toute écriture qui touche à la fois une prise et un stock passe
 * par une transaction, pour qu'un comprimé ne soit jamais décompté sans que la prise soit notée.
 */
class Depot(private val base: BaseDePilulier) {

    val reglages: Flow<Reglages> = base.reglages().observer().map(Reglages::depuis)
    val profils: Flow<List<Profil>> = base.profils().observer()

    fun medicaments(profilId: Long) = base.medicaments().observer(profilId)
    fun plans(profilId: Long) = base.plans().observer(profilId)
    fun prises(profilId: Long) = base.prises().observer(profilId)

    suspend fun regler(cle: String, valeur: String) = base.reglages().ecrire(Reglage(cle, valeur))

    /* --------------------------------------------------------------- PROFILS */

    suspend fun creerProfil(nom: String, relation: String): Long {
        val id = base.profils().inserer(Profil(nom = nom.trim(), relation = relation))
        regler(Reglages.PROFIL_ACTIF, id.toString())
        return id
    }

    suspend fun renommerProfil(id: Long, nom: String, relation: String) {
        val p = base.profils().parId(id) ?: return
        base.profils().maj(p.copy(nom = nom.trim(), relation = relation))
    }

    suspend fun terminerAccueil() = regler(Reglages.ACCUEILLI, "true")

    /**
     * Dépose les exemples choisis dans un carnet existant, ou crée le profil « Exemple » quand il
     * n'y en a aucun. Jamais appelé sans un geste de l'utilisateur.
     */
    suspend fun chargerExemple(profilId: Long?, choix: Set<String>, aujourdhui: LocalDate = LocalDate.now()) {
        base.withTransaction {
            val cible = profilId ?: base.profils().inserer(EXEMPLE_PROFIL).also {
                regler(Reglages.PROFIL_ACTIF, it.toString())
            }
            for (e in EXEMPLE_MEDICAMENTS.filter { it.med.nom in choix }) {
                val med = e.med.copy(
                    profilId = cible, debut = aujourdhui,
                    fin = e.finApresJours?.let { aujourdhui.plusDays(it) },
                )
                val id = base.medicaments().inserer(med)
                base.plans().inserer(listOf(Plan(medId = id, profilId = cible, horaires = e.horaires,
                    ancre = aujourdhui)))
            }
        }
    }

    /* ----------------------------------------------------------- MEDICAMENTS */

    /** Enregistre un médicament et remplace intégralement ses plans ; l'historique des prises reste. */
    suspend fun enregistrerMedicament(med: Medicament, plans: List<Plan>): Long = base.withTransaction {
        val id = if (med.id == 0L) base.medicaments().inserer(med)
        else med.id.also { base.medicaments().maj(med) }
        base.plans().supprimerDuMedicament(id)
        base.plans().inserer(plans.map {
            it.copy(id = 0, medId = id, profilId = med.profilId,
                ancre = it.ancre ?: med.debut ?: LocalDate.now())
        })
        id
    }

    suspend fun medicament(id: Long) = base.medicaments().parId(id)
    suspend fun plansDe(medId: Long) = base.plans().duMedicament(medId)

    /** Les plans, les prises et les mouvements de stock partent avec lui (clés en cascade). */
    suspend fun supprimerMedicament(id: Long) = base.medicaments().supprimer(id)

    /* ---------------------------------------------------------------- PRISES */

    suspend fun marquerPris(dose: Dose, quand: LocalDateTime = LocalDateTime.now(), stockAuto: Boolean) =
        repondre(dose, StatutEnregistre.PRIS, quand, stockAuto)

    suspend fun marquerSaute(dose: Dose, stockAuto: Boolean) =
        repondre(dose, StatutEnregistre.SAUTE, null, stockAuto)

    suspend fun annuler(dose: Dose, stockAuto: Boolean) = repondre(dose, null, null, stockAuto)

    private suspend fun repondre(
        dose: Dose, statut: StatutEnregistre?, quand: LocalDateTime?, stockAuto: Boolean,
    ) = base.withTransaction {
        /* Relire en base : l'écran peut avoir une image en retard d'un appui. */
        val avant = base.prises().trouver(dose.med.id, dose.creneau)
        val med = base.medicaments().parId(dose.med.id) ?: return@withTransaction
        if (statut == null) {
            avant?.let { base.prises().supprimer(it.id) }
        } else {
            base.prises().ecrire(Prise(
                id = avant?.id ?: 0, profilId = med.profilId, medId = med.id, planId = dose.plan.id,
                creneau = dose.creneau, prevuA = millis(dose.prevu), statut = statut,
                priseA = quand?.let(::millis), dose = dose.quantite,
            ))
        }
        val delta = deltaStock(avant?.statut, statut, dose.quantite, stockAuto, med.stock != null)
        if (delta != null && med.stock != null) {
            base.medicaments().majStock(med.id, stockApres(med.stock, delta))
            base.stock().inserer(MouvementStock(
                medId = med.id, profilId = med.profilId, delta = delta,
                raison = if (delta < 0) "prise" else "annulation", note = dose.creneau,
            ))
        }
    }

    private fun millis(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
