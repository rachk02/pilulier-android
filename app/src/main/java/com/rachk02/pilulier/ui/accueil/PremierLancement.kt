package com.rachk02.pilulier.ui.accueil

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.donnees.EXEMPLE_MEDICAMENTS
import com.rachk02.pilulier.ui.PilulierViewModel
import kotlinx.coroutines.launch

/*
 * Le premier lancement (onboarding.js). L'application arrive vide : c'est la première chose que
 * l'on voit. Chaque écran tient sans défiler sur un téléphone ordinaire et se saute ; le seul
 * obligatoire est le prénom, parce qu'un carnet de prises sans savoir de qui n'en est plus un.
 * Le choix de la langue suit l'appareil ; l'écran des rappels viendra avec les rappels.
 */
private enum class Pas { ACCUEIL, POUR_QUI, PROFIL, PAR_OU, EXEMPLES, FIN }

@Composable
fun PremierLancement(vm: PilulierViewModel, ouvrirFormulaire: () -> Unit) {
    var pas by rememberSaveable { mutableStateOf(Pas.ACCUEIL) }
    var pourProche by rememberSaveable { mutableStateOf(false) }
    var nom by rememberSaveable { mutableStateOf("") }
    /* Le profil, une fois créé : revenir en arrière puis repartir ne doit pas laisser deux carnets. */
    var profilId by rememberSaveable { mutableStateOf<Long?>(null) }
    var saisirEnSortant by rememberSaveable { mutableStateOf(false) }
    val choix = remember { mutableStateListOf<String>().apply { addAll(EXEMPLE_MEDICAMENTS.map { it.med.nom }) } }
    val portee = rememberCoroutineScope()

    val relation = stringResource(if (pourProche) R.string.relation_proche else R.string.relation_moi)
    fun creerProfil(puis: () -> Unit) = portee.launch {
        profilId = vm.creerOuRenommerProfil(profilId, nom, relation)
        puis()
    }
    fun sortir() {
        /* La visite est notée comme faite, même abrégée : la reproposer punirait qui veut aller vite. */
        vm.terminerAccueil()
        if (saisirEnSortant) ouvrirFormulaire()
    }

    BackHandler(enabled = pas != Pas.ACCUEIL) {
        pas = when (pas) {
            Pas.POUR_QUI -> Pas.ACCUEIL
            Pas.PROFIL -> Pas.POUR_QUI
            Pas.PAR_OU -> Pas.PROFIL
            Pas.EXEMPLES -> Pas.PAR_OU
            else -> Pas.PAR_OU
        }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()
            .imePadding().padding(20.dp),
    ) {
        Progression(pas.ordinal, Pas.entries.size - 1)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (pas) {
                Pas.ACCUEIL -> {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                    Lead(stringResource(R.string.pl_lead))
                    Point(stringResource(R.string.pl_point_sonne), stringResource(R.string.pl_point_sonne_detail))
                    Point(stringResource(R.string.pl_point_local), stringResource(R.string.pl_point_local_detail))
                    Point(stringResource(R.string.pl_point_plusieurs), stringResource(R.string.pl_point_plusieurs_detail))
                }
                Pas.POUR_QUI -> {
                    Titre(stringResource(R.string.pl_pour_qui))
                    Lead(stringResource(R.string.pl_pour_qui_lead))
                    Option(stringResource(R.string.pl_pour_moi), stringResource(R.string.pl_pour_moi_detail),
                        choisie = profilId != null && !pourProche) { pourProche = false; pas = Pas.PROFIL }
                    Option(stringResource(R.string.pl_pour_proche), stringResource(R.string.pl_pour_proche_detail),
                        choisie = profilId != null && pourProche) { pourProche = true; pas = Pas.PROFIL }
                }
                Pas.PROFIL -> {
                    Titre(stringResource(if (pourProche) R.string.pl_qui_proche else R.string.pl_qui_moi))
                    Lead(stringResource(R.string.pl_prenom_lead))
                    OutlinedTextField(
                        nom, { nom = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(stringResource(R.string.pl_prenom)) },
                        textStyle = MaterialTheme.typography.titleLarge,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    )
                }
                Pas.PAR_OU -> {
                    Titre(stringResource(R.string.pl_par_ou))
                    Lead(stringResource(R.string.pl_par_ou_lead))
                    Option(stringResource(R.string.pl_saisir), stringResource(R.string.pl_saisir_detail)) {
                        saisirEnSortant = true; pas = Pas.FIN
                    }
                    Option(stringResource(R.string.pl_exemples), stringResource(R.string.pl_exemples_detail)) {
                        saisirEnSortant = false; pas = Pas.EXEMPLES
                    }
                }
                Pas.EXEMPLES -> {
                    Titre(stringResource(R.string.pl_quels_exemples))
                    Lead(stringResource(R.string.pl_quels_exemples_lead, nom.trim()))
                    EXEMPLE_MEDICAMENTS.forEach { e ->
                        val coche = e.med.nom in choix
                        val bascule = { if (coche) choix.remove(e.med.nom) else choix.add(e.med.nom); Unit }
                        Option(
                            "${e.med.nom} ${e.med.dosage}",
                            e.horaires.joinToString(" · ") { it.texte } + " : " +
                                e.med.notes.removePrefix("Exemple : "),
                            choisie = coche, coche = coche, surClic = bascule,
                        )
                    }
                }
                Pas.FIN -> {
                    Titre(stringResource(R.string.pl_fin_titre))
                    Lead(stringResource(R.string.pl_fin_rappels))
                    Text(stringResource(R.string.pl_avertissement), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val haut = Modifier.heightIn(min = 56.dp)
            when (pas) {
                Pas.ACCUEIL -> {
                    TextButton(onClick = ::sortir, haut) { Text(stringResource(R.string.pl_passer)) }
                    Button(onClick = { pas = Pas.POUR_QUI }, haut.weight(1f)) { Text(stringResource(R.string.pl_commencer)) }
                }
                Pas.POUR_QUI -> OutlinedButton(onClick = { pas = Pas.ACCUEIL }, haut) { Text(stringResource(R.string.pl_retour)) }
                Pas.PROFIL -> {
                    OutlinedButton(onClick = { pas = Pas.POUR_QUI }, haut) { Text(stringResource(R.string.pl_retour)) }
                    Button(onClick = { creerProfil { pas = Pas.PAR_OU } }, haut.weight(1f), enabled = nom.isNotBlank()) {
                        Text(stringResource(R.string.pl_continuer))
                    }
                }
                Pas.PAR_OU -> OutlinedButton(onClick = { pas = Pas.PROFIL }, haut) { Text(stringResource(R.string.pl_retour)) }
                Pas.EXEMPLES -> {
                    OutlinedButton(onClick = { pas = Pas.PAR_OU }, haut) { Text(stringResource(R.string.pl_retour)) }
                    Button(
                        onClick = {
                            portee.launch {
                                vm.chargerExemple(profilId, choix.toSet())
                                pas = Pas.FIN
                            }
                        },
                        haut.weight(1f), enabled = choix.isNotEmpty(),
                    ) { Text(stringResource(R.string.pl_ajouter_carnet)) }
                }
                Pas.FIN -> Button(onClick = ::sortir, haut.fillMaxWidth()) { Text(stringResource(R.string.pl_cest_parti)) }
            }
        }
    }
}

/* Des tirets, pas une barre : on voit combien il reste. */
@Composable
private fun Progression(index: Int, dernier: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0..dernier) {
            Box(
                Modifier.weight(1f).height(6.dp).background(
                    if (i <= index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    RoundedCornerShape(3.dp),
                ),
            )
        }
    }
}

@Composable
private fun Titre(t: String) = Text(t, style = MaterialTheme.typography.headlineSmall)

@Composable
private fun Lead(t: String) = Text(t, style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Point(titre: String, detail: String) {
    Column {
        Text(titre, style = MaterialTheme.typography.titleMedium)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Option(
    titre: String, detail: String, choisie: Boolean = false, coche: Boolean? = null, surClic: () -> Unit,
) {
    Card(
        onClick = surClic, modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(if (choisie) 2.dp else 1.dp,
            if (choisie) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(16.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(titre, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(2.dp))
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (coche != null) Checkbox(checked = coche, onCheckedChange = { surClic() })
        }
    }
}
