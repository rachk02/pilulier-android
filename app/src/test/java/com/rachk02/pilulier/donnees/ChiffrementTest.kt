package com.rachk02.pilulier.donnees

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ChiffrementTest {

    /* Le minimum accepté à la lecture : les essais restent rapides, la vraie sauvegarde en prend six fois plus. */
    private val tours = 100_000
    private val clair = """{"app":"pilulier","format":2,"tables":{"profils":[{"nom":"Exemple"}]}}"""

    private fun refuse(texte: String, mdp: String, message: String) {
        try {
            Chiffrement.dechiffrer(texte, mdp.toCharArray())
            fail("devait être refusé")
        } catch (e: SauvegardeIllisible) {
            assertEquals(message, e.message)
        }
    }

    @Test fun `le bon mot de passe rend le texte clair`() {
        val f = Chiffrement.chiffrer(clair, "cheval batterie".toCharArray(), tours)
        assertEquals(clair, Chiffrement.dechiffrer(f, "cheval batterie".toCharArray()))
    }

    @Test fun `le fichier ne contient rien de lisible`() {
        val f = Chiffrement.chiffrer(clair, "cheval batterie".toCharArray(), tours)
        assertFalse(f.contains("Exemple"))
        assertFalse(f.contains("tables"))
        assertTrue(Chiffrement.estChiffree(f))
        assertFalse(Chiffrement.estChiffree(clair))
        assertFalse(Chiffrement.estChiffree("pas du json"))
    }

    @Test fun `deux sauvegardes du meme contenu different`() {
        val a = Chiffrement.chiffrer(clair, "cheval batterie".toCharArray(), tours)
        val b = Chiffrement.chiffrer(clair, "cheval batterie".toCharArray(), tours)
        assertNotEquals(a.substringAfter("\"chiffrement\""), b.substringAfter("\"chiffrement\""))
    }

    @Test fun `un mauvais mot de passe est refuse`() {
        val f = Chiffrement.chiffrer(clair, "cheval batterie".toCharArray(), tours)
        refuse(f, "cheval batteriE", "Mot de passe incorrect, ou fichier abîmé.")
    }

    @Test fun `un contenu modifie est refuse`() {
        val f = Chiffrement.chiffrer(clair, "cheval batterie".toCharArray(), tours)
        val donnees = Regex("\"donnees\": \"([^\"]+)\"").find(f)!!.groupValues[1]
        val octets = java.util.Base64.getDecoder().decode(donnees).also { it[3] = (it[3].toInt() xor 1).toByte() }
        refuse(f.replace(donnees, java.util.Base64.getEncoder().encodeToString(octets)), "cheval batterie",
            "Mot de passe incorrect, ou fichier abîmé.")
    }

    @Test fun `changer le nombre de tours dans le fichier le rend illisible`() {
        val f = Chiffrement.chiffrer(clair, "cheval batterie".toCharArray(), tours)
        refuse(f.replace("\"tours\": 100000", "\"tours\": 100001"), "cheval batterie", "Mot de passe incorrect, ou fichier abîmé.")
    }

    @Test fun `un nombre de tours hors des bornes est refuse sans calcul`() {
        val f = Chiffrement.chiffrer(clair, "cheval batterie".toCharArray(), tours)
        refuse(f.replace("\"tours\": 100000", "\"tours\": 2000000000"), "cheval batterie", "La sauvegarde est incomplète ou abîmée.")
    }

    @Test fun `un fichier tronque est refuse`() {
        refuse("""{"app":"pilulier","format":3}""", "cheval batterie", "La sauvegarde est incomplète ou abîmée.")
    }

    @Test fun `la lecture en clair renvoie vers le mot de passe`() {
        val f = Chiffrement.chiffrer(clair, "cheval batterie".toCharArray(), tours)
        try {
            Sauvegarde.importer(f)
            fail("devait être refusé")
        } catch (e: SauvegardeIllisible) {
            assertEquals("Cette sauvegarde est chiffrée : il faut son mot de passe.", e.message)
        }
    }

    @Test fun `le mot de passe a huit caracteres au moins`() {
        assertFalse(Chiffrement.motDePasseValide("1234567"))
        assertTrue(Chiffrement.motDePasseValide("12345678"))
    }
}
