package com.rachk02.pilulier.domaine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/*
 * Les visages doivent être ceux de l'ancien Pilulier, trait pour trait : la référence a été calculée par
 * son propre moteur (avatars.js), exécuté sous Node, pour huit graines et profils. Une seule différence
 * d'ordre dans les tirages changerait tous les visages déjà choisis.
 */
class VisagesTest {
    /* Un nombre écrit comme JavaScript l'écrit dans un gabarit : « 54.4 », « 54 », jamais « 54.0 ». */
    private fun js(v: Double): String {
        if (v == 0.0) return "0"
        val t = v.toBigDecimal().stripTrailingZeros().toPlainString()
        return t
    }

    private fun chemin(t: Trait) = t.points.mapIndexed { i, (x, y) -> (if (i == 0) "M" else "L") + js(x) + " " + js(y) }
        .joinToString("") + (if (t.ferme) "Z" else "")

    @Test fun `les visages sont ceux de l'ancien Pilulier`() {
        val lignes = javaClass.getResource("/visages_reference.txt")!!.readText().trim().lines()
        assertEquals(8, lignes.size)
        for (l in lignes) {
            val c = l.split(';')
            val graine = c[0].toLong().toInt()
            val attendus = c.drop(3)
            val traits = visage(graine, c[1].ifEmpty { null }, c[2].toIntOrNull())
            assertEquals("nombre de traits, graine ${c[0]}", attendus.size, traits.size)
            traits.zip(attendus).forEachIndexed { i, (t, a) ->
                val (d, w, op) = a.split('|')
                assertEquals("graine ${c[0]}, trait $i", d, chemin(t))
                assertEquals("graine ${c[0]}, épaisseur $i", w.toDouble(), t.epaisseur, 1e-9)
                assertEquals("graine ${c[0]}, opacité $i", op.toDouble(), t.opacite, 1e-9)
            }
        }
    }

    @Test fun `graine, initiales et planche`() {
        assertEquals("JD", initiales("Jean Dupont"))
        assertEquals("EX", initiales("Exemple"))
        assertEquals("?", initiales("  "))
        assertEquals(24757, graineDe("doodle", "24757", "Exemple"))
        assertEquals(hashGraine("|Exemple"), graineDe("", "", "Exemple"))
        val serie = serieDeGraines(12, 100)
        assertEquals(12, serie.toSet().size)
        assertNotEquals(visage(1).size, 0)
    }
}
