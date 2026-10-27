package com.rachk02.pilulier.ui.traitement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.nomDuPays
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut

/*
 * La source des médicaments d'un autre pays, en texte, là où ses médicaments sont proposés : pour la Belgique
 * (contrat de réutilisation SAM), la source, la version de SAMv2, la date des données et la mention « non
 * officielle ». Les logos des gestionnaires ne sont affichés que sur le site (décision de l'utilisateur du
 * 2026-10-27).
 */

/** « source, version » : la version n'existe que lorsque la licence demande de la citer. */
fun sourceDe(infos: Map<String, String>, defaut: String = ""): String =
    listOfNotNull(infos["source"]?.takeIf { it.isNotBlank() } ?: defaut.takeIf { it.isNotBlank() }, infos["version"])
        .joinToString(", ")

/** Vrai quand la licence du pays demande d'afficher sa source avec chaque médicament proposé. */
fun mentionExigee(infos: Map<String, String>?): Boolean = infos?.get("avertissement") != null

/** L'avertissement exigé par une licence ; rien pour un pays qui n'en demande pas. */
@Composable
fun MentionsLicence(infos: Map<String, String>, modifier: Modifier = Modifier) {
    val avertissement = infos["avertissement"] ?: return
    Text(avertissement, modifier, style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere)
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
