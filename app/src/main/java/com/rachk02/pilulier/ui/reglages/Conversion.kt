package com.rachk02.pilulier.ui.reglages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.TAUX_DATE
import com.rachk02.pilulier.domaine.convertir
import com.rachk02.pilulier.domaine.devise
import com.rachk02.pilulier.domaine.lireQuantite
import com.rachk02.pilulier.domaine.montant
import com.rachk02.pilulier.domaine.tauxExact
import com.rachk02.pilulier.domaine.tauxLisible
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Feuille
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Un changement de devise en attente de réponse : la devise d'avant, celle d'après, les prix du dossier. */
data class Conversion(val avant: String, val apres: String, val prix: List<Double>, val taux: Double)

/**
 * La conversion des prix (settings.js, changerDevise) : on ne touche jamais à l'argent de quelqu'un sans le
 * lui montrer. La feuille affiche le taux, ce que deviennent trois vrais prix et le total, et laisse
 * corriger le taux. La refermer annule : la devise reste celle d'avant.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeuilleConversion(c: Conversion, convertir: (Double) -> Unit, garder: () -> Unit, fermer: () -> Unit) {
    val de = devise(c.avant); val vers = devise(c.apres)
    var saisi by remember { mutableStateOf(tauxLisible(c.taux)) }
    val t = lireQuantite(saisi)?.takeIf { it > 0 } ?: c.taux
    val repere = LocalCouleursStatut.current.repere
    val mois = remember {
        YearMonth.parse(TAUX_DATE).format(DateTimeFormatter.ofPattern("MMMM yyyy", com.rachk02.pilulier.domaine.LANGUE))
    }
    Feuille(stringResource(R.string.dev_titre), rememberModalBottomSheetState(skipPartiallyExpanded = true), fermer) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Planche.marge).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.dev_question, de.libelle, vers.libelle), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(saisi, { saisi = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.dev_taux, de.libelle, vers.libelle)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Text(if (tauxExact(c.avant, c.apres)) stringResource(R.string.dev_exact) else stringResource(R.string.dev_indicatif, mois),
                style = MaterialTheme.typography.bodySmall, color = repere)
            Column(Modifier.fillMaxWidth().cadre().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                c.prix.take(3).forEach { p ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(montant(p, c.avant), style = MaterialTheme.typography.bodyMedium, color = repere)
                        Text("→", style = MaterialTheme.typography.bodyMedium, color = repere)
                        Text(montant(convertir(p, t, c.apres), c.apres), style = MaterialTheme.typography.titleSmall)
                    }
                }
                Filet()
                val somme = c.prix.sum()
                Text(stringResource(R.string.dev_total, c.prix.size, montant(somme, c.avant), montant(convertir(somme, t, c.apres), c.apres)),
                    style = MaterialTheme.typography.bodySmall, color = repere)
            }
            BoutonPrincipal(stringResource(R.string.dev_convertir), { convertir(t); fermer() }, Modifier.fillMaxWidth())
            BoutonSecondaire(stringResource(R.string.dev_garder), { garder(); fermer() }, Modifier.fillMaxWidth())
        }
    }
}
