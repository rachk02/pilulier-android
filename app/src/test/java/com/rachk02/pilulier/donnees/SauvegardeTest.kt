package com.rachk02.pilulier.donnees

import com.rachk02.pilulier.domaine.Forme
import com.rachk02.pilulier.domaine.Horaire
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.StatutEnregistre
import com.rachk02.pilulier.domaine.TypeMesure
import com.rachk02.pilulier.domaine.TypePlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/* Données entièrement fictives : aucune sauvegarde réelle n'entre dans le dépôt. */
class SauvegardeTest {

    @Test fun `aller-retour au format 2`() {
        val c = Contenu(
            profils = listOf(Profil(id = 1, nom = "Exemple", medecinNom = "Dr Martin", creeLe = 5,
                naissance = LocalDate.of(1960, 1, 1), sexe = "M", groupeSanguin = "O+", poidsKg = 70.5,
                aucuneAllergie = true, pathologies = "Exemple", urgenceNom = "Marie Dupont", urgenceTelephone = "00 00 00 00 00")),
            medicaments = listOf(Medicament(id = 3, profilId = 1, nom = "Paracétamol", forme = Forme.GELULE,
                repas = Repas.A_JEUN, debut = LocalDate.of(2026, 1, 2), stock = 12.5, prixBoite = null, creeLe = 7)),
            plans = listOf(Plan(id = 4, medId = 3, profilId = 1, type = TypePlan.CERTAINS_JOURS,
                horaires = listOf(Horaire(LocalTime.of(8, 0), 0.5)), joursSemaine = setOf(0, 3))),
            prises = listOf(Prise(id = 9, profilId = 1, medId = 3, planId = 4, creneau = "2026-01-02T08:00",
                prevuA = 100, statut = StatutEnregistre.PRIS, priseA = 120, dose = 0.5, majLe = 130)),
            reglages = listOf(Reglage(Reglages.ACCUEILLI, "true")),
            mesures = listOf(Mesure(id = 2, profilId = 1, type = TypeMesure.TENSION, v1 = 130.0, v2 = 80.0, le = 55)),
            symptomes = listOf(Symptome(id = 6, profilId = 1, cle = "vertiges", intensite = 3, le = 66)),
        )
        assertEquals(c, Sauvegarde.importer(Sauvegarde.exporter(c)))
    }

    @Test fun `la boite et ses photos survivent a l'aller-retour`() {
        val med = Medicament(id = 3, profilId = 1, nom = "Essairine", peremption = LocalDate.of(2027, 11, 30),
            lot = "ESSAI42", gtin = "09990000000012", photo = "a.jpg", photoDos = "b.jpg", creeLe = 7)
        val c = Contenu(profils = listOf(Profil(id = 1, nom = "Exemple", creeLe = 5)), medicaments = listOf(med),
            photos = mapOf("a.jpg" to byteArrayOf(1, 2, 3), "b.jpg" to byteArrayOf(4), "orpheline.jpg" to byteArrayOf(9)))
        val lu = Sauvegarde.importer(Sauvegarde.exporter(c))
        assertEquals(med, lu.medicaments.single())
        /* Une photo qu'aucun médicament ne cite n'est pas restaurée. */
        assertEquals(setOf("a.jpg", "b.jpg"), lu.photos.keys)
        assertTrue(lu.photos.getValue("a.jpg").contentEquals(byteArrayOf(1, 2, 3)))
    }

    @Test fun `les transmissions survivent a l'aller-retour, sauf celles d'un profil absent`() {
        val c = Contenu(profils = listOf(Profil(id = 1, nom = "Exemple", creeLe = 5)),
            transmissions = listOf(
                Transmission(id = 1, profilId = 1, texte = "A bien dormi", auteur = "Aidant fictif", important = false, le = 10),
                Transmission(id = 2, profilId = 1, texte = "Refuse le comprimé du soir", important = true, le = 20),
                Transmission(id = 3, profilId = 9, texte = "Orpheline", le = 30)))
        assertEquals(c.transmissions.take(2), Sauvegarde.importer(Sauvegarde.exporter(c)).transmissions)
    }

    @Test fun `un nom de photo qui sort du dossier est refuse`() {
        val med = Medicament(id = 3, profilId = 1, nom = "X", photo = "../x.jpg", creeLe = 7)
        val c = Contenu(profils = listOf(Profil(id = 1, nom = "Exemple", creeLe = 5)), medicaments = listOf(med),
            photos = mapOf("../x.jpg" to byteArrayOf(1)))
        assertTrue(Sauvegarde.importer(Sauvegarde.exporter(c)).photos.isEmpty())
    }

    @Test fun `lecture d'une sauvegarde de l'ancien Pilulier`() {
        val ancien = """
        {"app":"pilulier","format":1,"version":3,"data":{
          "profiles":{"rows":[{"id":1,"name":"Exemple","relation":"Proche","doctor_name":"Dr Martin","archived":0,"created_at":10,
             "birthdate":"1960-01-01","sex":"M","blood_type":"A+","weight_kg":72,"allergies":"Exemple","conditions":"Exemple",
             "emergency_name":"Marie Dupont","emergency_phone":"00 00 00 00 00"}],"seq":1},
          "meds":{"rows":[
            {"id":2,"profile_id":1,"name":"Paracétamol","dci":"Paracétamol","form":"gelule","strength":"500 mg",
             "color":"#2f5068","food_rule":"during","start_date":"2026-01-01","end_date":null,
             "stock_qty":20,"stock_alert":5,"pack_qty":20,"pack_price":500,"archived":0},
            {"id":7,"profile_id":99,"name":"Orphelin"}],"seq":7},
          "schedules":{"rows":[{"id":3,"med_id":2,"profile_id":1,"kind":"weekdays",
             "times":"[{\"t\":\"08:00\",\"dose\":0.5},{\"t\":\"20:00\",\"dose\":1}]","weekdays":"[1,3,5]",
             "interval_days":1,"cycle_on":0,"cycle_off":0,"anchor_date":"2026-01-01","active":1}],"seq":3},
          "intakes":{"rows":[
            {"id":4,"profile_id":1,"med_id":2,"schedule_id":3,"slot":"2026-01-05T08:00","planned_at":1000,
             "status":"taken","taken_at":1100,"dose":0.5},
            {"id":5,"profile_id":1,"med_id":2,"schedule_id":3,"slot":"2026-01-05T20:00","planned_at":2000,"status":"pending"}],"seq":5},
          "measures":{"rows":[{"id":1,"profile_id":1,"kind":"weight","v1":74.3,"at":3000}],"seq":1},
          "symptoms":{"rows":[{"id":1,"profile_id":1,"key":"fatigue","severity":2,"at":4000}],"seq":1},
          "settings":{"rows":[{"id":"alarm_window_min","value":"60"},{"id":"theme","value":"\"dark\""},
             {"id":"caregiver_name","value":"\"Marie Dupont\""},{"id":"active_profile","value":"1"}],"seq":0}
        }}""".trimIndent()
        val c = Sauvegarde.importer(ancien)
        assertEquals(listOf("Exemple"), c.profils.map { it.nom })
        val pr = c.profils.single()
        assertEquals(LocalDate.of(1960, 1, 1), pr.naissance)
        assertEquals("A+", pr.groupeSanguin)
        assertEquals("Marie Dupont", pr.urgenceNom)
        assertEquals(false, pr.aucuneAllergie)
        /* Le médicament d'un profil absent est écarté : la base refuserait sa clé étrangère. */
        assertEquals(listOf(2L), c.medicaments.map { it.id })
        val m = c.medicaments.single()
        assertEquals(Forme.GELULE, m.forme)
        assertEquals(Repas.PENDANT, m.repas)
        assertEquals(0xFF2F5068, m.couleur)
        assertEquals(20.0, m.stock!!, 0.0)
        val p = c.plans.single()
        assertEquals(TypePlan.CERTAINS_JOURS, p.type)
        assertEquals(listOf(Horaire(LocalTime.of(8, 0), 0.5), Horaire(LocalTime.of(20, 0), 1.0)), p.horaires)
        assertEquals(setOf(1, 3, 5), p.joursSemaine)
        /* Seules les réponses réelles sont reprises : « pending » n'est pas une prise. */
        assertEquals(listOf(StatutEnregistre.PRIS), c.prises.map { it.statut })
        assertEquals(TypeMesure.POIDS, c.mesures.single().type)
        assertEquals("fatigue", c.symptomes.single().cle)
        val r = Reglages.depuis(c.reglages)
        assertEquals(60L, r.fenetreMinutes)
        assertEquals(ChoixTheme.SOMBRE, r.theme)
        assertEquals("Marie Dupont", r.procheNom)
        assertEquals(1L, r.profilActif)
        assertTrue(r.accueilli)
    }

    @Test fun `une sauvegarde d'avant la v3 garde les valeurs par defaut`() {
        val v2 = """{"app":"pilulier","format":2,"tables":{"profils":[{"id":1,"nom":"Exemple","archive":false,"creeLe":1}]}}"""
        val p = Sauvegarde.importer(v2).profils.single()
        assertEquals(null, p.naissance)
        assertEquals("", p.allergies)
        assertEquals(false, p.aucuneAllergie)
    }

    @Test fun `un fichier etranger est refuse sans rien toucher`() {
        for (t in listOf("pas du json", """{"app":"autre"}""", """{"app":"pilulier","format":9}""")) {
            try { Sauvegarde.importer(t); fail("accepté : $t") } catch (_: SauvegardeIllisible) { }
        }
    }
}
