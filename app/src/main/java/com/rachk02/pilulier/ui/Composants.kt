package com.rachk02.pilulier.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.LANGUE
import com.rachk02.pilulier.domaine.dateLongue
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Echelle
import com.rachk02.pilulier.ui.theme.Planche
import com.rachk02.pilulier.ui.theme.echelle
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Les composants de la planche (app.css de l'ancien) : la hiérarchie vient des filets, des capitales
 * espacées et du vide, jamais d'une ombre. Aucune valeur de géométrie ici : tout vient de Planche.
 */

fun String.capitales(): String = uppercase(LANGUE)

/*
 * Le texte agrandi par le système (utilisateur de plus de 65 ans). Au-delà, l'interlettrage se resserre :
 * en monospace, espacé et agrandi, un mot ne tient plus sur une ligne et se coupe au milieu.
 */
@Composable
fun grandTexte(): Boolean = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.4f

/** Capitales espacées, la voix des étiquettes. */
@Composable
fun TextStyle.espace(): TextStyle =
    copy(letterSpacing = if (grandTexte()) Planche.interlettrageLeger else Planche.interlettrage)

@Composable
fun TextStyle.espaceLeger(): TextStyle =
    copy(letterSpacing = if (grandTexte()) androidx.compose.ui.unit.TextUnit.Unspecified else Planche.interlettrageLeger)

@Composable
fun MicroLibelle(texte: String, modifier: Modifier = Modifier, couleur: Color = Color.Unspecified) {
    Text(
        texte.capitales(), modifier = modifier,
        style = MaterialTheme.typography.labelMedium.espace(),
        color = if (couleur == Color.Unspecified) LocalCouleursStatut.current.repere else couleur,
    )
}

@Composable
fun Filet(modifier: Modifier = Modifier, couleur: Color = MaterialTheme.colorScheme.outline) =
    HorizontalDivider(modifier, thickness = Planche.filet, color = couleur)

/** Un cadre de filet, avec un fond de panneau. */
@Composable
fun Modifier.cadre(
    couleur: Color = MaterialTheme.colorScheme.outline,
    epaisseur: androidx.compose.ui.unit.Dp = Planche.filet,
    fond: Color = MaterialTheme.colorScheme.surfaceContainer,
): Modifier {
    val forme = MaterialTheme.shapes.small
    /* Découpé à la forme : le fond et ce qu'il porte ne débordent pas des coins. */
    return this.clip(forme).background(fond, forme).border(epaisseur, couleur, forme)
}

/*
 * Le panneau du jour : cadre appuyé et repères de coupe en haut à gauche et en bas à droite, comme une
 * planche qu'on viendrait de découper.
 */
@Composable
fun Panneau(modifier: Modifier = Modifier, contenu: @Composable ColumnScope.() -> Unit) {
    val encre = MaterialTheme.colorScheme.onSurface
    Column(
        modifier
            .fillMaxWidth()
            .cadre(encre, Planche.filetAppuye)
            .drawWithContent {
                drawContent()
                val m = 8.dp.toPx()
                val l = Planche.repere.toPx()
                val e = Planche.filetAppuye.toPx()
                drawLine(encre, Offset(m, m), Offset(m + l, m), e, StrokeCap.Square)
                drawLine(encre, Offset(m, m), Offset(m, m + l), e, StrokeCap.Square)
                val x = size.width - m
                val y = size.height - m
                drawLine(encre, Offset(x, y), Offset(x - l, y), e, StrokeCap.Square)
                drawLine(encre, Offset(x, y), Offset(x, y - l), e, StrokeCap.Square)
            }
            .padding(horizontal = 20.dp, vertical = 20.dp),
        content = contenu,
    )
}

/* ---------------------------------------------------------------- BOUTONS */

private val padBouton = PaddingValues(horizontal = 18.dp, vertical = 10.dp)

@Composable
private fun TexteBouton(texte: String, @DrawableRes icone: Int?) {
    if (icone != null) {
        Icon(painterResource(icone), null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(texte.capitales(), style = MaterialTheme.typography.labelLarge.espace(), textAlign = TextAlign.Center)
}

@Composable
fun BoutonPrincipal(
    texte: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, @DrawableRes icone: Int? = null,
) {
    Button(
        onClick, modifier.heightIn(min = 56.dp), enabled = enabled, shape = MaterialTheme.shapes.small,
        contentPadding = padBouton, elevation = null,
    ) { TexteBouton(texte, icone) }
}

@Composable
fun BoutonSecondaire(
    texte: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, @DrawableRes icone: Int? = null, danger: Boolean = false,
) {
    val couleur = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    OutlinedButton(
        onClick, modifier.heightIn(min = Planche.cible), enabled = enabled, shape = MaterialTheme.shapes.small,
        contentPadding = padBouton,
        border = androidx.compose.foundation.BorderStroke(Planche.filet, if (danger) couleur else MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = couleur),
    ) { TexteBouton(texte, icone) }
}

/** Le bouton qui se fait oublier : « PASSER », souligné. */
@Composable
fun BoutonDiscret(texte: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick, modifier.heightIn(min = Planche.cible), shape = MaterialTheme.shapes.small) {
        Text(
            texte.capitales(), style = MaterialTheme.typography.labelLarge.espace(),
            textDecoration = TextDecoration.Underline, color = LocalCouleursStatut.current.repere,
        )
    }
}

/** Une case carrée portant une icône : flèches du jour, « + » de la barre du haut. */
@Composable
fun BoutonCase(
    @DrawableRes icone: Int, description: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, taille: androidx.compose.ui.unit.Dp = Planche.cible,
    couleur: Color = MaterialTheme.colorScheme.onSurface,
) {
    Box(
        modifier.size(taille)
            .border(Planche.filet, couleur, MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icone), null, tint = couleur) }
}

/** La case à cocher d'une prise : vide, ou pleine d'encre avec la coche. */
@Composable
fun CaseACocher(coche: Boolean, description: String, onClick: () -> Unit, enRetard: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val bord = when {
        coche -> c.onSurface
        enRetard -> c.error
        else -> LocalCouleursStatut.current.filetAppuye
    }
    Box(
        Modifier.size(Planche.case)
            .background(if (coche) c.onSurface else Color.Transparent, MaterialTheme.shapes.small)
            .border(Planche.filetAppuye, bord, MaterialTheme.shapes.small)
            .toggleable(value = coche, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (coche) Icon(painterResource(R.drawable.ic_valider), null, tint = c.surface, modifier = Modifier.size(30.dp))
    }
}

/** L'icône de forme d'un médicament, dans sa petite case. */
@Composable
fun BoiteIcone(@DrawableRes icone: Int, couleur: Color = MaterialTheme.colorScheme.onSurface) {
    Box(
        Modifier.size(Planche.boiteIcone).border(Planche.filet, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icone), null, tint = couleur, modifier = Modifier.size(24.dp)) }
}

/** Une étiquette de filet : « 08:00 · 1 CP ». */
@Composable
fun Etiquette(texte: String, @DrawableRes icone: Int? = null, couleur: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        Modifier.border(Planche.filet, couleur, MaterialTheme.shapes.small).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icone != null) {
            Icon(painterResource(icone), null, tint = couleur, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(texte.capitales(), style = MaterialTheme.typography.labelMedium.espaceLeger(), color = couleur)
    }
}

/* ------------------------------------------------------------ LA COQUE */

/** Le titre de l'écran en capitales espacées, une action à droite, un filet dessous. */
@Composable
fun BarreHaut(titre: String, sousTitre: String? = null, debut: (@Composable () -> Unit)? = null,
              action: (@Composable RowScope.() -> Unit)? = null) {
    Column(Modifier.background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = Planche.marge, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            debut?.let { it(); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) {
                Text(titre.capitales(), style = MaterialTheme.typography.titleMedium.espace(),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                sousTitre?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            action?.invoke(this)
        }
        Filet()
    }
}

data class Onglet(@DrawableRes val icone: Int, val libelle: String)

/* La barre d'onglets : des cases séparées par des filets ; l'onglet choisi passe en négatif. */
@Composable
fun BarreOnglets(onglets: List<Onglet>, choisi: Int, choisir: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.background(c.background).navigationBarsPadding()) {
        Filet()
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            onglets.forEachIndexed { i, o ->
                val actif = i == choisi
                val encre = if (actif) c.surface else LocalCouleursStatut.current.repere
                /* En grand texte, cinq libellés ne tiennent plus : l'icône seule, le libellé passe à la
                   lecture d'écran. */
                val iconeSeule = grandTexte()
                Column(
                    Modifier.weight(1f).heightIn(min = Planche.barreOnglets)
                        .background(if (actif) c.onSurface else Color.Transparent)
                        .selectable(selected = actif, role = Role.Tab, onClick = { choisir(i) })
                        .semantics { contentDescription = o.libelle }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(painterResource(o.icone), null, tint = encre, modifier = Modifier.size(if (iconeSeule) 28.dp else 22.dp))
                    if (!iconeSeule) {
                        Spacer(Modifier.height(4.dp))
                        Text(o.libelle.capitales(), style = MaterialTheme.typography.labelSmall.espaceLeger(), color = encre,
                            maxLines = 1, softWrap = false)
                    }
                }
                if (i < onglets.lastIndex) VerticalDivider(Modifier.fillMaxHeight(), Planche.filet, c.outlineVariant)
            }
        }
    }
}

/* ------------------------------------------------------------ MESSAGES */

/** Un encadré d'alerte : filet d'accent et fond teinté, jamais un aplat rouge. */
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
    Row(
        modifier.fillMaxWidth().cadre(accent, fond = accent.copy(alpha = 0.16f)).padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(painterResource(icone), null, tint = accent, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(titre.capitales(), style = MaterialTheme.typography.labelLarge.espace())
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
        }
        action?.let { BoutonSecondaire(it, surAction) }
    }
}

@Composable
fun EtatVide(titre: String, detail: String, action: String? = null, surAction: () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(titre.capitales(), style = MaterialTheme.typography.titleMedium.espace(), textAlign = TextAlign.Center)
        Text(detail, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) {
            Spacer(Modifier.height(8.dp))
            BoutonPrincipal(action, surAction, icone = R.drawable.ic_ajouter)
        }
    }
}

/* -------------------------------------------------------------- FORMATS */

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

/* Une feuille du bas : un titre en capitales, la croix, un filet ; pas de poignée. */
@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun Feuille(
    titre: String,
    etat: androidx.compose.material3.SheetState,
    fermer: () -> Unit,
    contenu: @Composable ColumnScope.() -> Unit,
) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = fermer, sheetState = etat, dragHandle = null,
        shape = MaterialTheme.shapes.small, containerColor = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
    ) { Echelle {
        Row(
            Modifier.fillMaxWidth().padding(start = Planche.marge, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(titre.capitales(), style = MaterialTheme.typography.titleMedium.espace(), modifier = Modifier.weight(1f))
            androidx.compose.material3.IconButton(onClick = fermer, Modifier.size(Planche.cible)) {
                Icon(painterResource(R.drawable.ic_fermer), stringResource(R.string.fermer))
            }
        }
        Filet()
        Column(content = contenu)
    } }
}

/** Une puce de choix : cadre de filet, et l'encre pleine quand elle est choisie. */
@Composable
fun Choix(choisi: Boolean, texte: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    androidx.compose.material3.FilterChip(
        choisi, onClick, { Text(texte, style = MaterialTheme.typography.bodyMedium) },
        Modifier.heightIn(min = Planche.cible), shape = MaterialTheme.shapes.small,
        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
            selectedContainerColor = c.onSurface, selectedLabelColor = c.surface,
            containerColor = c.surfaceContainer, labelColor = c.onSurface,
        ),
        border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
            enabled = true, selected = choisi, borderColor = c.outline, selectedBorderColor = c.onSurface,
            borderWidth = Planche.filet, selectedBorderWidth = Planche.filet,
        ),
    )
}

/* ------------------------------------------------------------ RÉGLAGES */

/** Une section de relevé : micro-libellé, puis ses lignes dans un seul cadre, séparées de filets. */
@Composable
fun Section(titre: String, modifier: Modifier = Modifier, contenu: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(top = 8.dp)) {
        MicroLibelle(titre, Modifier.padding(bottom = 8.dp))
        Column(Modifier.fillMaxWidth().cadre(), content = contenu)
    }
}

/** Une ligne de réglage : icône, titre, précision, et à droite une valeur, un interrupteur ou une flèche. */
@Composable
fun LigneReglage(
    titre: String,
    sousTitre: String? = null,
    @DrawableRes icone: Int? = null,
    surClic: (() -> Unit)? = null,
    debut: (@Composable () -> Unit)? = null,
    droite: (@Composable () -> Unit)? = null,
) {
    val repere = LocalCouleursStatut.current.repere
    var m = Modifier.fillMaxWidth().heightIn(min = 64.dp)
    if (surClic != null) m = m.clickable(onClick = surClic)
    Row(m.padding(horizontal = Planche.marge, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (debut != null) { debut(); Spacer(Modifier.width(14.dp)) }
        else if (icone != null) {
            Icon(painterResource(icone), null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
        }
        /* En grand texte, la valeur de droite passe sous le texte : à côté, elle l'écraserait. */
        val dessous = droite != null && grandTexte()
        Column(Modifier.weight(1f)) {
            Text(titre, style = MaterialTheme.typography.titleSmall)
            sousTitre?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = repere, modifier = Modifier.padding(top = 2.dp)) }
            if (dessous) Box(Modifier.padding(top = 8.dp)) { droite!!() }
        }
        if (dessous) Unit
        else if (droite != null) {
            Spacer(Modifier.width(12.dp))
            droite()
        } else if (surClic != null) {
            Icon(painterResource(R.drawable.ic_suivant), null, tint = repere, modifier = Modifier.size(20.dp))
        }
    }
}

/** L'interrupteur de la planche : encre pleine quand il est mis. */
@Composable
fun Interrupteur(mis: Boolean, changer: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    androidx.compose.material3.Switch(
        mis, changer,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedThumbColor = c.surface, checkedTrackColor = c.onSurface, checkedBorderColor = c.onSurface,
            uncheckedThumbColor = LocalCouleursStatut.current.filetAppuye, uncheckedTrackColor = c.surfaceContainer,
            uncheckedBorderColor = LocalCouleursStatut.current.filetAppuye,
        ),
    )
}

/** Une valeur choisie à droite d'une ligne : son libellé, en capitales. */
@Composable
fun Valeur(texte: String) {
    Text(texte.capitales(), style = MaterialTheme.typography.labelMedium.espaceLeger(),
        modifier = Modifier.border(Planche.filet, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 8.dp))
}

/** La confirmation d'un geste qui ne se défait pas. */
@Composable
fun Confirmation(
    titre: String, message: String, ok: String, danger: Boolean = false,
    confirmer: () -> Unit, annuler: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = annuler, shape = MaterialTheme.shapes.small,
        title = echelle { Text(titre, style = MaterialTheme.typography.titleMedium) },
        text = echelle { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = echelle { if (danger) BoutonSecondaire(ok, confirmer, danger = true) else BoutonPrincipal(ok, confirmer) },
        dismissButton = echelle { BoutonDiscret(stringResource(R.string.annuler), annuler) },
    )
}

data class Option<T>(val valeur: T, val libelle: String, val detail: String? = null)

/** Le choix d'une valeur parmi quelques-unes, dans une feuille du bas (ui.js, choice). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun <T> FeuilleChoix(titre: String, options: List<Option<T>>, actuelle: T, choisir: (T) -> Unit, fermer: () -> Unit) {
    val etat = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    Feuille(titre, etat, fermer) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            options.forEachIndexed { i, o ->
                if (i > 0) Filet()
                LigneReglage(o.libelle, o.detail, surClic = { choisir(o.valeur); fermer() }) {
                    if (o.valeur == actuelle) Icon(painterResource(R.drawable.ic_valider), null, Modifier.size(24.dp))
                }
            }
        }
    }
}
