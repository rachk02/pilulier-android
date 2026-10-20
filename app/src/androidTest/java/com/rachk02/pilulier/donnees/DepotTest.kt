package com.rachk02.pilulier.donnees

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rachk02.pilulier.domaine.Horaire
import com.rachk02.pilulier.domaine.Statut
import com.rachk02.pilulier.domaine.dosesDuJour
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class DepotTest {
    private lateinit var base: BaseDePilulier
    private lateinit var depot: Depot
    private val jour = LocalDate.of(2026, 10, 12)

    @Before fun ouvrir() {
        base = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, BaseDePilulier::class.java,
        ).build()
        depot = Depot(base)
    }

    @After fun fermer() = base.close()

    private suspend fun doses(profilId: Long) = dosesDuJour(
        jour, depot.medicaments(profilId).first(), depot.plans(profilId).first(),
        depot.prises(profilId).first(), jour.atTime(9, 0),
    )

    @Test fun priseEtStockAvancentEnsemble() = runBlocking {
        val p = depot.creerProfil("Essai", "Moi")
        val id = depot.enregistrerMedicament(
            Medicament(profilId = p, nom = "Essai", stock = 10.0, debut = jour),
            listOf(Plan(medId = 0, profilId = p, horaires = listOf(Horaire(LocalTime.of(8, 0), 0.5)))),
        )
        val d = doses(p).single()
        depot.marquerPris(d, jour.atTime(8, 5), stockAuto = true)
        depot.marquerPris(doses(p).single(), jour.atTime(8, 6), stockAuto = true)
        assertEquals(9.5, depot.medicament(id)!!.stock!!, 0.0)
        assertEquals(Statut.PRIS, doses(p).single().statut)

        depot.marquerSaute(doses(p).single(), stockAuto = true)
        assertEquals(10.0, depot.medicament(id)!!.stock!!, 0.0)
        depot.annuler(doses(p).single(), stockAuto = true)
        assertEquals(Statut.A_PRENDRE, doses(p).single().statut)
        assertEquals(10.0, depot.medicament(id)!!.stock!!, 0.0)
    }

    @Test fun modifierUnTraitementGardeLHistorique() = runBlocking {
        val p = depot.creerProfil("Essai", "Moi")
        val plan = Plan(medId = 0, profilId = p, horaires = listOf(Horaire(LocalTime.of(8, 0), 1.0)))
        val id = depot.enregistrerMedicament(Medicament(profilId = p, nom = "Essai", debut = jour), listOf(plan))
        depot.marquerPris(doses(p).single(), jour.atTime(8, 0), stockAuto = true)
        depot.enregistrerMedicament(depot.medicament(id)!!.copy(nom = "Essai modifié"), listOf(plan))
        assertEquals(Statut.PRIS, doses(p).single().statut)
    }

    @Test fun lExempleNeVaQueDansLeCarnetChoisi() = runBlocking {
        val p = depot.creerProfil("Essai", "Moi")
        depot.chargerExemple(p, setOf("Paracétamol", "Amoxicilline"), jour)
        val meds = depot.medicaments(p).first()
        assertEquals(setOf("Paracétamol", "Amoxicilline"), meds.map { it.nom }.toSet())
        assertEquals(jour.plusDays(6), meds.first { it.nom == "Amoxicilline" }.fin)
        assertEquals(1, depot.profils.first().size)
        assertTrue(depot.reglages.first().profilActif == p)
    }

    /* Défaut de l'ancien : valider à vide puis annuler faisait apparaître un comprimé. */
    @Test fun annulerUnePriseFaiteAVideNeCreePasDeStock() = runBlocking {
        val p = depot.creerProfil("Essai", "Moi")
        val id = depot.enregistrerMedicament(
            Medicament(profilId = p, nom = "Essai", stock = 0.5, debut = jour),
            listOf(Plan(medId = 0, profilId = p, horaires = listOf(Horaire(LocalTime.of(8, 0), 1.0)))),
        )
        depot.marquerPris(doses(p).single(), jour.atTime(8, 0), stockAuto = true)
        assertEquals(0.0, depot.medicament(id)!!.stock!!, 0.0)
        depot.annuler(doses(p).single(), stockAuto = true)
        assertEquals(0.5, depot.medicament(id)!!.stock!!, 0.0)
        depot.marquerPris(doses(p).single(), jour.atTime(8, 0), stockAuto = true)
        depot.marquerSaute(doses(p).single(), stockAuto = true)
        assertEquals(0.5, depot.medicament(id)!!.stock!!, 0.0)
    }

    @Test fun deplacerUneHeureGardeLaPriseDejaFaite() = runBlocking {
        val p = depot.creerProfil("Essai", "Moi")
        val id = depot.enregistrerMedicament(Medicament(profilId = p, nom = "Essai", debut = jour),
            listOf(Plan(medId = 0, profilId = p, horaires = listOf(Horaire(LocalTime.of(8, 0), 1.0)))))
        depot.marquerPris(doses(p).single(), jour.atTime(8, 0), stockAuto = true)
        depot.enregistrerMedicament(depot.medicament(id)!!.copy(nom = "Autre nom"),
            listOf(Plan(medId = id, profilId = p, horaires = listOf(Horaire(LocalTime.of(8, 30), 1.0)))))
        val d = doses(p)
        assertEquals(listOf(Statut.PRIS, Statut.A_PRENDRE), d.map { it.statut })
        assertEquals("Autre nom", d.first().med.nom)
    }
}
