package com.rachk02.pilulier.ui

import com.rachk02.pilulier.ui.theme.Echelle
import com.rachk02.pilulier.ui.theme.echelle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.ui.theme.Planche
import com.rachk02.pilulier.ui.accueil.PremierLancement
import com.rachk02.pilulier.ui.aujourdhui.EcranAujourdhui
import com.rachk02.pilulier.ui.calendrier.EcranCalendrier
import com.rachk02.pilulier.ui.reglages.EcranReglages
import com.rachk02.pilulier.ui.reglages.FormulaireProfil
import com.rachk02.pilulier.ui.suivi.EcranSuivi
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
    var profilEdite by rememberSaveable { mutableStateOf<Long?>(null) }
    var tourneeOuverte by remember { mutableStateOf(false) }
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
    if (tourneeOuverte) {
        BackHandler { tourneeOuverte = false }
        com.rachk02.pilulier.ui.tournee.EcranTournee(vm, fermer = { tourneeOuverte = false }) { id ->
            vm.choisirProfil(id); tourneeOuverte = false; onglet = 0
        }
        return
    }
    profilEdite?.let { id ->
        BackHandler { profilEdite = null }
        FormulaireProfil(e, id.takeIf { it != NOUVEAU }, vm, fermer = { profilEdite = null })
        return
    }

    var creationProfil by remember { mutableStateOf(false) }
    val annonces = remember { SnackbarHostState() }
    val contexte = LocalContext.current
    LaunchedEffect(vm) {
        vm.messages.collect { m ->
            val texte = m.texteLibre
                ?: if (m.pluriel != 0) contexte.resources.getQuantityString(m.pluriel, m.n, m.n)
                else contexte.getString(m.texte)
            annonces.showSnackbar(texte)
        }
    }

    /* Le mode simple remplace tout : ni barre, ni onglets, un seul écran (app.js, is-simple). */
    if (e.reglages.modeSimple && e.profil != null) {
        Box(Modifier.fillMaxSize()) {
            com.rachk02.pilulier.ui.simple.EcranSimple(e, vm)
            SnackbarHost(annonces, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)) { donnees ->
                Snackbar(donnees, shape = MaterialTheme.shapes.small,
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface)
            }
        }
        return
    }

    val onglets = listOf(
        Onglet(R.drawable.ic_onglet_jour, stringResource(R.string.onglet_jour)),
        Onglet(R.drawable.ic_onglet_mois, stringResource(R.string.onglet_mois)),
        Onglet(R.drawable.ic_comprime, stringResource(R.string.onglet_medic)),
        Onglet(R.drawable.ic_onglet_suivi, stringResource(R.string.onglet_suivi)),
        Onglet(R.drawable.ic_onglet_reglages, stringResource(R.string.onglet_reglages)),
    )
    val titres = listOf(stringResource(R.string.onglet_aujourdhui), stringResource(R.string.titre_calendrier),
        stringResource(R.string.onglet_traitement), stringResource(R.string.onglet_suivi), stringResource(R.string.titre_reglages))

    Scaffold(
        topBar = {
            /* Avec plusieurs carnets, le nom de celui qui est ouvert reste sous les yeux : cocher la prise
               de la mauvaise personne est l'erreur à ne pas permettre. */
            /* Le portrait EST le profil (app.js) : il mène aux profils. */
            BarreHaut(titres[onglet], e.profil?.nom?.takeIf { e.profils.size > 1 }, debut = e.profil?.let { p -> {
                Portrait(p, 44.dp, Modifier.clickable(onClickLabel = stringResource(R.string.reg_profils)) { onglet = 4 })
            } }) {
                /* Qui suit plusieurs personnes voit d'un coup d'oeil ce qui reste à donner à chacune. */
                if (onglet == 0 && e.profils.count { !it.archive } > 1) {
                    BoutonCase(R.drawable.ic_personnes, stringResource(R.string.trn_titre),
                        { tourneeOuverte = true }, taille = Planche.boiteIcone + 12.dp)
                    androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                }
                if (e.profil != null && onglet <= 2) {
                    BoutonCase(R.drawable.ic_ajouter, stringResource(R.string.ajouter_medicament),
                        { edition = NOUVEAU }, taille = Planche.boiteIcone + 12.dp)
                }
            }
        },
        snackbarHost = {
            SnackbarHost(annonces) { donnees ->
                Snackbar(donnees, shape = MaterialTheme.shapes.small,
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface)
            }
        },
        bottomBar = { BarreOnglets(onglets, onglet) { onglet = it } },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        /* Sans carnet, les réglages restent ouverts : c'est par eux qu'on restaure une sauvegarde. */
        if (e.profil == null && onglet != 4) {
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
                voirTraitement = { onglet = 2 },
                voirReglages = { onglet = 4 },
                voirSuivi = { onglet = 3 },
            )
            1 -> EcranCalendrier(e, vm, padding, voirLeJour = { onglet = 0 })
            2 -> EcranTraitement(e, padding, ajouter = { edition = NOUVEAU }, modifier = { edition = it })
            3 -> EcranSuivi(e, vm, padding, ouvrirProfil = { profilEdite = e.profil?.id })
            else -> EcranReglages(e, vm, padding, ouvrirProfil = { profilEdite = it ?: NOUVEAU }, allerAuSuivi = { onglet = 3 })
        }
    }

    if (creationProfil) {
        var nom by remember { mutableStateOf("") }
        val relation = stringResource(R.string.relation_moi)
        AlertDialog(
            onDismissRequest = { creationProfil = false },
            title = echelle { Text(stringResource(R.string.creer_profil).capitales(), style = MaterialTheme.typography.titleMedium.espace()) },
            text = echelle {
                OutlinedTextField(
                    nom, { nom = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.pl_prenom)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            },
            confirmButton = echelle {
                BoutonPrincipal(stringResource(R.string.pl_continuer), {
                    vm.creerProfil(nom, relation); creationProfil = false
                }, enabled = nom.isNotBlank())
            },
            dismissButton = echelle { BoutonDiscret(stringResource(R.string.annuler), { creationProfil = false }) },
            shape = MaterialTheme.shapes.small,
        )
    }
}

