package com.rachk02.pilulier.ui.reglages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.rachk02.pilulier.R
import com.rachk02.pilulier.reseau.MiseAJour
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.Interrupteur
import com.rachk02.pilulier.ui.LigneReglage
import com.rachk02.pilulier.ui.Message
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.suivi.Envois
import kotlinx.coroutines.launch

/* Les lignes « mise à jour » de la section À propos : chercher sur demande, ou chaque semaine si on le choisit. */
@Composable
fun SectionMiseAJour(vm: PilulierViewModel) {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    var cherche by remember { mutableStateOf(false) }
    var annonce by remember { mutableStateOf(MiseAJour.annonce(c)) }
    var auto by remember { mutableStateOf(MiseAJour.auto(c)) }
    annonce?.let { a ->
        LigneReglage(stringResource(R.string.maj_disponible, a.version), stringResource(R.string.maj_disponible_detail),
            R.drawable.ic_telecharger, { if (!Envois.ouvrirPage(c, a.page)) vm.annoncer(Message(R.string.suivi_rien_ouvert)) })
        Filet()
    }
    LigneReglage(stringResource(if (cherche) R.string.maj_recherche else R.string.maj_chercher), stringResource(R.string.maj_chercher_detail),
        R.drawable.ic_rafraichir, surClic = {
            if (cherche) return@LigneReglage
            cherche = true
            portee.launch {
                when (val r = MiseAJour.verifier(c)) {
                    is MiseAJour.Resultat.Disponible -> annonce = r.annonce
                    MiseAJour.Resultat.AJour -> { annonce = null; vm.annoncer(Message(R.string.maj_a_jour)) }
                    is MiseAJour.Resultat.Echec -> vm.annoncer(Message(texteLibre = r.raison))
                }
                cherche = false
            }
        })
    Filet()
    LigneReglage(stringResource(R.string.maj_auto), stringResource(R.string.maj_auto_detail), null,
        { auto = !auto; MiseAJour.reglerAuto(c, auto) }) {
        Interrupteur(auto) { auto = it; MiseAJour.reglerAuto(c, it) }
    }
}
