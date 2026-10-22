package com.rachk02.pilulier.domaine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeTest {
    @Test fun `six chiffres, rien d'autre`() {
        assertTrue(codeValide("042917"))
        assertFalse(codeValide("12345"))
        assertFalse(codeValide("1234567"))
        assertFalse(codeValide("12a456"))
    }

    @Test fun `l'empreinte retrouve le bon code et seulement lui`() {
        val sel = nouveauSel()
        val e = empreinteCode("042917", sel, tours = 1000)
        assertTrue(memeEmpreinte(e, empreinteCode("042917", sel, tours = 1000)))
        assertFalse(memeEmpreinte(e, empreinteCode("042918", sel, tours = 1000)))
        /* Un autre sel, une autre empreinte : deux téléphones au même code ne se ressemblent pas. */
        assertFalse(memeEmpreinte(e, empreinteCode("042917", nouveauSel(), tours = 1000)))
    }

    @Test fun `l'attente grandit avec les erreurs`() {
        assertEquals(0L, attenteApres(4))
        assertEquals(30_000L, attenteApres(5))
        assertEquals(60_000L, attenteApres(6))
        assertEquals(300_000L, attenteApres(7))
        assertEquals(900_000L, attenteApres(12))
    }

    @Test fun `le cout reel d'une empreinte reste supportable`() {
        val t0 = System.nanoTime()
        empreinteCode("042917", nouveauSel())
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("empreinte du code : $ms ms")
        assertTrue(ms < 5_000)
    }
}
