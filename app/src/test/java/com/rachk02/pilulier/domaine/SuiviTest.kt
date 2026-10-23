package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Mesure
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Prise
import com.rachk02.pilulier.donnees.Profil
import com.rachk02.pilulier.donnees.Symptome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class SuiviTest {
    private val zone = ZoneOffset.UTC
    private val lundi = LocalDate.of(2026, 10, 12)

    private fun med(id: Long, nom: String, stock: Double? = 20.0, dci: String = "", boite: Double? = 30.0, prix: Double? = null) =
        Medicament(id = id, profilId = 1, nom = nom, dci = dci, stock = stock, qteBoite = boite, prixBoite = prix)

    private fun plan(medId: Long, vararg h: String) =
        Plan(id = medId, medId = medId, profilId = 1, horaires = h.map { Horaire(LocalTime.parse(it), 1.0) })

    private fun prise(medId: Long, creneau: String, statut: StatutEnregistre, a: String? = null) =
        Prise(profilId = 1, medId = medId, planId = medId, creneau = creneau, prevuA = 0, statut = statut, dose = 1.0,
            priseA = a?.let { java.time.LocalDateTime.parse(it).toInstant(zone).toEpochMilli() })

    private val meds = listOf(med(1, "Paracétamol"), med(2, "Ramipril", dci = "Ramipril"))
    private val plans = listOf(plan(1, "08:00", "20:00"), plan(2, "08:00"))

    private fun dosesDe(prises: List<Prise>, maintenant: java.time.LocalDateTime) =
        { d: LocalDate -> dosesDuJour(d, meds, plans, prises, maintenant) }

    @Test fun `serie et observance par medicament`() {
        val prises = listOf(
            prise(1, "2026-10-11T08:00", StatutEnregistre.PRIS), prise(1, "2026-10-11T20:00", StatutEnregistre.PRIS),
            prise(2, "2026-10-11T08:00", StatutEnregistre.SAUTE),
        )
        val dd = dosesDe(prises, lundi.atTime(9, 0))
        val s = serieObservance(lundi, 2, dd)
        assertEquals(listOf(3, 3), s.map { it.prevues })
        /* Hier tout est jugé ; aujourd'hui à 9 h, rien ne l'est encore (fenêtre de 90 min). */
        assertEquals(listOf(3, 0), s.map { it.jugees })
        assertEquals(67, s[0].taux)
        assertNull(s[1].taux)
        val par = observanceParMedicament(lundi, 2, dd)
        assertEquals(listOf("Ramipril", "Paracétamol"), par.map { it.med.nom })
        assertEquals(0, par[0].taux)
        assertEquals(100, par[1].taux)
    }

    @Test fun `ponctualite - un ecart de plus d'une demi-journee est une saisie apres coup`() {
        val prises = listOf(
            prise(1, "2026-10-11T08:00", StatutEnregistre.PRIS, "2026-10-11T08:20"),
            prise(1, "2026-10-11T20:00", StatutEnregistre.PRIS, "2026-10-12T09:00"),
            prise(2, "2026-10-11T08:00", StatutEnregistre.PRIS, "2026-10-11T07:50"),
        )
        val e = ecartsDePrise(lundi, 2, dosesDe(prises, lundi.atTime(23, 0)), zone)
        assertEquals(listOf(Ecart(8.0, 20), Ecart(8.0, -10)), e)
    }

    @Test fun `stock et liste pour la pharmacie`() {
        val m = listOf(med(1, "A", stock = 10.0, boite = 30.0, prix = 1000.0), med(2, "B", stock = 100.0), med(3, "C", stock = null))
        val pl = mapOf(1L to listOf(plan(1, "08:00", "20:00")), 2L to listOf(plan(2, "08:00")), 3L to listOf(plan(3, "08:00")))
        val etats = etatsDuStock(m, { pl[it].orEmpty() }, lundi)
        assertEquals(listOf("C", "A", "B"), etats.map { it.med.nom })
        assertEquals(5, etats[1].restants)
        assertTrue(etats[1].urgent)
        assertFalse(etats[2].urgent)
        val liste = listePharmacie(etats, 30)
        /* A : 60 pour 30 jours, 10 en stock, 50 à racheter, donc 2 boîtes de 30. */
        val a = liste.articles.first { it.med.nom == "A" }
        assertEquals(50, a.besoin)
        assertEquals(2, a.boites)
        assertEquals(2000.0, liste.total, 0.0)
        assertTrue(liste.articles.none { it.med.nom == "B" })
    }

    @Test fun `securite - reconnaissance sans accents et suspects`() {
        val furo = Medicament(id = 9, profilId = 1, nom = "Furosémide 40")
        assertEquals("diuretique_anse", familleDe(furo)?.id)
        assertEquals(listOf("Ramipril"), suspects("toux_seche", meds).map { it.med.nom })
        assertTrue("toux_seche" in symptomesSurveilles(meds).map { it.cle })
        assertTrue(symptomesSurveilles(meds).size <= 8)
    }

    @Test fun `mesures ecrites avec la precision de l'appareil`() {
        assertEquals("74,3 kg", formatMesure(Mesure(profilId = 1, type = TypeMesure.POIDS, v1 = 74.30001)))
        assertEquals("130/82 · 77 bpm", formatMesure(Mesure(profilId = 1, type = TypeMesure.TENSION, v1 = 130.0, v2 = 82.0, v3 = 77.0)))
        assertEquals("1,1 g/L", formatMesure(Mesure(profilId = 1, type = TypeMesure.GLYCEMIE, v1 = 1.10)))
    }

    @Test fun `bulletin du jour - aucun tiret cadratin et l'apercu relit le statut`() {
        val prises = listOf(prise(1, "2026-10-12T08:00", StatutEnregistre.PRIS, "2026-10-12T08:05"))
        val d = Dossier(Profil(nom = "Jean"), lundi, dosesDe(prises, lundi.atTime(12, 0)), { "cp" },
            symptomes = listOf(Symptome(profilId = 1, cle = "vertiges", le = lundi.atTime(10, 0).toInstant(zone).toEpochMilli())),
            zone = zone)
        val t = bulletinDuJour(d)
        assertFalse(t.contains(0x2014.toChar()))
        assertTrue(t.contains("Prises validées : 1 / 3"))
        assertTrue(t.contains("Oubliées : 1"))
        assertTrue(t.contains("(pris à 08:05)"))
        assertTrue(t.contains("Vertiges"))
        val lignes = t.lines()
        assertEquals(Statut.PRIS, Marques.statutDeLigne(lignes.first { it.contains("08:00  Paracétamol") }))
        assertEquals(Statut.EN_RETARD, Marques.statutDeLigne(lignes.first { it.contains("08:00  Ramipril") }))
    }

    @Test fun `bilan de la semaine et liste pharmacie`() {
        val d = Dossier(Profil(nom = "Jean"), lundi, dosesDe(emptyList(), lundi.atTime(23, 0)), { "cp" }, zone = zone)
        val s = bilanDeLaSemaine(d)
        assertFalse(s.contains(0x2014.toChar()))
        assertTrue(s.contains("Observance : 0%"))
        assertTrue(s.contains("Le plus souvent oublié"))
        val vide = listePourLaPharmacie(d, ListePharmacie(emptyList(), 0.0, 30), "FCFA")
        assertTrue(vide.contains("Rien à racheter"))
        /* Le séparateur des milliers est une espace insécable : on vérifie les chiffres et la devise. */
        val m = montant(1500.0, "FCFA")
        assertEquals("1500", m.filter(Char::isDigit))
        assertTrue(m.endsWith(" FCFA"))
    }

    @Test fun `le bilan de la semaine ecrit les constantes avec leurs accents`() {
        val m = Mesure(profilId = 1, type = TypeMesure.GLYCEMIE, v1 = 1.1, le = lundi.atTime(8, 0).toInstant(zone).toEpochMilli())
        val d = Dossier(Profil(nom = "Jean"), lundi, dosesDe(emptyList(), lundi.atTime(23, 0)), { "cp" }, mesures = listOf(m), zone = zone)
        assertTrue(bilanDeLaSemaine(d).contains("glycémie : 1,1 g/L"))
    }

    @Test fun `graduations aux pas ronds`() {
        assertEquals(listOf(-50.0, -25.0, 0.0, 25.0), graduations(-57.5, 30.0))
        assertEquals(listOf(75.0, 100.0, 125.0), graduations(52.5, 147.5))
        assertEquals(listOf(36.0, 37.0, 38.0, 39.0), graduations(35.8, 39.2))
        assertEquals("37", texteAxe(37.0))
        assertEquals("36,5", texteAxe(36.5))
    }
}
