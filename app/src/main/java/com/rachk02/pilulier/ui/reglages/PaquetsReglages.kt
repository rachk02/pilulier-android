package com.rachk02.pilulier.ui.reglages

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.rachk02.pilulier.PilulierApplication
import com.rachk02.pilulier.R
import com.rachk02.pilulier.reseau.Paquets
import com.rachk02.pilulier.ui.Confirmation
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.LigneReglage
import com.rachk02.pilulier.ui.Message
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.theme.Planche
import com.rachk02.pilulier.ui.traitement.MentionsLicence
import com.rachk02.pilulier.ui.traitement.sourceDe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Les médicaments d'autres pays : ceux installés (toucher pour retirer), puis « Ajouter un pays », qui ne
 * va chercher la liste sur le site qu'à l'appui. Chaque téléchargement est un geste de l'utilisateur.
 */
@Composable
fun SectionPaquets(vm: PilulierViewModel) {
    val c = LocalContext.current
    val application = c.applicationContext as PilulierApplication
    val portee = rememberCoroutineScope()
    var installes by remember { mutableStateOf(Paquets.installes(c)) }
    var offres by remember { mutableStateOf<List<Paquets.Offre>?>(null) }
    var cherche by remember { mutableStateOf(false) }
    var enCours by remember { mutableStateOf<String?>(null) }
    var aRetirer by remember { mutableStateOf<Paquets.Installe?>(null) }

    fun relire() { installes = Paquets.installes(c); application.oublierRepertoire() }

    installes.forEach { p ->
        LigneReglage(p.nom.ifBlank { p.code },
            stringResource(R.string.paquets_installe_detail, sourceDe(p.mentions, p.source), p.maj, p.licence),
            R.drawable.ic_boite, { aRetirer = p })
        MentionsLicence(p.mentions, Modifier.padding(start = Planche.marge, end = Planche.marge, bottom = 12.dp))
        Filet()
    }
    val proposees = offres?.filter { o -> installes.none { it.code == o.code } }
    if (proposees == null) {
        LigneReglage(stringResource(if (cherche) R.string.paquets_cherche else R.string.paquets_ajouter),
            stringResource(R.string.paquets_ajouter_detail), R.drawable.ic_telecharger, surClic = {
                if (cherche) return@LigneReglage
                cherche = true
                portee.launch {
                    when (val r = Paquets.offres()) {
                        is Paquets.Resultat.Ok -> offres = r.valeur
                        is Paquets.Resultat.Echec -> vm.annoncer(Message(texteLibre = r.raison))
                    }
                    cherche = false
                }
            })
    } else if (proposees.isEmpty()) {
        LigneReglage(stringResource(R.string.paquets_tous), icone = R.drawable.ic_info)
    } else proposees.forEachIndexed { i, o ->
        if (i > 0) Filet()
        LigneReglage(
            if (enCours == o.code) stringResource(R.string.paquets_installation) else o.nom,
            stringResource(R.string.paquets_offre, sourceDe(o.mentions, o.source), o.medicaments, Formatter.formatShortFileSize(c, o.octets)) +
                "\n" + o.licence + ", " + o.maj,
            R.drawable.ic_telecharger, surClic = {
                if (enCours != null) return@LigneReglage
                enCours = o.code
                portee.launch {
                    when (val r = Paquets.installer(c, o)) {
                        is Paquets.Resultat.Ok -> { relire(); vm.annoncer(Message(texteLibre = c.getString(R.string.paquets_installe, o.nom))) }
                        is Paquets.Resultat.Echec -> vm.annoncer(Message(texteLibre = r.raison))
                    }
                    enCours = null
                }
            })
        MentionsLicence(o.mentions, Modifier.padding(start = Planche.marge, end = Planche.marge, bottom = 12.dp))
    }

    aRetirer?.let { p ->
        Confirmation(
            c.getString(R.string.paquets_retirer, p.nom), stringResource(R.string.paquets_retirer_detail),
            stringResource(R.string.paquets_retirer, p.nom).removeSuffix(" ?"), danger = true,
            confirmer = {
                aRetirer = null
                portee.launch {
                    withContext(Dispatchers.IO) { Paquets.retirer(c, p.code) }
                    relire(); vm.annoncer(Message(texteLibre = c.getString(R.string.paquets_retire, p.nom)))
                }
            },
            annuler = { aRetirer = null },
        )
    }
}
