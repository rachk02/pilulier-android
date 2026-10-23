package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Convertisseurs
import com.rachk02.pilulier.donnees.doseLue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

class FormatsTest {

    @Test fun `doses en fractions`() {
        assertEquals("1/2", formatDose(0.5))
        assertEquals("1 1/2", formatDose(1.5))
        assertEquals("2", formatDose(2.0))
        assertEquals("1/4", formatDose(0.25))
        assertEquals("1,2", formatDose(1.2))
    }

    @Test fun `quantites saisies`() {
        assertEquals(0.5, lireQuantite("1/2")!!, 0.0)
        assertEquals(1.5, lireQuantite("1 1/2")!!, 0.0)
        assertEquals(1.5, lireQuantite("1,5")!!, 0.0)
        assertNull(lireQuantite(""))
        assertNull(lireQuantite("abc"))
        assertNull(lireQuantite("1/0"))
    }

    @Test fun `aller-retour des horaires`() {
        val h = listOf(Horaire(LocalTime.of(8, 0), 1.0), Horaire(LocalTime.of(21, 30), 0.5))
        val texte = Convertisseurs.horairesVersTexte(h)
        assertEquals("08:00=1.0;21:30=0.5", texte)
        assertEquals(h, Convertisseurs.texteVersHoraires(texte))
        assertEquals(emptyList<Horaire>(), Convertisseurs.texteVersHoraires(""))
    }

    @Test fun `une dose absente ou nulle vaut 1, comme dans l'ancien`() {
        assertEquals(1.0, doseLue(null), 0.0)
        assertEquals(1.0, doseLue("0"), 0.0)
        assertEquals(1.0, doseLue("x"), 0.0)
        assertEquals(0.5, doseLue("0.5"), 0.0)
    }

    @Test fun `jours de la semaine`() {
        assertEquals("0,1,3", Convertisseurs.joursVersTexte(setOf(3, 0, 1)))
        assertEquals(setOf(0, 1, 3), Convertisseurs.texteVersJours("0,1,3"))
        assertEquals(emptySet<Int>(), Convertisseurs.texteVersJours(""))
    }

    @Test fun `date longue en francais`() {
        assertEquals("Dimanche 18 octobre", dateLongue(LocalDate.of(2026, 10, 18), Locale.FRENCH))
    }

    @Test fun `de s'elide devant une voyelle ou un h`() {
        assertEquals("de Paul", de("Paul"))
        assertEquals("d’Exemple", de("Exemple"))
        assertEquals("d’Essai", de(" Essai "))
        assertEquals("d’Élise", de("Élise"))
        assertEquals("d’Hélène", de("Hélène"))
        assertEquals("d’Amoxicilline 500 mg", de("Amoxicilline 500 mg"))
        assertEquals("de Paracétamol", de("Paracétamol"))
    }
}
