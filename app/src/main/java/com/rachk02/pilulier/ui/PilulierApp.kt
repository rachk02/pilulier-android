package com.rachk02.pilulier.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rachk02.pilulier.R
import com.rachk02.pilulier.ui.accueil.PremierLancement
import com.rachk02.pilulier.ui.aujourdhui.EcranAujourdhui
import com.rachk02.pilulier.ui.traitement.EcranTraitement
import com.rachk02.pilulier.ui.traitement.FormulaireMedicament

/* Le formulaire s'ouvre par-dessus les onglets ; nouveau = id 0. */
private const val NOUVEAU = 0L

@Composable
fun PilulierApp(vm: PilulierViewModel) {
    val etat by vm.etat.collectAsStateWithLifecycle()
    var edition by rememberSaveable { mutableStateOf<Long?>(null) }
    /* Déclaré avant les sorties anticipées : fermer le formulaire ramène à l'onglet d'où l'on venait. */
    var onglet by rememberSaveable { mutableIntStateOf(0) }
    val e = etat
    if (e == null) {
        /* Le temps d'ouvrir la base : du papier, plutôt qu'un premier lancement qui clignote. */
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    if (!e.reglages.accueilli) {
        PremierLancement(vm, ouvrirFormulaire = { edition = NOUVEAU })
        return
    }
    edition?.let { id ->
        BackHandler { edition = null }
        FormulaireMedicament(e, id.takeIf { it != NOUVEAU }, vm, fermer = { edition = null })
        return
    }

    var creationProfil by remember { mutableStateOf(false) }
    val annonces = remember { SnackbarHostState() }
    val contexte = LocalContext.current
    LaunchedEffect(vm) {
        vm.messages.collect { m ->
            val texte = if (m.pluriel != 0) contexte.resources.getQuantityString(m.pluriel, m.n, m.n)
            else contexte.getString(m.texte)
            annonces.showSnackbar(texte)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(annonces) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                NavigationBarItem(
                    selected = onglet == 0, onClick = { onglet = 0 },
                    icon = { Icon(painterResource(R.drawable.ic_jour), null) },
                    label = { Text(stringResource(R.string.onglet_aujourdhui)) }, colors = couleursOnglet(),
                )
                NavigationBarItem(
                    selected = onglet == 1, onClick = { onglet = 1 },
                    icon = { Icon(painterResource(R.drawable.ic_liste), null) },
                    label = { Text(stringResource(R.string.onglet_traitement)) }, colors = couleursOnglet(),
                )
            }
        },
        floatingActionButton = {
            if (onglet == 1 && e.profil != null && e.traitement.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { edition = NOUVEAU },
                    icon = { Icon(painterResource(R.drawable.ic_ajouter), null) },
                    text = { Text(stringResource(R.string.ajouter_medicament)) },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (e.profil == null) {
            Box(Modifier.padding(padding)) {
                EtatVide(
                    stringResource(R.string.aucun_profil), stringResource(R.string.aucun_profil_detail),
                    stringResource(R.string.creer_profil),
                ) { creationProfil = true }
            }
        } else when (onglet) {
            0 -> EcranAujourdhui(
                e, vm, padding,
                ajouterMedicament = { edition = NOUVEAU },
                modifierMedicament = { edition = it },
                voirTraitement = { onglet = 1 },
            )
            else -> EcranTraitement(e, padding, ajouter = { edition = NOUVEAU }, modifier = { edition = it })
        }
    }

    if (creationProfil) {
        var nom by remember { mutableStateOf("") }
        val relation = stringResource(R.string.relation_moi)
        AlertDialog(
            onDismissRequest = { creationProfil = false },
            title = { Text(stringResource(R.string.creer_profil)) },
            text = {
                OutlinedTextField(
                    nom, { nom = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.pl_prenom)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            },
            confirmButton = {
                TextButton(enabled = nom.isNotBlank(), onClick = {
                    vm.creerProfil(nom, relation); creationProfil = false
                }) { Text(stringResource(R.string.pl_continuer)) }
            },
            dismissButton = { TextButton(onClick = { creationProfil = false }) { Text(stringResource(R.string.annuler)) } },
        )
    }
}

/* L'onglet choisi reste à l'encre : l'ocre est réservé à l'attention. */
@Composable
private fun couleursOnglet() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.onSurface,
    selectedTextColor = MaterialTheme.colorScheme.onSurface,
    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
)
