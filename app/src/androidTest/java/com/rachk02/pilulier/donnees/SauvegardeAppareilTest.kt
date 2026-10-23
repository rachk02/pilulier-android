package com.rachk02.pilulier.donnees

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/*
 * La sauvegarde chiffrée sur le vrai téléphone : le chiffrement d'Android n'est pas celui de l'ordinateur
 * où tournent les tests unitaires, et c'est lui qui doit relire ce qu'il a écrit. Bases en mémoire : rien
 * ne touche aux données de l'application.
 */
@RunWith(AndroidJUnit4::class)
class SauvegardeAppareilTest {
    private val contexte = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var source: BaseDePilulier
    private lateinit var cible: BaseDePilulier

    @Before fun ouvrir() {
        source = Room.inMemoryDatabaseBuilder(contexte, BaseDePilulier::class.java).build()
        cible = Room.inMemoryDatabaseBuilder(contexte, BaseDePilulier::class.java).build()
    }

    @After fun fermer() { source.close(); cible.close() }

    @Test fun unCarnetChiffreRevientEntierSurUnAutreTelephone() = runBlocking {
        val d = Depot(source)
        d.chargerExemple(null, EXEMPLE_MEDICAMENTS.map { it.med.nom }.toSet())
        val clair = d.exporter()

        val debut = System.currentTimeMillis()
        val chiffre = Chiffrement.chiffrer(clair, "cheval batterie agrafe".toCharArray())
        val duree = System.currentTimeMillis() - debut
        /* 600 000 tours : le prix d'une bonne clé, mais pas au point de faire croire à une panne. */
        assertTrue("chiffrer a pris $duree ms", duree < 15_000)
        EXEMPLE_MEDICAMENTS.forEach { assertFalse(it.med.nom, chiffre.contains(it.med.nom)) }

        val e = Depot(cible)
        e.restaurer(Chiffrement.dechiffrer(chiffre, "cheval batterie agrafe".toCharArray()))
        val avant = source.copie(); val apres = cible.copie()
        assertEquals(avant.profils().map { it.nom }, apres.profils().map { it.nom })
        assertEquals(avant.medicaments().map { it.nom }.sorted(), apres.medicaments().map { it.nom }.sorted())
        assertEquals(avant.plans().size, apres.plans().size)
        assertEquals(EXEMPLE_MEDICAMENTS.size, e.medicaments(apres.profils().single().id).first().size)
    }

    @Test fun unMauvaisMotDePasseNeRemplaceRien() = runBlocking {
        val d = Depot(source)
        d.chargerExemple(null, EXEMPLE_MEDICAMENTS.map { it.med.nom }.toSet())
        val chiffre = Chiffrement.chiffrer(d.exporter(), "cheval batterie agrafe".toCharArray())
        val e = Depot(cible)
        e.creerProfil("Témoin", "Moi")
        try {
            e.restaurer(Chiffrement.dechiffrer(chiffre, "cheval batterie agrafE".toCharArray()))
            fail("devait être refusé")
        } catch (_: SauvegardeIllisible) { }
        assertEquals(listOf("Témoin"), cible.copie().profils().map { it.nom })
    }
}
