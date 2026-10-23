package com.rachk02.pilulier.ui.reglages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.donnees.Chiffrement
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.BoutonDiscret
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Feuille
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import kotlinx.coroutines.launch

/*
 * Les deux feuilles de la sauvegarde chiffrée : choisir le mot de passe avant d'enregistrer, le donner
 * avant de restaurer. Le chiffrement lui-même est dans donnees/Chiffrement.kt.
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeuilleMdp(titre: String, fermer: () -> Unit, contenu: @Composable () -> Unit) {
    Feuille(titre, rememberModalBottomSheetState(skipPartiallyExpanded = true), fermer) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Planche.marge).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) { contenu() }
    }
}

/** Un champ de mot de passe, masqué sauf demande ; ni correction ni suggestion du clavier. */
@Composable
private fun ChampMdp(valeur: String, changer: (String) -> Unit, libelle: String, visible: Boolean, erreur: Boolean = false) {
    OutlinedTextField(valeur, changer, Modifier.fillMaxWidth(), label = { Text(libelle) }, singleLine = true, isError = erreur,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Next))
}

/** Avant d'enregistrer : un mot de passe tapé deux fois, ou, en le disant clairement, aucun. */
@Composable
fun FeuilleSauvegarde(fermer: () -> Unit, chiffrer: (CharArray) -> Unit, enClair: () -> Unit) {
    val repere = LocalCouleursStatut.current.repere
    var mdp by remember { mutableStateOf("") }
    var encore by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val differents = encore.isNotEmpty() && encore != mdp
    FeuilleMdp(stringResource(R.string.sv_titre), fermer) {
        Text(stringResource(R.string.sv_intro), style = MaterialTheme.typography.bodyMedium)
        ChampMdp(mdp, { mdp = it }, stringResource(R.string.sv_mdp), visible)
        ChampMdp(encore, { encore = it }, stringResource(R.string.sv_mdp_encore), visible, erreur = differents)
        Text(stringResource(if (differents) R.string.sv_differents else R.string.sv_mdp_aide),
            style = MaterialTheme.typography.bodySmall, color = if (differents) MaterialTheme.colorScheme.error else repere)
        BoutonDiscret(stringResource(if (visible) R.string.sv_masquer else R.string.sv_afficher), { visible = !visible })
        Bandeau(stringResource(R.string.sv_perdu_titre), stringResource(R.string.sv_perdu_detail))
        BoutonPrincipal(stringResource(R.string.sv_chiffrer), { chiffrer(mdp.toCharArray()) }, Modifier.fillMaxWidth(),
            enabled = Chiffrement.motDePasseValide(mdp) && mdp == encore, icone = R.drawable.ic_cadenas)
        Text(stringResource(R.string.sv_en_clair_detail), style = MaterialTheme.typography.bodySmall, color = repere)
        BoutonSecondaire(stringResource(R.string.sv_en_clair), enClair, Modifier.fillMaxWidth())
    }
}

/** Avant de restaurer une sauvegarde chiffrée : son mot de passe. [ouvrir] rend la raison d'un refus, ou nul. */
@Composable
fun FeuilleMotDePasse(fermer: () -> Unit, ouvrir: suspend (CharArray) -> String?) {
    val portee = rememberCoroutineScope()
    var mdp by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var erreur by remember { mutableStateOf<String?>(null) }
    var occupe by remember { mutableStateOf(false) }
    FeuilleMdp(stringResource(R.string.sv_ouvrir_titre), fermer) {
        Text(stringResource(R.string.sv_ouvrir_detail), style = MaterialTheme.typography.bodyMedium)
        ChampMdp(mdp, { mdp = it; erreur = null }, stringResource(R.string.sv_mdp), visible, erreur = erreur != null)
        erreur?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        BoutonDiscret(stringResource(if (visible) R.string.sv_masquer else R.string.sv_afficher), { visible = !visible })
        BoutonPrincipal(stringResource(if (occupe) R.string.sv_patience else R.string.sv_ouvrir), {
            occupe = true
            portee.launch { erreur = ouvrir(mdp.toCharArray()); occupe = false }
        }, Modifier.fillMaxWidth(), enabled = mdp.isNotEmpty() && !occupe, icone = R.drawable.ic_cadenas)
    }
}
