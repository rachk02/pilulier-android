package com.rachk02.pilulier.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * Le monospace partout, comme l'ancien : c'est lui qui donne le registre de planche technique.
 * Grand texte par défaut (réglage « large » de l'ancien, utilisateur de plus de 65 ans) ; les tailles
 * sont en sp, la taille de police du système s'y ajoute sans plafond.
 */
val Mono = FontFamily.Monospace

private fun style(taille: Int, interligne: Int, graisse: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Mono, fontSize = taille.sp, lineHeight = interligne.sp, fontWeight = graisse)

val Typography = Typography(
    displayMedium = style(44, 50, FontWeight.Bold),
    displaySmall = style(38, 44, FontWeight.Bold),
    headlineMedium = style(28, 36, FontWeight.Bold),
    headlineSmall = style(24, 32, FontWeight.Bold),
    titleLarge = style(22, 30, FontWeight.Bold),
    titleMedium = style(19, 26, FontWeight.Bold),
    titleSmall = style(17, 24, FontWeight.Bold),
    bodyLarge = style(18, 27),
    bodyMedium = style(16, 23),
    bodySmall = style(14, 20),
    labelLarge = style(16, 22, FontWeight.Bold),
    labelMedium = style(14, 20, FontWeight.Bold),
    labelSmall = style(13, 18, FontWeight.Bold),
)
