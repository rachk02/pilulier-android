package com.rachk02.pilulier.impression

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.File

/*
 * Imprimer un PDF déjà fabriqué : le service d'impression d'Android (imprimante, ou « Enregistrer en PDF »).
 * Le document est écrit d'abord, imprimé ensuite : les deux gestes restent séparés.
 */
object Imprimer {
    /** [ctx] doit être une activité : le service d'impression refuse le contexte de l'application. */
    fun pdf(ctx: Context, f: File, nom: String): Boolean {
        val pm = ctx.getSystemService(PrintManager::class.java) ?: return false
        val attributs = PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build()
        return runCatching { com.rachk02.pilulier.verrou.Verrou.accompagner(ctx); pm.print(nom, Adaptateur(f, nom), attributs) }.isSuccess
    }

    private class Adaptateur(private val f: File, private val nom: String) : PrintDocumentAdapter() {
        override fun onLayout(
            ancien: PrintAttributes?, nouveau: PrintAttributes, annulation: CancellationSignal?,
            rappel: LayoutResultCallback, extras: Bundle?,
        ) {
            if (annulation?.isCanceled == true) { rappel.onLayoutCancelled(); return }
            rappel.onLayoutFinished(PrintDocumentInfo.Builder("$nom.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), true)
        }

        override fun onWrite(
            pages: Array<out PageRange>?, sortie: ParcelFileDescriptor, annulation: CancellationSignal?,
            rappel: WriteResultCallback,
        ) {
            try {
                f.inputStream().use { entree ->
                    ParcelFileDescriptor.AutoCloseOutputStream(sortie).use { entree.copyTo(it) }
                }
                rappel.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                rappel.onWriteFailed(e.message)
            }
        }
    }
}
