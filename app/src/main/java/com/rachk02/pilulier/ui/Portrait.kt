package com.rachk02.pilulier.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.rachk02.pilulier.PilulierApplication
import com.rachk02.pilulier.domaine.Trait
import com.rachk02.pilulier.domaine.graineDe
import com.rachk02.pilulier.domaine.initiales
import com.rachk02.pilulier.domaine.visage
import com.rachk02.pilulier.donnees.Profil
import com.rachk02.pilulier.ui.theme.Mono
import com.rachk02.pilulier.ui.theme.Planche
import com.rachk02.pilulier.ui.traitement.imageDe
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * Le portrait d'un profil (avatars.js, avatarMarkup) : une photo, des initiales, ou le visage griffonné
 * de sa graine, tracé à l'encre du thème sur le papier.
 */

/** L'âge en années, pour infléchir le visage comme l'ancien (365,25 jours par an). */
fun ageDe(naissance: LocalDate?): Int? =
    naissance?.let { (ChronoUnit.DAYS.between(it, LocalDate.now()) / 365.25).toInt() }

@Composable
fun Portrait(p: Profil, taille: Dp, modifier: Modifier = Modifier) {
    val forme = MaterialTheme.shapes.small
    val base = modifier.size(taille).clip(forme).background(MaterialTheme.colorScheme.surfaceContainerHigh, forme)
        .border(Planche.filet, MaterialTheme.colorScheme.outline, forme).semantics { contentDescription = p.nom }
    when (p.avatarType) {
        "photo" -> {
            val fichier = (LocalContext.current.applicationContext as PilulierApplication).depot.photos?.fichier(p.avatarValeur)
            val image = imageDe(fichier)
            Box(base) { image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
        }
        "initials" -> Box(base, contentAlignment = Alignment.Center) {
            val ini = initiales(p.nom)
            Text(ini, fontFamily = Mono, fontWeight = FontWeight.Bold,
                fontSize = (taille.value * (if (ini.length > 2) .26f else .34f)).sp, color = MaterialTheme.colorScheme.onSurface)
        }
        else -> {
            val traits = remember(p.avatarType, p.avatarValeur, p.nom, p.sexe, p.naissance) {
                visage(graineDe(p.avatarType, p.avatarValeur, p.nom), p.sexe.ifEmpty { null }, ageDe(p.naissance))
            }
            Visage(traits, base)
        }
    }
}

/** Une vignette de la planche de contact : le visage d'une graine. */
@Composable
fun PortraitGraine(graine: Int, sexe: String?, age: Int?, taille: Dp, modifier: Modifier = Modifier) {
    val forme = MaterialTheme.shapes.small
    val traits = remember(graine, sexe, age) { visage(graine, sexe, age) }
    /* Sans taille donnée, la vignette prend la place que lui fait sa rangée. */
    val m = if (taille == Dp.Unspecified) modifier else modifier.size(taille)
    Visage(traits, m.clip(forme).background(MaterialTheme.colorScheme.surfaceContainerHigh, forme))
}

@Composable
private fun Visage(traits: List<Trait>, modifier: Modifier) {
    val encre = MaterialTheme.colorScheme.onSurface
    /* La peau et le vêtement : deux aplats posés sous les traits, tirés de la forme même du dessin (le
       contour de la tête, la ligne des épaules). Aucun tirage de plus : le visage reste celui de sa graine. */
    val peau = MaterialTheme.colorScheme.surfaceContainerLowest
    val habit = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f)
    Canvas(modifier) {
        val k = size.minDimension / 100f
        fun chemin(t: Trait, fermer: Boolean) = Path().apply {
            t.points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x.toFloat() * k, y.toFloat() * k) else lineTo(x.toFloat() * k, y.toFloat() * k) }
            if (fermer) close()
        }
        if (traits.size > 4) {
            drawPath(chemin(traits[traits.size - 2], true), habit)
            drawPath(chemin(traits[0], true), peau)
        }
        for (t in traits) {
            if (t.points.isEmpty()) continue
            val chemin = Path().apply {
                t.points.forEachIndexed { i, (x, y) ->
                    val o = Offset(x.toFloat() * k, y.toFloat() * k)
                    if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
                }
                if (t.ferme) close()
            }
            drawPath(chemin, encre.copy(alpha = t.opacite.toFloat()),
                style = Stroke(t.epaisseur.toFloat() * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
