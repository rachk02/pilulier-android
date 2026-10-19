package com.rachk02.pilulier.ui.aujourdhui

import com.rachk02.pilulier.ui.theme.Echelle
import com.rachk02.pilulier.ui.theme.echelle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.rachk02.pilulier.ui.BoutonDiscret
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Etiquette
import com.rachk02.pilulier.ui.Feuille
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import java.time.LocalTime

/* Le menu d'une prise (today.js, doseMenu). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MenuDose(dose: Dose, vm: PilulierViewModel, fermer: () -> Unit, modifier: () -> Unit) {
    var choixHeure by remember { mutableStateOf(false) }
    val feuille = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    Feuille(dose.med.nom, feuille, fermer) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = Planche.marge).padding(top = Planche.marge, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(Planche.espace),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val forme = stringResource(dose.med.forme.libelle)
                Etiquette("${dose.med.dosage} $forme".trim(), dose.med.forme.icone)
                Etiquette(
                    stringResource(R.string.dose_a_heure, formatDose(dose.quantite),
                        stringResource(dose.med.forme.unite), dose.heure.format(HH_MM)),
                    R.drawable.ic_heure,
                )
                if (dose.med.repas != Repas.PEU_IMPORTE) {
                    Etiquette(stringResource(dose.med.repas.libelle), couleur = MaterialTheme.colorScheme.secondary)
                }
            }
            if (dose.med.consignes.isNotBlank()) Text(dose.med.consignes, style = MaterialTheme.typography.bodyLarge)
            if (dose.med.notes.isNotBlank()) Text(
                dose.med.notes, style = MaterialTheme.typography.bodyMedium, color = LocalCouleursStatut.current.repere,
            )

            val large = Modifier.fillMaxWidth()
            /* Écouter la consigne : l'aide de qui lit mal un écran à bout de bras. */
            val (voix, etatVoix) = com.rachk02.pilulier.ui.reglages.voixDeLEcran()
            val reglages by vm.reglages.collectAsState()
            if (reglages?.voix != false && etatVoix == com.rachk02.pilulier.rappels.Voix.Etat.PRETE) {
                BoutonSecondaire(stringResource(R.string.voix_ecouter),
                    { voix.dire(com.rachk02.pilulier.domaine.phraseDose(dose), reglages?.debitVoix ?: 0.9f) }, large,
                    icone = R.drawable.ic_haut_parleur)
            }
            if (dose.statut == Statut.PRIS) {
                BoutonSecondaire(stringResource(R.string.annuler_prise), { vm.annuler(dose); fermer() }, large,
                    icone = R.drawable.ic_fermer)
            } else {
                BoutonPrincipal(stringResource(R.string.marquer_pris), { vm.marquerPris(dose); fermer() }, large,
                    icone = R.drawable.ic_valider)
                BoutonSecondaire(stringResource(R.string.pris_autre_heure), { choixHeure = true }, large,
                    icone = R.drawable.ic_heure)
                if (dose.statut != Statut.SAUTE) {
                    BoutonSecondaire(stringResource(R.string.sauter_prise), { vm.sauter(dose); fermer() }, large)
                }
            }
            BoutonSecondaire(stringResource(R.string.modifier_medicament), modifier, large)
        }
    }

    if (choixHeure) {
        val maintenant = LocalTime.now()
        val horloge = rememberTimePickerState(maintenant.hour, maintenant.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { choixHeure = false },
            shape = MaterialTheme.shapes.small,
            title = echelle { Text(stringResource(R.string.heure_reelle)) },
            text = echelle {
                Column {
                    Text(
                        stringResource(R.string.prevu_a, dose.med.nom, dose.heure.format(HH_MM)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    TimePicker(horloge)
                }
            },
            confirmButton = echelle {
                BoutonPrincipal(stringResource(R.string.enregistrer), {
                    vm.marquerPris(dose, LocalTime.of(horloge.hour, horloge.minute))
                    choixHeure = false; fermer()
                })
            },
            dismissButton = echelle { BoutonDiscret(stringResource(R.string.annuler), { choixHeure = false }) },
        )
    }
}
