package com.rachk02.pilulier.domaine

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Le QR de la fiche d'urgence (qr.js de l'ancien). Correction M : le carré reste lisible un peu froissé ou
 * sali ; une marge de trois modules, sans quoi certains lecteurs ne le trouvent pas. Rend nul quand le texte
 * est trop long pour un QR : l'appelant le dit plutôt que de planter.
 */
fun matriceQr(texte: String): BitMatrix? = try {
    QRCodeWriter().encode(texte, BarcodeFormat.QR_CODE, 0, 0, mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.MARGIN to 3,
        EncodeHintType.CHARACTER_SET to "UTF-8",
    ))
} catch (_: WriterException) {
    null
}
