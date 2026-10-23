package com.rachk02.pilulier.rappels

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/* Un récepteur dispose de quelques secondes : le travail part hors du fil principal, et goAsync() garde le
   processus en vie jusqu'à la fin. */
private val portee = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun BroadcastReceiver.enFond(bloc: suspend () -> Unit) {
    val r = goAsync()
    portee.launch { try { bloc() } finally { r.finish() } }
}

private data class Cible(val profil: Long, val date: LocalDate, val heure: LocalTime)

private fun Intent.cible(): Cible? = runCatching {
    Cible(getLongExtra(Rappels.EXTRA_PROFIL, 0), LocalDate.parse(getStringExtra(Rappels.EXTRA_DATE)),
        LocalTime.parse(getStringExtra(Rappels.EXTRA_HEURE)))
}.getOrNull()

/**
 * L'heure est arrivée (RecepteurAlarme.java). Le créneau est relu en base au moment de sonner : ce qui a
 * été pris entre-temps ne sonne plus, et si tout l'a été, rien ne sonne. Chaque réveil réarme la suite,
 * sans quoi les alarmes s'épuiseraient au bout de trois jours sans ouvrir l'application.
 */
class RecepteurAlarme : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = enFond {
        val cible = i.cible()
        if (cible != null) {
            val carnets = Rappels.depot(c).carnets()
            carnets.creneau(cible.profil, cible.date, cible.heure, LocalDateTime.now())
                ?.let { Rappels.notifier(c, it, carnets.fenetreMinutes) }
        }
        Rappels.armer(c)
        /* À l'heure d'un rappel, le proche voit la prise devenir « à prendre » même si personne ne touche au téléphone. */
        runCatching { com.rachk02.pilulier.reseau.SuiviDistance.publierTout(c) }
    }
}

/** Les boutons de la notification : « Tout pris » écrit la prise, « Plus tard » remet dans dix minutes. */
class RecepteurAction : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = enFond {
        val cible = i.cible() ?: return@enFond
        Rappels.taire(c, Rappels.cle(cible.profil, cible.date, cible.heure))
        when (i.action) {
            Rappels.ACTION_PRIS -> {
                val depot = Rappels.depot(c)
                val stockAuto = depot.reglagesActuels().stockAuto
                depot.carnets().creneau(cible.profil, cible.date, cible.heure, LocalDateTime.now())
                    ?.doses?.forEach { depot.marquerPris(it, LocalDateTime.now(), stockAuto) }
            }
            Rappels.ACTION_REPORT -> Rappels.reporter(c, cible.profil, cible.date, cible.heure)
        }
    }
}

/**
 * Android efface les alarmes au redémarrage, à la mise à jour de l'application et quand l'heure ou le
 * fuseau change (RecepteurDemarrage.java). Sans ce récepteur, le pilulier se tairait après la première
 * coupure de courant, et personne ne s'en apercevrait avant plusieurs prises manquées.
 */
class RecepteurDemarrage : BroadcastReceiver() {
    /* Ouvert aux annonces du système, il ne répond qu'à celles qu'il attend : une autre application ne
       peut pas le déclencher en lui envoyant autre chose. */
    private val attendues = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED, "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED")

    override fun onReceive(c: Context, i: Intent) {
        if (i.action in attendues) traiter(c, i)
    }

    private fun traiter(c: Context, i: Intent) = enFond {
        Rappels.creerCanal(c)
        Rappels.armer(c)
        if (i.action != Intent.ACTION_MY_PACKAGE_REPLACED) Rappels.sonnerCeQuiEstDu(c)
    }
}
