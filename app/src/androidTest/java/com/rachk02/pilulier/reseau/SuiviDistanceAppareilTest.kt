package com.rachk02.pilulier.reseau

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rachk02.pilulier.PilulierApplication
import com.rachk02.pilulier.donnees.EXEMPLE_MEDICAMENTS
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/*
 * Le suivi à distance de bout en bout, contre le relais du site lancé sur l'ordinateur et joint par
 * « adb reverse tcp:8767 tcp:8767 ». Carnet d'exemples fictifs, vidé après ; liaisons oubliées après.
 */
@RunWith(AndroidJUnit4::class)
class SuiviDistanceAppareilTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as PilulierApplication
    private val relais = "http://127.0.0.1:8767/api/suivi"

    @Before fun preparer() = runBlocking {
        app.depot.toutEffacer()
        app.depot.chargerExemple(null, EXEMPLE_MEDICAMENTS.map { it.med.nom }.toSet())
        app.getSharedPreferences("suivi-distance", 0).edit().clear().commit()
        Unit
    }

    @After fun ranger() = runBlocking {
        SuiviDistance.liens(app).forEach { SuiviDistance.rompre(app, it) }
        app.depot.toutEffacer()
        com.rachk02.pilulier.rappels.Rappels.armer(app)
        Unit
    }

    @Test fun leProcheLitCeQuePublieLaPersonneSuivie() = runBlocking {
        val profil = app.depot.carnets().profils.single()
        val partage = SuiviDistance.commencerPartage(app, profil.id, profil.nom, relais)
        assertNull(partage.erreur)
        assertTrue(SuiviDistance.liens(app).single().dernier > 0)
        /* Pour le lecteur indépendant, côté ordinateur : le code et l'identifiant, dans le journal du test. */
        val id = Liaison.cles(partage.code).id
        android.util.Log.i("PilulierEssai", "code=${partage.code} id=$id")
        android.util.Log.i("PilulierEssai", "bloc=" + Reseau.appeler("$relais?id=$id").corps)

        /* Le proche : une liaison qui suit, avec le même code. */
        val proche = SuiviDistance.Lien(partage.code, relais, SuiviDistance.Role.SUIT)
        val recu = SuiviDistance.recevoir(app, proche).getOrThrow()!!
        assertEquals(profil.nom, recu.rapport["profil"]!!.jsonObject["nom"]!!.jsonPrimitive.content)
        val noms = recu.rapport["doses"]!!.jsonArray.map { it.jsonObject["nom"]!!.jsonPrimitive.content }.toSet()
        assertTrue("$noms", noms.isNotEmpty() && noms.all { n -> EXEMPLE_MEDICAMENTS.any { it.med.nom == n } })

        /* Un compte rendu plus ancien que le dernier lu est refusé. */
        val plusTard = proche.copy(dernier = recu.lien.dernier + 60_000)
        assertTrue(SuiviDistance.recevoir(app, plusTard).isFailure)

        /* Rompre efface le bloc du relais : le proche ne trouve plus rien. */
        SuiviDistance.rompre(app, SuiviDistance.liens(app).single { it.role == SuiviDistance.Role.PARTAGE })
        assertNull(SuiviDistance.recevoir(app, proche).getOrThrow())
    }

    /* Une sauvegarde d'un autre carnet restaurée : la liaison du carnet remplacé ne doit pas publier la santé
       de la personne qui prend son numéro de profil. Elle est rompue, et son compte rendu effacé du relais. */
    @Test fun restaurerUnAutreCarnetRompLaLiaison() = runBlocking {
        val profil = app.depot.carnets().profils.single()
        val partage = SuiviDistance.commencerPartage(app, profil.id, profil.nom, relais)
        val proche = SuiviDistance.Lien(partage.code, relais, SuiviDistance.Role.SUIT)
        val autre = app.depot.exporter().replace("\"Exemple\"", "\"Autre personne\"")
        val vm = com.rachk02.pilulier.ui.PilulierViewModel(app.depot) { id -> SuiviDistance.oublier(app, id) }
        assertNull(vm.restaurer(autre))
        assertTrue(SuiviDistance.liens(app).isEmpty())
        assertNull(SuiviDistance.recevoir(app, proche).getOrThrow())
    }

    @Test fun leRelaisDitSiSonStockageEstDurable() = runBlocking {
        assertEquals("memoire", SuiviDistance.stockage(relais))
        assertNull(SuiviDistance.stockage("http://127.0.0.1:8766/api/suivi"))
    }
}
