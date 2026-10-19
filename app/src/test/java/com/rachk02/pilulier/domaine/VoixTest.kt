package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Profil
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class VoixTest {
    @Test fun `les heures en toutes lettres`() {
        assertEquals("huit heures", heureEnMots(LocalTime.of(8, 0)))
        assertEquals("midi et demie", heureEnMots(LocalTime.of(12, 30)))
        assertEquals("vingt et une heures et quart", heureEnMots(LocalTime.of(21, 15)))
        assertEquals("dix heures 55", heureEnMots(LocalTime.of(10, 55)))
    }

    @Test fun `les doses avec leur genre et leur pluriel`() {
        assertEquals("un demi-comprimé", doseEnMots(0.5, Forme.COMPRIME))
        assertEquals("une gélule", doseEnMots(1.0, Forme.GELULE))
        assertEquals("quatre gouttes", doseEnMots(4.0, Forme.GOUTTES))
        assertEquals("un comprimé et demi", doseEnMots(1.5, Forme.COMPRIME))
        assertEquals("une gélule et demie", doseEnMots(1.5, Forme.GELULE))
        assertEquals("un quart de comprimé", doseEnMots(0.25, Forme.COMPRIME))
    }

    @Test fun `l'annonce du rappel`() {
        val m1 = Medicament(id = 1, profilId = 1, nom = "Paracétamol", dosage = "500 mg")
        val m2 = Medicament(id = 2, profilId = 1, nom = "Vitamine D", forme = Forme.GOUTTES, dosage = "10 000 UI", repas = Repas.PENDANT)
        val p = Plan(medId = 1, profilId = 1)
        val j = LocalDate.of(2026, 10, 12)
        val h = LocalTime.of(8, 0)
        val cr = Creneau(Profil(id = 1, nom = "Jean"), j, h, listOf(
            Dose(m1, p, null, j, h, 1.0, Statut.A_PRENDRE), Dose(m2, p, null, j, h, 4.0, Statut.A_PRENDRE)))
        assertEquals("Il est huit heures. Un comprimé de Paracétamol, 500 milligrammes. " +
            "Quatre gouttes de Vitamine D, 10 000 unités, pendant le repas. En tout, deux médicaments.",
            phraseRappel(cr, plusieurs = false))
        assertEquals(true, phraseRappel(cr, plusieurs = true).contains("Jean, c'est l'heure de vos médicaments."))
    }
}
