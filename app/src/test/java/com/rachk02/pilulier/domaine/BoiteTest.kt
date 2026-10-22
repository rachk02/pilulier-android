package com.rachk02.pilulier.domaine

import com.google.zxing.BarcodeFormat
import com.google.zxing.datamatrix.DataMatrixWriter
import com.google.zxing.oned.EAN13Writer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.image.BufferedImage
import java.io.File
import java.time.LocalDate
import javax.imageio.ImageIO

/* Codes entièrement inventés : aucun ne vient d'une vraie boîte. */
private const val GTIN = "09990000000012"
private const val GS = "\u001D"

class BoiteTest {
    @Test fun `la boite est perimee au jour de la dose, pas avant`() {
        val med = com.rachk02.pilulier.donnees.Medicament(id = 1, profilId = 1, nom = "Essairine",
            peremption = LocalDate.of(2027, 11, 30), creeLe = 0)
        val plan = com.rachk02.pilulier.donnees.Plan(medId = 1, profilId = 1)
        fun dose(jour: LocalDate) = Dose(med, plan, null, jour, java.time.LocalTime.of(8, 0), 1.0, Statut.A_VENIR)
        assertEquals(false, dose(LocalDate.of(2027, 11, 30)).boitePerimee)
        assertEquals(true, dose(LocalDate.of(2027, 12, 1)).boitePerimee)
        assertEquals(false, dose(LocalDate.of(2027, 12, 1)).copy(med = med.copy(peremption = null)).boitePerimee)
    }

    @Test fun `un data matrix gs1 donne produit peremption lot et serie`() {
        val c = lireCode("01${GTIN}17271130" + "10ESSAI42$GS" + "21XYZ007", dataMatrix = true)!!
        assertEquals(TypeCode.GS1, c.type)
        assertEquals(GTIN, c.gtin)
        assertEquals(LocalDate.of(2027, 11, 30), c.peremption)
        assertEquals("ESSAI42", c.lot)
        assertEquals("XYZ007", c.serie)
    }

    @Test fun `un jour a zero veut dire fin du mois`() {
        assertEquals(LocalDate.of(2028, 2, 29), dateGs1("280200"))
        assertNull(dateGs1("281300"))
        assertNull(dateGs1("2802"))
    }

    @Test fun `un lot qui commence par des chiffres n'est pas pris pour un identifiant`() {
        val c = lireCode("]d201${GTIN}172606001012345$GS" + "21A1", dataMatrix = true)!!
        assertEquals("12345", c.lot)
        assertEquals(LocalDate.of(2026, 6, 30), c.peremption)
        assertEquals("A1", c.serie)
    }

    @Test fun `un ean seul ne donne que le code produit`() {
        val c = lireCode("9990000000012")!!
        assertEquals(TypeCode.EAN, c.type)
        assertEquals("09990000000012", c.gtin)
        assertNull(c.peremption)
    }

    @Test fun `un texte quelconque reste du texte`() {
        assertEquals(TypeCode.TEXTE, lireCode("bonjour")!!.type)
        assertNull(lireCode("  "))
    }

    @Test fun `la peremption recopiee a la main`() {
        assertEquals(LocalDate.of(2027, 12, 31), lirePeremptionEcrite("12/2027"))
        assertEquals(LocalDate.of(2027, 12, 31), lirePeremptionEcrite("EXP 12-27"))
        assertEquals(LocalDate.of(2027, 12, 31), lirePeremptionEcrite("2027-12"))
        assertEquals(LocalDate.of(2027, 12, 15), lirePeremptionEcrite("15/12/2027"))
        assertEquals(LocalDate.of(2028, 2, 29), lirePeremptionEcrite("FÉV 2028"))
        assertEquals(LocalDate.of(2027, 6, 30), lirePeremptionEcrite("juin 2027"))
        assertEquals(LocalDate.of(2027, 7, 31), lirePeremptionEcrite("juillet 2027"))
        assertNull(lirePeremptionEcrite("13/2027"))
        assertNull(lirePeremptionEcrite("rien"))
    }

    @Test fun `l'etat d'une boite selon sa peremption`() {
        val j = LocalDate.of(2026, 10, 20)
        assertEquals(NiveauPeremption.PERIME, etatPeremption(LocalDate.of(2026, 10, 19), j)!!.niveau)
        assertEquals(NiveauPeremption.BIENTOT, etatPeremption(LocalDate.of(2026, 12, 1), j)!!.niveau)
        assertEquals(NiveauPeremption.BON, etatPeremption(LocalDate.of(2027, 11, 30), j)!!.niveau)
        assertNull(etatPeremption(null, j))
    }

    /* Le vrai chemin : un Data Matrix GS1 dessiné dans une « photo » plus grande, puis relu par ZXing.
       C'est ce test qui dit si le séparateur survit, sans quoi le lot avalerait le numéro de série. */
    @Test fun `un data matrix dans une photo est relu avec son separateur`() {
        val image = photoDeBoite("01${GTIN}17271130" + "10ESSAI42$GS" + "21XYZ007")
        val c = chercherCode(pixels(image), image.width, image.height)
        /* Pour l'essayer à l'écran : la photo est laissée dans app/build. */
        ImageIO.write(image, "png", File("build/boite-essai.png"))
        assertNotNull(c)
        assertEquals(TypeCode.GS1, c!!.type)
        assertEquals(GTIN, c.gtin)
        assertEquals(LocalDate.of(2027, 11, 30), c.peremption)
        assertEquals("ESSAI42", c.lot)
        assertEquals("XYZ007", c.serie)
    }

    @Test fun `un ean 13 dans une photo est relu`() {
        val m = EAN13Writer().encode("9990000000012", BarcodeFormat.EAN_13, 600, 240)
        val image = BufferedImage(1200, 900, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = Color.WHITE; g.fillRect(0, 0, image.width, image.height)
        for (y in 0 until m.height) for (x in 0 until m.width) if (m[x, y]) image.setRGB(300 + x, 330 + y, 0)
        g.dispose()
        assertEquals("09990000000012", chercherCode(pixels(image), image.width, image.height)?.gtin)
    }

    @Test fun `une photo sans code ne trouve rien`() {
        val image = BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB)
        assertNull(chercherCode(pixels(image), image.width, image.height))
    }

    private fun pixels(i: BufferedImage) = i.getRGB(0, 0, i.width, i.height, null, 0, i.width)

    /** Une face de boîte : du texte, et un petit Data Matrix dans un coin, comme sur le carton. */
    private fun photoDeBoite(contenu: String): BufferedImage {
        /* Sans l'option GS1 de l'encodeur : son mode compact échoue sur le séparateur (assertion interne de
           ZXing). Le séparateur part alors en caractère 29 au lieu du FNC1 des vraies boîtes ; le lecteur
           rend le même caractère dans les deux cas. */
        val m = DataMatrixWriter().encode(contenu, BarcodeFormat.DATA_MATRIX, 0, 0)
        val image = BufferedImage(1600, 1200, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = Color(0xF4, 0xF1, 0xEA); g.fillRect(0, 0, image.width, image.height)
        g.color = Color(0x22, 0x22, 0x22)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 90); g.drawString("ESSAIRINE 75 mg", 120, 260)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 44)
        g.drawString("30 comprimés pelliculés", 120, 360)
        g.drawString("LOT ESSAI42   EXP 11/2027", 120, 1000)
        val module = 9
        val x0 = 1100; val y0 = 700
        g.color = Color.WHITE; g.fillRect(x0 - 40, y0 - 40, m.width * module + 80, m.height * module + 80)
        g.color = Color.BLACK
        for (y in 0 until m.height) for (x in 0 until m.width) if (m[x, y]) g.fillRect(x0 + x * module, y0 + y * module, module, module)
        g.dispose()
        return image
    }
}
