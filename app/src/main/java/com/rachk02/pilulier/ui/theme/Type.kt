package com.rachk02.pilulier.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * Grand texte par défaut : l'utilisateur type a plus de 65 ans (réglage « large » de l'ancien).
 * Les tailles restent en sp, donc la taille de police du système s'y ajoute sans plafond.
 * Le monospace reprend le registre de l'ancien pour les heures et les nombres.
 */
val Mono = FontFamily.Monospace

private fun style(taille: Int, interligne: Int, graisse: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = taille.sp, lineHeight = interligne.sp, fontWeight = graisse)

val Typography = Typography(
    displaySmall = style(40, 48, FontWeight.Bold).copy(fontFamily = Mono),
    headlineMedium = style(30, 38, FontWeight.SemiBold),
    headlineSmall = style(26, 34, FontWeight.SemiBold),
    titleLarge = style(24, 32, FontWeight.SemiBold),
    titleMedium = style(20, 28, FontWeight.SemiBold),
    titleSmall = style(18, 24, FontWeight.SemiBold),
    bodyLarge = style(19, 28),
    bodyMedium = style(17, 24),
    bodySmall = style(15, 21),
    labelLarge = style(17, 24, FontWeight.SemiBold),
    labelMedium = style(15, 20, FontWeight.Medium).copy(letterSpacing = 1.sp),
    labelSmall = style(14, 18, FontWeight.Medium).copy(letterSpacing = 1.sp),
)
