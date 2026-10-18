package com.rachk02.pilulier.ui.reglages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.donnees.Profil
import com.rachk02.pilulier.ui.BarreHaut
import com.rachk02.pilulier.ui.BoutonCase
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Choix
import com.rachk02.pilulier.ui.Confirmation
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.theme.Planche

/* Les liens proposés (schema.js, RELATIONS). */
private val RELATIONS = listOf("Père", "Mère", "Moi", "Conjoint(e)", "Enfant", "Frère", "Sœur",
    "Grand-père", "Grand-mère", "Proche")

/**
 * La fiche d'un profil (profiles.js, openProfileForm). Le médecin et la pharmacie servent au bouton
 * « appeler » des signes à ne pas laisser passer et à la liste pour la pharmacie.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormulaireProfil(etat: EtatApp, profilId: Long?, vm: PilulierViewModel, fermer: () -> Unit) {
    val base = remember(profilId) { etat.profils.firstOrNull { it.id == profilId } ?: Profil(nom = "") }
    var nom by remember { mutableStateOf(base.nom) }
    var relation by remember { mutableStateOf(base.relation) }
    var medecin by remember { mutableStateOf(base.medecinNom) }
    var medecinTel by remember { mutableStateOf(base.medecinTelephone) }
    var pharmacie by remember { mutableStateOf(base.pharmacieNom) }
    var pharmacieTel by remember { mutableStateOf(base.pharmacieTelephone) }
    var notes by remember { mutableStateOf(base.notes) }
    var nomManquant by remember { mutableStateOf(false) }
    var confirmer by remember { mutableStateOf(false) }

    fun enregistrer() {
        if (nom.isBlank()) { nomManquant = true; return }
        vm.enregistrerProfil(base.copy(nom = nom.trim(), relation = relation, medecinNom = medecin.trim(),
            medecinTelephone = medecinTel.trim(), pharmacieNom = pharmacie.trim(),
            pharmacieTelephone = pharmacieTel.trim(), notes = notes.trim()))
        fermer()
    }

    Scaffold(
        topBar = {
            BarreHaut(if (base.id == 0L) stringResource(R.string.profil_nouveau) else base.nom) {
                BoutonCase(R.drawable.ic_valider, stringResource(R.string.enregistrer), ::enregistrer)
                Spacer(Modifier.size(8.dp))
                BoutonCase(R.drawable.ic_fermer, stringResource(R.string.fermer), fermer)
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = Planche.marge, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(nom, { nom = it; nomManquant = false }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_nom)) }, singleLine = true, isError = nomManquant,
                supportingText = if (nomManquant) ({ Text(stringResource(R.string.champ_nom_requis)) }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            MicroLibelle(stringResource(R.string.profil_relation))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RELATIONS.forEach { r -> Choix(relation == r, r) { relation = if (relation == r) "" else r } }
            }
            Filet()
            OutlinedTextField(medecin, { medecin = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_medecin)) }, singleLine = true,
                placeholder = { Text("Dr Martin") })
            OutlinedTextField(medecinTel, { medecinTel = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_medecin_tel)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            OutlinedTextField(pharmacie, { pharmacie = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_pharmacie)) }, singleLine = true,
                placeholder = { Text("Pharmacie du Centre") })
            OutlinedTextField(pharmacieTel, { pharmacieTel = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_pharmacie_tel)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.champ_notes)) }, minLines = 2)
            BoutonPrincipal(stringResource(R.string.enregistrer), ::enregistrer, Modifier.fillMaxWidth())
            if (base.id != 0L) {
                BoutonSecondaire(stringResource(R.string.supprimer), { confirmer = true }, Modifier.fillMaxWidth(),
                    icone = R.drawable.ic_supprimer, danger = true)
            }
        }
    }

    if (confirmer) Confirmation(
        stringResource(R.string.profil_supprimer_titre, base.nom), stringResource(R.string.profil_supprimer_message),
        stringResource(R.string.supprimer), danger = true,
        confirmer = { vm.supprimerProfil(base.id); confirmer = false; fermer() }, annuler = { confirmer = false },
    )
}
