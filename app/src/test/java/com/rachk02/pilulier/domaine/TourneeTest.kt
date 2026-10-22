package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Prise
import com.rachk02.pilulier.donnees.Profil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/* Deux personnes fictives, un traitement chacune. */
class TourneeTest {
    private val jour = LocalDate.of(2026, 3, 2)
    private val a = Profil(id = 1, nom = "Exemple A", creeLe = 0)
    private val b = Profil(id = 2, nom = "Exemple B", creeLe = 0)
    private fun med(id: Long, p: Long) = Medicament(id = id, profilId = p, nom = "Essairine $id", debut = jour.minusDays(10), creeLe = 0)
    private fun plan(id: Long, m: Long, p: Long, vararg h: String) =
        Plan(id = id, medId = m, profilId = p, horaires = h.map { Horaire(LocalTime.parse(it), 1.0) }, ancre = jour.minusDays(10))

    private val carnets = Carnets(
        listOf(a, b), listOf(med(10, 1), med(20, 2)),
        listOf(plan(100, 10, 1, "08:00", "20:00"), plan(200, 20, 2, "12:00")), emptyList(), fenetreMinutes = 90,
    )

    @Test fun `en retard d'abord, puis ce qui vient dans les trois heures`() {
        val t = tournee(carnets, LocalDateTime.of(jour, LocalTime.of(10, 30)))
        /* A a sa prise de 8 h en retard : il passe devant. B a midi dans les trois heures. */
        assertEquals(listOf(1L, 2L), t.map { it.profil.id })
        assertEquals(listOf(LocalTime.of(8, 0)), t[0].doses.map { it.heure })
        assertEquals(1, t[0].retard)
        assertEquals(listOf(LocalTime.of(12, 0)), t[1].doses.map { it.heure })
    }

    @Test fun `ce qui est donne ou trop loin n'y figure pas`() {
        val pris = Prise(profilId = 1, medId = 10, planId = 100, creneau = creneauDe(jour, LocalTime.of(8, 0)),
            prevuA = LocalDateTime.of(jour, LocalTime.of(8, 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            statut = StatutEnregistre.PRIS, priseA = 0, dose = 1.0)
        val t = tournee(carnets.copy(prises = listOf(pris)), LocalDateTime.of(jour, LocalTime.of(10, 30)))
        assertEquals(listOf(2L), t.map { it.profil.id })
        /* À 6 h, rien n'est encore à moins de trois heures : midi et 20 h sont trop loin. */
        assertEquals(listOf(1L), tournee(carnets, LocalDateTime.of(jour, LocalTime.of(6, 0))).map { it.profil.id })
    }

    @Test fun `une personne archivee n'est pas dans la tournee`() {
        val t = tournee(carnets.copy(profils = listOf(a, b.copy(archive = true))), LocalDateTime.of(jour, LocalTime.of(11, 30)))
        assertTrue(t.none { it.profil.id == 2L })
    }
}
