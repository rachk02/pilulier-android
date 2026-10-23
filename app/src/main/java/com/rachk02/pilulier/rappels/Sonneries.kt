package com.rachk02.pilulier.rappels

import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import com.rachk02.pilulier.R

/*
 * Les sonneries du rappel : celles de l'ancien Pilulier (sound.js), rendues note pour note en fichiers
 * par outils/sonneries.py, et la sonnerie de réveil du téléphone pour qui la préfère.
 *
 * Le choix est gardé à part de la base, dans les préférences : la notification le lit au moment de
 * sonner, sans attendre la base. Le son d'un canal de notification ne se change plus une fois le canal
 * créé : chaque sonnerie a donc son canal, et changer de sonnerie remplace le canal.
 */
enum class Sonnerie(val cle: String, @StringRes val libelle: Int, @StringRes val detail: Int, @RawRes val son: Int?) {
    CARILLON("carillon", R.string.son_carillon, R.string.son_carillon_detail, R.raw.sonnerie_carillon),
    GOUTTE("goutte", R.string.son_goutte, R.string.son_goutte_detail, R.raw.sonnerie_goutte),
    KORA("kora", R.string.son_kora, R.string.son_kora_detail, R.raw.sonnerie_kora),
    DOUCE("douce", R.string.son_douce, R.string.son_douce_detail, R.raw.sonnerie_douce),
    REVEIL("reveil", R.string.son_reveil, R.string.son_reveil_detail, R.raw.sonnerie_reveil),
    URGENCE("urgence", R.string.son_urgence, R.string.son_urgence_detail, R.raw.sonnerie_urgence),
    TELEPHONE("telephone", R.string.son_telephone, R.string.son_telephone_detail, null),
}

object Sonneries {
    private const val PREFS = "sonnerie"
    private const val CHOIX = "choix"

    /** La vibration de l'ancien Pilulier pour une alarme (sound.js, VIBES.alarm). */
    val VIBRATION = longArrayOf(0, 420, 220, 420, 220, 620)

    val ALARME: AudioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

    /** Le Carillon par défaut, comme l'ancien. */
    fun choisie(c: Context): Sonnerie {
        val cle = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(CHOIX, null)
        return Sonnerie.entries.firstOrNull { it.cle == cle } ?: Sonnerie.CARILLON
    }

    fun choisir(c: Context, s: Sonnerie) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(CHOIX, s.cle).apply()
        Rappels.creerCanal(c)
    }

    fun uri(c: Context, s: Sonnerie): Uri = s.son?.let {
        Uri.Builder().scheme(ContentResolver.SCHEME_ANDROID_RESOURCE).authority(c.packageName).appendPath("raw")
            .appendPath(c.resources.getResourceEntryName(it)).build()
    } ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)

    /** Le canal de la sonnerie choisie : « rappels-carillon », « rappels-telephone »… */
    fun canal(c: Context) = "rappels-" + choisie(c).cle

    /** Retire les canaux des autres sonneries, et celui des versions d'avant (« rappels-alarme »). */
    fun menage(nm: NotificationManager, garde: String) {
        nm.notificationChannels.filter { it.id.startsWith("rappels") && it.id != garde }
            .forEach { nm.deleteNotificationChannel(it.id) }
    }

    /** Un lecteur au volume des alarmes ; [boucle] pour le rappel, une fois pour l'écoute. */
    fun lecteur(c: Context, s: Sonnerie, boucle: Boolean): MediaPlayer? = runCatching {
        MediaPlayer().apply {
            setAudioAttributes(ALARME)
            setDataSource(c, uri(c, s))
            isLooping = boucle
            prepare()
        }
    }.getOrNull()
}
