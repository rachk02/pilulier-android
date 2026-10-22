package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Mesure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConstantesTest {
    private fun m(t: TypeMesure, v1: Double, v2: Double? = null) = Mesure(profilId = 1, type = t, v1 = v1, v2 = v2)

    @Test fun `un seuil s'ecrit et se relit, vide il disparait`() {
        val s = Seuil(bas = 90.0, haut = 140.0, bas2 = 60.0, haut2 = 90.0)
        assertEquals(s, Seuil.decoder(s.encoder()))
        assertEquals(Seuil(bas = 94.0), Seuil.decoder(Seuil(bas = 94.0).encoder()))
        assertNull(Seuil.decoder(""))
        assertNull(Seuil.decoder(";;;"))
    }

    @Test fun `les seuils de chaque profil sont lus parmi les reglages`() {
        val r = mapOf(
            cleSeuil(1, TypeMesure.SATURATION) to Seuil(bas = 94.0).encoder(),
            cleSeuil(2, TypeMesure.TEMPERATURE) to Seuil(haut = 38.0).encoder(),
            "seuil.x.SATURATION" to "1;;;", "seuil.1.INCONNU" to "1;;;", "theme" to "SOMBRE",
        )
        val s = seuilsDepuis(r)
        assertEquals(setOf(1L, 2L), s.keys)
        assertEquals(94.0, s[1]!![TypeMesure.SATURATION]!!.bas!!, 0.0)
        assertEquals(38.0, s[2]!![TypeMesure.TEMPERATURE]!!.haut!!, 0.0)
    }

    @Test fun `depassements, la tension sur ses deux valeurs`() {
        val t = Seuil(bas = 90.0, haut = 140.0, bas2 = 60.0, haut2 = 90.0)
        assertTrue(depassements(m(TypeMesure.TENSION, 130.0, 80.0), t).isEmpty())
        assertEquals(listOf(Depassement(Sens.TROP_HAUT, 140.0)), depassements(m(TypeMesure.TENSION, 150.0, 85.0), t))
        assertEquals(listOf(Depassement(Sens.TROP_HAUT, 90.0, secondaire = true)), depassements(m(TypeMesure.TENSION, 135.0, 95.0), t))
        assertEquals(listOf(Depassement(Sens.TROP_BAS, 94.0)), depassements(m(TypeMesure.SATURATION, 91.0), Seuil(bas = 94.0)))
        /* Sans seuil, rien n'est jugé. */
        assertTrue(depassements(m(TypeMesure.SATURATION, 80.0), null).isEmpty())
        /* La borne elle-même n'est pas un dépassement. */
        assertTrue(depassements(m(TypeMesure.TEMPERATURE, 38.0), Seuil(haut = 38.0)).isEmpty())
    }

    @Test fun `glycemie en mmol par litre`() {
        assertEquals("6,1", nombreAffiche(TypeMesure.GLYCEMIE, 1.1, mmol = true))
        assertEquals("1,1", nombreAffiche(TypeMesure.GLYCEMIE, 1.1, mmol = false))
        assertEquals(1.1, depuisAffichage(TypeMesure.GLYCEMIE, versAffichage(TypeMesure.GLYCEMIE, 1.1, true), true), 1e-9)
        assertEquals("6,1 mmol/L", formatMesure(m(TypeMesure.GLYCEMIE, 1.1), mmol = true))
        /* Les autres constantes ne changent pas d'unité. */
        assertEquals(37.5, versAffichage(TypeMesure.TEMPERATURE, 37.5, true), 0.0)
    }

    @Test fun `ecriture des nouvelles constantes`() {
        assertEquals("96 %", formatMesure(m(TypeMesure.SATURATION, 96.0)))
        assertEquals("4/10", formatMesure(m(TypeMesure.DOULEUR, 4.0)))
        assertEquals("18 /min", formatMesure(m(TypeMesure.RESPIRATION, 18.0)))
        assertEquals("72 bpm", formatMesure(m(TypeMesure.POULS, 72.0)))
    }

    @Test fun `imc et corpulence`() {
        assertEquals(24.2, imc(70.0, 170.0)!!, 0.05)
        assertNull(imc(70.0, null))
        assertNull(imc(null, 170.0))
        assertEquals(Corpulence.NORMALE, corpulence(24.2))
        assertEquals(Corpulence.SURPOIDS, corpulence(25.0))
        assertEquals(Corpulence.MAIGREUR, corpulence(18.4))
        assertEquals(Corpulence.OBESITE, corpulence(31.0))
    }

    @Test fun `le tableau des releves, du plus ancien au plus recent`() {
        val z = java.time.ZoneOffset.UTC
        val t = tableauConstantes("Exemple", listOf(
            Mesure(profilId = 1, type = TypeMesure.GLYCEMIE, v1 = 1.1, note = "à jeun; au réveil", le = 2_000_000L),
            Mesure(profilId = 1, type = TypeMesure.TENSION, v1 = 130.0, v2 = 82.0, v3 = 77.0, le = 1_000_000L),
        ), { it.name.lowercase() }, mmol = false, zone = z)
        val lignes = t.removePrefix("﻿").trimEnd().split("\r\n")
        assertEquals("Personne;Date;Heure;Constante;Valeur;Valeur 2;Pouls;Unité;Note", lignes[0])
        assertEquals("Exemple;1970-01-01;00:16;tension;130;82;77;mmHg;", lignes[1])
        /* Un point-virgule dans la note est mis entre guillemets, sans quoi il ouvrirait une colonne. */
        assertEquals("Exemple;1970-01-01;00:33;glycemie;1,1;;;g/L;\"à jeun; au réveil\"", lignes[2])
    }

    @Test fun `les reperes adultes restent dans le plausible`() {
        for ((t, s) in REPERES_ADULTE) {
            listOfNotNull(s.bas, s.haut).forEach { assertTrue("$t $it", it in t.plausible) }
        }
    }
}
