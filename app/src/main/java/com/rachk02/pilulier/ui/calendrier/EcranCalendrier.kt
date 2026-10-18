package com.rachk02.pilulier.ui.calendrier

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.EtatJour
import com.rachk02.pilulier.domaine.LANGUE
import com.rachk02.pilulier.domaine.Statut
import com.rachk02.pilulier.domaine.dateLongue
import com.rachk02.pilulier.domaine.etatDuJour
import com.rachk02.pilulier.ui.BoutonCase
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.aujourdhui.LigneDose
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.capitales
import com.rachk02.pilulier.ui.espace
import com.rachk02.pilulier.ui.grandTexte
import com.rachk02.pilulier.ui.jourRelatif
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import com.rachk02.pilulier.ui.traitement.JOURS_COURTS
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/* La vue mensuelle (calendar.js) : d'un coup d'oeil, les jours tenus et les oublis. */
@Composable
fun EcranCalendrier(etat: EtatApp, vm: PilulierViewModel, padding: PaddingValues, voirLeJour: () -> Unit) {
    /* Le mois affiché, gardé en texte pour survivre à une rotation. */
    var mois by rememberSaveable { mutableStateOf(YearMonth.from(etat.date).toString()) }
    val curseur = YearMonth.parse(mois)
    val aujourdhui = etat.maintenant.toLocalDate()
    val o = etat.observance30
    val grand = grandTexte()

    LazyColumn(
        contentPadding = PaddingValues(
            start = Planche.marge, end = Planche.marge, top = padding.calculateTopPadding() + Planche.marge,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(Planche.espace),
    ) {
        /* En grand texte, les quatre chiffres l'un sous l'autre : à deux par ligne, les libellés se coupent. */
        if (grand) item {
            Column(Modifier.cadre()) {
                Chiffre(o.taux?.let { "$it%" } ?: "-", stringResource(R.string.cal_observance), Modifier.fillMaxWidth())
                Filet()
                Chiffre(etat.serie.toString(), stringResource(R.string.cal_affilee), Modifier.fillMaxWidth())
                Filet()
                Chiffre(o.prises.toString(), stringResource(R.string.cal_validees), Modifier.fillMaxWidth())
                Filet()
                Chiffre(o.oubliees.toString(), stringResource(R.string.cal_oubliees), Modifier.fillMaxWidth())
            }
        } else item {
            Column(Modifier.cadre()) {
                Row(Modifier.height(IntrinsicSize.Min)) {
                    Chiffre(o.taux?.let { "$it%" } ?: "-", stringResource(R.string.cal_observance), Modifier.weight(1f))
                    VerticalDivider(Modifier.fillMaxHeight(), Planche.filet, MaterialTheme.colorScheme.outline)
                    Chiffre(etat.serie.toString(), stringResource(R.string.cal_affilee), Modifier.weight(1f))
                }
                Filet()
                Row(Modifier.height(IntrinsicSize.Min)) {
                    Chiffre(o.prises.toString(), stringResource(R.string.cal_validees), Modifier.weight(1f))
                    VerticalDivider(Modifier.fillMaxHeight(), Planche.filet, MaterialTheme.colorScheme.outline)
                    Chiffre(o.oubliees.toString(), stringResource(R.string.cal_oubliees), Modifier.weight(1f))
                }
            }
        }

        item { Grille(curseur, etat, aujourdhui, { mois = it.toString() }) { vm.changerJour(it) } }

        item {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                MicroLibelle(jourRelatif(etat.date, aujourdhui), Modifier.weight(1f))
                BoutonSecondaire(stringResource(R.string.cal_detail), voirLeJour)
            }
        }
        val doses = etat.doses
        if (doses.isEmpty()) item {
            Text(stringResource(R.string.cal_rien), style = MaterialTheme.typography.bodyMedium,
                color = LocalCouleursStatut.current.repere,
                modifier = Modifier.fillMaxWidth().cadre().padding(20.dp))
        } else item {
            Column(Modifier.fillMaxWidth().cadre()) {
                doses.forEachIndexed { i, d ->
                    if (i > 0) Filet()
                    LigneDose(d, surCase = { vm.basculer(d) }, surLigne = voirLeJour)
                }
            }
        }
    }
}

@Composable
private fun Chiffre(valeur: String, libelle: String, modifier: Modifier) {
    Column(modifier.padding(16.dp)) {
        Text(valeur, style = MaterialTheme.typography.headlineMedium)
        MicroLibelle(libelle, Modifier.padding(top = 4.dp))
    }
}

private val TITRE_MOIS: DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", LANGUE)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Grille(
    curseur: YearMonth, etat: EtatApp, aujourdhui: LocalDate,
    changerMois: (YearMonth) -> Unit, choisir: (LocalDate) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val s = LocalCouleursStatut.current
    Column(Modifier.fillMaxWidth().cadre().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BoutonCase(R.drawable.ic_precedent, stringResource(R.string.cal_mois_precedent), { changerMois(curseur.minusMonths(1)) })
            Text(curseur.atDay(1).format(TITRE_MOIS).capitales(), style = MaterialTheme.typography.titleMedium.espace(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f))
            BoutonCase(R.drawable.ic_suivant, stringResource(R.string.cal_mois_suivant), { changerMois(curseur.plusMonths(1)) })
        }
        Filet(Modifier.padding(vertical = 12.dp))
        /* La semaine commence le lundi ; 0 = dimanche dans la table des noms courts. */
        val initiale = grandTexte()
        Row {
            listOf(1, 2, 3, 4, 5, 6, 0).forEach {
                val nom = stringResource(JOURS_COURTS[it])
                /* En grand texte, l'initiale seule : trois lettres ne tiennent plus dans la colonne. */
                Text(if (initiale) nom.take(1) else nom, style = MaterialTheme.typography.bodySmall, color = s.repere,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f).padding(vertical = 6.dp))
            }
        }
        val premier = curseur.atDay(1)
        val debut = premier.minusDays(((premier.dayOfWeek.value + 6) % 7).toLong())
        for (semaine in 0 until 6) {
            Row {
                for (j in 0 until 7) {
                    val d = debut.plusDays((semaine * 7 + j).toLong())
                    Jour(d, d.month == curseur.month, d == aujourdhui, d == etat.date, etat, Modifier.weight(1f)) { choisir(d) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Legende(s.ok, stringResource(R.string.cal_tout_pris))
            Legende(s.attention, stringResource(R.string.cal_partiel))
            Legende(c.error, stringResource(R.string.cal_oublie))
            Legende(c.outline, stringResource(R.string.cal_a_venir))
        }
        /* La légende nomme les couleurs ; cette phrase dit quand elles changent. */
        Text(stringResource(R.string.cal_regle), style = MaterialTheme.typography.bodySmall, color = s.repere,
            modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Jour(
    d: LocalDate, duMois: Boolean, estAujourdhui: Boolean, choisi: Boolean, etat: EtatApp,
    modifier: Modifier, choisir: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val s = LocalCouleursStatut.current
    /* Recalculé seulement quand les données ou le jour changent, pas à chaque recomposition. */
    val doses = androidx.compose.runtime.remember(etat.dosesDe, d) { etat.dosesDe(d) }
    val e = etatDuJour(doses)
    val prises = doses.count { it.statut == Statut.PRIS }
    val couleur = when (e) {
        EtatJour.COMPLET -> s.ok
        EtatJour.PARTIEL -> s.attention
        EtatJour.MANQUE -> c.error
        else -> c.outline
    }
    val encre = when {
        estAujourdhui -> c.surface
        duMois -> c.onSurface
        else -> c.outline
    }
    val description = "${dateLongue(d)}, " + stringResource(
        when (e) {
            EtatJour.COMPLET -> R.string.cal_tout_pris
            EtatJour.PARTIEL -> R.string.cal_partiel
            EtatJour.MANQUE -> R.string.cal_oublie
            else -> R.string.cal_a_venir
        },
    ) + if (doses.isNotEmpty()) " ($prises / ${doses.size})" else ""
    Column(
        modifier.heightIn(min = 52.dp)
            .background(if (estAujourdhui) c.onSurface else Color.Transparent)
            .border(if (choisi) Planche.filetAppuye else Planche.filet,
                if (choisi) c.onSurface else c.outlineVariant)
            .selectable(selected = choisi, role = Role.Button, onClick = choisir)
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(d.dayOfMonth.toString(), style = MaterialTheme.typography.bodyLarge, color = encre)
        /* Un point par prise, quatre au plus : plein si elle est validée. */
        if (e != EtatJour.VIDE) {
            val n = minOf(4, doses.size)
            val pleins = minOf(n, Math.round(prises.toFloat() / doses.size * n))
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (i in 0 until n) {
                    val point = Modifier.size(5.dp)
                    Box(if (i < pleins) point.background(if (estAujourdhui) c.surface else couleur)
                        else point.border(1.dp, if (estAujourdhui) c.surface else couleur))
                }
            }
        }
    }
}

@Composable
private fun Legende(couleur: Color, texte: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(couleur))
        Spacer(Modifier.width(6.dp))
        Text(texte.capitales(), style = MaterialTheme.typography.labelSmall.espace(), color = LocalCouleursStatut.current.repere)
    }
}
