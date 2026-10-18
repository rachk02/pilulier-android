package com.rachk02.pilulier.ui.suivi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.DRAPEAUX_ROUGES
import com.rachk02.pilulier.domaine.Dossier
import com.rachk02.pilulier.domaine.EtatStock
import com.rachk02.pilulier.domaine.Marques
import com.rachk02.pilulier.domaine.SYMPTOMES
import com.rachk02.pilulier.domaine.Statut
import com.rachk02.pilulier.domaine.SymptomeConnu
import com.rachk02.pilulier.domaine.TypeMesure
import com.rachk02.pilulier.domaine.dateCourte
import com.rachk02.pilulier.domaine.libelleSymptome
import com.rachk02.pilulier.domaine.listePharmacie
import com.rachk02.pilulier.domaine.listePourLaPharmacie
import com.rachk02.pilulier.domaine.montant
import com.rachk02.pilulier.domaine.suspects
import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Mesure
import com.rachk02.pilulier.donnees.Profil
import com.rachk02.pilulier.donnees.Symptome
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.BoutonCase
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Choix
import com.rachk02.pilulier.ui.Confirmation
import com.rachk02.pilulier.ui.Feuille
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.LigneReglage
import com.rachk02.pilulier.ui.Message
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import java.time.Instant
import java.time.ZoneId

/* Les feuilles de l'onglet Suivi (suivi.js : measureSheet, logSymptom, pharmacySheet, sendBulletin). */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeuilleDefilante(titre: String, fermer: () -> Unit, contenu: @Composable () -> Unit) {
    Feuille(titre, rememberModalBottomSheetState(skipPartiallyExpanded = true), fermer) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Planche.marge).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { contenu() }
    }
}

/* ------------------------------------------------------------- RELEVÉ */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeuilleReleve(profilId: Long, vm: PilulierViewModel, fermer: () -> Unit) {
    var type by remember { mutableStateOf(TypeMesure.TENSION) }
    val valeurs = remember { mutableStateListOf("", "", "") }
    var note by remember { mutableStateOf("") }
    var manque by remember { mutableStateOf(false) }
    FeuilleDefilante(stringResource(R.string.suivi_nouveau_releve), fermer) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TypeMesure.entries.forEach { t -> Choix(type == t, stringResource(t.libelle)) { type = t } }
        }
        val champs = if (type == TypeMesure.TENSION)
            listOf(R.string.suivi_systolique_champ, R.string.suivi_diastolique, R.string.suivi_pouls) else listOf(R.string.suivi_valeur)
        champs.forEachIndexed { i, c ->
            OutlinedTextField(valeurs[i], { valeurs[i] = it; manque = false }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(c)) }, singleLine = true, isError = manque && i == 0,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
        Text(stringResource(R.string.suivi_unite, type.unite), style = MaterialTheme.typography.bodySmall,
            color = LocalCouleursStatut.current.repere)
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.suivi_note)) },
            placeholder = { Text(stringResource(R.string.suivi_note_aide)) })
        if (manque) Text(stringResource(R.string.suivi_premiere_valeur), color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium)
        BoutonPrincipal(stringResource(R.string.enregistrer), {
            val v = valeurs.map { it.trim().replace(',', '.').toDoubleOrNull() }
            val v1 = v[0]
            if (v1 == null) { manque = true; return@BoutonPrincipal }
            vm.noterMesure(Mesure(profilId = profilId, type = type, v1 = v1,
                v2 = if (type == TypeMesure.TENSION) v[1] else null, v3 = if (type == TypeMesure.TENSION) v[2] else null,
                note = note.trim()))
            fermer()
        }, Modifier.fillMaxWidth())
    }
}

/* ------------------------------------------------------------- RESSENTI */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeuilleRessenti(s: SymptomeConnu, profil: Profil, meds: List<Medicament>, vm: PilulierViewModel, fermer: () -> Unit) {
    val contexte = LocalContext.current
    var intensite by remember { mutableIntStateOf(2) }
    var note by remember { mutableStateOf("") }
    val qui = suspects(s.cle, meds)
    FeuilleDefilante(s.libelle, fermer) {
        if (s.cle in DRAPEAUX_ROUGES) {
            Bandeau(stringResource(R.string.suivi_signe_urgent), stringResource(R.string.suivi_signe_urgent_detail), grave = true)
            if (profil.medecinTelephone.isNotBlank()) {
                BoutonSecondaire(stringResource(R.string.suivi_appeler, profil.medecinNom.ifBlank { stringResource(R.string.suivi_le_medecin) }), {
                    if (!Envois.appeler(contexte, profil.medecinTelephone)) vm.annoncer(Message(R.string.suivi_rien_ouvert))
                }, Modifier.fillMaxWidth(), icone = R.drawable.ic_telephone, danger = true)
            }
        }
        if (qui.isNotEmpty()) {
            Bandeau(stringResource(R.string.suivi_traitement_cause),
                qui.joinToString("\n") { "· ${it.med.nom} : ${it.famille.libelle}" } + "\n" + stringResource(R.string.suivi_signaler),
                icone = R.drawable.ic_info)
        }
        MicroLibelle(stringResource(R.string.suivi_intensite))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1 to R.string.suivi_leger, 2 to R.string.suivi_genant, 3 to R.string.suivi_fort).forEach { (v, l) ->
                Choix(intensite == v, stringResource(l)) { intensite = v }
            }
        }
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.suivi_note)) })
        BoutonPrincipal(stringResource(R.string.enregistrer), {
            vm.noterSymptome(Symptome(profilId = profil.id, cle = s.cle, intensite = intensite, note = note.trim()))
            fermer()
        }, Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeuilleTousRessentis(choisir: (SymptomeConnu) -> Unit, fermer: () -> Unit) {
    FeuilleDefilante(stringResource(R.string.suivi_quel_ressenti), fermer) {
        Column(Modifier.fillMaxWidth().cadre()) {
            SYMPTOMES.forEachIndexed { i, s ->
                if (i > 0) Filet()
                LigneReglage(s.libelle, icone = if (s.cle in DRAPEAUX_ROUGES) R.drawable.ic_alerte else R.drawable.ic_info,
                    surClic = { choisir(s) })
            }
        }
    }
}

@Composable
fun FeuilleHistorique(symptomes: List<Symptome>, vm: PilulierViewModel, fermer: () -> Unit) {
    var aSupprimer by remember { mutableStateOf<Symptome?>(null) }
    val intensites = listOf("", stringResource(R.string.suivi_leger), stringResource(R.string.suivi_genant), stringResource(R.string.suivi_fort))
    FeuilleDefilante(stringResource(R.string.suivi_historique_titre), fermer) {
        if (symptomes.isEmpty()) {
            Text(stringResource(R.string.suivi_rien_note), style = MaterialTheme.typography.bodyMedium,
                color = LocalCouleursStatut.current.repere)
        } else Column(Modifier.fillMaxWidth().cadre()) {
            symptomes.take(60).forEachIndexed { i, s ->
                if (i > 0) Filet()
                val jour = Instant.ofEpochMilli(s.le).atZone(ZoneId.systemDefault()).toLocalDate()
                LigneReglage(libelleSymptome(s.cle),
                    "${dateCourte(jour)} · ${intensites.getOrElse(s.intensite) { "" }.lowercase()}" + if (s.note.isNotBlank()) " · ${s.note}" else "",
                    if (s.cle in DRAPEAUX_ROUGES) R.drawable.ic_alerte else R.drawable.ic_info) {
                    BoutonCase(R.drawable.ic_supprimer, stringResource(R.string.supprimer), { aSupprimer = s })
                }
            }
        }
    }
    aSupprimer?.let { s ->
        Confirmation(stringResource(R.string.suivi_supprimer_note), libelleSymptome(s.cle), stringResource(R.string.supprimer),
            danger = true, confirmer = { vm.supprimerSymptome(s.id); aSupprimer = null }, annuler = { aSupprimer = null })
    }
}

/* ------------------------------------------------------------- PHARMACIE */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeuillePharmacie(d: Dossier, stocks: List<EtatStock>, devise: String, vm: PilulierViewModel, fermer: () -> Unit) {
    val contexte = LocalContext.current
    var jours by remember { mutableIntStateOf(30) }
    val liste = listePharmacie(stocks, jours)
    val titre = stringResource(R.string.suivi_pharmacie)
    FeuilleDefilante(titre, fermer) {
        MicroLibelle(stringResource(R.string.suivi_couvrir))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 60, 90).forEach { n -> Choix(jours == n, stringResource(R.string.suivi_n_jours, n)) { jours = n } }
        }
        if (liste.articles.isEmpty()) {
            Text(stringResource(R.string.suivi_rien_racheter), style = MaterialTheme.typography.bodyMedium,
                color = LocalCouleursStatut.current.repere)
        } else {
            Column(Modifier.fillMaxWidth().cadre()) {
                liste.articles.forEachIndexed { i, a ->
                    if (i > 0) Filet()
                    LigneReglage("${a.med.nom} ${a.med.dosage}".trim(),
                        pluralStringResource(R.plurals.suivi_boites, a.boites, a.boites, a.besoin, stringResource(a.med.forme.unite)),
                        a.med.forme.icone) {
                        Text(a.cout?.let { montant(it, devise) } ?: "-", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (liste.total > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                MicroLibelle(stringResource(R.string.suivi_total), Modifier.weight(1f))
                Text(montant(liste.total, devise), style = MaterialTheme.typography.titleLarge)
            }
        }
        if (d.profil.pharmacieTelephone.isNotBlank()) {
            BoutonSecondaire(stringResource(R.string.suivi_appeler, d.profil.pharmacieNom.ifBlank { stringResource(R.string.suivi_la_pharmacie) }), {
                if (!Envois.appeler(contexte, d.profil.pharmacieTelephone)) vm.annoncer(Message(R.string.suivi_rien_ouvert))
            }, Modifier.fillMaxWidth(), icone = R.drawable.ic_telephone)
        }
        BoutonPrincipal(stringResource(R.string.suivi_envoyer), {
            if (!Envois.partager(contexte, listePourLaPharmacie(d, liste, devise), titre)) vm.annoncer(Message(R.string.suivi_rien_ouvert))
        }, Modifier.fillMaxWidth(), icone = R.drawable.ic_partager)
    }
}

/* ------------------------------------------------------------- BULLETIN */
/*
 * L'aperçu relit le texte déjà fabriqué : chaque ligne de prise y reçoit sa case dessinée, retrouvée par
 * son premier caractère. L'aperçu ne peut donc pas dire autre chose que ce qui partira.
 */
@Composable
fun FeuilleBulletin(texte: String, telephone: String, vm: PilulierViewModel, fermer: () -> Unit) {
    val contexte = LocalContext.current
    val legende = listOf(Marques.PRIS, Marques.OUBLIE, Marques.SAUTE, Marques.A_VENIR)
    FeuilleDefilante(stringResource(R.string.suivi_bulletin), fermer) {
        Column(Modifier.fillMaxWidth().cadre().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (ligne in texte.lines()) {
                val statut = Marques.statutDeLigne(ligne)
                when {
                    legende.count { it in ligne } >= 3 -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(Statut.PRIS to R.string.marque_pris, Statut.EN_RETARD to R.string.marque_oublie,
                            Statut.SAUTE to R.string.marque_saute, Statut.A_VENIR to R.string.marque_a_venir).forEach { (st, mot) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MarqueDessinee(st, 14.dp); Spacer(Modifier.width(4.dp))
                                Text(stringResource(mot), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    statut != null -> Row(verticalAlignment = Alignment.Top) {
                        MarqueDessinee(statut); Spacer(Modifier.width(8.dp))
                        Text(ligne.trimStart().drop(1).trimStart(), style = MaterialTheme.typography.bodyMedium)
                    }
                    else -> Text(ligne.ifEmpty { " " }, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BoutonSecondaire(stringResource(R.string.suivi_partager), {
                if (!Envois.partager(contexte, texte, "Pilulier")) vm.annoncer(Message(R.string.suivi_rien_ouvert))
            }, Modifier.weight(1f), icone = R.drawable.ic_partager)
            BoutonPrincipal(stringResource(R.string.suivi_whatsapp), {
                if (!Envois.whatsapp(contexte, texte, telephone)) vm.annoncer(Message(R.string.suivi_rien_ouvert))
            }, Modifier.weight(1f), icone = R.drawable.ic_telephone)
        }
    }
}
