package com.rachk02.pilulier.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/*
 * Pas de couleurs dynamiques : le papier kaki est l'identité de l'application, et un contraste
 * maîtrisé compte plus qu'un accord avec le fond d'écran. Une planche se décrit par sa palette ; le
 * contraste renforcé de l'ancien (encre plus noire, filets plus marqués) n'en change que quelques
 * valeurs.
 */
private data class Palette(
    val papier: Color, val papierHaut: Color, val papierBas: Color, val papierTerne: Color,
    val encre: Color, val encre2: Color, val encre3: Color, val encreInverse: Color,
    val accent: Color, val accentEncre: Color, val ok: Color, val attention: Color,
    val filet: Color, val filetDiscret: Color, val filetAppuye: Color, val sombre: Boolean,
)

private val CLAIR = Palette(
    Papier, PapierHaut, PapierBas, PapierTerne, Encre, Encre2, Encre3, EncreInverse,
    Accent, AccentEncre, Ok, Attention, Filet, FiletDiscret, FiletAppuye, sombre = false,
)
private val SOMBRE = Palette(
    NuitPapier, NuitPapierHaut, NuitPapierBas, NuitPapierTerne, NuitEncre, NuitEncre2, NuitEncre3, NuitPapier,
    NuitAccent, NuitPapier, NuitOk, NuitAttention, NuitFilet, NuitFiletDiscret, NuitFiletAppuye, sombre = true,
)
private val CLAIR_CONTRASTE = CLAIR.copy(
    encre = Color(0xFF0C0B06), encre2 = Color(0xFF241F13), encre3 = Color(0xFF3D3826),
    filet = Color(0xFF5F593F), filetDiscret = Color(0xFF7B7454), filetAppuye = Color(0xFF33301F),
    papier = Color(0xFFD6CFA8), papierHaut = Color(0xFFDED7B3),
)
private val SOMBRE_CONTRASTE = SOMBRE.copy(
    encre = Color(0xFFF2ECD0), encre2 = Color(0xFFCEC6A2), encre3 = Color(0xFFA49C7C),
    filet = Color(0xFF776F52), filetDiscret = Color(0xFF5A5540),
)

private fun Palette.schema(): ColorScheme {
    val base = if (sombre) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = encre, onPrimary = encreInverse,
        primaryContainer = papierBas, onPrimaryContainer = encre,
        secondary = attention, onSecondary = accentEncre,
        secondaryContainer = papierTerne, onSecondaryContainer = encre,
        tertiary = ok, onTertiary = accentEncre,
        error = accent, onError = accentEncre,
        errorContainer = if (sombre) Color(0xFF4A2219) else Color(0xFFD9B79E), onErrorContainer = encre,
        background = papier, onBackground = encre,
        surface = papier, onSurface = encre,
        surfaceVariant = papierBas, onSurfaceVariant = encre2,
        surfaceContainerLowest = papierHaut, surfaceContainerLow = papierHaut,
        surfaceContainer = papierHaut, surfaceContainerHigh = papierBas,
        surfaceContainerHighest = papierTerne,
        outline = filet, outlineVariant = filetDiscret,
        inverseSurface = encre, inverseOnSurface = papier,
    )
}

/** Ce que Material n'a pas : pris (ok), attention, l'encre des repères et le filet appuyé. */
@Immutable
data class CouleursStatut(val ok: Color, val attention: Color, val repere: Color, val filetAppuye: Color)

val LocalCouleursStatut = staticCompositionLocalOf { CouleursStatut(Ok, Attention, Encre3, FiletAppuye) }

/** Le réglage « Taille du texte », gardé à part : une feuille ou un dialogue s'ouvre dans sa propre
    fenêtre, qui repart de la densité du système et doit le réappliquer (voir [Echelle]). */
val LocalEchelleTexte = staticCompositionLocalOf { 1f }

/** Un emplacement de dialogue, enveloppé dans [Echelle] : `text = echelle { ... }`. */
fun echelle(content: @Composable () -> Unit): @Composable () -> Unit = { Echelle(content) }

/** Réapplique la taille du texte de l'application dans une fenêtre à part (feuille, dialogue). */
@Composable
fun Echelle(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    val e = LocalEchelleTexte.current
    val systeme = androidx.compose.ui.platform.LocalConfiguration.current.fontScale
    /* Si la fenêtre a déjà l'échelle de l'application, on ne la multiplie pas une seconde fois. */
    val dejaAppliquee = kotlin.math.abs(d.fontScale - systeme * e) < 0.01f && e != 1f
    if (dejaAppliquee) content()
    else CompositionLocalProvider(LocalDensity provides Density(d.density, systeme * e), content = content)
}

/* Un seul rayon pour tout, tiré de la planche. */
private val Formes = Shapes(
    extraSmall = RoundedCornerShape(Planche.rayon), small = RoundedCornerShape(Planche.rayon),
    medium = RoundedCornerShape(Planche.rayon), large = RoundedCornerShape(Planche.rayon),
    extraLarge = RoundedCornerShape(Planche.rayon),
)

/**
 * [echelleTexte] multiplie la taille de police du système (réglage « Taille du texte ») : passer par la
 * densité plutôt que par la typographie fait que tout ce qui lit l'échelle effective, comme les mises en
 * page pour grand texte, voit la même valeur.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PilulierTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    contraste: Boolean = false,
    echelleTexte: Float = 1f,
    content: @Composable () -> Unit,
) {
    val p = when {
        darkTheme && contraste -> SOMBRE_CONTRASTE
        darkTheme -> SOMBRE
        contraste -> CLAIR_CONTRASTE
        else -> CLAIR
    }
    val d = LocalDensity.current
    val schema = p.schema()
    MaterialTheme(colorScheme = schema, typography = Typography, shapes = Formes) {
        /* Pas d'ondulation au toucher : le mouvement est réduit au minimum, à la demande du
           propriétaire de l'ancien Pilulier. L'encre par défaut est celle de la planche : hors d'un
           Scaffold ou d'une Surface, Compose écrirait en noir, illisible sur la planche de nuit. */
        CompositionLocalProvider(
            LocalContentColor provides schema.onBackground,
            LocalCouleursStatut provides CouleursStatut(p.ok, p.attention, p.encre3, p.filetAppuye),
            LocalRippleConfiguration provides null,
            LocalDensity provides Density(d.density, d.fontScale * echelleTexte),
            LocalEchelleTexte provides echelleTexte,
            content = content,
        )
    }
}
