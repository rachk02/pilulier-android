package com.rachk02.pilulier.verrou

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.LONGUEUR_CODE
import com.rachk02.pilulier.ui.BoutonDiscret
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.capitales
import com.rachk02.pilulier.ui.espace
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Echelle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Le clavier du code, comme sur un téléphone : six points, dix chiffres, et la vérification dès le
 * sixième chiffre, sans bouton à presser. Une erreur fait vibrer, rougit les points et les vide.
 */
@Composable
fun ClavierCode(
    titre: String,
    detail: String?,
    erreur: String?,
    bloque: Boolean = false,
    biometrie: (() -> Unit)? = null,
    remiseAZero: Int = 0,
    code: (String) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var saisi by remember(remiseAZero) { mutableStateOf("") }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(titre, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = LocalCouleursStatut.current.repere, textAlign = TextAlign.Center) }
        Row(Modifier.semantics { contentDescription = "${saisi.length} / $LONGUEUR_CODE" },
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(LONGUEUR_CODE) { i ->
                val plein = i < saisi.length
                val teinte = if (erreur != null) c.error else c.onSurface
                Box(Modifier.size(18.dp).border(2.dp, teinte, CircleShape).background(if (plein) teinte else c.background, CircleShape))
            }
        }
        Text(erreur ?: " ", style = MaterialTheme.typography.bodyMedium, color = c.error, textAlign = TextAlign.Center)
        val touches = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "B", "0", "X")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            touches.chunked(3).forEach { ligne ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    ligne.forEach { t ->
                        when (t) {
                            "B" -> if (biometrie != null) Touche(icone = R.drawable.ic_empreinte, description = stringResource(R.string.vrr_biometrie), actif = true) { biometrie() }
                                else Spacer(Modifier.size(76.dp))
                            "X" -> Touche(icone = R.drawable.ic_effacer_chiffre, description = stringResource(R.string.vrr_effacer), actif = saisi.isNotEmpty()) {
                                saisi = saisi.dropLast(1)
                            }
                            else -> Touche(texte = t, actif = !bloque) {
                                if (saisi.length < LONGUEUR_CODE) {
                                    saisi += t
                                    if (saisi.length == LONGUEUR_CODE) code(saisi)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Touche(texte: String? = null, icone: Int? = null, description: String? = null, actif: Boolean, appui: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(76.dp).border(1.dp, if (actif) c.outline else c.outlineVariant, CircleShape)
            .clickable(enabled = actif, role = Role.Button, onClick = appui)
            .semantics { description?.let { contentDescription = it } },
        contentAlignment = Alignment.Center,
    ) {
        if (texte != null) Text(texte, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 30.sp),
            color = if (actif) c.onSurface else c.outline)
        if (icone != null) Icon(painterResource(icone), null, Modifier.size(28.dp), tint = if (actif) c.onSurface else c.outline)
    }
}

/** « 30 s », « 4 min » : l'attente restante, arrondie vers le haut. */
@Composable
private fun duree(ms: Long): String {
    val s = (ms + 999) / 1000
    return if (s < 60) stringResource(R.string.vrr_secondes, s.toInt()) else stringResource(R.string.vrr_minutes, ((s + 59) / 60).toInt())
}

/*
 * L'écran verrouillé. C'est une fenêtre à part, plein écran, posée au-dessus de tout ce que
 * l'application avait ouvert (feuille, dialogue) : rien ne se lit derrière, et rien ne se perd du
 * travail en cours une fois le code donné.
 */
@Composable
fun EcranVerrou(verrou: Verrou, toutEffacer: () -> Unit) {
    val contexte = LocalContext.current
    val activite = contexte as? Activity
    val vibre = LocalHapticFeedback.current
    val portee = rememberCoroutineScope()
    var erreur by remember { mutableStateOf<String?>(null) }
    var essai by remember { mutableIntStateOf(0) }
    var attente by remember { mutableLongStateOf(verrou.attente()) }
    var oubli by remember { mutableStateOf(false) }
    val biometrie = if (verrou.biometrie && activite != null && Verrou.biometrieDisponible(contexte)) ({
        Verrou.demanderBiometrie(activite, contexte.getString(R.string.vrr_titre), contexte.getString(R.string.vrr_biometrie_detail),
            contexte.getString(R.string.vrr_avec_code)) { verrou.ouvertParBiometrie() }
    }) else null

    /* L'empreinte est proposée d'emblée, comme sur un téléphone ; le clavier reste dessous. */
    LaunchedEffect(Unit) { biometrie?.invoke() }
    LaunchedEffect(attente) {
        while (attente > 0) { delay(1000); attente = verrou.attente() }
        if (erreur != null && attente == 0L) erreur = null
    }

    Dialog({}, DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false)) {
        Echelle {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Spacer(Modifier.height(12.dp))
                    Icon(painterResource(R.drawable.ic_cadenas), null, Modifier.size(36.dp))
                    MicroLibelle(stringResource(R.string.vrr_pilulier))
                    if (oubli) {
                        Oubli(fermer = { oubli = false }) { verrou.retirer(); toutEffacer() }
                    } else {
                        ClavierCode(
                            stringResource(R.string.vrr_saisir), null,
                            erreur = if (attente > 0) stringResource(R.string.vrr_attendre, duree(attente)) else erreur,
                            bloque = attente > 0, biometrie = biometrie, remiseAZero = essai,
                        ) { code ->
                            portee.launch {
                                when (val r = verrou.essayer(code)) {
                                    Verrou.Reponse.Juste -> Unit
                                    is Verrou.Reponse.Faux -> {
                                        vibre.performHapticFeedback(HapticFeedbackType.Reject)
                                        erreur = contexte.getString(R.string.vrr_faux)
                                        delay(500); essai++
                                    }
                                    is Verrou.Reponse.Attendre -> {
                                        vibre.performHapticFeedback(HapticFeedbackType.Reject)
                                        attente = r.ms; delay(500); essai++
                                    }
                                }
                            }
                        }
                        BoutonDiscret(stringResource(R.string.vrr_oublie), { oubli = true })
                    }
                }
            }
        }
    }
}

/* Le code oublié : il n'y a pas de porte dérobée. L'empreinte, ou tout effacer. */
@Composable
private fun Oubli(fermer: () -> Unit, effacer: () -> Unit) {
    var mot by remember { mutableStateOf("") }
    val attendu = stringResource(R.string.vrr_mot_effacer)
    Column(Modifier.widthIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.vrr_oublie_titre), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.vrr_oublie_detail, attendu), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(mot, { mot = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.vrr_taper, attendu)) })
        BoutonSecondaire(stringResource(R.string.vrr_tout_effacer), { if (mot.trim().equals(attendu, ignoreCase = true)) effacer() },
            Modifier.fillMaxWidth(), danger = true)
        BoutonDiscret(stringResource(R.string.vrr_retour_code), fermer)
        Text(stringResource(R.string.vrr_conseil_sauvegarde).capitales(), style = MaterialTheme.typography.labelMedium.espace(),
            color = LocalCouleursStatut.current.repere)
    }
}
