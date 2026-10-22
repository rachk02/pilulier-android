package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Profil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime

/* Un traitement fictif. */
class AgendaTest {
    private val profil = Profil(id = 1, nom = "Exemple", creeLe = 0)
    private val debut = LocalDate.of(2026, 3, 2)
    private fun med(id: Long, fin: LocalDate? = null) =
        Medicament(id = id, profilId = 1, nom = "Essairine", dosage = "75 mg", debut = debut, fin = fin, creeLe = 0)
    private fun h(t: String, d: Double = 1.0) = Horaire(LocalTime.parse(t), d)
    private fun agenda(meds: List<Medicament>, plans: List<Plan>) = agendaIcs(profil, meds, { id -> plans.filter { it.medId == id } },
        { "cp" }, aujourdhui = debut, maintenant = ZonedDateTime.of(2026, 3, 1, 9, 0, 0, 0, ZoneOffset.UTC))
    private fun regles(a: Agenda) = a.texte.split("\r\n").filter { it.startsWith("RRULE:") || it.startsWith("DTSTART:") }

    @Test fun `tous les jours, avec la fin du traitement`() {
        val a = agenda(listOf(med(1, fin = LocalDate.of(2026, 3, 31))),
            listOf(Plan(id = 10, medId = 1, profilId = 1, horaires = listOf(h("08:00"), h("20:00", 0.5)))))
        assertEquals(2, a.evenements)
        assertEquals(listOf("DTSTART:20260302T080000", "RRULE:FREQ=DAILY;UNTIL=20260331T235959",
            "DTSTART:20260302T200000", "RRULE:FREQ=DAILY;UNTIL=20260331T235959"), regles(a))
        assertTrue(a.texte.contains("SUMMARY:Essairine 75 mg · 1/2 cp"))
        assertTrue(a.texte.startsWith("BEGIN:VCALENDAR\r\n"))
        assertTrue(a.texte.endsWith("END:VCALENDAR\r\n"))
    }

    @Test fun `certains jours, dimanche compte zero`() {
        val a = agenda(listOf(med(1)), listOf(Plan(id = 10, medId = 1, profilId = 1, type = TypePlan.CERTAINS_JOURS,
            horaires = listOf(h("08:00")), joursSemaine = setOf(5, 1, 0))))
        assertEquals("RRULE:FREQ=WEEKLY;BYDAY=SU,MO,FR", regles(a)[1])
    }

    @Test fun `un cycle donne une serie par jour de prise, sur la periode entiere`() {
        val a = agenda(listOf(med(1)), listOf(Plan(id = 10, medId = 1, profilId = 1, type = TypePlan.CYCLE,
            horaires = listOf(h("08:00")), cycleOn = 3, cycleOff = 4, ancre = debut)))
        assertEquals(3, a.evenements)
        assertEquals(listOf("DTSTART:20260302T080000", "RRULE:FREQ=DAILY;INTERVAL=7", "DTSTART:20260303T080000",
            "RRULE:FREQ=DAILY;INTERVAL=7", "DTSTART:20260304T080000", "RRULE:FREQ=DAILY;INTERVAL=7"), regles(a))
    }

    @Test fun `un jour sur deux garde la cadence de l'ancre`() {
        val a = agenda(listOf(med(1)), listOf(Plan(id = 10, medId = 1, profilId = 1, type = TypePlan.INTERVALLE,
            horaires = listOf(h("08:00")), intervalleJours = 2, ancre = debut.minusDays(1))))
        /* L'ancre est la veille du début : le premier jour de prise est le lendemain du début. */
        assertEquals("DTSTART:20260303T080000", regles(a)[0])
        assertEquals("RRULE:FREQ=DAILY;INTERVAL=2", regles(a)[1])
    }

    @Test fun `si besoin et archive ne sonnent pas, les lignes longues sont pliees`() {
        val long = med(2).copy(nom = "Essairine au nom particulièrement long pour éprouver le pliage des lignes")
        val a = agenda(listOf(med(1).copy(archive = true), long),
            listOf(Plan(id = 10, medId = 1, profilId = 1, horaires = listOf(h("08:00"))),
                Plan(id = 11, medId = 2, profilId = 1, type = TypePlan.SI_BESOIN),
                Plan(id = 12, medId = 2, profilId = 1, horaires = listOf(h("09:00")))))
        assertEquals(1, a.evenements)
        assertTrue(a.texte.split("\r\n").all { it.toByteArray(Charsets.UTF_8).size <= 75 })
    }
}
