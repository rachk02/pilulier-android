package com.rachk02.pilulier.ui.simple

import com.rachk02.pilulier.domaine.de
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.Dose
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.Statut
import com.rachk02.pilulier.domaine.boitePerimee
import com.rachk02.pilulier.domaine.creneauDuMoment
import com.rachk02.pilulier.domaine.dateLongue
import com.rachk02.pilulier.domaine.formatDose
import com.rachk02.pilulier.domaine.phraseDose
import com.rachk02.pilulier.rappels.Voix
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.Message
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.capitales
import com.rachk02.pilulier.ui.dureeRelative
import com.rachk02.pilulier.ui.espace
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import com.rachk02.pilulier.ui.traitement.imageDe
import kotlinx.coroutines.launch
import java.io.File

/*
 * L'écran du patient (simple.js). Pas d'onglets, pas de menu, pas de réglages : une prise à la fois, en
 * très gros, et deux boutons. Tout ce qui n'aide pas à avaler le bon comprimé a été retiré. On n'en sort
 * que par le bas, et, sortie protégée, par trois secondes d'appui.
 */
@Composable
fun EcranSimple(etat: EtatApp, vm: PilulierViewModel) {
    val c = MaterialTheme.colorScheme
    val repere = LocalCouleursStatut.current.repere
    val r = etat.reglages
    val ctx = LocalContext.current
    val retour = LocalHapticFeedback.current
    val voix = remember { Voix(ctx) }
    DisposableEffect(voix) { onDispose { voix.fermer() } }

    /* Toujours aujourd'hui : le patient ne feuillette pas les jours. */
    val jour = etat.maintenant.toLocalDate()
    val doses = if (etat.estAujourdhui) etat.doses else etat.dosesDe(jour)
    val faites = doses.count { it.statut == Statut.PRIS }
    val groupe = creneauDuMoment(doses, etat.maintenant.toLocalTime())

    Column(
        Modifier.fillMaxSize().background(c.background).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = Planche.marge, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MicroLibelle(dateLongue(jour), Modifier.weight(1f))
            Text("$faites / ${doses.size}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        }
        Filet()

        if (groupe == null) {
            Spacer(Modifier.height(24.dp))
            Box(Modifier.size(96.dp).border(Planche.filetAppuye, c.onSurface, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_valider), null, Modifier.size(64.dp))
            }
            Text(stringResource(if (doses.isEmpty()) R.string.simple_rien else R.string.simple_tout_pris),
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 32.sp, lineHeight = 40.sp), textAlign = TextAlign.Center)
            Text(stringResource(if (doses.isEmpty()) R.string.simple_rien_detail else R.string.simple_tout_pris_detail),
                style = MaterialTheme.typography.bodyLarge, color = repere, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
        } else {
            val enAttente = groupe.doses.filter { it.prise == null }
            val d = enAttente.first()
            val retard = d.statut == Statut.EN_RETARD
            val teinte = if (retard) c.error else c.onSurface

            /* L'heure en très grand, à la largeur de l'écran, quelle que soit la taille de texte choisie. */
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val taille = with(LocalDensity.current) { minOf(maxWidth / 3.3f, 104.dp).toSp() }
                Text(d.heure.toString(), color = teinte, maxLines = 1,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = taille, lineHeight = taille, fontWeight = FontWeight.Bold))
            }
            Text((if (retard) stringResource(R.string.simple_en_retard) else dureeRelative(d.prevu, etat.maintenant)).capitales(),
                style = MaterialTheme.typography.labelLarge.espace(), color = if (retard) c.error else repere, textAlign = TextAlign.Center)

            CarteDose(d, enAttente.size - 1, d.med.photo.takeIf { it.isNotBlank() }?.let(vm::fichierPhoto))

            GrosBouton(stringResource(R.string.simple_pris), R.drawable.ic_valider, plein = true) {
                retour.performHapticFeedback(HapticFeedbackType.Confirm)
                voix.taire()
                vm.marquerPris(d)
                if (r.voix) {
                    val reste = doses.count { it.prise == null } - 1
                    voix.dire(ctx.getString(if (reste > 0) R.string.simple_note else R.string.simple_note_fini), r.debitVoix)
                }
            }
            GrosBouton(stringResource(R.string.simple_pas_encore), R.drawable.ic_report, plein = false) {
                retour.performHapticFeedback(HapticFeedbackType.ContextClick)
                voix.taire()
                vm.annoncer(Message(R.string.simple_plus_tard))
            }
            if (r.voix && voix.etat != Voix.Etat.ABSENTE) {
                Row(
                    Modifier.heightIn(min = 48.dp).border(Planche.filet, c.outline, MaterialTheme.shapes.small)
                        .clickable { voix.dire(phraseDose(d), r.debitVoix) }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_haut_parleur), null, Modifier.size(20.dp))
                    Text(stringResource(R.string.simple_reecouter).capitales(), style = MaterialTheme.typography.labelLarge.espace())
                }
            }
        }

        Filet()
        Sortie(r.sortieProtegee) { vm.regler(com.rachk02.pilulier.donnees.Reglages.MODE_SIMPLE, "false") }
    }
}

/** Le médicament : la photo de sa boîte, sinon sa forme dessinée ; son nom en grand, la dose, la consigne de repas. */
@Composable
private fun CarteDose(d: Dose, autres: Int, photo: File?) {
    val c = MaterialTheme.colorScheme
    val repere = LocalCouleursStatut.current.repere
    val forme = MaterialTheme.shapes.small
    Row(Modifier.fillMaxWidth().border(Planche.filetAppuye, c.onSurface, forme)) {
        Column(Modifier.weight(1f).background(c.surfaceContainer, forme).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val image = imageDe(photo)
            if (image != null) {
                Image(image, stringResource(R.string.photo_boite_de, de(d.med.nom)),
                    Modifier.fillMaxWidth().heightIn(max = 200.dp).border(Planche.filet, c.outline, forme), contentScale = ContentScale.Fit)
            } else Box(Modifier.fillMaxWidth().height(76.dp).background(c.surfaceContainerHigh, forme).border(Planche.filet, c.outline, forme),
                contentAlignment = Alignment.Center) {
                Icon(painterResource(d.med.forme.icone), null, Modifier.size(44.dp), tint = repere)
            }
            if (d.boitePerimee) Text(stringResource(R.string.perimee_court).capitales() + "\n" + stringResource(R.string.peremption_perime_conseil),
                style = MaterialTheme.typography.titleMedium, color = c.error, textAlign = TextAlign.Center)
            Text(d.med.nom, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 32.sp, lineHeight = 40.sp), textAlign = TextAlign.Center)
            val dose = "${formatDose(d.quantite)} ${stringResource(d.med.forme.unite)}" +
                (d.med.dosage.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
            Text(dose, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            if (d.med.repas != Repas.PEU_IMPORTE) {
                Text(stringResource(d.med.repas.libelle).capitales(), style = MaterialTheme.typography.labelLarge.espace(),
                    color = c.error, textAlign = TextAlign.Center)
            }
            if (autres > 0) Text(pluralStringResource(R.plurals.simple_autres, autres, autres),
                style = MaterialTheme.typography.bodyMedium, color = repere, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun GrosBouton(texte: String, icone: Int, plein: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val forme = MaterialTheme.shapes.small
    val fond = if (plein) c.onSurface else Color.Transparent
    val encre = if (plein) c.surface else c.onSurface
    Row(
        Modifier.fillMaxWidth().heightIn(min = 84.dp).background(fond, forme).border(Planche.filetAppuye, c.onSurface, forme)
            .clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
    ) {
        Icon(painterResource(icone), null, Modifier.size(34.dp), tint = encre)
        Text(texte.capitales(), color = encre, style = MaterialTheme.typography.headlineSmall.espace().copy(fontWeight = FontWeight.Bold))
    }
}

/**
 * La sortie. Protégée, elle demande trois secondes d'appui ; le filet qui se remplit dit combien il en
 * reste, c'est le seul mouvement de l'écran et il porte une information.
 */
@Composable
private fun Sortie(protegee: Boolean, quitter: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val repere = LocalCouleursStatut.current.repere
    val retour = LocalHapticFeedback.current
    val avance = remember { Animatable(0f) }
    val portee = rememberCoroutineScope()
    val geste = if (!protegee) Modifier.clickable(onClick = quitter) else Modifier.semantics { role = Role.Button }.pointerInput(Unit) {
        detectTapGestures(onPress = {
            val tenue = portee.launch {
                avance.animateTo(1f, tween(3000, easing = LinearEasing))
                retour.performHapticFeedback(HapticFeedbackType.Confirm)
                quitter()
            }
            tryAwaitRelease()
            tenue.cancel()
            portee.launch { avance.snapTo(0f) }
        })
    }
    Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).then(geste), contentAlignment = Alignment.Center) {
        Text(stringResource(if (protegee) R.string.simple_quitter_long else R.string.simple_quitter).capitales(),
            style = MaterialTheme.typography.labelLarge.espace(), color = repere)
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(avance.value).height(3.dp).background(c.onSurface))
    }
}
