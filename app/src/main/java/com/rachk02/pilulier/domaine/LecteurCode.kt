package com.rachk02.pilulier.domaine

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer

/*
 * Chercher un code-barres dans une photo de boîte, hors ligne (le BarcodeDetector de l'ancien).
 *
 * ZXing plutôt que ML Kit : il est déjà là pour le QR, il lit l'image sur le téléphone et ne parle à
 * aucun serveur. Son détecteur de Data Matrix est moins bon sur un petit carré perdu
 * dans une grande photo : on refait donc un passage sur le centre de l'image, là où l'on vise.
 *
 * Prend les pixels ARGB tels qu'un Bitmap les rend : c'est testable sans Android.
 */

private val FORMATS = listOf(
    BarcodeFormat.DATA_MATRIX, BarcodeFormat.QR_CODE, BarcodeFormat.EAN_13, BarcodeFormat.EAN_8,
    BarcodeFormat.CODE_128, BarcodeFormat.ITF, BarcodeFormat.PDF_417,
)

/** Le code trouvé dans l'image, ou nul. */
fun chercherCode(pixels: IntArray, largeur: Int, hauteur: Int): CodeLu? =
    balayer(pixels, largeur, hauteur) { lireCode(it.text, dataMatrix = it.barcodeFormat == BarcodeFormat.DATA_MATRIX) }

/** Le texte du premier code que [accepter] retient (le QR code d'une liaison, par exemple), ou nul. */
fun chercherTexte(pixels: IntArray, largeur: Int, hauteur: Int, accepter: (String) -> Boolean): String? =
    balayer(pixels, largeur, hauteur) { r -> r.text.takeIf(accepter) }

private fun <T> balayer(pixels: IntArray, largeur: Int, hauteur: Int, retenir: (com.google.zxing.Result) -> T?): T? {
    val lecteur = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to FORMATS, DecodeHintType.TRY_HARDER to true))
    }
    val entiere = RGBLuminanceSource(largeur, hauteur, pixels)
    /* Le détecteur de Data Matrix part du centre de l'image : un carré dans un coin, entouré de texte,
       lui échappe. On balaie donc l'image par fenêtres qui se chevauchent, de la moitié, du tiers puis
       du quart de la photo, en commençant par le centre. */
    val essais = sequence<LuminanceSource> {
        yield(entiere)
        for (n in intArrayOf(2, 3, 4)) {
            val l = largeur / n
            val h = hauteur / n
            if (l < 60 || h < 60) continue
            val pas = 2 * n - 1
            val cases = (0 until pas).flatMap { i -> (0 until pas).map { j -> i to j } }
                .sortedBy { (i, j) -> maxOf(kotlin.math.abs(2 * i - (pas - 1)), kotlin.math.abs(2 * j - (pas - 1))) }
            for ((i, j) in cases) {
                yield(entiere.crop((largeur - l) * i / (pas - 1), (hauteur - h) * j / (pas - 1), l, h))
            }
        }
    }
    for (source in essais) {
        for (binaire in listOf(HybridBinarizer(source), GlobalHistogramBinarizer(source))) {
            val r = try { lecteur.decodeWithState(BinaryBitmap(binaire)) } catch (e: NotFoundException) { null }
            catch (e: ReaderException) { null } finally { lecteur.reset() }
            r ?: continue
            return retenir(r) ?: continue
        }
    }
    return null
}
