package com.rachk02.pilulier.domaine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarnetTest {
    @Test fun `un nom commercial courant retrouve la substance`() {
        val t = chercherAuCarnet("Doliprane 1000").first()
        assertEquals("Paracétamol", t.entree.dci)
        assertEquals(Forme.COMPRIME, t.entree.forme)
        assertTrue(t.entree.schemas.any { it.horaires.isEmpty() })
    }

    @Test fun `accents et casse ne comptent pas`() {
        assertEquals(100, chercherAuCarnet("PARACETAMOL").first().score)
        assertEquals("Lévothyroxine", chercherAuCarnet("levothyrox").first().entree.dci)
    }

    @Test fun `une faute de frappe est rattrapee mais dite incertaine`() {
        val t = chercherAuCarnet("amoxiciline").first()
        assertEquals("Amoxicilline", t.entree.dci)
        assertTrue(t.score < 70)
    }

    @Test fun `trop court ou inconnu ne propose rien`() {
        assertTrue(chercherAuCarnet("am").isEmpty())
        assertTrue(chercherAuCarnet("zzzzzz").isEmpty())
    }

    /* Les noms relevés sur des boîtes réelles de l'ancien carnet ne sont pas dans le dépôt. */
    @Test fun `aucun nom tire de boites reelles`() {
        val noms = CARNET.flatMap { it.noms }
        listOf("dapaglin", "clopi denk", "nebimac").forEach { assertTrue(it !in noms) }
        assertTrue(CARNET.all { e -> (e.note ?: "").none { it.code == 0x2014 } })
    }
}
