package com.rachk02.pilulier.ui.traitement

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.TypePlan
import com.rachk02.pilulier.domaine.dateCourte
import com.rachk02.pilulier.domaine.formatDose
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.EtatVide
import com.rachk02.pilulier.ui.LigneTraitement

@Composable
fun EcranTraitement(etat: EtatApp, padding: PaddingValues, ajouter: () -> Unit, modifier: (Long) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 16.dp,
            /* Laisser la place au bouton flottant. */
            bottom = padding.calculateBottomPadding() + 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (etat.traitement.isEmpty()) {
            item {
                EtatVide(
                    stringResource(R.string.aucun_medicament),
                    stringResource(R.string.aucun_medicament_detail, etat.profil?.nom.orEmpty()),
                    stringResource(R.string.ajouter_medicament), ajouter,
                )
            }
        }
        items(etat.traitement, key = { it.med.id }) { l -> CarteMedicament(l) { modifier(l.med.id) } }
    }
}

@Composable
private fun CarteMedicament(l: LigneTraitement, ouvrir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth().clickable(onClick = ouvrir),
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainer),
    ) {
        Row(Modifier.heightIn(min = 80.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(8.dp).height(80.dp).background(Color(l.med.couleur)))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(l.med.nom, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                val forme = stringResource(l.med.forme.libelle)
                Text(listOf(l.med.dosage, forme).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                Text(resumeHoraires(l), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val stock = when {
                l.med.stock == null -> stringResource(R.string.stock_non_suivi)
                l.joursRestants != null -> stringResource(R.string.jours_restants, l.joursRestants)
                else -> null
            }
            if (stock != null) Text(
                stock, style = MaterialTheme.typography.labelLarge,
                color = if (l.stockBas) c.error else c.onSurfaceVariant,
                modifier = Modifier.padding(end = 16.dp),
            )
        }
    }
}

@Composable
private fun resumeHoraires(l: LigneTraitement): String {
    val unite = stringResource(l.med.forme.unite)
    val morceaux = mutableListOf<String>()
    val plan = l.plans.firstOrNull()
    if (plan == null || plan.type == TypePlan.SI_BESOIN) morceaux += stringResource(R.string.si_besoin_court)
    else {
        if (plan.type != TypePlan.QUOTIDIEN) morceaux += stringResource(plan.type.libelle)
        morceaux += plan.horaires.joinToString("  ") { "${it.texte} (${formatDose(it.dose)} $unite)" }
    }
    l.med.fin?.let { morceaux += stringResource(R.string.fin_le, dateCourte(it)) }
    return morceaux.joinToString(" · ")
}
