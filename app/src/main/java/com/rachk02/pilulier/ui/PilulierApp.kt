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
import androidx.compose.runtime.collectAsState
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

/** L'onglet des proches suivis à distance ; présent seulement quand ce téléphone suit quelqu'un. */
const val ONGLET_PROCHES = 5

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

    /* L'onglet « Proches » n'apparaît que si ce téléphone suit quelqu'un. Les numéros d'onglet restent fixes
       (4 pour les réglages, 5 pour les proches) : seule leur place dans la barre change. */
    val contexteApp = androidx.compose.ui.platform.LocalContext.current
    val versionLiens by com.rachk02.pilulier.reseau.SuiviDistance.changements.collectAsState()
    val suitQuelquun = remember(versionLiens) {
        com.rachk02.pilulier.reseau.SuiviDistance.liens(contexteApp).any { it.role == com.rachk02.pilulier.reseau.SuiviDistance.Role.SUIT }
    }
    if (!suitQuelquun && onglet == ONGLET_PROCHES) onglet = 0
    /* Le téléphone d'un proche n'a souvent aucun carnet à lui : il s'ouvre alors sur ceux qu'il suit. */
    LaunchedEffect(suitQuelquun, e.profil == null) { if (suitQuelquun && e.profil == null && onglet == 0) onglet = ONGLET_PROCHES }
    val tous = mapOf(
        0 to Onglet(R.drawable.ic_onglet_jour, stringResource(R.string.onglet_jour)),
        1 to Onglet(R.drawable.ic_onglet_mois, stringResource(R.string.onglet_mois)),
        2 to Onglet(R.drawable.ic_comprime, stringResource(R.string.onglet_medic)),
        3 to Onglet(R.drawable.ic_onglet_suivi, stringResource(R.string.onglet_suivi)),
        ONGLET_PROCHES to Onglet(R.drawable.ic_personnes, stringResource(R.string.onglet_proches)),
        4 to Onglet(R.drawable.ic_onglet_reglages, stringResource(R.string.onglet_reglages)),
    )
    val ordre = listOf(0, 1, 2, 3) + (if (suitQuelquun) listOf(ONGLET_PROCHES) else emptyList()) + 4
    val onglets = ordre.map { tous.getValue(it) }
    val titres = mapOf(0 to stringResource(R.string.onglet_aujourdhui), 1 to stringResource(R.string.titre_calendrier),
        2 to stringResource(R.string.onglet_traitement), 3 to stringResource(R.string.onglet_suivi), 4 to stringResource(R.string.titre_reglages),
        ONGLET_PROCHES to stringResource(R.string.titre_proches))

    Scaffold(
        topBar = {
            /* Avec plusieurs carnets, le nom de celui qui est ouvert reste sous les yeux : cocher la prise
               de la mauvaise personne est l'erreur à ne pas permettre. */
            /* Le portrait EST le profil (app.js) : il mène aux profils. */
            BarreHaut(titres.getValue(onglet), e.profil?.nom?.takeIf { e.profils.size > 1 }, debut = e.profil?.let { p -> {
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
        bottomBar = { BarreOnglets(onglets, ordre.indexOf(onglet)) { onglet = ordre[it] } },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        /* Sans carnet, les réglages restent ouverts : c'est par eux qu'on restaure une sauvegarde. */
        if (e.profil == null && onglet != 4 && onglet != ONGLET_PROCHES) {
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
            ONGLET_PROCHES -> com.rachk02.pilulier.ui.distance.EcranProches(vm, padding)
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

