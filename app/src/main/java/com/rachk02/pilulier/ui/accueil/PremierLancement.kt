package com.rachk02.pilulier.ui.accueil

import com.rachk02.pilulier.domaine.de
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import com.rachk02.pilulier.ui.BoutonDiscret
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.CaseACocher
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.capitales
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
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
            .imePadding().padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Progression(pas.ordinal, Pas.entries.size - 1)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (pas) {
                Pas.ACCUEIL -> {
                    Icon(painterResource(R.drawable.ic_marque), null, Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.onSurface)
                    Text(stringResource(R.string.app_name).capitales(),
                        style = MaterialTheme.typography.displayMedium.copy(letterSpacing = Planche.interlettrage * 2))
                    Lead(stringResource(R.string.pl_lead))
                    Column {
                        Filet()
                        Point(R.drawable.ic_onglet_jour, stringResource(R.string.pl_point_sonne), stringResource(R.string.pl_point_sonne_detail))
                        Point(R.drawable.ic_bouclier, stringResource(R.string.pl_point_local), stringResource(R.string.pl_point_local_detail))
                        Point(R.drawable.ic_personnes, stringResource(R.string.pl_point_plusieurs), stringResource(R.string.pl_point_plusieurs_detail))
                    }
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
                    Option(stringResource(R.string.pl_saisir), stringResource(R.string.pl_saisir_detail),
                        icone = R.drawable.ic_ajouter) { saisirEnSortant = true; pas = Pas.FIN }
                    Option(stringResource(R.string.pl_exemples), stringResource(R.string.pl_exemples_detail),
                        icone = R.drawable.ic_loupe) { saisirEnSortant = false; pas = Pas.EXEMPLES }
                }
                Pas.EXEMPLES -> {
                    Titre(stringResource(R.string.pl_quels_exemples))
                    Lead(stringResource(R.string.pl_quels_exemples_lead, de(nom)))
                    EXEMPLE_MEDICAMENTS.forEach { e ->
                        val coche = e.med.nom in choix
                        val bascule = { if (coche) choix.remove(e.med.nom) else choix.add(e.med.nom); Unit }
                        Option(
                            "${e.med.nom} ${e.med.dosage}",
                            e.horaires.joinToString(" · ") { it.texte } + " : " +
                                e.med.notes.removePrefix("Exemple : "),
                            choisie = coche, coche = coche, icone = e.med.forme.icone, surClic = bascule,
                        )
                    }
                }
                Pas.FIN -> {
                    Titre(stringResource(R.string.pl_fin_titre))
                    Lead(stringResource(R.string.pl_fin_rappels))
                    Column(Modifier.fillMaxWidth().cadre()) {
                        com.rachk02.pilulier.ui.reglages.LignesRappels(com.rachk02.pilulier.ui.reglages.etatRappels())
                    }
                    Text(stringResource(R.string.pl_avertissement), style = MaterialTheme.typography.bodyMedium,
                        color = LocalCouleursStatut.current.repere)
                }
            }
        }

        Filet()
        Row(
            Modifier.padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            val retour = stringResource(R.string.pl_retour)
            when (pas) {
                Pas.ACCUEIL -> {
                    BoutonDiscret(stringResource(R.string.pl_passer), ::sortir)
                    BoutonPrincipal(stringResource(R.string.pl_commencer), { pas = Pas.POUR_QUI }, Modifier.weight(1f))
                }
                Pas.POUR_QUI -> BoutonSecondaire(retour, { pas = Pas.ACCUEIL })
                Pas.PROFIL -> {
                    BoutonSecondaire(retour, { pas = Pas.POUR_QUI })
                    BoutonPrincipal(stringResource(R.string.pl_continuer), { creerProfil { pas = Pas.PAR_OU } },
                        Modifier.weight(1f), enabled = nom.isNotBlank())
                }
                Pas.PAR_OU -> BoutonSecondaire(retour, { pas = Pas.PROFIL })
                Pas.EXEMPLES -> {
                    BoutonSecondaire(retour, { pas = Pas.PAR_OU })
                    BoutonPrincipal(
                        stringResource(R.string.pl_ajouter_carnet),
                        { portee.launch { vm.chargerExemple(profilId, choix.toSet()); pas = Pas.FIN } },
                        Modifier.weight(1f), enabled = choix.isNotEmpty(),
                    )
                }
                Pas.FIN -> BoutonPrincipal(stringResource(R.string.pl_cest_parti), ::sortir, Modifier.fillMaxWidth())
            }
        }
    }
}

/* Des tirets droits, pas une barre : on voit combien il reste. */
@Composable
private fun Progression(index: Int, dernier: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 0..dernier) {
            Box(
                Modifier.weight(1f).height(4.dp).background(
                    if (i <= index) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                ),
            )
        }
    }
}

@Composable
private fun Titre(t: String) = Text(t, style = MaterialTheme.typography.headlineMedium)

@Composable
private fun Lead(t: String) = Text(t, style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant)

/* Une promesse de l'accueil : une icône, un titre, une phrase, un filet dessous. */
@Composable
private fun Point(icone: Int, titre: String, detail: String) {
    Row(Modifier.padding(vertical = 16.dp)) {
        Icon(painterResource(icone), null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurface)
        Column(Modifier.padding(start = 16.dp)) {
            Text(titre, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = LocalCouleursStatut.current.repere,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
    Filet()
}

@Composable
private fun Option(
    titre: String, detail: String, choisie: Boolean = false, coche: Boolean? = null, icone: Int? = null,
    surClic: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .cadre(if (choisie) c.onSurface else c.outline, if (choisie) Planche.filetAppuye else Planche.filet)
            .clickable(onClick = surClic)
            .padding(18.dp).heightIn(min = Planche.cible),
        verticalAlignment = Alignment.Top,
    ) {
        if (icone != null) {
            Icon(painterResource(icone), null, Modifier.size(28.dp), tint = c.onSurface)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(titre, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = LocalCouleursStatut.current.repere,
                modifier = Modifier.padding(top = 4.dp))
        }
        if (coche != null) {
            Spacer(Modifier.width(12.dp))
            CaseACocher(coche, titre, surClic)
        }
    }
}
