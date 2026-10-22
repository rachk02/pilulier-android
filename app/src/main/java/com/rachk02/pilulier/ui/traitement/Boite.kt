package com.rachk02.pilulier.ui.traitement

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.EtatPeremption
import com.rachk02.pilulier.domaine.NiveauPeremption
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/* Les morceaux d'écran de la boîte : photo, tuile de prise de vue, loupe, état de péremption. */

/** La photo d'une boîte, décodée hors du fil de l'écran ; rien tant qu'elle n'est pas prête. */
@Composable
fun imageDe(fichier: File?): ImageBitmap? {
    val image by produceState<ImageBitmap?>(null, fichier) {
        value = fichier?.let { f ->
            withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull() }
        }
    }
    return image
}

/**
 * La photo de la boîte, entière, au moment de la prise : il y a six boîtes sur la table et il faut prendre
 * la bonne. Rien tant qu'elle n'est pas chargée, rien s'il n'y en a pas.
 */
@Composable
fun PhotoBoite(fichier: File?, description: String, modifier: Modifier = Modifier, ouvrir: (() -> Unit)? = null) {
    val image = imageDe(fichier) ?: return
    val m = modifier.cadre().clipToBounds()
    Image(image, description, if (ouvrir != null) m.clickable(onClick = ouvrir) else m, contentScale = ContentScale.Fit)
}

/** Une case « Face avant » / « Face arrière » : la photo si elle existe, sinon l'appareil et ce qu'on y lit. */
@Composable
fun TuilePhoto(titre: String, aide: String, fichier: File?, modifier: Modifier, ouvrir: () -> Unit) {
    val repere = LocalCouleursStatut.current.repere
    val image = imageDe(fichier)
    Box(
        modifier.aspectRatio(4f / 3f).cadre().clipToBounds().clickable(onClick = ouvrir),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(image, titre, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Text(
                titre, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)).padding(6.dp),
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(8.dp)) {
                Icon(painterResource(R.drawable.ic_appareil), null, Modifier.size(28.dp))
                Text(titre, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                Text(aide, style = MaterialTheme.typography.bodySmall, color = repere, textAlign = TextAlign.Center)
            }
        }
    }
}

/** La loupe : la photo en grand, à faire glisser et grossir, pour recopier le petit texte. */
@Composable
fun Loupe(fichier: File, fermer: () -> Unit) {
    val image = imageDe(fichier)
    var zoom by remember { mutableFloatStateOf(2.4f) }
    var decalage by remember { mutableStateOf(Offset.Zero) }
    val geste = rememberTransformableState { z, d, _ ->
        zoom = (zoom * z).coerceIn(1f, 6f)
        decalage += d
    }
    Dialog(fermer, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MicroLibelle(stringResource(R.string.loupe_titre))
            Text(stringResource(R.string.loupe_aide), style = MaterialTheme.typography.bodySmall,
                color = LocalCouleursStatut.current.repere)
            Box(
                Modifier.weight(1f).fillMaxWidth().border(Planche.filet, MaterialTheme.colorScheme.outline)
                    .clipToBounds().transformable(geste),
                contentAlignment = Alignment.Center,
            ) {
                image?.let {
                    Image(it, null, Modifier.fillMaxSize().graphicsLayer {
                        scaleX = zoom; scaleY = zoom; translationX = decalage.x; translationY = decalage.y
                    }, contentScale = ContentScale.Fit)
                }
            }
            /* Des boutons en plus du pincement : deux doigts ne sont pas un geste évident pour tout le monde. */
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BoutonSecondaire(stringResource(R.string.loupe_moins), { zoom = (zoom - 0.6f).coerceAtLeast(1f) }, Modifier.weight(1f))
                BoutonSecondaire(stringResource(R.string.loupe_plus), { zoom = (zoom + 0.6f).coerceAtMost(6f) }, Modifier.weight(1f))
            }
            BoutonPrincipal(stringResource(R.string.fermer), fermer, Modifier.fillMaxWidth())
        }
    }
}

/** « périme dans 15 mois », « périmé depuis 3 jours ». */
@Composable
fun libellePeremption(e: EtatPeremption): String = when {
    e.niveau == NiveauPeremption.PERIME -> pluralStringResource(R.plurals.perime_depuis, (-e.jours).toInt(), (-e.jours).toInt())
    e.niveau == NiveauPeremption.BIENTOT -> pluralStringResource(R.plurals.perime_dans_jours, e.jours.toInt(), e.jours.toInt())
    else -> stringResource(R.string.perime_dans_mois, Math.round(e.jours / 30.0).toInt())
}
