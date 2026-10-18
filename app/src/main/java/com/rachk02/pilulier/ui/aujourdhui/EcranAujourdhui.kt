package com.rachk02.pilulier.ui.aujourdhui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.Dose
import com.rachk02.pilulier.domaine.EtatRepere
import com.rachk02.pilulier.domaine.HH_MM
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.Statut
import com.rachk02.pilulier.domaine.dateLongue
import com.rachk02.pilulier.domaine.formatDose
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.EtatVide
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.dureeRelative
import com.rachk02.pilulier.ui.jourRelatif
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Mono
import java.time.Instant
import java.time.ZoneId

@Composable
fun EcranAujourdhui(
    etat: EtatApp,
    vm: PilulierViewModel,
    padding: PaddingValues,
    ajouterMedicament: () -> Unit,
    modifierMedicament: (Long) -> Unit,
    voirTraitement: () -> Unit,
) {
    var menu by remember { mutableStateOf<Dose?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 16.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { PanneauDuJour(etat, vm) }

        val bas = etat.stocksBas
        if (bas.isNotEmpty()) item {
            Bandeau(
                titre = if (bas.size == 1) stringResource(R.string.stock_bas_un)
                else stringResource(R.string.stock_bas_plusieurs, bas.size),
                detail = bas.joinToString(", ") { it.nom },
                action = stringResource(R.string.voir), surAction = voirTraitement,
            )
        }

        val enRetard = etat.doses.count { it.statut == Statut.EN_RETARD }
        if (enRetard > 0 && etat.estAujourdhui) item {
            Bandeau(
                titre = pluralStringResource(R.plurals.prises_en_retard, enRetard, enRetard),
                detail = stringResource(R.string.en_retard_detail),
                grave = true, icone = R.drawable.ic_heure,
            )
        }

        if (etat.doses.isEmpty()) {
            item {
                EtatVide(
                    titre = stringResource(R.string.rien_de_prevu),
                    detail = if (etat.estAujourdhui) stringResource(R.string.rien_aujourdhui)
                    else stringResource(R.string.rien_le, dateLongue(etat.date)),
                    action = stringResource(R.string.ajouter_medicament), surAction = ajouterMedicament,
                )
            }
            return@LazyColumn
        }

        for (g in etat.groupes) {
            val repere = etat.repere?.takeIf { it.heure == g.heure }
            item(key = "h" + g.heure) {
                EnteteCreneau(
                    heure = g.heure.format(HH_MM),
                    repere = repere?.etat,
                    toutValider = if (g.doses.size > 1 && g.doses.any { it.statut != Statut.PRIS }) {
                        { vm.toutValider(g.doses) }
                    } else null,
                )
            }
            items(g.doses, key = { it.cle }) { d ->
                LigneDose(d, surCase = { vm.basculer(d) }, surLigne = { menu = d })
            }
        }

        item {
            Text(
                stringResource(R.string.aide_pastille),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }

    menu?.let { d ->
        /* L'écran se recompose à chaque minute : on suit la dose par sa clé pour montrer son état réel. */
        val actuelle = etat.doses.firstOrNull { it.cle == d.cle } ?: d
        MenuDose(actuelle, vm, fermer = { menu = null }, modifier = {
            menu = null; modifierMedicament(actuelle.med.id)
        })
    }
}

/* Le panneau d'en-tête : la date, une réglette d'un segment par prise, et ce qui vient ensuite. */
@Composable
private fun PanneauDuJour(etat: EtatApp, vm: PilulierViewModel) {
    val prises = etat.doses.count { it.statut == Statut.PRIS }
    val total = etat.doses.size
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MicroLibelle(jourRelatif(etat.date, etat.maintenant.toLocalDate()), Modifier.weight(1f))
                OutlinedIconButton(onClick = { vm.changerJour(etat.date.minusDays(1)) }, Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_precedent), stringResource(R.string.jour_precedent))
                }
                if (!etat.estAujourdhui) {
                    TextButton(onClick = { vm.changerJour(etat.maintenant.toLocalDate()) },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.jour_revenir))
                    }
                }
                Spacer(Modifier.width(8.dp))
                OutlinedIconButton(onClick = { vm.changerJour(etat.date.plusDays(1)) }, Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_suivant), stringResource(R.string.jour_suivant))
                }
            }
            Text(dateLongue(etat.date), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            Reglette(etat.doses, stringResource(R.string.prises_validees, prises, total))
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    if (total > 0) "${prises * 100 / total} %" else "-",
                    style = MaterialTheme.typography.displaySmall,
                )
                Spacer(Modifier.width(12.dp))
                MicroLibelle(stringResource(R.string.prises_validees, prises, total), Modifier.padding(bottom = 8.dp))
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline)
            val p = etat.prochaine
            when {
                total > 0 && prises == total -> {
                    MicroLibelle(stringResource(R.string.journee_complete))
                    if (etat.serie > 0) Text(
                        pluralStringResource(R.plurals.serie_jours, etat.serie, etat.serie),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                p != null -> {
                    MicroLibelle(stringResource(R.string.prochaine_prise))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${p.dose.heure.format(HH_MM)} · ${p.dose.med.nom}",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Text(
                            dureeRelative(p.dose.prevu, etat.maintenant),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (p.memeHeure.size > 1) Text(
                        pluralStringResource(R.plurals.meds_meme_heure, p.memeHeure.size, p.memeHeure.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                etat.estAujourdhui -> {
                    MicroLibelle(stringResource(R.string.rien_a_venir))
                    Text(stringResource(R.string.rien_a_venir_detail), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/* Rempli = pris, estompé = sauté, encadré rouge = en retard. */
@Composable
private fun Reglette(doses: List<Dose>, description: String) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(16.dp).semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val liste = doses.ifEmpty { listOf(null) }
        for (d in liste) {
            val forme = RoundedCornerShape(4.dp)
            val m = Modifier.weight(1f).fillMaxHeight()
            when (d?.statut) {
                Statut.PRIS -> Box(m.background(c.primary, forme))
                Statut.SAUTE -> Box(m.background(c.outline.copy(alpha = 0.45f), forme))
                Statut.EN_RETARD -> Box(m.border(2.dp, c.error, forme))
                else -> Box(m.background(c.surfaceContainerHighest, forme))
            }
        }
    }
}

@Composable
private fun EnteteCreneau(heure: String, repere: EtatRepere?, toutValider: (() -> Unit)?) = Column {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(heure, style = MaterialTheme.typography.titleLarge.copy(fontFamily = Mono))
        Spacer(Modifier.width(12.dp))
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
        if (repere != null) {
            Spacer(Modifier.width(8.dp))
            val (texte, couleur) = when (repere) {
                EtatRepere.MAINTENANT -> stringResource(R.string.repere_maintenant) to MaterialTheme.colorScheme.primary
                EtatRepere.RETARD -> stringResource(R.string.repere_retard) to MaterialTheme.colorScheme.error
                EtatRepere.SUIVANT -> stringResource(R.string.repere_suivant) to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(shape = RoundedCornerShape(8.dp), color = couleur) {
                Text(
                    texte.uppercase(), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
    /* Sur sa propre ligne : en grand texte, l'heure, le repère et ce bouton ne tiennent pas ensemble. */
    if (toutValider != null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = toutValider, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.tout_valider))
            }
        }
    }
}

@Composable
fun metaDose(d: Dose): String {
    val morceaux = mutableListOf<String>()
    if (d.med.dosage.isNotBlank()) morceaux += d.med.dosage
    morceaux += "${formatDose(d.quantite)} ${stringResource(d.med.forme.unite)}"
    if (d.med.repas != Repas.PEU_IMPORTE) morceaux += stringResource(d.med.repas.libelle).lowercase()
    when (d.statut) {
        Statut.PRIS -> d.prise?.priseA?.let {
            val h = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime()
            morceaux += stringResource(R.string.pris_a, h.format(HH_MM))
        }
        Statut.SAUTE -> morceaux += stringResource(R.string.sautee)
        Statut.EN_RETARD -> morceaux += stringResource(R.string.repere_retard)
        else -> Unit
    }
    return morceaux.joinToString(" · ")
}

@Composable
private fun LigneDose(d: Dose, surCase: () -> Unit, surLigne: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val pris = d.statut == Statut.PRIS
    val bord = when (d.statut) {
        Statut.EN_RETARD -> BorderStroke(2.dp, c.error)
        Statut.A_PRENDRE -> BorderStroke(2.dp, c.primary)
        else -> null
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = surLigne),
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainer),
        border = bord,
    ) {
        Row(Modifier.heightIn(min = 72.dp), verticalAlignment = Alignment.CenterVertically) {
            /* La couleur de repérage du médicament, en filet. */
            Box(Modifier.width(8.dp).height(72.dp).background(Color(d.med.couleur)))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    d.med.nom, style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (pris) TextDecoration.LineThrough else null,
                    color = if (d.statut == Statut.SAUTE) c.onSurfaceVariant else c.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    metaDose(d), style = MaterialTheme.typography.bodyMedium,
                    color = if (d.statut == Statut.EN_RETARD) c.error else c.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            val description = stringResource(if (pris) R.string.annuler_prise else R.string.marquer_pris)
            if (pris) {
                FilledIconButton(
                    onClick = surCase, modifier = Modifier.padding(end = 12.dp).size(56.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = LocalCouleursStatut.current.ok, contentColor = c.surface,
                    ),
                ) { Icon(painterResource(R.drawable.ic_valider), description) }
            } else {
                OutlinedIconButton(
                    onClick = surCase, modifier = Modifier.padding(end = 12.dp).size(56.dp),
                    border = BorderStroke(2.dp, c.primary),
                ) {
                    Icon(painterResource(R.drawable.ic_valider), description,
                        tint = c.primary.copy(alpha = 0.35f))
                }
            }
        }
    }
}
