package com.rachk02.pilulier.ui.aujourdhui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.Dose
import com.rachk02.pilulier.domaine.HH_MM
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.Statut
import com.rachk02.pilulier.domaine.formatDose
import com.rachk02.pilulier.ui.PilulierViewModel
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MenuDose(dose: Dose, vm: PilulierViewModel, fermer: () -> Unit, modifier: () -> Unit) {
    var choixHeure by remember { mutableStateOf(false) }
    val feuille = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = fermer, sheetState = feuille) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(dose.med.nom, style = MaterialTheme.typography.headlineSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val forme = stringResource(dose.med.forme.libelle)
                AssistChip(onClick = {}, label = { Text("${dose.med.dosage} $forme".trim()) })
                AssistChip(onClick = {}, label = {
                    Text(stringResource(R.string.dose_a_heure, formatDose(dose.quantite),
                        stringResource(dose.med.forme.unite), dose.heure.format(HH_MM)))
                })
                if (dose.med.repas != Repas.PEU_IMPORTE) {
                    AssistChip(onClick = {}, label = { Text(stringResource(dose.med.repas.libelle)) })
                }
            }
            if (dose.med.consignes.isNotBlank()) Text(dose.med.consignes, style = MaterialTheme.typography.bodyLarge)
            if (dose.med.notes.isNotBlank()) Text(
                dose.med.notes, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val grand = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            if (dose.statut == Statut.PRIS) {
                OutlinedButton(onClick = { vm.annuler(dose); fermer() }, grand) {
                    Text(stringResource(R.string.annuler_prise))
                }
            } else {
                Button(onClick = { vm.marquerPris(dose); fermer() }, grand) {
                    Text(stringResource(R.string.marquer_pris))
                }
                OutlinedButton(onClick = { choixHeure = true }, grand) {
                    Text(stringResource(R.string.pris_autre_heure))
                }
                if (dose.statut != Statut.SAUTE) {
                    OutlinedButton(onClick = { vm.sauter(dose); fermer() }, grand) {
                        Text(stringResource(R.string.sauter_prise))
                    }
                }
            }
            OutlinedButton(onClick = modifier, grand) { Text(stringResource(R.string.modifier_medicament)) }
        }
    }

    if (choixHeure) {
        val maintenant = LocalTime.now()
        val horloge = rememberTimePickerState(maintenant.hour, maintenant.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { choixHeure = false },
            title = { Text(stringResource(R.string.heure_reelle)) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.prevu_a, dose.med.nom, dose.heure.format(HH_MM)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    TimePicker(horloge)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.marquerPris(dose, LocalTime.of(horloge.hour, horloge.minute))
                    choixHeure = false; fermer()
                }) { Text(stringResource(R.string.enregistrer)) }
            },
            dismissButton = { TextButton(onClick = { choixHeure = false }) { Text(stringResource(R.string.annuler)) } },
        )
    }
}
