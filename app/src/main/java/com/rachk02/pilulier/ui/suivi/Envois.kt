package com.rachk02.pilulier.ui.suivi

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/*
 * Ce qui part du téléphone, toujours sur un geste explicite (bulletin.js, share et whatsapp). Chaque
 * envoi rend vrai s'il a ouvert quelque chose : l'appelant dit à l'écran quand rien ne s'est ouvert,
 * un bouton ne doit jamais échouer en silence.
 */
object Envois {
    /** Le sélecteur d'Android : toutes les messageries installées. */
    fun partager(contexte: Context, texte: String, titre: String): Boolean = lancer(contexte,
        Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texte)
            putExtra(Intent.EXTRA_SUBJECT, titre)
        }, titre))

    /** Un fichier (le tableau des constantes) : la messagerie, la messagerie électronique ou le Drive choisis. */
    fun partagerFichier(contexte: Context, fichier: java.io.File, type: String, titre: String): Boolean {
        val uri = androidx.core.content.FileProvider.getUriForFile(contexte, "${contexte.packageName}.photos", fichier)
        return lancer(contexte, Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            this.type = type
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, titre)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }, titre))
    }

    /** Un fichier ouvert dans l'application qui le lit (l'agenda pour un .ics), sinon proposé au partage. */
    fun ouvrirFichier(contexte: Context, fichier: java.io.File, type: String, titre: String): Boolean {
        val uri = androidx.core.content.FileProvider.getUriForFile(contexte, "${contexte.packageName}.photos", fichier)
        val voir = Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return lancer(contexte, Intent.createChooser(voir, titre)) || partagerFichier(contexte, fichier, type, titre)
    }

    /** WhatsApp avec le message prêt ; sans numéro, WhatsApp propose le choix du contact. */
    fun whatsapp(contexte: Context, texte: String, telephone: String): Boolean {
        val numero = telephone.filter(Char::isDigit)
        return lancer(contexte, Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$numero?text=${Uri.encode(texte)}")))
    }

    /** Une page du site du Pilulier, dans le navigateur. */
    fun ouvrirPage(contexte: Context, adresse: String): Boolean = lancer(contexte, Intent(Intent.ACTION_VIEW, Uri.parse(adresse)))

    /** Ouvre le clavier d'appel, numéro composé : l'appel lui-même reste un geste de l'utilisateur. */
    fun appeler(contexte: Context, telephone: String): Boolean =
        lancer(contexte, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + telephone.filter { it.isDigit() || it == '+' })))

    private fun lancer(contexte: Context, intention: Intent): Boolean = try {
        contexte.startActivity(intention.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
