package com.rachk02.pilulier.boite

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.rachk02.pilulier.domaine.CodeLu
import com.rachk02.pilulier.domaine.chercherCode
import com.rachk02.pilulier.domaine.chercherTexte
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/*
 * D'une photo de boîte à ce qu'on en garde : le code-barres lu, et une copie réduite à conserver.
 *
 * Le code se lit sur une image de 2000 pixels au plus, jamais sur les douze mégapixels d'origine (le
 * tableau de pixels pèserait près de 50 Mo) ; ce n'est qu'ensuite qu'on réduit pour stocker. La
 * proportion est conservée : une boîte n'est pas carrée.
 */

/** Ce que rend une photo : la copie à garder (JPEG), et le code s'il y en avait un. */
class PhotoLue(val jpeg: ByteArray, val code: CodeLu?)

private const val COTE_LECTURE = 2000

/** Où l'appareil photo du système dépose la prise de vue, et l'adresse qu'on lui donne pour y écrire. */
fun cibleDePriseDeVue(context: Context): Uri {
    val f = File(context.cacheDir, "prise").apply { mkdirs() }.resolve("boite.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.photos", f)
}

/** Rend nul si l'image est illisible. [coteGarde] : le grand côté de la copie conservée. */
suspend fun lirePhoto(context: Context, uri: Uri, coteGarde: Int): PhotoLue? = withContext(Dispatchers.Default) {
    val image = ouvrir(context, uri) ?: return@withContext null
    val pixels = IntArray(image.width * image.height)
    image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
    val code = chercherCode(pixels, image.width, image.height)
    val k = minOf(1f, coteGarde.toFloat() / maxOf(image.width, image.height))
    val garde = if (k < 1f) Bitmap.createScaledBitmap(image, (image.width * k).toInt(), (image.height * k).toInt(), true) else image
    val jpeg = ByteArrayOutputStream().use { garde.compress(Bitmap.CompressFormat.JPEG, 82, it); it.toByteArray() }
    if (garde !== image) garde.recycle()
    image.recycle()
    PhotoLue(jpeg, code)
}

/** Le texte d'un QR code photographié que [accepter] retient, ou nul. La photo n'est pas gardée. */
suspend fun lireTexteDuCode(context: Context, uri: Uri, accepter: (String) -> Boolean): String? = withContext(Dispatchers.Default) {
    val image = ouvrir(context, uri) ?: return@withContext null
    val pixels = IntArray(image.width * image.height)
    image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
    val l = image.width; val h = image.height
    image.recycle()
    chercherTexte(pixels, l, h, accepter)
}

private fun ouvrir(context: Context, uri: Uri): Bitmap? = runCatching {
    val r = context.contentResolver
    val bornes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bornes) }
    if (bornes.outWidth <= 0 || bornes.outHeight <= 0) return null
    var echantillon = 1
    while (maxOf(bornes.outWidth, bornes.outHeight) / (echantillon * 2) >= COTE_LECTURE) echantillon *= 2
    val brute = r.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = echantillon })
    } ?: return null
    /* BitmapFactory ignore l'orientation notée par l'appareil photo : sans cela, la boîte s'affiche couchée. */
    val angle = r.openInputStream(uri)?.use {
        when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } ?: 0f
    val bornee = if (maxOf(brute.width, brute.height) > COTE_LECTURE) {
        val k = COTE_LECTURE.toFloat() / maxOf(brute.width, brute.height)
        Bitmap.createScaledBitmap(brute, (brute.width * k).toInt(), (brute.height * k).toInt(), true).also { brute.recycle() }
    } else brute
    if (angle == 0f) bornee
    else Bitmap.createBitmap(bornee, 0, 0, bornee.width, bornee.height, Matrix().apply { postRotate(angle) }, true)
        .also { if (it !== bornee) bornee.recycle() }
}.getOrNull()

/** Une photo de profil : le carré central de l'image, 256 pixels de côté, en JPEG (avatars.js, photoToDataURL). */
suspend fun photoCarree(context: Context, uri: Uri, cote: Int = 256): ByteArray? = withContext(Dispatchers.Default) {
    val image = ouvrir(context, uri) ?: return@withContext null
    val s = minOf(image.width, image.height)
    val carre = Bitmap.createBitmap(image, (image.width - s) / 2, (image.height - s) / 2, s, s)
    val petit = Bitmap.createScaledBitmap(carre, cote, cote, true)
    val jpeg = ByteArrayOutputStream().use { petit.compress(Bitmap.CompressFormat.JPEG, 82, it); it.toByteArray() }
    listOf(petit, carre, image).distinct().forEach { it.recycle() }
    jpeg
}
