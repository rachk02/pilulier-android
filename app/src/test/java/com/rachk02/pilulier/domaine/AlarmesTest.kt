package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Prise
import com.rachk02.pilulier.donnees.Profil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class AlarmesTest {
    private val lundi = LocalDate.of(2026, 10, 12)
    private val jean = Profil(id = 1, nom = "Jean")
    private val marie = Profil(id = 2, nom = "Marie")

    private fun med(id: Long, profil: Long, fin: LocalDate? = null) =
        Medicament(id = id, profilId = profil, nom = "M$id", fin = fin)

    private fun plan(medId: Long, profil: Long, vararg h: String) =
        Plan(id = medId, medId = medId, profilId = profil, horaires = h.map { Horaire(LocalTime.parse(it), 1.0) })

    private val carnets = Carnets(
        profils = listOf(jean, marie),
        meds = listOf(med(1, 1), med(2, 1), med(3, 2)),
        plans = listOf(plan(1, 1, "08:00", "20:00"), plan(2, 1, "08:00"), plan(3, 2, "08:00")),
        prises = emptyList(),
    )

    @Test fun `un reveil par creneau, et un par profil a la meme heure`() {
        val a = prochainesAlarmes(carnets, lundi.atTime(7, 0), horizonJours = 0)
        assertEquals(listOf("1|2026-10-12|08:00", "2|2026-10-12|08:00", "1|2026-10-12|20:00"), a.map { it.cle })
        assertEquals(2, a[0].doses.size)
    }

    @Test fun `ce qui est passe, pris ou saute ne sonne pas`() {
        val prises = listOf(Prise(profilId = 1, medId = 1, planId = 1, creneau = "2026-10-12T20:00", prevuA = 0,
            statut = StatutEnregistre.SAUTE, dose = 1.0))
        val a = prochainesAlarmes(carnets.copy(prises = prises), lundi.atTime(9, 0), horizonJours = 0)
        assertTrue(a.isEmpty())
        /* À moins de trente secondes de l'heure, il est trop tard pour armer. */
        assertTrue(prochainesAlarmes(carnets, lundi.atTime(7, 59, 45), horizonJours = 0).none { it.heure == LocalTime.of(8, 0) })
    }

    @Test fun `horizon, plafond et fin de traitement`() {
        val a = prochainesAlarmes(carnets, lundi.atTime(7, 0))
        assertEquals(12, a.size)
        assertEquals(lundi.plusDays(3), a.last().date)
        assertEquals(5, prochainesAlarmes(carnets, lundi.atTime(7, 0), max = 5).size)
        val court = carnets.copy(meds = listOf(med(1, 1, fin = lundi)), plans = listOf(plan(1, 1, "08:00")))
        assertEquals(listOf(lundi), prochainesAlarmes(court, lundi.atTime(7, 0)).map { it.date })
    }

    @Test fun `apres un redemarrage, le creneau encore dans sa fenetre sonne`() {
        val en = creneauxEnCours(carnets, lundi.atTime(8, 20))
        assertEquals(listOf("1|2026-10-12|08:00", "2|2026-10-12|08:00"), en.map { it.cle })
        assertTrue(creneauxEnCours(carnets, lundi.atTime(10, 0)).isEmpty())
        /* Le créneau relu ne garde que ce qui reste à prendre. */
        val prise = Prise(profilId = 1, medId = 1, planId = 1, creneau = "2026-10-12T08:00", prevuA = 0,
            statut = StatutEnregistre.PRIS, dose = 1.0)
        val c = carnets.copy(prises = listOf(prise))
        assertEquals(listOf(2L), c.creneau(1, lundi, LocalTime.of(8, 0), lundi.atTime(8, 1))!!.doses.map { it.med.id })
        assertNull(c.copy(prises = listOf(prise, prise.copy(medId = 2))).creneau(1, lundi, LocalTime.of(8, 0), lundi.atTime(8, 1)))
    }
}
