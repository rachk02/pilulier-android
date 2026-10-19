package com.rachk02.pilulier.ui.suivi

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.FicheUrgence
import com.rachk02.pilulier.domaine.Rapport
import com.rachk02.pilulier.domaine.ficheUrgence
import com.rachk02.pilulier.domaine.rapport
import com.rachk02.pilulier.impression.Imprimer
import com.rachk02.pilulier.impression.fichePdf
import com.rachk02.pilulier.impression.rapportPdf
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Choix
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.Feuille
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.Message
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.capitales
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/* La fiche d'urgence et le rapport du médecin, fabriqués depuis l'état de l'écran. */

fun ficheDe(ctx: Context, etat: EtatApp): FicheUrgence? = etat.profil?.let { p ->
    val plans = etat.plans.groupBy { it.medId }
    ficheUrgence(p, etat.traitement.map { it.med }, { plans[it].orEmpty() }, { ctx.getString(it.unite) },
        etat.maintenant.toLocalDate())
}

fun rapportDe(ctx: Context, etat: EtatApp): Rapport? = etat.profil?.let { p ->
    val plans = etat.plans.groupBy { it.medId }
    rapport(p, etat.traitement.map { it.med }, { plans[it].orEmpty() }, etat.dosesDe, etat.mesures, etat.serie,
        { ctx.getString(it.libelle) }, { ctx.getString(it.libelle) }, etat.maintenant.toLocalDate())
}

/** Imprimer le rapport : le PDF est écrit hors du fil de l'écran, puis confié au service d'impression. */
suspend fun imprimerRapport(ctx: Context, etat: EtatApp, vm: PilulierViewModel) {
    val r = rapportDe(ctx, etat) ?: return
    val f = withContext(Dispatchers.IO) { runCatching { rapportPdf(ctx, r) }.getOrNull() }
    if (f == null || !Imprimer.pdf(ctx, f, ctx.getString(R.string.urg_rapport_titre))) vm.annoncer(Message(R.string.urg_impression_echec))
}

/** La feuille de la fiche d'urgence (urgence.js, openEmergencyCard) : l'aperçu, ce qui manque, imprimer, envoyer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeuilleUrgence(etat: EtatApp, vm: PilulierViewModel, ouvrirProfil: () -> Unit, fermer: () -> Unit) {
    val ctx = LocalContext.current
    val f = remember(etat) { ficheDe(ctx, etat) } ?: return
    val portee = rememberCoroutineScope()
    var deux by remember { mutableStateOf(false) }
    val repere = LocalCouleursStatut.current.repere
    Feuille(stringResource(R.string.urg_titre), rememberModalBottomSheetState(skipPartiallyExpanded = true), fermer) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Planche.marge).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.urg_explication), style = MaterialTheme.typography.bodyMedium, color = repere)
            Column(Modifier.fillMaxWidth().cadre().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row { MicroLibelle(stringResource(R.string.urg_titre), Modifier.weight(1f)); Text(f.date, style = MaterialTheme.typography.bodySmall) }
                Filet()
                Text(f.nom, style = MaterialTheme.typography.titleLarge)
                if (f.identite.isNotBlank()) Text(f.identite, style = MaterialTheme.typography.bodySmall, color = repere)
                (f.avant + f.apres).forEach { l ->
                    Text(l.libelle.capitales() + " : " + l.valeur, style = MaterialTheme.typography.bodyMedium,
                        color = if (l.forte) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
                MicroLibelle(stringResource(R.string.urg_traitement))
                f.traitement.forEach { t ->
                    Text(t.nom, style = MaterialTheme.typography.titleSmall)
                    Text(t.horaires, style = MaterialTheme.typography.bodySmall, color = repere)
                }
            }
            if (f.manquants.isNotEmpty()) {
                Bandeau(stringResource(R.string.urg_manquants), stringResource(R.string.urg_manquants_detail, f.manquants.joinToString(", ")),
                    action = stringResource(R.string.urg_completer), surAction = { fermer(); ouvrirProfil() })
            }
            /* Le second exemplaire est une option, pas un défaut. */
            Choix(deux, stringResource(R.string.urg_double)) { deux = !deux }
            BoutonPrincipal(stringResource(R.string.urg_imprimer), {
                portee.launch {
                    val pdf = withContext(Dispatchers.IO) { runCatching { fichePdf(ctx, f, if (deux) 2 else 1) }.getOrNull() }
                    if (pdf == null || !Imprimer.pdf(ctx, pdf, ctx.getString(R.string.urg_titre))) vm.annoncer(Message(R.string.urg_impression_echec))
                }
            }, Modifier.fillMaxWidth(), icone = R.drawable.ic_telecharger)
            BoutonSecondaire(stringResource(R.string.suivi_envoyer), {
                if (!Envois.partager(ctx, f.texteQr, ctx.getString(R.string.urg_titre))) vm.annoncer(Message(R.string.suivi_rien_ouvert))
            }, Modifier.fillMaxWidth(), icone = R.drawable.ic_partager)
        }
    }
}
