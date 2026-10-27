package com.rachk02.pilulier.ui.traitement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.PilulierApplication
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.Fiche
import com.rachk02.pilulier.domaine.Fiches
import com.rachk02.pilulier.domaine.Repertoire
import com.rachk02.pilulier.domaine.Specialite
import com.rachk02.pilulier.domaine.dateDeLaBase
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.BoutonDiscret
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.suivi.Envois
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import java.time.LocalDate

/*
 * La fiche d'un médicament reconnu dans la base publique : ce qu'elle en dit, daté et sourcé. Elle ne
 * conseille rien ; une rupture, un arrêt de vente ou une information de sécurité renvoient au pharmacien ou
 * au médecin, et le lien mène à la page de l'ANSM ou de la HAS, ouverte seulement si l'on touche.
 */

private const val MEMBRES_MONTRES = 6

@Composable
fun FicheBase(s: Specialite, repertoire: Repertoire, cip13: String?) {
    val context = LocalContext.current
    val application = context.applicationContext as PilulierApplication
    var fiches by remember { mutableStateOf<Fiches?>(null) }
    LaunchedEffect(Unit) { fiches = application.fiches.await() }
    val lesFiches = fiches ?: return
    val fiche = remember(s.cis, lesFiches) { lesFiches.de(s.cis, LocalDate.now()) }
    val ouvrir = { lien: String -> Envois.ouvrirPage(context, lien); Unit }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MicroLibelle(stringResource(R.string.fiche_titre))

        if (!s.commercialisee) Bandeau(
            stringResource(R.string.fiche_plus_vendu),
            stringResource(R.string.fiche_plus_vendu_detail, listOf(s.etat, s.statutAmm).filter { it.isNotBlank() }.joinToString(", "),
                repertoire.majs["CIS_bdpm.txt"].orEmpty()),
        )
        fiche.disponibilites.filter { it.cip13.isEmpty() || it.cip13 == cip13 || cip13 == null }.forEach { d ->
            Bandeau(
                d.libelle,
                stringResource(R.string.fiche_dispo_detail, dateDeLaBase(d.debut), dateDeLaBase(d.miseAJour)) +
                    (if (d.cip13.isNotEmpty()) "\n" + stringResource(R.string.fiche_dispo_boite,
                        repertoire.presentations(s).firstOrNull { it.cip13 == d.cip13 }?.libelle ?: d.cip13) else "") +
                    (if (d.remise.isNotBlank()) "\n" + stringResource(R.string.fiche_dispo_remise, dateDeLaBase(d.remise)) else ""),
                grave = d.alerte, icone = if (d.alerte) R.drawable.ic_alerte else R.drawable.ic_info,
                action = d.lien.takeIf { it.isNotBlank() }?.let { stringResource(R.string.fiche_lire) },
                surAction = { ouvrir(d.lien) },
            )
        }
        /* Les informations de sécurité s'accumulent (une par point de situation) : la plus récente seule,
           les autres et le détail de la fiche sur demande, pour que le formulaire reste court. */
        var deplie by remember(s.cis) { mutableStateOf(false) }
        val infos = fiche.infos.sortedByDescending { it.debut }
        (if (deplie) infos else infos.take(1)).forEach { i ->
            Bandeau(
                stringResource(R.string.fiche_info_securite), i.texte + "\n" +
                    stringResource(R.string.fiche_info_depuis, dateDeLaBase(i.debut)),
                icone = R.drawable.ic_info,
                action = i.lien.takeIf { it.isNotBlank() }?.let { stringResource(R.string.fiche_lire) },
                surAction = { ouvrir(i.lien) },
            )
        }
        if (fiche.surveillanceRenforcee) Bandeau(
            stringResource(R.string.fiche_surveillance), stringResource(R.string.fiche_surveillance_detail), icone = R.drawable.ic_info,
        )
        if (!deplie) {
            BoutonDiscret(
                if (infos.size > 1) pluralStringResource(R.plurals.fiche_voir_tout, infos.size - 1, infos.size - 1)
                else stringResource(R.string.fiche_voir),
                { deplie = true },
            )
            return@Column
        }

        Column(Modifier.fillMaxWidth().cadre().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s.denomination, style = MaterialTheme.typography.bodyLarge)
            if (s.homeopathie) Text(stringResource(R.string.fiche_homeopathie), style = MaterialTheme.typography.bodySmall)
            Ligne(stringResource(R.string.fiche_laboratoire), fiche.titulaires)
            Ligne(stringResource(R.string.fiche_autorisation), listOf(
                fiche.dateAmm.takeIf { it.isNotBlank() }?.let { stringResource(R.string.fiche_depuis, it) },
                s.statutAmm.takeIf { it.isNotBlank() && it != "Autorisation active" },
            ).filterNotNull().joinToString(", "))
            Ligne(stringResource(R.string.fiche_delivrance), fiche.conditions.joinToString("\n"))
            Boites(s, repertoire, lesFiches, cip13)
            Generiques(fiche, repertoire)
            fiche.smr?.let { h ->
                Ligne(stringResource(R.string.fiche_smr), stringResource(R.string.fiche_smr_valeur, h.valeur, dateDeLaBase(h.date)))
                if (h.lien.isNotBlank()) BoutonDiscret(stringResource(R.string.fiche_lire_has), { ouvrir(h.lien) })
            }
            if (fiche.interetMajeur) Ligne(stringResource(R.string.fiche_mitm),
                listOfNotNull(stringResource(R.string.fiche_mitm_oui), fiche.atc?.let { stringResource(R.string.fiche_atc, it) }).joinToString("\n"))
        }
        Text(
            stringResource(R.string.fiche_source, (repertoire.majs + lesFiches.majs).values
                .minByOrNull { it.split('/').reversed().joinToString("") }.orEmpty()),
            style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere,
        )
    }
}

@Composable
private fun Ligne(libelle: String, valeur: String) {
    if (valeur.isBlank()) return
    Column {
        MicroLibelle(libelle)
        Text(valeur, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Les boîtes, avec leur remboursement et leur prix ; celle du code-barres, si on l'a, seule. */
@Composable
private fun Boites(s: Specialite, repertoire: Repertoire, fiches: Fiches, cip13: String?) {
    val boites = repertoire.presentations(s).filter { cip13 == null || it.cip13 == cip13 }
        .mapNotNull { p -> fiches.boite(p.cip13)?.let { p to it } }
        .filter { (_, d) -> !d.etat.contains("arrêt", ignoreCase = true) || cip13 != null }
    if (boites.isEmpty()) return
    Filet()
    MicroLibelle(stringResource(R.string.fiche_boites))
    boites.forEach { (p, d) ->
        val details = listOfNotNull(
            d.taux.takeIf { it.isNotBlank() }?.let { stringResource(R.string.fiche_rembourse, it) }
                ?: stringResource(R.string.fiche_non_rembourse),
            d.prix.takeIf { it.isNotBlank() }?.let { stringResource(R.string.fiche_prix, it) },
            d.etat.takeIf { it.contains("arrêt", ignoreCase = true) },
        )
        Column {
            Text(p.libelle, style = MaterialTheme.typography.bodyMedium)
            Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                color = LocalCouleursStatut.current.repere)
        }
    }
}

@Composable
private fun Generiques(fiche: Fiche, repertoire: Repertoire) {
    val groupe = fiche.groupe ?: return
    Filet()
    MicroLibelle(stringResource(R.string.fiche_generiques))
    val type = when (fiche.type) {
        "0" -> stringResource(R.string.fiche_princeps)
        "1" -> stringResource(R.string.fiche_generique)
        "2" -> stringResource(R.string.fiche_generique_complementaire)
        "4" -> stringResource(R.string.fiche_generique_substituable)
        else -> null
    }
    type?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    Text(stringResource(R.string.fiche_groupe, groupe), style = MaterialTheme.typography.bodySmall)
    /* Les autres membres encore vendus, le médicament d'origine en tête. */
    val autres = fiche.membres.sortedBy { it.second != "0" }
        .mapNotNull { (cis, _) -> repertoire.specialite(cis)?.takeIf { it.commercialisee } }
    if (autres.isNotEmpty()) Text(
        autres.take(MEMBRES_MONTRES).joinToString("\n") { it.denomination } +
            if (autres.size > MEMBRES_MONTRES) "\n" + stringResource(R.string.fiche_et_autres, autres.size - MEMBRES_MONTRES) else "",
        style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere,
    )
    Text(stringResource(R.string.fiche_generiques_aide), style = MaterialTheme.typography.bodySmall)
}
