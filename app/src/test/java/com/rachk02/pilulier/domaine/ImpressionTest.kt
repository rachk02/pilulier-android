package com.rachk02.pilulier.domaine

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Mesure
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Profil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/* Données entièrement fictives : le profil d'exemple, Dr Martin, la Pharmacie du Centre. */
class ImpressionTest {
    private val jour = LocalDate.of(2026, 8, 26)
    private val profil = Profil(id = 1, nom = "Exemple", naissance = LocalDate.of(1960, 1, 1), sexe = "M",
        medecinNom = "Dr Martin", medecinTelephone = "00 00 00 00 00", pharmacieNom = "Pharmacie du Centre",
        pharmacieTelephone = "00 00 00 00 00")
    private val meds = listOf(
        Medicament(id = 1, profilId = 1, nom = "Paracétamol", dosage = "500 mg", consignes = "1 comprimé matin et soir.", debut = jour),
        Medicament(id = 2, profilId = 1, nom = "Comprimé du soir", dosage = "25 mg", repas = Repas.A_JEUN, debut = jour),
    )
    private val plans = mapOf(
        1L to listOf(Plan(medId = 1, profilId = 1, horaires = listOf(Horaire(LocalTime.of(8, 0), 1.0), Horaire(LocalTime.of(20, 0), 1.0)))),
        2L to listOf(Plan(medId = 2, profilId = 1, horaires = listOf(Horaire(LocalTime.of(21, 0), 0.5)))),
    )
    private val unite = { _: Forme -> "cp" }

    @Test fun `fiche d'urgence - un champ vide ne dit jamais aucune allergie`() {
        val f = ficheUrgence(profil, meds, { plans[it].orEmpty() }, unite, jour)
        assertEquals("66 ans · Homme", f.identite)
        assertEquals("Non renseignées", f.avant.single { it.libelle == "Allergies" }.valeur)
        assertEquals(listOf("groupe sanguin", "allergies", "personne à prévenir"), f.manquants)
        assertEquals("08:00 1 cp · 20:00 1 cp", f.traitement.first().horaires)
        val declaree = ficheUrgence(profil.copy(aucuneAllergie = true), meds, { plans[it].orEmpty() }, unite, jour)
        assertEquals("Aucune connue", declaree.avant.single { it.libelle == "Allergies" }.valeur)
        assertTrue("allergies" !in declaree.manquants)
    }

    @Test fun `texte du qr sans tiret cadratin`() {
        val t = texteUrgence(profil, meds, { plans[it].orEmpty() }, unite, jour)
        assertFalse(t.contains(0x2014.toChar()))
        assertTrue(t.startsWith("FICHE URGENCE / EMERGENCY\nExemple, 66 ans, M\n"))
        assertTrue(t.contains("Allergies: Non renseignees"))
        assertTrue(t.contains("- Paracétamol 500 mg 08:00 1 20:00 1"))
        assertTrue(t.contains("Medecin: Dr Martin 00 00 00 00 00"))
    }

    /* Un QR ne se vérifie pas à l'œil : on le relit avec le lecteur de ZXing et on compare au texte. */
    @Test fun `le qr se relit exactement`() {
        val texte = texteUrgence(profil, meds, { plans[it].orEmpty() }, unite, jour)
        val m = matriceQr(texte)!!
        val px = 6
        val l = m.width * px; val h = m.height * px
        val pixels = IntArray(l * h) { i -> if (m.get((i % l) / px, (i / l) / px)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        val lu = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(l, h, pixels))),
            mapOf(DecodeHintType.CHARACTER_SET to "UTF-8"))
        assertEquals(texte, lu.text)
        assertNull(matriceQr("x".repeat(5000)))
    }

    @Test fun `le rapport du medecin`() {
        val p = Plan(medId = 1, profilId = 1, horaires = listOf(Horaire(LocalTime.of(8, 0), 1.0)))
        val dosesDe = { d: LocalDate -> dosesDuJour(d, meds.take(1), listOf(p), emptyList(), jour.atTime(23, 0)) }
        val mes = listOf(Mesure(profilId = 1, type = TypeMesure.TENSION, v1 = 130.0, v2 = 80.0,
            le = jour.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()))
        val r = rapport(profil, meds, { plans[it].orEmpty() }, dosesDe, mes, 0, { "À jeun" }, { "Tension" }, jour, ZoneOffset.UTC)
        assertEquals("01/01/1960", r.naissance)
        assertEquals("26/08/2026", r.editeLe)
        assertEquals(listOf("Médecin : Dr Martin · 00 00 00 00 00"), r.sousTitres)
        assertEquals("08:00 (1)  20:00 (1)", r.traitement[0].horaires)
        assertEquals("À jeun", r.traitement[1].consigne)
        /* Le traitement commence ce jour-là : un seul jour a des prises, les autres ne s'affichent pas. */
        assertEquals(1, r.jours.size)
        assertEquals("130/80", r.mesures.single().valeur)
        assertFalse(r.pied.contains(0x2014.toChar()))
    }
}
