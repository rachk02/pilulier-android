package com.rachk02.pilulier.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rachk02.pilulier.MainActivity
import com.rachk02.pilulier.PilulierApplication
import com.rachk02.pilulier.donnees.EXEMPLE_MEDICAMENTS
import com.rachk02.pilulier.rappels.Rappels
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/*
 * Les écrans de la version d'essai, sur un carnet d'exemples entièrement fictifs. Le carnet est vidé et
 * les alarmes retirées après chaque essai : rien ne sonne plus tard sur le téléphone.
 */
@RunWith(AndroidJUnit4::class)
class EcransAppareilTest {
    @get:Rule val regle = createEmptyComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as PilulierApplication
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before fun preparer() = runBlocking {
        app.verrou.retirer()
        app.depot.toutEffacer()
        app.depot.chargerExemple(null, EXEMPLE_MEDICAMENTS.map { it.med.nom }.toSet())
        app.depot.terminerAccueil()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun ranger() = runBlocking {
        scenario.close()
        app.depot.toutEffacer()
        Rappels.armer(app)
        Unit
    }

    private fun texte(t: String) = regle.onAllNodesWithText(t, substring = true, ignoreCase = true).onFirst()

    @Test fun leJourMontreLeCarnet() {
        regle.waitUntil(10_000) { regle.onAllNodesWithText(EXEMPLE_MEDICAMENTS.first().med.nom).fetchSemanticsNodes().isNotEmpty() }
        texte(EXEMPLE_MEDICAMENTS.first().med.nom).assertExists()
    }

    @Test fun leSuiviDessineSesGraphesEtLeursLegendes() {
        regle.waitUntil(10_000) { regle.onAllNodesWithText(EXEMPLE_MEDICAMENTS.first().med.nom).fetchSemanticsNodes().isNotEmpty() }
        regle.onNodeWithContentDescription("Suivi").performClick()
        texte("Observance").assertExists()
        texte("part prise").assertExists()
        texte("non prise").assertExists()
        texte("Répartition").assertExists()
        texte("validées").assertExists()
    }

    /* Chaque groupe des réglages s'ouvre, défile jusqu'en bas et se referme : c'est là que l'application se figeait. */
    @Test fun chaqueGroupeDesReglagesSOuvreEtDefile() {
        regle.waitUntil(10_000) { regle.onAllNodesWithText(EXEMPLE_MEDICAMENTS.first().med.nom).fetchSemanticsNodes().isNotEmpty() }
        regle.onNodeWithContentDescription("Régl.").performClick()
        for (g in com.rachk02.pilulier.ui.reglages.Groupe.entries) {
            val titre = app.getString(g.titre)
            regle.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(titre))
            regle.onNodeWithText(titre).performClick()
            regle.onNodeWithText("‹ Tous les réglages", ignoreCase = true).assertExists()
            regle.onAllNodes(hasScrollAction()).onFirst().performScrollToIndex(0)
            regle.onNodeWithText("‹ Tous les réglages", ignoreCase = true).performClick()
        }
        texte("Rechercher un réglage").assertExists()
    }

    @Test fun laRechercheMeneAuBonGroupe() {
        regle.waitUntil(10_000) { regle.onAllNodesWithText(EXEMPLE_MEDICAMENTS.first().med.nom).fetchSemanticsNodes().isNotEmpty() }
        regle.onNodeWithContentDescription("Régl.").performClick()
        regle.onNodeWithText("Rechercher un réglage").performTextInput("empreinte")
        regle.onNodeWithText("Empreinte ou visage").performClick()
        texte("Verrouiller par un code").assertExists()
    }

    @Test fun laSauvegardeExigeDeuxFoisLeMemeMotDePasse() {
        regle.waitUntil(10_000) { regle.onAllNodesWithText(EXEMPLE_MEDICAMENTS.first().med.nom).fetchSemanticsNodes().isNotEmpty() }
        regle.onNodeWithContentDescription("Régl.").performClick()
        regle.onNodeWithText(app.getString(com.rachk02.pilulier.ui.reglages.Groupe.DONNEES.titre)).performClick()
        regle.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Sauvegarder"))
        regle.onNodeWithText("Sauvegarder").performClick()
        val bouton = regle.onNodeWithText("Chiffrer et enregistrer", ignoreCase = true)
        bouton.assertIsNotEnabled()
        regle.onNodeWithText("Mot de passe").performTextInput("cheval batterie")
        regle.onNodeWithText("Le même, encore une fois").performTextInput("cheval batteri")
        texte("ne sont pas les mêmes").assertExists()
        bouton.assertIsNotEnabled()
        regle.onNode(hasText("Le même, encore une fois")).performTextInput("e")
        bouton.assertIsEnabled()
    }
}
