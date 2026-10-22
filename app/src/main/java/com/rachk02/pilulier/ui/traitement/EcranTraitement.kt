package com.rachk02.pilulier.ui.traitement

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.TypePlan
import com.rachk02.pilulier.domaine.consommationJournaliere
import com.rachk02.pilulier.domaine.dateCourte
import com.rachk02.pilulier.domaine.formatDose
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.domaine.NiveauPeremption
import com.rachk02.pilulier.domaine.etatPeremption
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.BoiteIcone
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.EtatVide
import com.rachk02.pilulier.ui.Etiquette
import com.rachk02.pilulier.ui.LigneTraitement
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche

/* Le traitement (meds.js) : une fiche par médicament, ses heures et son stock. */
@Composable
fun EcranTraitement(etat: EtatApp, padding: PaddingValues, ajouter: () -> Unit, modifier: (Long) -> Unit) {
    /* La lecture du répertoire prend quelques secondes sur un téléphone modeste : on la lance ici, d'où
       l'on va ajouter un médicament, pour qu'il soit prêt quand on tape le nom. */
    val application = androidx.compose.ui.platform.LocalContext.current.applicationContext
    androidx.compose.runtime.LaunchedEffect(Unit) { (application as com.rachk02.pilulier.PilulierApplication).repertoire }
    LazyColumn(
        contentPadding = PaddingValues(
            start = Planche.marge, end = Planche.marge, top = padding.calculateTopPadding() + Planche.marge,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(Planche.espace),
    ) {
        /* Ce qui ne doit plus être avalé, en tête (expiryWatch) : les périmées d'abord. */
        val aSurveiller = etat.traitement.mapNotNull { l -> etatPeremption(l.med.peremption)?.let { l.med to it } }
            .filter { it.second.niveau != NiveauPeremption.BON }.sortedBy { it.second.jours }
        if (aSurveiller.isNotEmpty()) {
            item {
                val perimee = aSurveiller.any { it.second.niveau == NiveauPeremption.PERIME }
                val liste = aSurveiller.joinToString(" · ") { (m, _) -> "${m.nom} : ${dateCourte(m.peremption!!)}" }
                Bandeau(
                    stringResource(if (perimee) R.string.peremption_perime_titre else R.string.peremption_proche_titre),
                    if (perimee) liste + "\n" + stringResource(R.string.peremption_perime_conseil) else liste,
                    grave = perimee,
                )
            }
        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CarteMedicament(l: LigneTraitement, ouvrir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val repere = LocalCouleursStatut.current.repere
    val m = l.med
    val unite = stringResource(m.forme.unite)
    Row(Modifier.fillMaxWidth().cadre().clickable(onClick = ouvrir)) {
        Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BoiteIcone(m.forme.icone)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(m.nom, style = MaterialTheme.typography.titleMedium, maxLines = 2,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (m.dosage.isNotBlank()) Text(
                            m.dosage, style = MaterialTheme.typography.bodyMedium, color = repere,
                            modifier = Modifier.padding(start = 10.dp),
                        )
                    }
                    val sous = listOf(m.dci, stringResource(m.forme.libelle),
                        if (m.repas != Repas.PEU_IMPORTE) stringResource(m.repas.libelle) else "")
                        .filter { it.isNotBlank() }.joinToString(" · ")
                    Text(sous, style = MaterialTheme.typography.bodySmall, color = repere, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                }
                Icon(painterResource(R.drawable.ic_suivant), null, tint = repere, modifier = Modifier.size(20.dp))
            }

            val plan = l.plans.firstOrNull()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plan?.horaires?.sortedBy { it.heure }?.forEach {
                    Etiquette("${it.texte} · ${formatDose(it.dose)} $unite", R.drawable.ic_heure)
                }
                val rythme = rythme(plan)
                if (rythme != null) Etiquette(rythme, couleur = repere)
                m.fin?.let { Etiquette(stringResource(R.string.fin_le, dateCourte(it)), couleur = repere) }
            }

            etatPeremption(m.peremption)?.let { e ->
                val alerte = e.niveau != NiveauPeremption.BON
                Column {
                    Text(stringResource(R.string.peremption_le, dateCourte(m.peremption!!)), style = MaterialTheme.typography.bodyMedium,
                        color = if (alerte) c.error else c.onSurface)
                    Text(if (e.niveau == NiveauPeremption.PERIME) stringResource(R.string.peremption_perime) else libellePeremption(e),
                        style = MaterialTheme.typography.bodySmall, color = if (alerte) c.error else repere)
                }
            }

            if (m.stock == null) {
                Text(stringResource(R.string.stock_non_suivi), style = MaterialTheme.typography.bodySmall, color = repere)
            } else {
                /* La jauge de stock : rapportée à une boîte, ou au stock s'il dépasse la boîte. */
                val capacite = maxOf(m.qteBoite ?: 30.0, m.stock)
                val part = if (capacite > 0) (m.stock / capacite).toFloat().coerceIn(0f, 1f) else 0f
                val epuise = m.stock <= 0.0
                val couleur = if (l.stockBas || epuise) c.error else c.onSurface
                Box(Modifier.fillMaxWidth().height(10.dp).background(c.surfaceContainerHighest, MaterialTheme.shapes.small)) {
                    Box(Modifier.fillMaxWidth(part).fillMaxHeight().background(couleur, MaterialTheme.shapes.small))
                }
                Row {
                    Text(stringResource(R.string.en_stock, formatDose(m.stock), unite),
                        style = MaterialTheme.typography.bodySmall, color = repere, modifier = Modifier.weight(1f))
                    val parJour = consommationJournaliere(l.plans)
                    val droite = when {
                        epuise -> stringResource(R.string.epuise)
                        l.joursRestants != null -> pluralStringResource(R.plurals.environ_jours, l.joursRestants, l.joursRestants)
                        parJour > 0 -> stringResource(R.string.par_jour, formatDose(parJour), unite)
                        else -> ""
                    }
                    Text(droite, style = MaterialTheme.typography.bodySmall, color = if (l.stockBas || epuise) c.error else repere)
                }
            }
        }
    }
}

@Composable
private fun rythme(plan: Plan?): String? = when (plan?.type) {
    null, TypePlan.SI_BESOIN -> stringResource(R.string.si_besoin_court)
    TypePlan.QUOTIDIEN -> null
    TypePlan.CERTAINS_JOURS -> listOf(1, 2, 3, 4, 5, 6, 0).filter { it in plan.joursSemaine }
        .map { stringResource(JOURS_COURTS[it]) }.joinToString(", ")
    TypePlan.INTERVALLE -> stringResource(R.string.tous_les_n_jours, plan.intervalleJours)
    TypePlan.CYCLE -> stringResource(R.string.cycle_n_m, plan.cycleOn, plan.cycleOff)
}

val JOURS_COURTS = listOf(
    R.string.jour_court_0, R.string.jour_court_1, R.string.jour_court_2, R.string.jour_court_3,
    R.string.jour_court_4, R.string.jour_court_5, R.string.jour_court_6,
)
