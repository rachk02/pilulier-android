package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Prise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class OccurrencesTest {

    private val lundi = LocalDate.of(2026, 10, 12)
    private val dimanche = LocalDate.of(2026, 10, 18)

    private fun med(id: Long = 1, nom: String = "Paracétamol", stock: Double? = 20.0,
                    debut: LocalDate? = null, fin: LocalDate? = null) =
        Medicament(id = id, profilId = 1, nom = nom, stock = stock, debut = debut, fin = fin)

    private fun plan(medId: Long = 1, type: TypePlan = TypePlan.QUOTIDIEN, vararg h: Pair<String, Double>,
                     jours: Set<Int> = emptySet(), intervalle: Int = 1, on: Int = 0, off: Int = 0,
                     ancre: LocalDate? = lundi) =
        Plan(id = medId, medId = medId, profilId = 1, type = type,
            horaires = h.map { Horaire(LocalTime.parse(it.first), it.second) },
            joursSemaine = jours, intervalleJours = intervalle, cycleOn = on, cycleOff = off, ancre = ancre)

    private fun prise(medId: Long, creneau: String, statut: StatutEnregistre) =
        Prise(profilId = 1, medId = medId, planId = medId, creneau = creneau, prevuA = 0, statut = statut, dose = 1.0)

    @Test fun `dimanche vaut 0 comme dans l'ancien`() {
        assertEquals(DayOfWeek.SUNDAY, dimanche.dayOfWeek)
        val p = plan(type = TypePlan.CERTAINS_JOURS, jours = setOf(0))
        assertTrue(planTourneLe(p, med(), dimanche))
        assertFalse(planTourneLe(p, med(), lundi))
        assertTrue(planTourneLe(plan(type = TypePlan.CERTAINS_JOURS, jours = setOf(1)), med(), lundi))
    }

    @Test fun `debut et fin sont inclus`() {
        val m = med(debut = lundi, fin = lundi.plusDays(6))
        val p = plan()
        assertFalse(planTourneLe(p, m, lundi.minusDays(1)))
        assertTrue(planTourneLe(p, m, lundi))
        assertTrue(planTourneLe(p, m, lundi.plusDays(6)))
        assertFalse(planTourneLe(p, m, lundi.plusDays(7)))
    }

    @Test fun `intervalle et cycle ne tournent pas avant l'ancre`() {
        val tousLes2 = plan(type = TypePlan.INTERVALLE, intervalle = 2)
        assertTrue(planTourneLe(tousLes2, med(), lundi))
        assertFalse(planTourneLe(tousLes2, med(), lundi.plusDays(1)))
        assertTrue(planTourneLe(tousLes2, med(), lundi.plusDays(2)))
        assertFalse(planTourneLe(tousLes2, med(), lundi.minusDays(2)))

        val cycle = plan(type = TypePlan.CYCLE, on = 3, off = 2)
        val tourne = (0L..6L).map { planTourneLe(cycle, med(), lundi.plusDays(it)) }
        assertEquals(listOf(true, true, true, false, false, true, true), tourne)
        assertFalse(planTourneLe(cycle, med(), lundi.minusDays(1)))
    }

    @Test fun `si besoin ne produit aucune prise`() {
        val p = plan(1, TypePlan.SI_BESOIN, "08:00" to 1.0)
        assertTrue(dosesDuJour(lundi, listOf(med()), listOf(p), emptyList(), lundi.atTime(7, 0)).isEmpty())
    }

    @Test fun `statuts selon la fenetre de 90 minutes`() {
        val p = plan(1, TypePlan.QUOTIDIEN, "08:00" to 1.0)
        fun statutA(h: Int, m: Int) =
            dosesDuJour(lundi, listOf(med()), listOf(p), emptyList(), lundi.atTime(h, m)).single().statut
        assertEquals(Statut.A_VENIR, statutA(7, 59))
        assertEquals(Statut.A_PRENDRE, statutA(8, 0))
        assertEquals(Statut.A_PRENDRE, statutA(9, 30))
        assertEquals(Statut.EN_RETARD, statutA(9, 31))
    }

    @Test fun `la prise enregistree l'emporte et se retrouve par medicament et creneau`() {
        val p = plan(1, TypePlan.QUOTIDIEN, "08:00" to 1.0)
        val pr = prise(1, "2026-10-12T08:00", StatutEnregistre.PRIS).copy(planId = 999)
        val d = dosesDuJour(lundi, listOf(med()), listOf(p), listOf(pr), lundi.atTime(20, 0)).single()
        assertEquals(Statut.PRIS, d.statut)
        assertEquals("2026-10-12T08:00", d.creneau)
    }

    @Test fun `tri par heure puis par nom, archives exclues`() {
        val meds = listOf(med(1, "Vitamine D"), med(2, "Amoxicilline"), med(3, "Zinc").copy(archive = true))
        val plans = listOf(plan(1, TypePlan.QUOTIDIEN, "08:00" to 4.0),
            plan(2, TypePlan.QUOTIDIEN, "08:00" to 1.0, "13:00" to 1.0), plan(3, TypePlan.QUOTIDIEN, "07:00" to 1.0))
        val doses = dosesDuJour(lundi, meds, plans, emptyList(), lundi.atTime(6, 0))
        assertEquals(listOf("08:00 Amoxicilline", "08:00 Vitamine D", "13:00 Amoxicilline"),
            doses.map { "${it.heure.format(HH_MM)} ${it.med.nom}" })
    }

    @Test fun `repere - c'est l'heure, sinon le dernier retard, sinon le suivant`() {
        val plans = listOf(plan(1, TypePlan.QUOTIDIEN, "08:00" to 1.0, "12:00" to 1.0, "20:00" to 1.0))
        fun repereA(h: Int, prises: List<Prise> = emptyList()) =
            repereDuJour(groupesParHeure(dosesDuJour(lundi, listOf(med()), plans, prises, lundi.atTime(h, 0))))
        assertEquals(Repere(LocalTime.of(12, 0), EtatRepere.MAINTENANT), repereA(13))
        assertEquals(Repere(LocalTime.of(12, 0), EtatRepere.RETARD), repereA(15))
        val toutPris = listOf("08:00", "12:00").map { prise(1, "2026-10-12T$it", StatutEnregistre.PRIS) }
        assertEquals(Repere(LocalTime.of(20, 0), EtatRepere.SUIVANT), repereA(15, toutPris))
        val journeeFaite = toutPris + prise(1, "2026-10-12T20:00", StatutEnregistre.SAUTE)
        assertNull(repereA(22, journeeFaite))
    }

    @Test fun `prochaine prise - la premiere sans reponse et celles de la meme heure`() {
        val meds = listOf(med(1, "A"), med(2, "B"))
        val plans = listOf(plan(1, TypePlan.QUOTIDIEN, "20:00" to 1.0), plan(2, TypePlan.QUOTIDIEN, "20:00" to 1.0))
        val maintenant = lundi.atTime(21, 0)
        val jours = (0L..2L).map { dosesDuJour(lundi.plusDays(it), meds, plans, emptyList(), maintenant) }
        val p = prochaineDose(jours, maintenant)!!
        assertEquals(LocalDateTime.of(lundi.plusDays(1), LocalTime.of(20, 0)), p.dose.prevu)
        assertEquals(2, p.memeHeure.size)
    }

    @Test fun `consommation et jours restants`() {
        val plans = listOf(
            plan(1, TypePlan.QUOTIDIEN, "08:00" to 1.0, "20:00" to 1.0),
            plan(1, TypePlan.CERTAINS_JOURS, "12:00" to 1.0, jours = setOf(1, 3, 5, 6, 0, 2, 4)),
            plan(1, TypePlan.INTERVALLE, "12:00" to 2.0, intervalle = 2),
            plan(1, TypePlan.CYCLE, "12:00" to 1.0, on = 21, off = 7),
        )
        assertEquals(2.0 + 1.0 + 1.0 + 0.75, consommationJournaliere(plans), 1e-9)
        assertEquals(10, joursRestants(med(stock = 20.0), plans.take(1)))
        assertNull(joursRestants(med(stock = null), plans.take(1)))
        assertNull(joursRestants(med(), listOf(plan(type = TypePlan.SI_BESOIN))))
    }

    @Test fun `stock bas - sous le seuil ou cinq jours au plus`() {
        val deuxParJour = listOf(plan(1, TypePlan.QUOTIDIEN, "08:00" to 1.0, "20:00" to 1.0))
        assertTrue(stockBas(med(stock = 7.0).copy(seuilAlerte = 7.0), deuxParJour))
        assertTrue(stockBas(med(stock = 10.0).copy(seuilAlerte = null), deuxParJour))
        assertFalse(stockBas(med(stock = 12.0).copy(seuilAlerte = null), deuxParJour))
        assertFalse(stockBas(med(stock = null), deuxParJour))
    }

    @Test fun `mouvements de stock`() {
        val pris = StatutEnregistre.PRIS
        val saute = StatutEnregistre.SAUTE
        assertEquals(-0.5, deltaStock(null, pris, 0.5, stockAuto = true, stockSuivi = true))
        assertEquals(-1.0, deltaStock(saute, pris, 1.0, stockAuto = true, stockSuivi = true))
        assertNull(deltaStock(pris, pris, 1.0, stockAuto = true, stockSuivi = true))
        assertEquals(1.0, deltaStock(pris, saute, 1.0, stockAuto = true, stockSuivi = true))
        assertEquals(1.0, deltaStock(pris, null, 1.0, stockAuto = true, stockSuivi = true))
        assertNull(deltaStock(saute, null, 1.0, stockAuto = true, stockSuivi = true))
        assertNull(deltaStock(null, pris, 1.0, stockAuto = false, stockSuivi = true))
        assertNull(deltaStock(null, pris, 1.0, stockAuto = true, stockSuivi = false))
        assertEquals(0.0, stockApres(0.5, -1.0), 0.0)
        assertEquals(19.5, stockApres(20.0, -0.5), 0.0)
    }

    @Test fun `serie - un jour sans prise prevue ne la casse pas`() {
        val m = med()
        val p = plan(1, TypePlan.CERTAINS_JOURS, "08:00" to 1.0, jours = setOf(1, 3, 5))
        /* Lundi 12, mercredi 14, vendredi 16 pris ; le week-end est vide. Dimanche 18 = aujourd'hui. */
        val prises = listOf(12, 14, 16).map { prise(1, "2026-10-${it}T08:00", StatutEnregistre.PRIS) }
        val maintenant = dimanche.atTime(10, 0)
        val dosesDe = { d: LocalDate -> dosesDuJour(d, listOf(m), listOf(p), prises, maintenant) }
        /* Le vendredi 9 n'a pas été pris : la série s'arrête là. */
        assertEquals(3, serieSansOubli(dimanche, dosesDe))
    }

    @Test fun `etat du jour`() {
        val p = plan(1, TypePlan.QUOTIDIEN, "08:00" to 1.0, "20:00" to 1.0)
        fun etatA(h: Int, prises: List<Prise>) =
            etatDuJour(dosesDuJour(lundi, listOf(med()), listOf(p), prises, lundi.atTime(h, 0)))
        assertEquals(EtatJour.A_VENIR, etatA(7, emptyList()))
        assertEquals(EtatJour.MANQUE, etatA(12, emptyList()))
        val matin = listOf(prise(1, "2026-10-12T08:00", StatutEnregistre.PRIS))
        assertEquals(EtatJour.PARTIEL, etatA(23, matin))
        assertEquals(EtatJour.COMPLET,
            etatA(23, matin + prise(1, "2026-10-12T20:00", StatutEnregistre.PRIS)))
        assertEquals(EtatJour.VIDE, etatDuJour(emptyList()))
    }

    @Test fun `observance - ce qui n'est pas encore jugeable ne compte pas`() {
        val p = plan(1, TypePlan.QUOTIDIEN, "08:00" to 1.0, "20:00" to 1.0)
        /* Hier : pris le matin, sauté le soir. Aujourd'hui à 9 h : matin à prendre, soir à venir. */
        val prises = listOf(prise(1, "2026-10-11T08:00", StatutEnregistre.PRIS),
            prise(1, "2026-10-11T20:00", StatutEnregistre.SAUTE))
        val maintenant = lundi.atTime(9, 0)
        val dosesDe = { d: LocalDate -> dosesDuJour(d, listOf(med(debut = lundi.minusDays(2))), listOf(p), prises, maintenant) }
        val o = observance(lundi, 7, dosesDe)
        /* Le 10 : deux oubliées ; le 11 : une prise, une sautée ; le 12 : rien de jugeable. */
        assertEquals(Observance(prises = 1, sautees = 1, oubliees = 2, total = 4), o)
        assertEquals(25, o.taux)
        assertNull(observance(lundi, 1, dosesDe).taux)
    }

    /* Mode simple : le dernier créneau arrivé encore ouvert, sinon le prochain ; rien quand tout est fait. */
    @Test fun `le creneau du moment`() {
        val p = plan(1, TypePlan.QUOTIDIEN, "08:00" to 1.0, "13:00" to 1.0, "20:00" to 1.0)
        fun doses(prises: List<Prise>, h: String) = dosesDuJour(lundi, listOf(med()), listOf(p), prises, lundi.atTime(LocalTime.parse(h)))
        assertEquals(LocalTime.of(8, 0), creneauDuMoment(doses(emptyList(), "06:00"), LocalTime.of(6, 0))?.heure)
        assertEquals(LocalTime.of(13, 0), creneauDuMoment(doses(emptyList(), "14:00"), LocalTime.of(14, 0))?.heure)
        val matin = listOf(prise(1, "2026-10-12T08:00", StatutEnregistre.PRIS), prise(1, "2026-10-12T13:00", StatutEnregistre.SAUTE))
        assertEquals(LocalTime.of(20, 0), creneauDuMoment(doses(matin, "14:00"), LocalTime.of(14, 0))?.heure)
        val tout = matin + prise(1, "2026-10-12T20:00", StatutEnregistre.PRIS)
        assertNull(creneauDuMoment(doses(tout, "21:00"), LocalTime.of(21, 0)))
    }

    /* Déplacer une heure ne fait pas disparaître ce qui a été pris à l'ancienne heure. */
    @Test fun `une prise notee reste visible apres un changement de plan`() {
        val avant = prise(1, "2026-10-12T08:00", StatutEnregistre.PRIS)
        val nouveau = plan(1, TypePlan.QUOTIDIEN, "08:30" to 1.0)
        val d = dosesDuJour(lundi, listOf(med()), listOf(nouveau), listOf(avant), lundi.atTime(9, 0))
        assertEquals(listOf(LocalTime.of(8, 0), LocalTime.of(8, 30)), d.map { it.heure })
        assertEquals(listOf(Statut.PRIS, Statut.A_PRENDRE), d.map { it.statut })
        /* Une prise d'un autre jour ne s'invite pas. */
        assertEquals(1, dosesDuJour(lundi.plusDays(1), listOf(med()), listOf(nouveau), listOf(avant), lundi.atTime(9, 0)).size)
    }
}
