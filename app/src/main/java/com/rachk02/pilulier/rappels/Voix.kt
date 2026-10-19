package com.rachk02.pilulier.rappels

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/*
 * La voix (Pont.parler de l'ancienne coque) : la synthèse vocale d'Android, telle quelle. Aucun fichier,
 * aucun réseau, rien qui sorte du téléphone.
 *
 * Le moteur s'initialise en différé : la première réponse est toujours « pas prêt ». D'où trois états, et
 * une phrase demandée trop tôt qui est gardée puis dite dès que le moteur répond, au lieu d'être perdue.
 * Le son passe par le flux des alarmes : il s'entend au volume du réveil, même téléphone en silencieux.
 */
class Voix(contexte: Context, private val avant: () -> Unit = {}, private val apres: () -> Unit = {}) {
    enum class Etat { ATTENTE, PRETE, ABSENTE }

    @Volatile var etat = Etat.ATTENTE
        private set
    private var enAttente: Pair<String, Float>? = null
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(contexte.applicationContext) { statut ->
            val t = tts
            if (statut != TextToSpeech.SUCCESS || t == null) { etat = Etat.ABSENTE; return@TextToSpeech }
            val langue = t.setLanguage(Locale.FRENCH)
            etat = if (langue == TextToSpeech.LANG_MISSING_DATA || langue == TextToSpeech.LANG_NOT_SUPPORTED)
                Etat.ABSENTE else Etat.PRETE
            if (etat == Etat.PRETE) {
                t.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) = avant()
                    override fun onDone(id: String?) = apres()
                    @Deprecated("Remplacée par la variante à code d'erreur")
                    override fun onError(id: String?) = apres()
                })
                enAttente?.let { (texte, debit) -> dire(texte, debit) }
            }
            enAttente = null
        }
    }

    /** Rend faux quand rien ne sera dit : l'appelant peut alors le montrer. */
    fun dire(texte: String, debit: Float = 0.9f): Boolean {
        val t = tts ?: return false
        return when (etat) {
            Etat.ATTENTE -> { enAttente = texte to debit; true }
            Etat.ABSENTE -> false
            Etat.PRETE -> {
                t.setSpeechRate(debit)
                t.speak(texte, TextToSpeech.QUEUE_FLUSH, Bundle(), "pilulier") == TextToSpeech.SUCCESS
            }
        }
    }

    fun taire() { tts?.stop() }

    fun fermer() { tts?.shutdown(); tts = null }
}
