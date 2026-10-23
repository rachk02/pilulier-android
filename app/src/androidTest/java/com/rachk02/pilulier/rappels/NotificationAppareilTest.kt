package com.rachk02.pilulier.rappels

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rachk02.pilulier.domaine.Creneau
import com.rachk02.pilulier.domaine.dosesDuJour
import com.rachk02.pilulier.donnees.EXEMPLE_MEDICAMENTS
import com.rachk02.pilulier.donnees.EXEMPLE_PROFIL
import com.rachk02.pilulier.donnees.Plan
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/*
 * La notification de rappel telle qu'Android la tient, dans la version d'essai : avec la discrétion, ni le
 * nom de la personne ni ceux des médicaments, et pas de « Tout pris » ; sans elle, tout le détail.
 * Le créneau est fabriqué en mémoire : aucune alarme n'est posée.
 */
@RunWith(AndroidJUnit4::class)
class NotificationAppareilTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val c = instr.targetContext
    private val nm = c.getSystemService(NotificationManager::class.java)
    private val jour = LocalDate.now()

    @Before fun autoriser() {
        if (Build.VERSION.SDK_INT >= 33) instr.uiAutomation.grantRuntimePermission(c.packageName, Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun ranger() {
        nm.cancelAll()
        Discretion.regler(c, false)
    }

    private fun creneau(): Creneau {
        val profil = EXEMPLE_PROFIL.copy(id = 1)
        val meds = EXEMPLE_MEDICAMENTS.take(2).mapIndexed { i, e -> e.med.copy(id = i + 1L, profilId = 1, debut = jour) }
        /* Les deux à la même heure : un créneau de deux médicaments. */
        val horaire = EXEMPLE_MEDICAMENTS.first().horaires.first()
        val plans = meds.map { m -> Plan(id = m.id, medId = m.id, profilId = 1, horaires = listOf(horaire)) }
        val heure = plans.first().horaires.first().heure
        val doses = dosesDuJour(jour, meds, plans, emptyList(), jour.atTime(heure)).filter { it.heure == heure }
        return Creneau(profil, jour, heure, doses)
    }

    private fun affichee(): Notification {
        Thread.sleep(500)
        return nm.activeNotifications.single().notification
    }

    @Test fun enDiscretionRienNeDitDeQuiNiQuoi() {
        val cr = creneau()
        Discretion.regler(c, true)
        Rappels.notifier(c, cr, 90, essai = true)
        val n = affichee()
        val titre = n.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        val texte = n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        assertFalse(titre, titre.contains(cr.profil.nom))
        cr.doses.forEach { d -> assertFalse(texte, texte.contains(d.med.nom)); assertFalse(titre, titre.contains(d.med.nom)) }
        assertTrue(texte, texte.contains(cr.doses.size.toString()))
        assertEquals(1, n.actions.size)
    }

    @Test fun sansDiscretionLeDetailEstLa() {
        val cr = creneau()
        Rappels.notifier(c, cr, 90, essai = true)
        val n = affichee()
        val texte = n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        cr.doses.forEach { d -> assertTrue(texte, texte.contains(d.med.nom)) }
        assertEquals(2, n.actions.size)
    }
}
