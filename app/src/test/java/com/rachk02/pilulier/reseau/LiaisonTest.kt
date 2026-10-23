package com.rachk02.pilulier.reseau

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class LiaisonTest {
    @Test fun `un code a vingt signes sans lettres ambigues`() {
        repeat(50) {
            val c = Liaison.nouveauCode()
            assertEquals(20, c.length)
            assertFalse(c, c.any { it in "O0I1" })
        }
        assertEquals("ABCD-EFGH-JKLM-NPQR-STUV", Liaison.joli("abcd efgh-jklm npqr stuv"))
        assertTrue(Liaison.valide("abcd-efgh-jklm-npqr-stuv"))
        assertFalse(Liaison.valide("ABCD-EFGH-JKLM-NPQR-STU"))
    }

    @Test fun `le lien porte le code et le relais, et rien d autre ne passe`() {
        val l = Liaison.lireLien(Liaison.lien("abcd-efgh-jklm-npqr-stuv", SuiviDistance.RELAIS))!!
        assertEquals("ABCDEFGHJKLMNPQRSTUV", l.code)
        /* Un autre serveur, même en HTTPS, est refusé : le Pilulier n'appelle que son site. */
        assertNull(Liaison.lireLien(Liaison.lien("ABCDEFGHJKLMNPQRSTUV", "https://ailleurs.example/api/suivi")))
        assertNull(Liaison.lireLien(Liaison.lien("ABCDEFGHJKLMNPQRSTUV", "https://ailleurs.example/api/suivi")) { false })
        assertNull(Liaison.lireLien("PILULIER1|ABCDEFGHJKLM|https://x.app"))
        assertNull(Liaison.lireLien("PILULIER2|ABCDEFGHJKLMNPQRSTUV|http://exemple.com/api"))
    }

    @Test fun `le bon code ouvre, un autre non`() {
        val a = Liaison.cles("ABCDEFGHJKLMNPQRSTUV")
        assertEquals(32, a.id.length)
        val bloc = Liaison.sceller("""{"profil":"Exemple"}""", a)
        assertFalse(bloc.contains("Exemple"))
        assertEquals("""{"profil":"Exemple"}""", Liaison.ouvrir(bloc, Liaison.cles("abcd efgh jklm npqr stuv")))
        try { Liaison.ouvrir(bloc, Liaison.cles("ABCDEFGHJKLMNPQRSTUW")); fail() } catch (_: Liaison.Illisible) { }
    }

    @Test fun `l identifiant ne revele pas le code`() {
        assertNotEquals(Liaison.cles("ABCDEFGHJKLMNPQRSTUV").id, Liaison.cles("ABCDEFGHJKLMNPQRSTUW").id)
        assertEquals(Liaison.cles("ABCDEFGHJKLMNPQRSTUV").id, Liaison.cles("ABCDEFGHJKLMNPQRSTUV").id)
    }
}
