package com.rachk02.pilulier.ui.tournee

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.HH_MM
import com.rachk02.pilulier.domaine.Passage
import com.rachk02.pilulier.domaine.dateCourte
import com.rachk02.pilulier.domaine.tournee
import com.rachk02.pilulier.donnees.Profil
import com.rachk02.pilulier.donnees.Transmission
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.BarreHaut
import com.rachk02.pilulier.ui.BoutonCase
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Choix
import com.rachk02.pilulier.ui.Confirmation
import com.rachk02.pilulier.ui.EtatVide
import com.rachk02.pilulier.ui.Feuille
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.LigneReglage
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.aujourdhui.LigneDose
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/*
 * La tournée de l'aidant ou du soignant : chaque personne qui a quelque chose à prendre maintenant ou
 * dans les trois heures, en retard d'abord, avec sa dernière transmission importante. Chaque ligne
 * porte le nom de la personne : cocher la prise de la mauvaise personne est l'erreur à ne pas permettre.
 */
@Composable
fun EcranTournee(vm: PilulierViewModel, fermer: () -> Unit, ouvrirCarnet: (Long) -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    var passages by remember { mutableStateOf<List<Passage>?>(null) }
    var notes by remember { mutableStateOf<Map<Long, Transmission>>(emptyMap()) }
    var noterPour by remember { mutableStateOf<Profil?>(null) }
    /* Recalculée après chaque prise, et chaque minute : une prise à venir passe à l'heure, puis en retard. */
    LaunchedEffect(version) {
        while (true) {
            val c = vm.carnets()
            passages = tournee(c, LocalDateTime.now())
            notes = vm.transmissionsDepuis(System.currentTimeMillis() - 48 * 3_600_000L)
                .groupBy { it.profilId }.mapValues { (_, l) -> l.firstOrNull { it.important } ?: l.first() }
            delay(60_000)
        }
    }

    Scaffold(
        topBar = { BarreHaut(stringResource(R.string.trn_titre)) { BoutonCase(R.drawable.ic_fermer, stringResource(R.string.fermer), fermer) } },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val l = passages
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Planche.marge, end = Planche.marge,
                top = padding.calculateTopPadding() + Planche.marge, bottom = padding.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(Planche.espace),
        ) {
            item {
                Text(stringResource(R.string.trn_aide), style = MaterialTheme.typography.bodyMedium,
                    color = LocalCouleursStatut.current.repere)
            }
            if (l != null && l.isEmpty()) item {
                EtatVide(stringResource(R.string.trn_rien), stringResource(R.string.trn_rien_detail))
            }
            l?.forEach { p ->
                item(key = "p" + p.profil.id) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.rachk02.pilulier.ui.Portrait(p.profil, 52.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.profil.nom, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    if (p.retard > 0) pluralStringResource(R.plurals.prises_en_retard, p.retard, p.retard)
                                    else pluralStringResource(R.plurals.trn_a_donner, p.doses.size, p.doses.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (p.retard > 0) MaterialTheme.colorScheme.error else LocalCouleursStatut.current.repere,
                                )
                            }
                            BoutonSecondaire(stringResource(R.string.trn_carnet), { ouvrirCarnet(p.profil.id) })
                        }
                        notes[p.profil.id]?.let { n -> NoteCourte(n) }
                        Column(Modifier.fillMaxWidth().cadre()) {
                            p.doses.forEachIndexed { i, d ->
                                if (i > 0) Filet()
                                Column {
                                    MicroLibelle(d.heure.format(HH_MM) + if (d.date != LocalDateTime.now().toLocalDate()) " · " + dateCourte(d.date) else "",
                                        Modifier.padding(start = 14.dp, top = 10.dp))
                                    LigneDose(d, surCase = { vm.basculer(d); version++ }, surLigne = { ouvrirCarnet(p.profil.id) })
                                }
                            }
                        }
                        BoutonSecondaire(stringResource(R.string.trn_noter), { noterPour = p.profil }, Modifier.fillMaxWidth(),
                            icone = R.drawable.ic_texte)
                    }
                }
            }
        }
    }
    noterPour?.let { p ->
        FeuilleTransmissions(p, vm, fermer = { noterPour = null; version++ })
    }
}

/** La dernière transmission d'une personne, en tête de son passage. */
@Composable
private fun NoteCourte(n: Transmission) {
    val quand = Instant.ofEpochMilli(n.le).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val qui = listOfNotNull(n.auteur.takeIf { it.isNotBlank() }, dateCourte(quand.toLocalDate()) + " " + quand.toLocalTime().format(HH_MM))
        .joinToString(" · ")
    if (n.important) Bandeau(stringResource(R.string.trn_a_savoir), n.texte + "\n" + qui, grave = true, icone = R.drawable.ic_alerte)
    else Text("« ${n.texte} » · $qui", style = MaterialTheme.typography.bodyMedium, color = LocalCouleursStatut.current.repere)
}

/*
 * Les transmissions d'une personne : les dernières, et une nouvelle à écrire. Le nom de qui écrit est
 * gardé d'une fois sur l'autre sur ce téléphone, pour ne pas le retaper à chaque passage.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeuilleTransmissions(profil: Profil, vm: PilulierViewModel, fermer: () -> Unit) {
    val liste by vm.transmissions(profil.id).collectAsState(emptyList())
    val r by vm.reglages.collectAsState()
    var texte by remember { mutableStateOf("") }
    var auteur by remember(r?.signature) { mutableStateOf(r?.signature.orEmpty()) }
    var important by remember { mutableStateOf(false) }
    var aSupprimer by remember { mutableStateOf<Transmission?>(null) }
    Feuille(stringResource(R.string.trn_feuille, profil.nom), rememberModalBottomSheetState(skipPartiallyExpanded = true), fermer) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Planche.marge).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(texte, { texte = it }, Modifier.fillMaxWidth(), minLines = 3,
                label = { Text(stringResource(R.string.trn_texte)) }, placeholder = { Text(stringResource(R.string.trn_texte_aide)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            OutlinedTextField(auteur, { auteur = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.trn_auteur)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choix(!important, stringResource(R.string.trn_ordinaire)) { important = false }
                Choix(important, stringResource(R.string.trn_important)) { important = true }
            }
            BoutonPrincipal(stringResource(R.string.enregistrer), {
                vm.noterTransmission(Transmission(profilId = profil.id, texte = texte.trim(), auteur = auteur.trim(), important = important))
                if (auteur.trim() != r?.signature) vm.regler(com.rachk02.pilulier.donnees.Reglages.SIGNATURE, auteur.trim())
                texte = ""; important = false
            }, Modifier.fillMaxWidth(), enabled = texte.isNotBlank())
            if (liste.isNotEmpty()) {
                MicroLibelle(stringResource(R.string.trn_precedentes))
                Column(Modifier.fillMaxWidth().cadre()) {
                    liste.take(30).forEachIndexed { i, n ->
                        if (i > 0) Filet()
                        val quand = Instant.ofEpochMilli(n.le).atZone(ZoneId.systemDefault()).toLocalDateTime()
                        LigneReglage(n.texte,
                            listOfNotNull(n.auteur.takeIf { it.isNotBlank() }, dateCourte(quand.toLocalDate()) + " " + quand.toLocalTime().format(HH_MM))
                                .joinToString(" · "),
                            if (n.important) R.drawable.ic_alerte else R.drawable.ic_texte) {
                            BoutonCase(R.drawable.ic_supprimer, stringResource(R.string.supprimer), { aSupprimer = n })
                        }
                    }
                }
            }
            Spacer(Modifier.width(1.dp))
        }
    }
    aSupprimer?.let { n ->
        Confirmation(stringResource(R.string.trn_supprimer), n.texte, stringResource(R.string.supprimer), danger = true,
            confirmer = { vm.supprimerTransmission(n.id); aSupprimer = null }, annuler = { aSupprimer = null })
    }
}
