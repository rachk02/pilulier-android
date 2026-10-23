package com.rachk02.pilulier.reseau

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MiseAJourTest {
    private val publie = """{"versionCode": 7, "version": "1.3.0", "android": "8.0", "page": "installer.html"}"""

    @Test fun `un numero plus grand est une mise a jour`() {
        val a = MiseAJour.lire(publie)!!
        assertEquals(MiseAJour.Resultat.Disponible(a), MiseAJour.comparer(a, 6))
        assertEquals("https://pilulier-inky.vercel.app/installer.html", a.page)
    }

    @Test fun `le meme numero ou un plus petit ne l est pas`() {
        val a = MiseAJour.lire(publie)
        assertEquals(MiseAJour.Resultat.AJour, MiseAJour.comparer(a, 7))
        assertEquals(MiseAJour.Resultat.AJour, MiseAJour.comparer(a, 8))
    }

    @Test fun `une page hors du site est refusee`() {
        assertNull(MiseAJour.lire("""{"versionCode": 9, "version": "9", "page": "https://ailleurs.example/x.html"}"""))
        assertNull(MiseAJour.lire("""{"versionCode": 9, "version": "9", "page": "../x.html"}"""))
    }

    @Test fun `un fichier illisible est un echec et non une mise a jour`() {
        assertTrue(MiseAJour.comparer(MiseAJour.lire("<html>"), 6) is MiseAJour.Resultat.Echec)
        assertTrue(MiseAJour.comparer(MiseAJour.lire("""{"version": "1.3.0"}"""), 6) is MiseAJour.Resultat.Echec)
    }
}
