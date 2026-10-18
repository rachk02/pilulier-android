package com.rachk02.pilulier.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.dateLongue
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/** Les micro-libellés de l'ancien : petites capitales espacées. */
@Composable
fun MicroLibelle(texte: String, modifier: Modifier = Modifier, couleur: Color = Color.Unspecified) {
    Text(
        texte.uppercase(), modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = if (couleur == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else couleur,
    )
}

/** Un encadré d'alerte : un filet d'accent et un fond léger, jamais un aplat rouge. */
@Composable
fun Bandeau(
    titre: String,
    detail: String?,
    modifier: Modifier = Modifier,
    grave: Boolean = false,
    @DrawableRes icone: Int = R.drawable.ic_alerte,
    action: String? = null,
    surAction: () -> Unit = {},
) {
    val accent = if (grave) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.14f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icone), null, tint = accent, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(titre, style = MaterialTheme.typography.titleSmall)
                detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            action?.let { TextButton(onClick = surAction) { Text(it) } }
        }
    }
}

@Composable
fun EtatVide(titre: String, detail: String, action: String? = null, surAction: () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(titre, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(detail, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) {
            Spacer(Modifier.height(8.dp))
            Button(onClick = surAction, modifier = Modifier.height(56.dp)) {
                Icon(painterResource(R.drawable.ic_ajouter), null)
                Spacer(Modifier.size(8.dp))
                Text(action)
            }
        }
    }
}

/** « Aujourd'hui », « Demain », « Hier », sinon la date longue (util.js, relDay). */
@Composable
fun jourRelatif(d: LocalDate, aujourdhui: LocalDate): String = when (ChronoUnit.DAYS.between(aujourdhui, d)) {
    0L -> stringResource(R.string.jour_aujourdhui)
    1L -> stringResource(R.string.jour_demain)
    -1L -> stringResource(R.string.jour_hier)
    else -> dateLongue(d)
}

/** « dans 12 min », « il y a 3 h » (util.js, relTime). */
@Composable
fun dureeRelative(cible: LocalDateTime, maintenant: LocalDateTime): String {
    val m = ChronoUnit.MINUTES.between(maintenant, cible).toInt()
    val a = abs(m)
    if (a < 1) return stringResource(R.string.a_l_instant)
    val txt = when {
        a < 60 -> stringResource(R.string.duree_min, a)
        a < 1440 -> if (a % 60 != 0) stringResource(R.string.duree_h_min, a / 60, a % 60)
        else stringResource(R.string.duree_h, a / 60)
        else -> stringResource(R.string.duree_j, (a / 1440.0).roundToInt())
    }
    return if (m > 0) stringResource(R.string.dans, txt) else stringResource(R.string.il_y_a, txt)
}
