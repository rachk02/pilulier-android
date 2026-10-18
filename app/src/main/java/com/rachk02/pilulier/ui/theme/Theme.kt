package com.rachk02.pilulier.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * Pas de couleurs dynamiques : le papier kaki est l'identité de l'application, et un contraste
 * maîtrisé compte plus qu'un accord avec le fond d'écran.
 */
private val Clair = lightColorScheme(
    primary = Encre, onPrimary = EncreInverse,
    primaryContainer = PapierBas, onPrimaryContainer = Encre,
    secondary = Attention, onSecondary = AccentEncre,
    secondaryContainer = PapierTerne, onSecondaryContainer = Encre,
    tertiary = Ok, onTertiary = AccentEncre,
    error = Accent, onError = AccentEncre,
    errorContainer = Color(0xFFD9B79E), onErrorContainer = Encre,
    background = Papier, onBackground = Encre,
    surface = Papier, onSurface = Encre,
    surfaceVariant = PapierBas, onSurfaceVariant = Encre2,
    surfaceContainerLowest = PapierHaut, surfaceContainerLow = PapierHaut,
    surfaceContainer = PapierHaut, surfaceContainerHigh = PapierBas,
    surfaceContainerHighest = PapierTerne,
    outline = Filet, outlineVariant = FiletDiscret,
    inverseSurface = Encre, inverseOnSurface = EncreInverse,
)

private val Sombre = darkColorScheme(
    primary = NuitEncre, onPrimary = NuitPapier,
    primaryContainer = NuitPapierTerne, onPrimaryContainer = NuitEncre,
    secondary = NuitAttention, onSecondary = NuitPapier,
    secondaryContainer = NuitPapierTerne, onSecondaryContainer = NuitEncre,
    tertiary = NuitOk, onTertiary = NuitPapier,
    error = NuitAccent, onError = NuitPapier,
    errorContainer = Color(0xFF4A2219), onErrorContainer = NuitEncre,
    background = NuitPapier, onBackground = NuitEncre,
    surface = NuitPapier, onSurface = NuitEncre,
    surfaceVariant = NuitPapierBas, onSurfaceVariant = NuitEncre2,
    surfaceContainerLowest = NuitPapierHaut, surfaceContainerLow = NuitPapierHaut,
    surfaceContainer = NuitPapierHaut, surfaceContainerHigh = NuitPapierBas,
    surfaceContainerHighest = NuitPapierTerne,
    outline = NuitFilet, outlineVariant = NuitFiletDiscret,
    inverseSurface = NuitEncre, inverseOnSurface = NuitPapier,
)

/** Ce que Material n'a pas : pris (ok), attention, l'encre des repères et le filet appuyé. */
@Immutable
data class CouleursStatut(val ok: Color, val attention: Color, val repere: Color, val filetAppuye: Color)

val LocalCouleursStatut = staticCompositionLocalOf { CouleursStatut(Ok, Attention, Encre3, FiletAppuye) }

/* Un seul rayon pour tout, tiré de la planche. */
private val Formes = Shapes(
    extraSmall = RoundedCornerShape(Planche.rayon), small = RoundedCornerShape(Planche.rayon),
    medium = RoundedCornerShape(Planche.rayon), large = RoundedCornerShape(Planche.rayon),
    extraLarge = RoundedCornerShape(Planche.rayon),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PilulierTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val statut = if (darkTheme) CouleursStatut(NuitOk, NuitAttention, NuitEncre3, NuitFiletAppuye)
    else CouleursStatut(Ok, Attention, Encre3, FiletAppuye)
    MaterialTheme(colorScheme = if (darkTheme) Sombre else Clair, typography = Typography, shapes = Formes) {
        /* Pas d'ondulation au toucher : le mouvement est réduit au minimum, à la demande du
           propriétaire de l'ancien Pilulier. */
        androidx.compose.runtime.CompositionLocalProvider(
            LocalCouleursStatut provides statut,
            LocalRippleConfiguration provides null,
            content = content,
        )
    }
}
