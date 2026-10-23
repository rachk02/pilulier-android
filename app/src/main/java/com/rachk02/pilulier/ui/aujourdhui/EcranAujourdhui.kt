package com.rachk02.pilulier.ui.aujourdhui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.Dose
import com.rachk02.pilulier.domaine.EtatRepere
import com.rachk02.pilulier.domaine.Groupe
import com.rachk02.pilulier.domaine.HH_MM
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.Statut
import com.rachk02.pilulier.domaine.boitePerimee
import com.rachk02.pilulier.domaine.dateLongue
import com.rachk02.pilulier.domaine.depassements
import com.rachk02.pilulier.domaine.formatMesure
import com.rachk02.pilulier.ui.suivi.phraseDepassement
import com.rachk02.pilulier.domaine.formatDose
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.BoiteIcone
import com.rachk02.pilulier.ui.BoutonCase
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.CaseACocher
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.EtatVide
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.Panneau
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.capitales
import com.rachk02.pilulier.ui.dureeRelative
import com.rachk02.pilulier.ui.espace
import com.rachk02.pilulier.ui.espaceLeger
import com.rachk02.pilulier.ui.grandTexte
import com.rachk02.pilulier.ui.jourRelatif
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import java.time.Instant
import java.time.ZoneId

/* L'écran du jour (today.js) : la journée en cours, prise par prise. */
@Composable
fun EcranAujourdhui(
    etat: EtatApp,
    vm: PilulierViewModel,
    padding: PaddingValues,
    ajouterMedicament: () -> Unit,
    modifierMedicament: (Long) -> Unit,
    voirTraitement: () -> Unit,
    voirReglages: () -> Unit = {},
    voirSuivi: () -> Unit = {},
) {
    var menu by remember { mutableStateOf<Dose?>(null) }
    val rappels = com.rachk02.pilulier.ui.reglages.etatRappels()
    val contexte = androidx.compose.ui.platform.LocalContext.current
    /* Relue à chaque retour sur l'écran : la recherche se fait à l'ouverture de l'application. */
    var maj by remember { mutableStateOf(com.rachk02.pilulier.reseau.MiseAJour.annonce(contexte)) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        maj = com.rachk02.pilulier.reseau.MiseAJour.annonce(contexte)
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = Planche.marge, end = Planche.marge, top = padding.calculateTopPadding() + Planche.marge,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(Planche.espace),
    ) {
        item { PanneauDuJour(etat, vm) }

        /* Un rappel qui ne sonnera pas sans le dire est la pire panne : on le dit ici, en tête. */
        if (!rappels.complet) item {
            Bandeau(stringResource(R.string.sys_bandeau), stringResource(R.string.sys_bandeau_detail), grave = true,
                icone = R.drawable.ic_cloche, action = stringResource(R.string.sys_regler), surAction = voirReglages)
        }

        /* Une version plus récente, annoncée par la recherche que l'utilisateur a choisie : le dire, sans insister. */
        maj?.let { annonce -> item {
            val c = androidx.compose.ui.platform.LocalContext.current
            Bandeau(stringResource(R.string.maj_disponible, annonce.version), stringResource(R.string.maj_disponible_detail),
                icone = R.drawable.ic_telecharger, action = stringResource(R.string.maj_voir),
                surAction = { com.rachk02.pilulier.ui.suivi.Envois.ouvrirPage(c, annonce.page) })
        } }

        val bas = etat.stocksBas
        if (bas.isNotEmpty()) item {
            Bandeau(
                titre = if (bas.size == 1) stringResource(R.string.stock_bas_un)
                else stringResource(R.string.stock_bas_plusieurs, bas.size),
                detail = bas.joinToString(", ") { it.nom },
                icone = R.drawable.ic_boite,
                action = stringResource(R.string.voir), surAction = voirTraitement,
            )
        }

        /* Une constante relevée ces dernières 24 heures, hors des seuils fixés pour cette personne. */
        val seuils = etat.profil?.let { etat.reglages.seuils[it.id] }.orEmpty()
        val depuis = System.currentTimeMillis() - 24 * 3_600_000L
        val horsSeuil = etat.mesures.filter { it.le >= depuis }.groupBy { it.type }
            .mapNotNull { (t, l) -> depassements(l.first(), seuils[t]).takeIf { it.isNotEmpty() }?.let { l.first() to it } }
        if (etat.estAujourdhui && horsSeuil.isNotEmpty()) item {
            val mmol = etat.reglages.glycemieMmol
            Bandeau(
                stringResource(R.string.cst_bandeau_titre),
                horsSeuil.map { (m, ds) -> "${formatMesure(m, mmol)} · " + ds.map { phraseDepassement(m.type, it, mmol) }.joinToString(", ") }
                    .joinToString("\n"),
                grave = true, icone = R.drawable.ic_alerte, action = stringResource(R.string.voir), surAction = voirSuivi,
            )
        }

        val enRetard = etat.doses.count { it.statut == Statut.EN_RETARD }
        if (enRetard > 0 && etat.estAujourdhui) item {
            Bandeau(
                titre = pluralStringResource(R.plurals.prises_en_retard, enRetard, enRetard),
                detail = pluralStringResource(R.plurals.en_retard_detail, enRetard),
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
            item(key = "h" + g.heure) {
                Creneau(g, etat.repere?.takeIf { it.heure == g.heure }?.etat, vm) { menu = it }
            }
        }

        item {
            Text(
                stringResource(R.string.aide_pastille),
                style = MaterialTheme.typography.bodySmall,
                color = LocalCouleursStatut.current.repere,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                textAlign = TextAlign.Center,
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

/* Le panneau d'en-tête : la date, une réglette d'une case par prise, et ce qui vient ensuite. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanneauDuJour(etat: EtatApp, vm: PilulierViewModel) {
    val prises = etat.doses.count { it.statut == Statut.PRIS }
    val total = etat.doses.size
    Panneau {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MicroLibelle(jourRelatif(etat.date, etat.maintenant.toLocalDate()), Modifier.weight(1f))
            if (!etat.estAujourdhui) {
                BoutonSecondaire(stringResource(R.string.jour_revenir), { vm.changerJour(etat.maintenant.toLocalDate()) })
                Spacer(Modifier.width(8.dp))
            }
            BoutonCase(R.drawable.ic_precedent, stringResource(R.string.jour_precedent),
                { vm.changerJour(etat.date.minusDays(1)) })
            Spacer(Modifier.width(8.dp))
            BoutonCase(R.drawable.ic_suivant, stringResource(R.string.jour_suivant),
                { vm.changerJour(etat.date.plusDays(1)) })
        }
        Spacer(Modifier.height(16.dp))
        Text(dateLongue(etat.date).capitales(), style = MaterialTheme.typography.headlineSmall.espaceLeger())
        Spacer(Modifier.height(16.dp))
        Reglette(etat.doses, stringResource(R.string.prises_validees, prises, total))
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (total > 0) "${prises * 100 / total}%" else "-", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.width(14.dp))
            MicroLibelle(stringResource(R.string.prises_validees, prises, total))
        }
        Filet(Modifier.padding(vertical = 16.dp))
        val p = etat.prochaine
        when {
            total > 0 && prises == total -> {
                MicroLibelle(stringResource(R.string.journee_complete))
                if (etat.estAujourdhui && etat.serie > 0) Text(
                    pluralStringResource(R.plurals.serie_jours, etat.serie, etat.serie),
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp),
                )
            }
            p != null -> {
                MicroLibelle(stringResource(R.string.prochaine_prise))
                /* L'heure relative passe dessous plutôt que de rogner le nom. */
                FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    itemVerticalAlignment = Alignment.Bottom) {
                    Text("${p.dose.heure.format(HH_MM)} · ${p.dose.med.nom}", style = MaterialTheme.typography.titleLarge)
                    Text(dureeRelative(p.dose.prevu, etat.maintenant), style = MaterialTheme.typography.bodySmall,
                        color = LocalCouleursStatut.current.repere)
                }
                if (p.memeHeure.size > 1) Text(
                    pluralStringResource(R.plurals.meds_meme_heure, p.memeHeure.size, p.memeHeure.size),
                    style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere,
                )
            }
            etat.estAujourdhui -> {
                MicroLibelle(stringResource(R.string.rien_a_venir))
                Text(stringResource(R.string.rien_a_venir_detail), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

/* Encre = pris, hachure = sauté, cadre d'accent teinté = en retard, case vide = à venir. */
@Composable
private fun Reglette(doses: List<Dose>, description: String) {
    val c = MaterialTheme.colorScheme
    val filet = LocalCouleursStatut.current.filetAppuye
    Row(
        Modifier.fillMaxWidth().height(28.dp).semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (d in doses.ifEmpty { listOf(null) }) {
            val forme = MaterialTheme.shapes.small
            val m = Modifier.weight(1f).fillMaxHeight()
            when (d?.statut) {
                Statut.PRIS -> Box(m.background(c.onSurface, forme))
                Statut.SAUTE -> Box(m.border(Planche.filet, filet, forme).clipToBounds().hachure(filet))
                Statut.EN_RETARD -> Box(m.background(c.error.copy(alpha = 0.18f), forme).border(Planche.filet, c.error, forme))
                else -> Box(m.border(Planche.filet, filet, forme))
            }
        }
    }
}

/** La hachure, seule matière que la planche autorise à la place d'un aplat. */
private fun Modifier.hachure(couleur: Color) = drawBehind {
    val pas = 6.dp.toPx()
    var x = -size.height
    while (x < size.width) {
        drawLine(couleur, Offset(x, size.height), Offset(x + size.height, 0f), 1.dp.toPx())
        x += pas
    }
}

/* Un créneau : la grande heure, un filet, le repère ; puis ses prises dans un seul cadre. */
@Composable
private fun Creneau(g: Groupe, repere: EtatRepere?, vm: PilulierViewModel, ouvrir: (Dose) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(g.heure.format(HH_MM), style = MaterialTheme.typography.headlineMedium,
                color = if (repere == EtatRepere.MAINTENANT) c.error else c.onSurface)
            Spacer(Modifier.width(14.dp))
            Filet(Modifier.weight(1f))
            if (repere != null) {
                Spacer(Modifier.width(10.dp))
                val (texte, plein) = when (repere) {
                    EtatRepere.MAINTENANT -> stringResource(R.string.repere_maintenant) to true
                    EtatRepere.RETARD -> stringResource(R.string.repere_retard) to false
                    EtatRepere.SUIVANT -> stringResource(R.string.repere_suivant) to false
                }
                val accent = if (repere == EtatRepere.SUIVANT) c.onSurface else c.error
                Text(
                    texte.capitales(), style = MaterialTheme.typography.labelMedium.espace(),
                    color = if (plein) c.onError else accent,
                    modifier = Modifier
                        .background(if (plein) c.error else Color.Transparent, MaterialTheme.shapes.small)
                        .border(Planche.filet, accent, MaterialTheme.shapes.small)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
        /* Sur sa propre ligne : en grand texte, l'heure, le repère et ce bouton ne tiennent pas ensemble. */
        if (g.doses.size > 1 && g.doses.any { it.statut != Statut.PRIS }) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                BoutonSecondaire(stringResource(R.string.tout_valider), { vm.toutValider(g.doses) })
            }
        }
        Spacer(Modifier.height(10.dp))
        /* Le créneau à l'heure prend le cadre appuyé, d'un seul tenant. */
        val aLHeure = g.doses.any { it.statut == Statut.A_PRENDRE }
        Column(Modifier.fillMaxWidth().cadre(
            if (aLHeure) c.onSurface else c.outline, if (aLHeure) Planche.filetAppuye else Planche.filet)) {
            g.doses.forEachIndexed { i, d ->
                if (i > 0) Filet()
                LigneDose(d, surCase = { vm.basculer(d) }, surLigne = { ouvrir(d) })
            }
        }
    }
}

@Composable
fun metaDose(d: Dose): String {
    val morceaux = mutableListOf<String>()
    /* En tête : la ligne est rognée à deux lignes, et c'est ce qui ne doit pas disparaître. */
    if (d.boitePerimee) morceaux += stringResource(R.string.perimee_court)
    if (d.med.dosage.isNotBlank()) morceaux += d.med.dosage
    morceaux += "${formatDose(d.quantite)} ${stringResource(d.med.forme.unite)}"
    if (d.med.repas != Repas.PEU_IMPORTE) morceaux += stringResource(d.med.repas.libelle)
    when (d.statut) {
        Statut.PRIS -> d.prise?.priseA?.let {
            val h = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime()
            morceaux += stringResource(R.string.pris_a, h.format(HH_MM))
        }
        Statut.SAUTE -> morceaux += stringResource(R.string.sautee)
        Statut.EN_RETARD -> morceaux += stringResource(R.string.repere_retard)
        else -> Unit
    }
    return morceaux.joinToString(" · ").capitales()
}

@Composable
fun LigneDose(d: Dose, surCase: () -> Unit, surLigne: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val repere = LocalCouleursStatut.current.repere
    /* La case répond au doigt tout de suite : l'enregistrement et le calcul de l'écran prennent un moment,
       et une case qui ne bouge pas fait toucher deux fois. Dès que la base répond, c'est elle qui fait foi. */
    var touche by remember(d.statut, d.prise?.priseA) { mutableStateOf<Boolean?>(null) }
    val pris = touche ?: (d.statut == Statut.PRIS)
    val retard = d.statut == Statut.EN_RETARD && !pris
    var m = Modifier.fillMaxWidth().height(IntrinsicSize.Min)
    if (retard) m = m.background(c.error.copy(alpha = 0.16f)).border(Planche.filet, c.error)
    Row(m.clickable(onClick = surLigne).heightIn(min = 84.dp), verticalAlignment = Alignment.CenterVertically) {
        /* En grand texte, la case d'icône cède sa place au nom. */
        if (!grandTexte()) {
            Spacer(Modifier.width(14.dp))
            BoiteIcone(d.med.forme.icone, if (pris) repere else c.onSurface)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                d.med.nom, style = MaterialTheme.typography.titleMedium,
                textDecoration = if (pris) TextDecoration.LineThrough else null,
                color = if (pris || d.statut == Statut.SAUTE) repere else c.onSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                metaDose(d), style = MaterialTheme.typography.bodySmall.espaceLeger(),
                color = if (retard || d.boitePerimee) c.error else repere,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
            )
        }
        CaseACocher(
            coche = pris,
            description = stringResource(if (pris) R.string.annuler_prise else R.string.marquer_pris) + ", " + d.med.nom,
            onClick = { touche = !pris; surCase() }, enRetard = retard,
        )
        Spacer(Modifier.width(14.dp))
    }
}
