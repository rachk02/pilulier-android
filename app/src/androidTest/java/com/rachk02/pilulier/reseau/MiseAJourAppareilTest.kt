package com.rachk02.pilulier.reseau

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/*
 * La recherche de mise à jour, réseau compris, contre un faux site servi par l'ordinateur, joint par
 * « adb reverse tcp:8765 tcp:8765 » (permis en clair dans la version d'essai seulement). Le faux site note les en-têtes reçus.
 */
@RunWith(AndroidJUnit4::class)
class MiseAJourAppareilTest {
    private val c = InstrumentationRegistry.getInstrumentation().targetContext
    private val faux = "http://127.0.0.1:8765/"

    @After fun oublier() { c.getSharedPreferences("mise-a-jour", 0).edit().clear().commit() }

    @Test fun uneVersionPlusRecenteEstAnnonceeEtGardee() = runBlocking {
        val r = MiseAJour.verifier(c, faux + "version.json")
        assertTrue("$r", r is MiseAJour.Resultat.Disponible)
        assertEquals("99.0", MiseAJour.annonce(c)?.version)
    }

    @Test fun unSiteMuetEstUnEchecQuiNAnnonceRien() = runBlocking {
        val r = MiseAJour.verifier(c, "http://127.0.0.1:8766/version.json")
        assertTrue("$r", r is MiseAJour.Resultat.Echec)
        assertNull(MiseAJour.annonce(c))
    }

    @Test fun laVraieVersionPubliqueEstLisible() = runBlocking {
        /* Le vrai site : la version d'essai porte un numéro plus récent que la dernière publiée. */
        val r = MiseAJour.verifier(c)
        assertTrue("$r", r is MiseAJour.Resultat.AJour)
    }
}
