package com.rachk02.pilulier.domaine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevisesTest {
    @Test fun `les anciennes etiquettes se relisent en codes`() {
        assertEquals("XOF", normaliserDevise("FCFA"))
        assertEquals("EUR", normaliserDevise("€"))
        assertEquals("XAF", normaliserDevise("xaf"))
        assertEquals("XOF", normaliserDevise(null))
        assertEquals("XOF", normaliserDevise("inconnue"))
    }

    @Test fun `le franc CFA et l'euro sont a parite fixe`() {
        assertEquals(1 / 655.957, taux("XOF", "EUR")!!, 1e-12)
        assertTrue(tauxExact("FCFA", "EUR"))
        assertFalse(tauxExact("XOF", "USD"))
    }

    /* Le piège de l'ancien : 21 000 FCFA ne doivent jamais devenir 21 000 €. */
    @Test fun `la conversion arrondit a la precision de la devise d'arrivee`() {
        assertEquals(32.01, convertir(21000.0, taux("XOF", "EUR")!!, "EUR"), 0.0)
        /* 32,01 x 655,957 = 20 997,18 : le franc CFA n'a pas de centimes. */
        assertEquals(20997.0, convertir(32.01, taux("EUR", "XOF")!!, "XOF"), 0.0)
    }

    @Test fun `un montant s'ecrit comme dans sa devise`() {
        assertEquals("21${' '}000 FCFA", montant(21000.0, "XOF"))
        assertEquals("32,01 €", montant(32.01, "EUR"))
        assertEquals("655,957", tauxLisible(655.957))
        assertEquals("0,0015244902", tauxLisible(1 / 655.957))
    }
}
