package com.rachk02.pilulier.ui.reglages

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.rachk02.pilulier.R
import com.rachk02.pilulier.rappels.Rappels
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.LigneReglage
import com.rachk02.pilulier.ui.Message
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.Valeur
import kotlinx.coroutines.launch

/*
 * Ce que le système peut faire taire (settings.js, « Rappels du système » ; capture 17). Trois verrous,
 * et une alarme qui ne sonne pas en a rarement un seul : les notifications, l'alarme exacte, l'écran
 * plein format. L'état est relu à chaque retour dans l'application : revenir d'un réglage d'Android ne
 * redessinait rien dans l'ancien, et l'on restait devant « Autoriser » alors que c'était accordé.
 */
data class EtatRappels(val notifications: Boolean, val exactes: Boolean, val pleinEcran: Boolean) {
    val complet: Boolean get() = notifications && exactes && pleinEcran
}

@Composable
fun etatRappels(): EtatRappels {
    val c = LocalContext.current
    fun lire() = EtatRappels(Rappels.notifications(c), Rappels.alarmesExactes(c), Rappels.pleinEcran(c))
    var etat by remember { mutableStateOf(lire()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { etat = lire() }
    return etat
}

/** Demander les notifications ; refusées une fois pour toutes, c'est le réglage d'Android qui s'ouvre. */
@Composable
fun demandeNotifications(): () -> Unit {
    val c = LocalContext.current
    val lanceur = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { accorde ->
        if (!accorde) Rappels.ouvrirReglageNotifications(c)
    }
    return {
        if (Build.VERSION.SDK_INT >= 33) { com.rachk02.pilulier.verrou.Verrou.accompagner(c); lanceur.launch(Manifest.permission.POST_NOTIFICATIONS) }
        else Rappels.ouvrirReglageNotifications(c)
    }
}

/** Les trois lignes, chacune avec son état et le bouton qui ouvre le bon réglage. */
@Composable
fun LignesRappels(etat: EtatRappels) {
    val c = LocalContext.current
    val demander = demandeNotifications()
    val actif = stringResource(R.string.sys_actif)
    LigneReglage(stringResource(R.string.sys_notifications),
        stringResource(if (etat.notifications) R.string.sys_notifications_ok else R.string.sys_notifications_non),
        R.drawable.ic_cloche) {
        if (etat.notifications) Valeur(actif) else BoutonSecondaire(stringResource(R.string.sys_autoriser), demander)
    }
    Filet()
    LigneReglage(stringResource(R.string.sys_exacte),
        stringResource(if (etat.exactes) R.string.sys_exacte_ok else R.string.sys_exacte_non), R.drawable.ic_heure) {
        if (etat.exactes) Valeur(actif) else BoutonSecondaire(stringResource(R.string.sys_autoriser), { Rappels.ouvrirReglageAlarmes(c) })
    }
    Filet()
    LigneReglage(stringResource(R.string.sys_plein_ecran),
        stringResource(if (etat.pleinEcran) R.string.sys_plein_ecran_ok else R.string.sys_plein_ecran_non), R.drawable.ic_info) {
        if (etat.pleinEcran) Valeur(actif) else BoutonSecondaire(stringResource(R.string.sys_autoriser), { Rappels.ouvrirReglagePleinEcran(c) })
    }
}

/** La section des réglages : les trois verrous et l'essai du vrai chemin de rappel. */
@Composable
fun SectionRappelsSysteme(vm: PilulierViewModel, etat: EtatRappels) {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    Column {
        LignesRappels(etat)
        Filet()
        LigneReglage(stringResource(R.string.sys_tester), stringResource(R.string.sys_tester_detail), R.drawable.ic_cloche,
            surClic = {
                portee.launch {
                    when {
                        !etat.notifications -> vm.annoncer(Message(R.string.sys_tester_sans_notif))
                        !Rappels.essayer(c) -> vm.annoncer(Message(R.string.sys_tester_rien))
                    }
                }
            })
    }
}

/** Une voix pour l'écran en cours, fermée avec lui ; son état est relu tant que le moteur se prépare. */
@Composable
fun voixDeLEcran(): Pair<com.rachk02.pilulier.rappels.Voix, com.rachk02.pilulier.rappels.Voix.Etat> {
    val c = LocalContext.current
    val voix = remember { com.rachk02.pilulier.rappels.Voix(c) }
    androidx.compose.runtime.DisposableEffect(voix) { onDispose { voix.fermer() } }
    var etat by remember { mutableStateOf(voix.etat) }
    androidx.compose.runtime.LaunchedEffect(voix) {
        /* Le moteur de synthèse peut mettre bien plus de six secondes à répondre au premier lancement :
           on attend tant que l'écran est ouvert, l'effet s'arrête avec lui. */
        while (true) {
            etat = voix.etat
            if (etat != com.rachk02.pilulier.rappels.Voix.Etat.ATTENTE) return@LaunchedEffect
            kotlinx.coroutines.delay(250)
        }
    }
    return voix to etat
}

/** La section « La voix » des réglages (settings.js). */
@Composable
fun SectionVoix(
    r: com.rachk02.pilulier.donnees.Reglages, vm: PilulierViewModel,
    voix: com.rachk02.pilulier.rappels.Voix, etat: com.rachk02.pilulier.rappels.Voix.Etat, choisirDebit: () -> Unit,
) {
    val exemple = stringResource(R.string.voix_exemple_texte)
    Column {
        LigneReglage(stringResource(R.string.voix_annoncer), stringResource(R.string.voix_annoncer_detail), R.drawable.ic_haut_parleur,
            { vm.regler(com.rachk02.pilulier.donnees.Reglages.VOIX, (!r.voix).toString()) }) {
            com.rachk02.pilulier.ui.Interrupteur(r.voix) { vm.regler(com.rachk02.pilulier.donnees.Reglages.VOIX, it.toString()) }
        }
        Filet()
        LigneReglage(stringResource(R.string.voix_debit), icone = R.drawable.ic_heure, surClic = choisirDebit) {
            Valeur(stringResource(libelleDebit(r.debitVoix)))
        }
        Filet()
        when (etat) {
            com.rachk02.pilulier.rappels.Voix.Etat.ABSENTE ->
                LigneReglage(stringResource(R.string.voix_exemple), stringResource(R.string.voix_absente), R.drawable.ic_alerte)
            com.rachk02.pilulier.rappels.Voix.Etat.ATTENTE ->
                LigneReglage(stringResource(R.string.voix_exemple), stringResource(R.string.voix_attente), R.drawable.ic_haut_parleur)
            else -> LigneReglage(stringResource(R.string.voix_exemple), icone = R.drawable.ic_haut_parleur,
                surClic = { voix.dire(exemple, r.debitVoix) })
        }
    }
}

val DEBITS = listOf(0.75f, 0.9f, 1.05f)

fun libelleDebit(d: Float) = when {
    d < 0.85f -> R.string.voix_lente
    d > 0.97f -> R.string.voix_rapide
    else -> R.string.voix_normale
}
