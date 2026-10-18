package com.rachk02.pilulier.ui.traitement

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.donnees.COULEURS_MEDICAMENT
import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.domaine.Forme
import com.rachk02.pilulier.domaine.HH_MM
import com.rachk02.pilulier.domaine.Horaire
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.TypePlan
import com.rachk02.pilulier.domaine.dateCourte
import com.rachk02.pilulier.domaine.formatDose
import com.rachk02.pilulier.domaine.lireQuantite
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/* Une ligne d'horaire en cours de saisie : la dose reste du texte tant qu'on tape. */
private class LigneHoraire(heure: LocalTime, dose: String) {
    var heure by mutableStateOf(heure)
    var dose by mutableStateOf(dose)
}

private fun nombre(d: Double?): String = d?.let(::formatDose) ?: ""

/**
 * Le formulaire d'un médicament (meds.js, openMedForm). [medId] nul = nouveau. Un seul plan par
 * médicament, comme dans l'ancien formulaire.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FormulaireMedicament(etat: EtatApp, medId: Long?, vm: PilulierViewModel, fermer: () -> Unit) {
    val existant = remember(medId) { etat.traitement.firstOrNull { it.med.id == medId } }
    val base = existant?.med ?: Medicament(profilId = etat.profil?.id ?: 0, nom = "", debut = LocalDate.now())
    val planBase = existant?.plans?.firstOrNull()

    var nom by remember { mutableStateOf(base.nom) }
    var dci by remember { mutableStateOf(base.dci) }
    var dosage by remember { mutableStateOf(base.dosage) }
    var forme by remember { mutableStateOf(base.forme) }
    var repas by remember { mutableStateOf(base.repas) }
    var consignes by remember { mutableStateOf(base.consignes) }
    var notes by remember { mutableStateOf(base.notes) }
    var couleur by remember { mutableStateOf(base.couleur) }
    var debut by remember { mutableStateOf(base.debut) }
    var fin by remember { mutableStateOf(base.fin) }
    var stock by remember { mutableStateOf(nombre(base.stock)) }
    var seuil by remember { mutableStateOf(nombre(base.seuilAlerte)) }
    var boite by remember { mutableStateOf(nombre(base.qteBoite)) }

    var type by remember { mutableStateOf(planBase?.type ?: TypePlan.QUOTIDIEN) }
    val jours = remember { mutableStateListOf<Int>().apply { addAll(planBase?.joursSemaine ?: setOf(1, 2, 3, 4, 5)) } }
    var intervalle by remember { mutableStateOf((planBase?.intervalleJours?.takeIf { it > 1 } ?: 2).toString()) }
    var cycleOn by remember { mutableStateOf((planBase?.cycleOn?.takeIf { it > 0 } ?: 21).toString()) }
    var cycleOff by remember { mutableStateOf((planBase?.cycleOff?.takeIf { it > 0 } ?: 7).toString()) }
    val horaires = remember {
        mutableStateListOf<LigneHoraire>().apply {
            val h = planBase?.horaires.orEmpty().ifEmpty { listOf(Horaire(LocalTime.of(8, 0), 1.0)) }
            addAll(h.map { LigneHoraire(it.heure, formatDose(it.dose)) })
        }
    }

    var nomManquant by remember { mutableStateOf(false) }
    var heureEnCours by remember { mutableStateOf<LigneHoraire?>(null) }
    var dateEnCours by remember { mutableStateOf<String?>(null) }
    var confirmerSuppression by remember { mutableStateOf(false) }

    fun enregistrer() {
        if (nom.isBlank()) { nomManquant = true; return }
        val med = base.copy(
            nom = nom.trim(), dci = dci.trim(), dosage = dosage.trim(), forme = forme, repas = repas,
            consignes = consignes.trim(), notes = notes.trim(), couleur = couleur, debut = debut, fin = fin,
            stock = lireQuantite(stock), seuilAlerte = lireQuantite(seuil), qteBoite = lireQuantite(boite),
        )
        val plan = Plan(
            medId = med.id, profilId = med.profilId, type = type,
            horaires = if (type == TypePlan.SI_BESOIN) emptyList()
            else horaires.map { Horaire(it.heure, lireQuantite(it.dose)?.takeIf { d -> d > 0 } ?: 1.0) }
                .distinctBy { it.heure }.sortedBy { it.heure },
            joursSemaine = jours.toSet(),
            intervalleJours = intervalle.toIntOrNull()?.coerceIn(1, 90) ?: 1,
            cycleOn = cycleOn.toIntOrNull()?.coerceAtLeast(1) ?: 1,
            cycleOff = cycleOff.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        )
        vm.enregistrer(med, listOf(plan))
        fermer()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existant == null) stringResource(R.string.nouveau_medicament) else base.nom) },
                navigationIcon = {
                    IconButton(onClick = fermer, Modifier.size(48.dp)) {
                        Icon(painterResource(R.drawable.ic_fermer), stringResource(R.string.fermer))
                    }
                },
                actions = {
                    TextButton(onClick = ::enregistrer, Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.enregistrer))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                nom, { nom = it; nomManquant = false }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.champ_nom)) }, singleLine = true,
                isError = nomManquant,
                supportingText = if (nomManquant) ({ Text(stringResource(R.string.champ_nom_requis)) }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(dosage, { dosage = it }, Modifier.weight(1f),
                    label = { Text(stringResource(R.string.champ_dosage)) },
                    placeholder = { Text(stringResource(R.string.champ_dosage_exemple)) }, singleLine = true)
                OutlinedTextField(dci, { dci = it }, Modifier.weight(1.4f),
                    label = { Text(stringResource(R.string.champ_dci)) }, singleLine = true)
            }

            MicroLibelle(stringResource(R.string.champ_forme))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Forme.entries.forEach { f ->
                    FilterChip(forme == f, { forme = f }, { Text(stringResource(f.libelle)) },
                        Modifier.heightIn(min = 48.dp))
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            MicroLibelle(stringResource(R.string.champ_plan))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TypePlan.entries.forEach { t ->
                    FilterChip(type == t, { type = t }, { Text(stringResource(t.libelle)) },
                        Modifier.heightIn(min = 48.dp))
                }
            }
            when (type) {
                TypePlan.CERTAINS_JOURS -> {
                    MicroLibelle(stringResource(R.string.champ_jours))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        /* Lundi d'abord ; 0 = dimanche, comme l'ancien. */
                        listOf(1, 2, 3, 4, 5, 6, 0).forEach { j ->
                            FilterChip(j in jours, { if (j in jours) jours.remove(j) else jours.add(j) },
                                { Text(stringResource(JOURS_COURTS[j])) }, Modifier.heightIn(min = 48.dp))
                        }
                    }
                }
                TypePlan.INTERVALLE -> OutlinedTextField(
                    intervalle, { intervalle = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.champ_intervalle)) },
                    supportingText = { Text(stringResource(R.string.champ_intervalle_aide)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                )
                TypePlan.CYCLE -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(cycleOn, { cycleOn = it.filter(Char::isDigit) }, Modifier.weight(1f),
                        label = { Text(stringResource(R.string.champ_cycle_on)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(cycleOff, { cycleOff = it.filter(Char::isDigit) }, Modifier.weight(1f),
                        label = { Text(stringResource(R.string.champ_cycle_off)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                else -> Unit
            }

            if (type != TypePlan.SI_BESOIN) {
                MicroLibelle(stringResource(R.string.champ_horaires))
                val unite = stringResource(forme.unite)
                horaires.forEach { l ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { heureEnCours = l }, Modifier.heightIn(min = 56.dp)) {
                            Text(l.heure.format(HH_MM), style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            l.dose, { l.dose = it }, Modifier.weight(1f),
                            label = { Text(stringResource(R.string.champ_dose)) },
                            suffix = { Text(unite) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        IconButton(onClick = {
                            horaires.remove(l)
                            if (horaires.isEmpty()) horaires.add(LigneHoraire(LocalTime.of(8, 0), "1"))
                        }, Modifier.size(48.dp)) {
                            Icon(painterResource(R.drawable.ic_supprimer), stringResource(R.string.retirer))
                        }
                    }
                }
                TextButton(onClick = {
                    val derniere = horaires.lastOrNull()
                    val h = derniere?.let { minOf(23, it.heure.hour + 6) } ?: 8
                    horaires.add(LigneHoraire(LocalTime.of(h, 0), derniere?.dose ?: "1"))
                }, Modifier.heightIn(min = 48.dp)) {
                    Icon(painterResource(R.drawable.ic_ajouter), null)
                    Text(stringResource(R.string.ajouter_heure), Modifier.padding(start = 8.dp))
                }
                Text(stringResource(R.string.avertissement_horaires), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            MicroLibelle(stringResource(R.string.champ_repas))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Repas.entries.forEach { r ->
                    FilterChip(repas == r, { repas = r }, { Text(stringResource(r.libelle)) },
                        Modifier.heightIn(min = 48.dp))
                }
            }
            OutlinedTextField(consignes, { consignes = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.champ_consignes)) },
                placeholder = { Text(stringResource(R.string.champ_consignes_exemple)) })

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChampDate(stringResource(R.string.champ_debut), debut, Modifier.weight(1f)) { dateEnCours = "debut" }
                ChampDate(stringResource(R.string.champ_fin), fin, Modifier.weight(1f)) { dateEnCours = "fin" }
            }
            if (fin != null) TextButton(onClick = { fin = null }) { Text(stringResource(R.string.sans_fin)) }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            /* L'un sous l'autre : côte à côte, en grand texte, les libellés sont coupés. */
            ChampNombre(stringResource(R.string.champ_stock), stock, Modifier.fillMaxWidth()) { stock = it }
            ChampNombre(stringResource(R.string.champ_seuil), seuil, Modifier.fillMaxWidth()) { seuil = it }
            ChampNombre(stringResource(R.string.champ_boite), boite, Modifier.fillMaxWidth()) { boite = it }
            Text(stringResource(R.string.champ_stock_aide), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)

            MicroLibelle(stringResource(R.string.champ_couleur))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                COULEURS_MEDICAMENT.forEachIndexed { i, c ->
                    val choisie = couleur == c
                    val description = stringResource(R.string.couleur_n, i + 1)
                    Box(
                        Modifier.size(48.dp)
                            .border(if (choisie) 3.dp else 1.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            .padding(if (choisie) 6.dp else 3.dp)
                            .background(Color(c), CircleShape)
                            .clickable { couleur = c }
                            .semantics { contentDescription = description },
                    )
                }
            }

            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.champ_notes)) },
                placeholder = { Text(stringResource(R.string.champ_notes_exemple)) }, minLines = 2)

            Button(onClick = ::enregistrer, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.enregistrer))
            }
            if (existant != null) {
                OutlinedButton(
                    onClick = { confirmerSuppression = true }, Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.supprimer), color = MaterialTheme.colorScheme.error) }
            }
        }
    }

    heureEnCours?.let { l ->
        val horloge = rememberTimePickerState(l.heure.hour, l.heure.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { heureEnCours = null },
            text = { TimePicker(horloge) },
            confirmButton = {
                TextButton(onClick = { l.heure = LocalTime.of(horloge.hour, horloge.minute); heureEnCours = null }) {
                    Text(stringResource(R.string.choisir))
                }
            },
            dismissButton = { TextButton(onClick = { heureEnCours = null }) { Text(stringResource(R.string.annuler)) } },
        )
    }

    dateEnCours?.let { quel ->
        val initiale = if (quel == "debut") debut else fin
        val calendrier = rememberDatePickerState(
            initialSelectedDateMillis = (initiale ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { dateEnCours = null },
            confirmButton = {
                TextButton(onClick = {
                    /* Le sélecteur rend minuit UTC : on le relit en UTC pour ne pas glisser d'un jour. */
                    val choisie = calendrier.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    if (quel == "debut") debut = choisie else fin = choisie
                    dateEnCours = null
                }) { Text(stringResource(R.string.choisir)) }
            },
            dismissButton = { TextButton(onClick = { dateEnCours = null }) { Text(stringResource(R.string.annuler)) } },
        ) { DatePicker(calendrier) }
    }

    if (confirmerSuppression && existant != null) {
        AlertDialog(
            onDismissRequest = { confirmerSuppression = false },
            title = { Text(stringResource(R.string.supprimer_titre, existant.med.nom)) },
            text = { Text(stringResource(R.string.supprimer_detail)) },
            confirmButton = {
                TextButton(onClick = { vm.supprimer(existant.med.id); confirmerSuppression = false; fermer() }) {
                    Text(stringResource(R.string.supprimer), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmerSuppression = false }) { Text(stringResource(R.string.annuler)) } },
        )
    }
}

private val JOURS_COURTS = listOf(
    R.string.jour_court_0, R.string.jour_court_1, R.string.jour_court_2, R.string.jour_court_3,
    R.string.jour_court_4, R.string.jour_court_5, R.string.jour_court_6,
)

@Composable
private fun ChampDate(libelle: String, valeur: LocalDate?, modifier: Modifier, ouvrir: () -> Unit) {
    OutlinedButton(onClick = ouvrir, modifier.heightIn(min = 56.dp), shape = MaterialTheme.shapes.small) {
        Column(horizontalAlignment = Alignment.Start, modifier = Modifier.fillMaxWidth()) {
            MicroLibelle(libelle)
            Text(valeur?.let { dateCourte(it) } ?: "-", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ChampNombre(libelle: String, valeur: String, modifier: Modifier, changer: (String) -> Unit) {
    OutlinedTextField(
        valeur, changer, modifier, label = { Text(libelle) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}
