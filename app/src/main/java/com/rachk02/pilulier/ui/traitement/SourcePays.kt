package com.rachk02.pilulier.ui.traitement

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.nomDuPays
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut

/*
 * La source des médicaments d'un autre pays, telle que sa licence demande de l'afficher là où ses médicaments le sont :
 * pour la Belgique (contrat de réutilisation SAM), la source, la version de SAMv2, la date des données, la
 * mention « non officielle » et les logos des quatre gestionnaires.
 */

/** Les logos connus de l'application, par le nom que leur donne l'en-tête du fichier d'un pays. */
private val LOGOS = mapOf(
    "afmps" to (R.drawable.logo_afmps to "AFMPS"),
    "cbip" to (R.drawable.logo_cbip to "CBIP"),
    "inami" to (R.drawable.logo_inami to "INAMI"),
    "spf_economie" to (R.drawable.logo_spf_economie to "SPF Économie"),
)

/** « source, version » : la version n'existe que lorsque la licence demande de la citer. */
fun sourceDe(infos: Map<String, String>, defaut: String = ""): String =
    listOfNotNull(infos["source"]?.takeIf { it.isNotBlank() } ?: defaut.takeIf { it.isNotBlank() }, infos["version"])
        .joinToString(", ")

/** Vrai quand la licence du pays demande d'afficher sa source avec chaque médicament proposé. */
fun mentionExigee(infos: Map<String, String>?): Boolean = infos?.get("logos") != null

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogosSource(logos: String, modifier: Modifier = Modifier) {
    val connus = logos.split(' ').mapNotNull { LOGOS[it] }
    if (connus.isEmpty()) return
    /* Sur fond blanc, pour lequel ces logos sont dessinés, y compris en thème sombre. */
    FlowRow(
        modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color.White).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        connus.forEach { (image, nom) -> Image(painterResource(image), contentDescription = nom, Modifier.height(36.dp)) }
    }
}

/** Avertissement et logos exigés par une licence ; rien pour un pays qui n'en demande pas. */
@Composable
fun MentionsLicence(infos: Map<String, String>, modifier: Modifier = Modifier) {
    if (!mentionExigee(infos)) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        infos["avertissement"]?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere)
        }
        LogosSource(infos.getValue("logos"))
    }
}

/** Sous un médicament étranger choisi (conseil compris) ou sous des suggestions d'un pays qui l'exige. */
@Composable
fun SourcePays(code: String, infos: Map<String, String>, defaut: String = "", conseil: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(if (conseil) R.string.repertoire_source_pays else R.string.repertoire_source_pays_court,
                nomDuPays(code), sourceDe(infos, defaut), infos["maj"].orEmpty()),
            style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere,
        )
        MentionsLicence(infos)
    }
}
