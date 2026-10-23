package com.rachk02.pilulier.ui.reglages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.rappels.Sonnerie
import com.rachk02.pilulier.rappels.Sonneries
import com.rachk02.pilulier.ui.Feuille
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.LigneReglage
import com.rachk02.pilulier.ui.Valeur
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche

/* La sonnerie du rappel (settings.js, ringtoneSheet) : toucher une sonnerie la fait entendre et la choisit. */

@Composable
fun LigneSonnerie(ouvrir: () -> Unit) {
    val c = LocalContext.current
    LigneReglage(stringResource(R.string.son_titre), stringResource(R.string.son_titre_detail), R.drawable.ic_cloche, ouvrir) {
        Valeur(stringResource(Sonneries.choisie(c).libelle))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeuilleSonnerie(fermer: () -> Unit) {
    val c = LocalContext.current
    var choisie by remember { mutableStateOf(Sonneries.choisie(c)) }
    /* Une seule écoute à la fois ; elle s'arrête quand la feuille se ferme. */
    var lecteur by remember { mutableStateOf<android.media.MediaPlayer?>(null) }
    DisposableEffect(Unit) { onDispose { lecteur?.release() } }
    fun ecouter(s: Sonnerie) {
        lecteur?.release()
        lecteur = Sonneries.lecteur(c, s, boucle = false)?.apply { start() }
    }
    Feuille(stringResource(R.string.son_titre), rememberModalBottomSheetState(skipPartiallyExpanded = true), fermer) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Planche.marge).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.son_aide), style = MaterialTheme.typography.bodyMedium,
                color = LocalCouleursStatut.current.repere)
            Column(Modifier.fillMaxWidth().cadre()) {
                Sonnerie.entries.forEachIndexed { i, s ->
                    if (i > 0) Filet()
                    LigneReglage(stringResource(s.libelle), stringResource(s.detail), surClic = {
                        choisie = s; Sonneries.choisir(c, s); ecouter(s)
                    }) { RadioButton(choisie == s, { choisie = s; Sonneries.choisir(c, s); ecouter(s) }) }
                }
            }
        }
    }
}
