package com.rachk02.pilulier.verrou

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/* Le code sur le vrai téléphone, dans la version d'essai : ses réglages sont les siens, effacés après. */
@RunWith(AndroidJUnit4::class)
class VerrouAppareilTest {
    private val verrou = Verrou(InstrumentationRegistry.getInstrumentation().targetContext)

    /* retirer() écrit en arrière-plan ; le processus d'essai s'arrête parfois avant : on attend l'écriture. */
    @After fun effacer() {
        verrou.retirer()
        InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("verrou", 0).edit().clear().commit()
    }

    @Test fun leBonCodeOuvreEtLesErreursImposentUneAttente() = runBlocking {
        verrou.definir("482916")
        assertTrue(verrou.actif)
        assertEquals(Verrou.Reponse.Juste, verrou.essayer("482916"))

        repeat(4) { assertTrue(verrou.essayer("000000") is Verrou.Reponse.Faux) }
        val cinquieme = verrou.essayer("000000")
        assertTrue("$cinquieme", cinquieme is Verrou.Reponse.Attendre)
        /* Pendant l'attente, même le bon code est refusé : c'est ce qui rend les essais en série coûteux. */
        assertTrue(verrou.essayer("482916") is Verrou.Reponse.Attendre)
        assertTrue(verrou.attente() in 1..30_000)
    }

    @Test fun retirerLeCodeLibereLApplication() = runBlocking {
        verrou.definir("482916")
        verrou.retirer()
        assertFalse(verrou.actif)
        assertFalse(verrou.verrouille)
    }

    @Test fun unRetourAussitotNeVerrouillePas() = runBlocking {
        verrou.definir("482916")
        verrou.sortieAccompagnee(); verrou.quitte(); verrou.revient()
        assertFalse(verrou.verrouille)
        verrou.quitte(); verrou.revient()
        assertFalse(verrou.verrouille)
    }
}
