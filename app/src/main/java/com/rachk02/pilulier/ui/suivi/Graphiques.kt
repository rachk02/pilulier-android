package com.rachk02.pilulier.ui.suivi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.domaine.JourObservance
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.capitales
import com.rachk02.pilulier.ui.espace
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import kotlin.math.max
import kotlin.math.min

/*
 * Les graphiques (charts.js de l'ancien). Trois règles reprises telles quelles : la hachure remplace
 * tout dégradé, chaque point mesuré est marqué (une courbe qui passe à côté de ses points ment), et
 * aucune courbe en dessous de trois relevés (elle donnerait l'illusion d'une tendance).
 */

/**
 * L'anatomie commune d'une carte (suivi.js, chartCard) : micro-libellé et période, chiffre en grand,
 * le dessin, deux faits en pied. Une page de graphiques se lit alors comme un tableau de bord.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CarteGraphique(
    libelle: String,
    periode: String,
    valeur: String? = null,
    unite: String? = null,
    gauche: String? = null,
    droite: String? = null,
    dessin: @Composable () -> Unit,
) {
    val repere = LocalCouleursStatut.current.repere
    Column(Modifier.fillMaxWidth().cadre().padding(20.dp)) {
        /* En deux morceaux qui passent à la ligne : côte à côte en grand texte, l'un écrase l'autre. */
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically) {
            Text(libelle.capitales(), style = MaterialTheme.typography.labelLarge.espace(), modifier = Modifier.padding(end = 12.dp))
            MicroLibelle(periode)
        }
        if (valeur != null) {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.Bottom) {
                Text(valeur, style = MaterialTheme.typography.displayMedium)
                if (unite != null) {
                    Spacer(Modifier.width(10.dp))
                    MicroLibelle(unite, Modifier.padding(bottom = 10.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        dessin()
        if (gauche != null || droite != null) {
            Filet(Modifier.padding(top = 16.dp, bottom = 12.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(gauche.orEmpty(), style = MaterialTheme.typography.bodySmall, color = repere, modifier = Modifier.padding(end = 12.dp))
                Text(droite.orEmpty(), style = MaterialTheme.typography.bodySmall, color = repere)
            }
        }
    }
}

/** Des diagonales serrées, bornées par le chemin : la matière de la planche. */
fun DrawScope.hachurer(chemin: Path, couleur: Color, pas: Float = 5.dp.toPx(), epaisseur: Float = 1.dp.toPx()) {
    val b = chemin.getBounds()
    clipPath(chemin) {
        var x = b.left - b.height
        while (x < b.right) {
            drawLine(couleur, Offset(x, b.bottom), Offset(x + b.height, b.top), epaisseur)
            x += pas
        }
    }
}

/*
 * Une gélule par jour : son contour dit ce qui était prévu, son remplissage hachuré ce qui a été pris.
 * On lit la semaine sans chercher l'axe. Un jour sans rien de prévu reste au trait léger.
 */
@Composable
fun Gelules(serie: List<JourObservance>, description: String, hauteur: Dp = 150.dp) {
    val encre = MaterialTheme.colorScheme.onSurface
    val leger = MaterialTheme.colorScheme.outline
    Canvas(Modifier.fillMaxWidth().height(hauteur).semantics { contentDescription = description }) {
        val n = max(1, serie.size)
        val pas = size.width / n
        val largeur = min(pas * 0.55f, 26.dp.toPx())
        val trait = if (n > 30) 1.dp.toPx() else 1.5.dp.toPx()
        val bas = size.height - 2.dp.toPx()
        serie.forEachIndexed { i, j ->
            val x = i * pas + (pas - largeur) / 2
            val rayon = CornerRadius(largeur / 2, largeur / 2)
            val corps = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(x, 0f, x + largeur, bas), rayon)) }
            val taux = j.taux
            if (taux != null && taux > 0) {
                val haut = bas - bas * taux / 100f
                val plein = Path().apply { addRect(Rect(x, haut, x + largeur, bas)) }
                val rempli = Path().apply { op(corps, plein, androidx.compose.ui.graphics.PathOperation.Intersect) }
                hachurer(rempli, encre, pas = 3.dp.toPx())
            }
            drawPath(corps, if (j.prevues == 0) leger.copy(alpha = 0.5f) else if (taux == null) leger else encre, style = Stroke(trait))
        }
        drawLine(encre, Offset(0f, size.height - trait / 2), Offset(size.width, size.height - trait / 2), trait)
    }
}

/* L'anneau fendu : plein = validées, hachuré = oubliées, vide = sautées. La fente sépare mieux que la
   couleur, et la planche n'a qu'une encre. Il reste là même vide : un cadran qui disparaît ne se lit pas. */
@Composable
fun AnneauFendu(prises: Int, oubliees: Int, sautees: Int, description: String, taille: Dp = 132.dp) {
    val encre = MaterialTheme.colorScheme.onSurface
    val leger = MaterialTheme.colorScheme.outline
    Canvas(Modifier.size(taille).semantics { contentDescription = description }) {
        val epaisseur = size.minDimension * 0.16f
        val r = size.minDimension / 2 - epaisseur / 2 - 2.dp.toPx()
        val centre = Offset(size.width / 2, size.height / 2)
        val total = prises + oubliees + sautees
        val boite = Rect(centre.x - r, centre.y - r, centre.x + r, centre.y + r)
        if (total == 0) {
            drawCircle(leger, r, centre, style = Stroke(1.5.dp.toPx()))
            return@Canvas
        }
        val fente = if (listOf(prises, oubliees, sautees).count { it > 0 } > 1) 6f else 0f
        var debut = -90f
        for ((n, matiere) in listOf(prises to 0, oubliees to 1, sautees to 2)) {
            if (n == 0) continue
            val angle = 360f * n / total - fente
            val anneau = Path().apply {
                arcTo(boite.inflate(epaisseur / 2), debut, angle, true)
                arcTo(boite.deflate(epaisseur / 2), debut + angle, -angle, false)
                close()
            }
            when (matiere) {
                0 -> drawPath(anneau, encre)
                1 -> hachurer(anneau, encre, pas = 4.dp.toPx())
            }
            drawPath(anneau, encre, style = Stroke(1.5.dp.toPx()))
            debut += angle + fente
        }
    }
}

/** Un point mesuré : x et y dans leur unité, plein pour le dernier relevé. */
data class Point(val x: Double, val y: Double, val plein: Boolean = false)

/*
 * Le nuage : un nœud par relevé, une zone de repère hachurée (l'heure prévue à un quart d'heure près, ou
 * la tension habituelle). Les bornes s'élargissent pour que rien ne sorte du cadre.
 */
@Composable
fun Nuage(
    points: List<Point>, zoneX: ClosedRange<Double>, zoneY: ClosedRange<Double>, description: String,
    hauteur: Dp = 190.dp,
) {
    val encre = MaterialTheme.colorScheme.onSurface
    val leger = MaterialTheme.colorScheme.outline
    val papier = MaterialTheme.colorScheme.surfaceContainer
    Canvas(Modifier.fillMaxWidth().height(hauteur).semantics { contentDescription = description }) {
        /* Une marge d'un quart de la zone autour d'elle et des points : la zone reste au milieu, lisible. */
        val mx = (zoneX.endInclusive - zoneX.start) / 4; val my = (zoneY.endInclusive - zoneY.start) / 4
        val minX = min(zoneX.start, points.minOf { it.x }) - mx; val maxX = max(zoneX.endInclusive, points.maxOf { it.x }) + mx
        val minY = min(zoneY.start, points.minOf { it.y }) - my; val maxY = max(zoneY.endInclusive, points.maxOf { it.y }) + my
        val m = 12.dp.toPx()
        fun px(x: Double) = (m + (x - minX) / (maxX - minX).coerceAtLeast(1e-9) * (size.width - 2 * m)).toFloat()
        fun py(y: Double) = (size.height - m - (y - minY) / (maxY - minY).coerceAtLeast(1e-9) * (size.height - 2 * m)).toFloat()
        val zone = Path().apply { addRect(Rect(px(zoneX.start), py(zoneY.endInclusive), px(zoneX.endInclusive), py(zoneY.start))) }
        hachurer(zone, leger)
        drawPath(zone, leger, style = Stroke(1.dp.toPx()))
        drawLine(encre, Offset(m / 2, m / 2), Offset(m / 2, size.height - m / 2), 1.5.dp.toPx())
        drawLine(encre, Offset(m / 2, size.height - m / 2), Offset(size.width, size.height - m / 2), 1.5.dp.toPx())
        val r = 5.dp.toPx()
        for (p in points) {
            val c = Offset(px(p.x), py(p.y))
            drawCircle(if (p.plein) encre else papier, r, c)
            drawCircle(encre, r, c, style = Stroke(1.5.dp.toPx()))
        }
    }
}

/*
 * La courbe : une ou deux séries (la haute et la basse), chaque point marqué, la bande entre les deux
 * hachurée. Le trait est droit d'un point à l'autre : une courbe lissée inventerait des valeurs.
 */
@Composable
fun Courbe(series: List<List<Double>>, description: String, hauteur: Dp = 150.dp, limites: List<Double> = emptyList()) {
    val encre = MaterialTheme.colorScheme.onSurface
    val alerte = MaterialTheme.colorScheme.error
    val leger = MaterialTheme.colorScheme.outline
    val papier = MaterialTheme.colorScheme.surfaceContainer
    Canvas(Modifier.fillMaxWidth().height(hauteur).semantics { contentDescription = description }) {
        val toutes = series.flatten() + limites
        val bas = toutes.min(); val haut = toutes.max()
        val marge = (haut - bas).coerceAtLeast(1.0) * 0.1
        val m = 8.dp.toPx()
        val n = series.maxOf { it.size }
        fun px(i: Int) = m + i * (size.width - 2 * m) / max(1, n - 1)
        fun py(v: Double) = (size.height - m - (v - bas + marge) / (haut - bas + 2 * marge) * (size.height - 2 * m)).toFloat()
        if (series.size == 2) {
            val bande = Path().apply {
                series[0].forEachIndexed { i, v -> if (i == 0) moveTo(px(i), py(v)) else lineTo(px(i), py(v)) }
                for (i in series[1].indices.reversed()) lineTo(px(i), py(series[1][i]))
                close()
            }
            hachurer(bande, leger)
        }
        for (y in listOf(0f, 0.5f, 1f)) {
            val yy = m + y * (size.height - 2 * m)
            drawLine(leger, Offset(0f, yy), Offset(size.width, yy), 1.dp.toPx())
        }
        /* Les seuils fixés : un pointillé, pour ne pas les confondre avec une mesure. */
        for (l in limites) {
            drawLine(alerte, Offset(0f, py(l)), Offset(size.width, py(l)), 1.5.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())))
        }
        series.forEachIndexed { s, serie ->
            val trait = if (s == 0) 2.5.dp.toPx() else 1.5.dp.toPx()
            val ligne = Path().apply { serie.forEachIndexed { i, v -> if (i == 0) moveTo(px(i), py(v)) else lineTo(px(i), py(v)) } }
            drawPath(ligne, encre, style = Stroke(trait, cap = StrokeCap.Round))
            serie.forEachIndexed { i, v ->
                drawCircle(papier, 4.dp.toPx(), Offset(px(i), py(v)))
                drawCircle(encre, 4.dp.toPx(), Offset(px(i), py(v)), style = Stroke(1.5.dp.toPx()))
            }
        }
    }
}

/** Le fil : la même mesure sur ses derniers relevés, en une ligne. Un chiffre seul ne dit pas s'il monte. */
@Composable
fun Fil(valeurs: List<Double>, modifier: Modifier = Modifier) {
    val encre = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.width(92.dp).height(26.dp)) {
        val bas = valeurs.min(); val haut = valeurs.max()
        fun px(i: Int) = i * size.width / max(1, valeurs.size - 1)
        fun py(v: Double) = (size.height - 2 - (v - bas) / (haut - bas).coerceAtLeast(1e-9) * (size.height - 4)).toFloat()
        val ligne = Path().apply { valeurs.forEachIndexed { i, v -> if (i == 0) moveTo(px(i), py(v)) else lineTo(px(i), py(v)) } }
        drawPath(ligne, encre, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(encre, 3.dp.toPx(), Offset(px(valeurs.lastIndex), py(valeurs.last())))
    }
}

/* Les quatre marques de statut dessinées (icons.js : markTaken, markMissed, markSkipped, markDue), pour
   l'aperçu du bulletin : le texte envoyé garde ses caractères, l'écran trace de vraies cases. */
@Composable
fun MarqueDessinee(statut: com.rachk02.pilulier.domaine.Statut, taille: Dp = 18.dp) {
    val encre = MaterialTheme.colorScheme.onSurface
    /* La coche d'une case pleine se trace dans la couleur du papier, quel que soit le thème. */
    val papier = MaterialTheme.colorScheme.surface
    Box(Modifier.size(taille)) {
        Canvas(Modifier.size(taille)) {
            val e = 1.6.dp.toPx()
            val boite = Rect(e, e, size.width - e, size.height - e)
            val cadre = Path().apply { addRect(boite) }
            when (statut) {
                com.rachk02.pilulier.domaine.Statut.PRIS -> {
                    drawPath(cadre, encre)
                    val c = Path().apply {
                        moveTo(size.width * 0.25f, size.height * 0.52f); lineTo(size.width * 0.43f, size.height * 0.7f)
                        lineTo(size.width * 0.76f, size.height * 0.3f)
                    }
                    drawPath(c, papier, style = Stroke(e * 1.2f, cap = StrokeCap.Round))
                }
                com.rachk02.pilulier.domaine.Statut.EN_RETARD -> {
                    drawPath(cadre, encre, style = Stroke(e * 1.4f))
                    drawLine(encre, Offset(boite.left, boite.top), Offset(boite.right, boite.bottom), e * 1.4f)
                    drawLine(encre, Offset(boite.right, boite.top), Offset(boite.left, boite.bottom), e * 1.4f)
                }
                com.rachk02.pilulier.domaine.Statut.SAUTE -> {
                    hachurer(cadre, encre, pas = 3.dp.toPx())
                    drawPath(cadre, encre, style = Stroke(e))
                }
                else -> drawPath(cadre, encre.copy(alpha = 0.6f), style = Stroke(e * 0.8f))
            }
        }
    }
}
