package com.rachk02.pilulier.verrou

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.PilulierApplication
import com.rachk02.pilulier.R
import com.rachk02.pilulier.ui.Feuille
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.Interrupteur
import com.rachk02.pilulier.ui.LigneReglage
import com.rachk02.pilulier.ui.Message
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.Section
import com.rachk02.pilulier.ui.theme.Planche
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/* Ce que la feuille du code doit faire une fois le bon code donné. */
private enum class Apres { DESACTIVER, CHANGER }

/*
 * La section « Verrouillage » des Réglages. Activer pose un code (choisi puis confirmé) ; le retirer
 * ou le changer demande d'abord l'actuel ; l'empreinte ne s'active qu'après une empreinte réussie.
 */
@Composable
fun SectionVerrou(vm: PilulierViewModel) {
    val contexte = LocalContext.current
    val verrou = (contexte.applicationContext as PilulierApplication).verrou
    var actif by remember { mutableStateOf(verrou.actif) }
    var bio by remember { mutableStateOf(verrou.biometrie) }
    var creer by remember { mutableStateOf(false) }
    var verifier by remember { mutableStateOf<Apres?>(null) }
    val disponible = remember { Verrou.biometrieDisponible(contexte) }

    Section(stringResource(R.string.vrr_section)) {
        LigneReglage(stringResource(R.string.vrr_activer), stringResource(R.string.vrr_activer_detail), R.drawable.ic_cadenas,
            { if (actif) verifier = Apres.DESACTIVER else creer = true }) {
            Interrupteur(actif) { if (it) creer = true else verifier = Apres.DESACTIVER }
        }
        Filet()
        var discret by remember { mutableStateOf(com.rachk02.pilulier.rappels.Discretion.active(contexte)) }
        LigneReglage(stringResource(R.string.vrr_discretion), stringResource(R.string.vrr_discretion_detail), R.drawable.ic_bouclier,
            { discret = !discret; com.rachk02.pilulier.rappels.Discretion.regler(contexte, discret) }) {
            Interrupteur(discret) { discret = it; com.rachk02.pilulier.rappels.Discretion.regler(contexte, it) }
        }
        if (actif) {
            Filet()
            LigneReglage(stringResource(R.string.vrr_changer), surClic = { verifier = Apres.CHANGER })
            if (disponible) {
                Filet()
                fun basculer(voulu: Boolean) {
                    val a = contexte as? Activity ?: return
                    if (!voulu) { verrou.regler(false); bio = false; return }
                    Verrou.demanderBiometrie(a, contexte.getString(R.string.vrr_biometrie), contexte.getString(R.string.vrr_biometrie_activer),
                        contexte.getString(R.string.annuler)) { verrou.regler(true); bio = true }
                }
                LigneReglage(stringResource(R.string.vrr_biometrie), stringResource(R.string.vrr_biometrie_ligne), R.drawable.ic_empreinte,
                    { basculer(!bio) }) { Interrupteur(bio) { basculer(it) } }
            }
        }
    }

    if (creer) FeuilleNouveauCode(verrou, fermer = { creer = false }) {
        creer = false; actif = true; bio = verrou.biometrie
        vm.annoncer(Message(R.string.vrr_code_pose))
    }
    verifier?.let { apres ->
        FeuilleCodeActuel(verrou, fermer = { verifier = null }) {
            verifier = null
            when (apres) {
                Apres.DESACTIVER -> { verrou.retirer(); actif = false; bio = false; vm.annoncer(Message(R.string.vrr_code_retire)) }
                Apres.CHANGER -> creer = true
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeuilleCode(titre: String, fermer: () -> Unit, contenu: @Composable () -> Unit) {
    Feuille(titre, rememberModalBottomSheetState(skipPartiallyExpanded = true), fermer) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Planche.marge).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) { contenu() }
    }
}

/** Choisir le code, puis le taper une seconde fois : une faute de frappe ne doit pas enfermer dehors. */
@Composable
private fun FeuilleNouveauCode(verrou: Verrou, fermer: () -> Unit, pose: () -> Unit) {
    val contexte = LocalContext.current
    val vibre = LocalHapticFeedback.current
    val portee = rememberCoroutineScope()
    var premier by remember { mutableStateOf<String?>(null) }
    var erreur by remember { mutableStateOf<String?>(null) }
    var essai by remember { mutableIntStateOf(0) }
    FeuilleCode(stringResource(R.string.vrr_nouveau), fermer) {
        ClavierCode(
            stringResource(if (premier == null) R.string.vrr_choisir else R.string.vrr_confirmer),
            stringResource(if (premier == null) R.string.vrr_choisir_detail else R.string.vrr_confirmer_detail),
            erreur, remiseAZero = essai,
        ) { code ->
            portee.launch {
                val p = premier
                when {
                    p == null -> { premier = code; erreur = null; essai++ }
                    p == code -> { verrou.definir(code); pose() }
                    else -> {
                        vibre.performHapticFeedback(HapticFeedbackType.Reject)
                        erreur = contexte.getString(R.string.vrr_differents)
                        delay(500); premier = null; essai++
                    }
                }
            }
        }
    }
}

/** Le code actuel, avant de le changer ou de le retirer ; mêmes attentes qu'au déverrouillage. */
@Composable
private fun FeuilleCodeActuel(verrou: Verrou, fermer: () -> Unit, juste: () -> Unit) {
    val contexte = LocalContext.current
    val vibre = LocalHapticFeedback.current
    val portee = rememberCoroutineScope()
    var erreur by remember { mutableStateOf<String?>(null) }
    var essai by remember { mutableIntStateOf(0) }
    FeuilleCode(stringResource(R.string.vrr_actuel), fermer) {
        ClavierCode(stringResource(R.string.vrr_saisir), null, erreur, remiseAZero = essai) { code ->
            portee.launch {
                when (val r = verrou.essayer(code)) {
                    Verrou.Reponse.Juste -> juste()
                    is Verrou.Reponse.Faux -> {
                        vibre.performHapticFeedback(HapticFeedbackType.Reject)
                        erreur = contexte.getString(R.string.vrr_faux); delay(500); essai++
                    }
                    is Verrou.Reponse.Attendre -> {
                        vibre.performHapticFeedback(HapticFeedbackType.Reject)
                        erreur = contexte.getString(R.string.vrr_trop_essais); delay(500); essai++
                    }
                }
            }
        }
    }
}
