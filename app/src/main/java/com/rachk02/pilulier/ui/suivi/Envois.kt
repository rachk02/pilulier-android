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

    /** WhatsApp avec le message prêt ; sans numéro, WhatsApp propose le choix du contact. */
    fun whatsapp(contexte: Context, texte: String, telephone: String): Boolean {
        val numero = telephone.filter(Char::isDigit)
        return lancer(contexte, Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$numero?text=${Uri.encode(texte)}")))
    }

    /** Ouvre le clavier d'appel, numéro composé : l'appel lui-même reste un geste de l'utilisateur. */
    fun appeler(contexte: Context, telephone: String): Boolean =
        lancer(contexte, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + telephone.filter { it.isDigit() || it == '+' })))

    private fun lancer(contexte: Context, intention: Intent): Boolean = try {
        contexte.startActivity(intention.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
