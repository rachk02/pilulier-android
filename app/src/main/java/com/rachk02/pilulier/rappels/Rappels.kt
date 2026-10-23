package com.rachk02.pilulier.rappels

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.rachk02.pilulier.PilulierApplication
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.Creneau
import com.rachk02.pilulier.domaine.HH_MM
import com.rachk02.pilulier.domaine.creneauxEnCours
import com.rachk02.pilulier.domaine.dureeRestante
import com.rachk02.pilulier.domaine.formatDose
import com.rachk02.pilulier.domaine.prochainesAlarmes
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/*
 * Les rappels (Rappels.java de l'ancienne coque) : la raison d'être d'une application native.
 *
 * setAlarmClock() et rien d'autre : c'est le mécanisme du réveil du téléphone, le seul qu'Android sort du
 * mode Doze et que l'économiseur de batterie ne repousse pas. À l'heure, le récepteur publie une
 * notification d'alarme qui porte une intention plein écran : depuis Android 10, c'est le seul chemin
 * qui ouvre un écran par-dessus tout, téléphone verrouillé.
 *
 * Rien n'est gardé de côté : à chaque réarmement, la liste est recalculée depuis la base par le moteur
 * d'occurrences, la même source que l'écran du jour.
 */
object Rappels {
    /* Un canal est figé dès sa création, sa sonnerie ne change plus : changer de son voudra un nouvel id. */
    /** Au-delà, on n'arme plus : chaque réveil réarme la suite. */
    const val MAX = 24
    /** Le report d'un rappel, comme le réglage par défaut de l'ancien. */
    const val REPORT_MINUTES = 10L

    const val ACTION_SONNE = "com.rachk02.pilulier.SONNE"
    const val ACTION_PRIS = "com.rachk02.pilulier.PRIS"
    const val ACTION_REPORT = "com.rachk02.pilulier.REPORT"
    const val EXTRA_PROFIL = "profil"
    const val EXTRA_DATE = "date"
    const val EXTRA_HEURE = "heure"

    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun depot(c: Context) = (c.applicationContext as PilulierApplication).depot

    /* ---------------------------------------------------------------- CANAL */

    fun creerCanal(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        val id = Sonneries.canal(c)
        Sonneries.menage(nm, id)
        if (nm.getNotificationChannel(id) != null) return
        val canal = NotificationChannel(id, c.getString(R.string.canal_rappels), NotificationManager.IMPORTANCE_HIGH).apply {
            description = c.getString(R.string.canal_rappels_desc)
            /* La sonnerie choisie, jouée comme une alarme, au volume des alarmes. */
            setSound(Sonneries.uri(c, Sonneries.choisie(c)), Sonneries.ALARME)
            enableVibration(true)
            vibrationPattern = Sonneries.VIBRATION
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(canal)
    }

    /* -------------------------------------------------------------- ARMER */

    /** Efface puis repose toutes les alarmes ; rend le nombre posé. */
    suspend fun armer(c: Context): Int {
        val am = c.getSystemService(AlarmManager::class.java) ?: return 0
        effacer(c, am)
        val maintenant = LocalDateTime.now()
        val creneaux = prochainesAlarmes(depot(c).carnets(), maintenant, max = MAX)
        creneaux.forEachIndexed { i, cr -> poser(c, am, i, millis(cr.quand), intentionSonne(c, cr.profil.id, cr.date, cr.heure)) }
        return creneaux.size
    }

    /** Après un redémarrage ou un changement d'heure : ce qui est encore dans sa fenêtre sonne aussitôt. */
    suspend fun sonnerCeQuiEstDu(c: Context) {
        val carnets = depot(c).carnets()
        for (cr in creneauxEnCours(carnets, LocalDateTime.now())) notifier(c, cr, carnets.fenetreMinutes)
    }

    private fun poser(c: Context, am: AlarmManager, code: Int, quand: Long, i: Intent) {
        val pi = PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (alarmesExactes(c)) {
            val voir = PendingIntent.getActivity(c, 10_000 + code,
                Intent(c, com.rachk02.pilulier.MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            am.setAlarmClock(AlarmManager.AlarmClockInfo(quand, voir), pi)
        } else {
            /* La permission d'alarme exacte a été retirée : on prévient quand même, moins précisément,
               plutôt que de se taire. Réglages le signale. */
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quand, pi)
        }
    }

    private fun effacer(c: Context, am: AlarmManager) {
        for (i in 0 until MAX) {
            val pi = PendingIntent.getBroadcast(c, i, Intent(c, RecepteurAlarme::class.java).setAction(ACTION_SONNE),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) ?: continue
            am.cancel(pi); pi.cancel()
        }
    }

    /** Remet le créneau [REPORT_MINUTES] plus tard, par une alarme à part que le réarmement n'efface pas. */
    fun reporter(c: Context, profil: Long, date: LocalDate, heure: LocalTime) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val i = intentionSonne(c, profil, date, heure).setAction(ACTION_REPORT + "|" + cle(profil, date, heure))
        poser(c, am, 20_000 + (cle(profil, date, heure).hashCode() and 0xFFFF),
            System.currentTimeMillis() + REPORT_MINUTES * 60_000, i)
    }

    private fun intentionSonne(c: Context, profil: Long, date: LocalDate, heure: LocalTime) =
        Intent(c, RecepteurAlarme::class.java).setAction(ACTION_SONNE)
            .putExtra(EXTRA_PROFIL, profil).putExtra(EXTRA_DATE, date.toString()).putExtra(EXTRA_HEURE, heure.format(HH_MM))

    /* ------------------------------------------------------------ SONNER */

    fun cle(profil: Long, date: LocalDate, heure: LocalTime) = com.rachk02.pilulier.domaine.cleDe(profil, date, heure)
    fun idNotification(cle: String) = cle.hashCode() and 0x7FFFFFFF

    /**
     * La notification d'alarme : elle sonne avec la sonnerie de réveil et insiste jusqu'à une réponse, puis
     * se retire d'elle-même à la fin de la fenêtre, quand la prise passe « en retard ».
     */
    fun notifier(c: Context, cr: Creneau, fenetreMinutes: Long, essai: Boolean = false) {
        creerCanal(c)
        val id = idNotification(cr.cle)
        val ecran = Intent(c, ActiviteAlarme::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_PROFIL, cr.profil.id).putExtra(EXTRA_DATE, cr.date.toString())
            .putExtra(EXTRA_HEURE, cr.heure.format(HH_MM))
            .setData(Uri.parse("pilulier://alarme/${Uri.encode(cr.cle)}"))
        val plein = PendingIntent.getActivity(c, id, ecran, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun action(a: String) = PendingIntent.getBroadcast(c, id, Intent(c, RecepteurAction::class.java).setAction(a)
            .setData(Uri.parse("pilulier://action/${Uri.encode(cr.cle)}"))
            .putExtra(EXTRA_PROFIL, cr.profil.id).putExtra(EXTRA_DATE, cr.date.toString())
            .putExtra(EXTRA_HEURE, cr.heure.format(HH_MM)), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        /*
         * Discrétion : la notification elle-même ne dit ni le nom de la personne ni ceux des médicaments.
         * Une simple version publique ne suffit pas : Android ne la montre que si le téléphone est réglé
         * pour masquer le contenu des notifications, ce qui n'est pas le cas par défaut. Le détail est sur
         * l'écran de rappel, une fois le téléphone déverrouillé.
         */
        val discret = Discretion.active(c)
        val titre = if (discret) c.getString(R.string.rappel_discret_titre, cr.heure.format(HH_MM))
            else c.getString(R.string.rappel_titre, cr.heure.format(HH_MM), cr.profil.nom)
        val texte = if (discret) c.getString(R.string.rappel_discret_texte, cr.doses.size)
            else cr.doses.joinToString(", ") { d -> "${d.med.nom} ${formatDose(d.quantite)} ${c.getString(d.med.forme.unite)}" }
        val b = Notification.Builder(c, Sonneries.canal(c))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(titre)
            .setContentText(texte)
            .setStyle(Notification.BigTextStyle().bigText(texte))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(plein)
            .setFullScreenIntent(plein, true)
            .setAutoCancel(false)
            .setOngoing(!essai)
            .setTimeoutAfter(if (essai) 120_000 else dureeRestante(cr, LocalDateTime.now(), fenetreMinutes))
        /* « Tout pris » sans voir quoi serait une erreur : en discrétion, il attend l'écran de rappel. */
        if (!discret) b.addAction(Notification.Action.Builder(null, c.getString(R.string.rappel_tout_pris), action(ACTION_PRIS)).build())
        b.addAction(Notification.Action.Builder(null, c.getString(R.string.rappel_plus_tard), action(ACTION_REPORT)).build())
        val n = b.build()
        /* Elle insiste : un seul bip ne suffit pas à qui a plus de soixante-cinq ans. */
        n.flags = n.flags or Notification.FLAG_INSISTENT
        runCatching { c.getSystemService(NotificationManager::class.java)?.notify(id, n) }
    }

    fun taire(c: Context, cle: String) {
        c.getSystemService(NotificationManager::class.java)?.cancel(idNotification(cle))
    }

    /* --------------------------------------------- CE QUE LE SYSTÈME PERMET */

    fun notifications(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled()

    fun alarmesExactes(c: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

    fun pleinEcran(c: Context): Boolean =
        Build.VERSION.SDK_INT < 34 || c.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true

    fun ouvrirReglageNotifications(c: Context) = ouvrir(c,
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName))

    fun ouvrirReglageAlarmes(c: Context) = if (Build.VERSION.SDK_INT >= 31)
        ouvrir(c, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + c.packageName))) else false

    fun ouvrirReglagePleinEcran(c: Context) = if (Build.VERSION.SDK_INT >= 34)
        ouvrir(c, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + c.packageName))) else false

    private fun ouvrir(c: Context, i: Intent): Boolean =
        runCatching { com.rachk02.pilulier.verrou.Verrou.accompagner(c); c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    /** « Tester l'alarme » : le vrai chemin de notification, tout de suite, sur le prochain créneau. */
    suspend fun essayer(c: Context): Boolean {
        val carnets = depot(c).carnets()
        val cr = (creneauxEnCours(carnets, LocalDateTime.now()) + prochainesAlarmes(carnets, LocalDateTime.now(), max = 1)).firstOrNull()
            ?: return false
        notifier(c, cr, carnets.fenetreMinutes, essai = true)
        return true
    }

    private fun millis(t: LocalDateTime) = t.atZone(zone).toInstant().toEpochMilli()
}
