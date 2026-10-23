package com.rachk02.pilulier.ui.distance

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.boite.cibleDePriseDeVue
import com.rachk02.pilulier.boite.lireTexteDuCode
import com.rachk02.pilulier.domaine.HH_MM
import com.rachk02.pilulier.domaine.matriceQr
import com.rachk02.pilulier.reseau.Liaison
import com.rachk02.pilulier.reseau.SuiviDistance
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.Feuille
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.LigneReglage
import com.rachk02.pilulier.ui.Message
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.Section
import com.rachk02.pilulier.ui.Valeur
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.dureeRelative
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/*
 * Les écrans du suivi à distance : partager le carnet ouvert avec un proche, suivre un proche depuis ce
 * téléphone, et lire son dernier compte rendu. Le chiffrement et le réseau sont dans reseau/.
 */

private sealed interface Feuilles {
    data object Expliquer : Feuilles
    data class Partage(val lien: SuiviDistance.Lien) : Feuilles
    data object Suivre : Feuilles
    data class Proche(val lien: SuiviDistance.Lien) : Feuilles
}

/** La section des réglages. [version] change à chaque modification des liaisons, pour relire la liste. */
@Composable
fun SectionSuiviDistance(etat: EtatApp, vm: PilulierViewModel) {
    val c = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    val liens = remember(version) { SuiviDistance.liens(c) }
    var feuille by remember { mutableStateOf<Feuilles?>(null) }
    val profil = etat.profil
    val partage = profil?.let { p -> liens.firstOrNull { it.role == SuiviDistance.Role.PARTAGE && it.profilId == p.id } }

    Section(stringResource(R.string.sd_section)) {
        if (profil != null) {
            if (partage == null) {
                LigneReglage(stringResource(R.string.sd_partager, profil.nom), stringResource(R.string.sd_partager_detail),
                    R.drawable.ic_partager, { feuille = Feuilles.Expliquer })
            } else {
                LigneReglage(stringResource(R.string.sd_partage_actif, profil.nom), etatDuLien(partage), R.drawable.ic_partager,
                    { feuille = Feuilles.Partage(partage) })
            }
            Filet()
        }
        for (l in liens.filter { it.role == SuiviDistance.Role.SUIT }) {
            LigneReglage(l.nom.ifEmpty { stringResource(R.string.sd_proche) }, etatDuLien(l), R.drawable.ic_personnes,
                { feuille = Feuilles.Proche(l) })
            Filet()
        }
        LigneReglage(stringResource(R.string.sd_suivre), stringResource(R.string.sd_suivre_detail), R.drawable.ic_ajouter,
            { feuille = Feuilles.Suivre })
    }

    val fermer: () -> Unit = { feuille = null; version++ }
    when (val f = feuille) {
        Feuilles.Expliquer -> FeuilleExpliquer(fermer) {
            val p = profil ?: return@FeuilleExpliquer
            val l = SuiviDistance.commencerPartage(c, p.id, p.nom)
            version++; feuille = Feuilles.Partage(l)
        }
        is Feuilles.Partage -> FeuillePartage(f.lien, vm, fermer)
        Feuilles.Suivre -> FeuilleSuivre(vm, fermer)
        is Feuilles.Proche -> FeuilleProche(f.lien, vm, fermer)
        null -> Unit
    }
}

/** « il y a 3 min », « à l’instant » : l'heure d'un envoi ou d'une lecture, vue d'ici. */
@Composable
private fun depuis(millis: Long): String =
    dureeRelative(java.time.LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()), java.time.LocalDateTime.now())

@Composable
private fun etatDuLien(l: SuiviDistance.Lien): String = when {
    l.erreur != null -> l.erreur
    l.dernier > 0 && l.role == SuiviDistance.Role.PARTAGE -> stringResource(R.string.sd_envoye, depuis(l.dernier))
    l.dernier > 0 -> stringResource(R.string.sd_recu, depuis(l.dernier))
    else -> stringResource(R.string.sd_jamais)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeuilleDefilante(titre: String, fermer: () -> Unit, contenu: @Composable () -> Unit) {
    Feuille(titre, rememberModalBottomSheetState(skipPartiallyExpanded = true), fermer) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Planche.marge).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) { contenu() }
    }
}

/* ------------------------------------------------------------ PARTAGER */

/** Avant de partager : ce qui part, où, chiffré comment. Le geste qui suit est un accord éclairé. */
@Composable
private fun FeuilleExpliquer(fermer: () -> Unit, commencer: suspend () -> Unit) {
    val portee = rememberCoroutineScope()
    var occupe by remember { mutableStateOf(false) }
    val repere = LocalCouleursStatut.current.repere
    FeuilleDefilante(stringResource(R.string.sd_expliquer_titre), fermer) {
        Text(stringResource(R.string.sd_expliquer_1), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.sd_expliquer_2), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.sd_expliquer_3), style = MaterialTheme.typography.bodySmall, color = repere)
        BoutonPrincipal(stringResource(if (occupe) R.string.sd_preparation else R.string.sd_commencer), {
            occupe = true; portee.launch { commencer(); occupe = false }
        }, Modifier.fillMaxWidth(), enabled = !occupe, icone = R.drawable.ic_cadenas)
    }
}

/** Le QR code et le code de la liaison, à montrer au proche, et l'état du relais. */
@Composable
private fun FeuillePartage(lien: SuiviDistance.Lien, vm: PilulierViewModel, fermer: () -> Unit) {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    val repere = LocalCouleursStatut.current.repere
    var stockage by remember { mutableStateOf<String?>("…") }
    var actuel by remember { mutableStateOf(lien) }
    var rompre by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { stockage = SuiviDistance.stockage(lien.relais) }
    FeuilleDefilante(stringResource(R.string.sd_partage_titre), fermer) {
        Text(stringResource(R.string.sd_partage_lead), style = MaterialTheme.typography.bodyMedium)
        DessinQr(Liaison.lien(lien.code, lien.relais), Modifier.fillMaxWidth().padding(horizontal = 24.dp))
        MicroLibelle(stringResource(R.string.sd_code))
        Text(Liaison.joli(lien.code), style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace))
        Text(stringResource(R.string.sd_code_secret), style = MaterialTheme.typography.bodySmall, color = repere)
        when (stockage) {
            "durable" -> Unit
            "memoire" -> Bandeau(stringResource(R.string.sd_memoire_titre), stringResource(R.string.sd_memoire_detail))
            "…" -> Unit
            else -> Bandeau(stringResource(R.string.sd_relais_muet_titre), stringResource(R.string.sd_relais_muet_detail))
        }
        Text(etatDuLien(actuel), style = MaterialTheme.typography.bodySmall, color = repere)
        BoutonSecondaire(stringResource(R.string.sd_envoyer), {
            portee.launch {
                val e = SuiviDistance.publier(c, actuel)
                actuel = SuiviDistance.liens(c).firstOrNull { it.code == lien.code && it.role == lien.role } ?: actuel
                vm.annoncer(if (e == null) Message(R.string.sd_envoye_ok) else Message(texteLibre = e))
            }
        }, Modifier.fillMaxWidth(), icone = R.drawable.ic_rafraichir)
        BoutonSecondaire(stringResource(R.string.sd_rompre), { rompre = true }, Modifier.fillMaxWidth(), danger = true)
    }
    if (rompre) com.rachk02.pilulier.ui.Confirmation(stringResource(R.string.sd_rompre_titre), stringResource(R.string.sd_rompre_partage),
        stringResource(R.string.sd_rompre), danger = true,
        confirmer = { portee.launch { SuiviDistance.rompre(c, lien); rompre = false; fermer() } }, annuler = { rompre = false })
}

@Composable
private fun DessinQr(texte: String, modifier: Modifier) {
    val m = remember(texte) { matriceQr(texte) } ?: return
    /* Un QR code se lit noir sur blanc, quel que soit le thème : le papier kaki sombre le rendrait illisible. */
    Canvas(modifier.aspectRatio(1f).background(Color.White).semantics { contentDescription = "QR code de la liaison" }) {
        val k = size.width / m.width
        for (y in 0 until m.height) for (x in 0 until m.width) if (m.get(x, y)) {
            drawRect(Color.Black, Offset(x * k, y * k), Size(k + 0.5f, k + 0.5f))
        }
    }
}

/* -------------------------------------------------------------- SUIVRE */

@Composable
private fun FeuilleSuivre(vm: PilulierViewModel, fermer: () -> Unit) {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var relais by remember { mutableStateOf(SuiviDistance.RELAIS) }
    var erreur by remember { mutableStateOf<String?>(null) }
    var occupe by remember { mutableStateOf(false) }
    val repere = LocalCouleursStatut.current.repere
    fun essayer() {
        occupe = true; erreur = null
        portee.launch {
            val e = SuiviDistance.suivre(c, code, relais)
            occupe = false
            if (e == null || e.startsWith("Rien n’a encore")) {
                vm.annoncer(Message(texteLibre = e ?: c.getString(R.string.sd_suivi_ok))); fermer()
            } else erreur = e
        }
    }
    val cible = remember { cibleDePriseDeVue(c) }
    val photographier = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (!ok) return@rememberLauncherForActivityResult
        portee.launch {
            val texte = lireTexteDuCode(c, cible) { Liaison.lireLien(it) != null }
            val l = texte?.let { Liaison.lireLien(it) }
            if (l == null) erreur = c.getString(R.string.sd_qr_illisible)
            else { code = Liaison.joli(l.code); relais = l.relais; essayer() }
        }
    }
    FeuilleDefilante(stringResource(R.string.sd_suivre_titre), fermer) {
        Text(stringResource(R.string.sd_suivre_lead), style = MaterialTheme.typography.bodyMedium)
        BoutonPrincipal(stringResource(R.string.sd_photographier), {
            try { com.rachk02.pilulier.verrou.Verrou.accompagner(c); photographier.launch(cible) }
            catch (_: ActivityNotFoundException) { erreur = c.getString(R.string.sd_pas_appareil) }
        }, Modifier.fillMaxWidth(), enabled = !occupe, icone = R.drawable.ic_appareil)
        MicroLibelle(stringResource(R.string.sd_ou_taper))
        OutlinedTextField(code, { code = it; erreur = null }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.sd_code)) },
            singleLine = true, isError = erreur != null, textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false))
        erreur?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        Text(stringResource(R.string.sd_suivre_note), style = MaterialTheme.typography.bodySmall, color = repere)
        BoutonPrincipal(stringResource(if (occupe) R.string.sd_lecture else R.string.sd_suivre_bouton), ::essayer,
            Modifier.fillMaxWidth(), enabled = Liaison.valide(code) && !occupe)
    }
}

/* ------------------------------------------------------- L'ONGLET PROCHES */

/**
 * L'onglet « Proches », présent dès que ce téléphone suit quelqu'un : le dernier compte rendu de chaque
 * proche, relu à l'ouverture, sans passer par les réglages.
 */
@Composable
fun EcranProches(vm: PilulierViewModel, padding: androidx.compose.foundation.layout.PaddingValues) {
    val c = LocalContext.current
    val version by SuiviDistance.changements.collectAsState()
    val suivis = remember(version) { SuiviDistance.liens(c).filter { it.role == SuiviDistance.Role.SUIT } }
    var occupe by remember { mutableStateOf(false) }
    var ouvert by remember { mutableStateOf<SuiviDistance.Lien?>(null) }
    var ajouter by remember { mutableStateOf(false) }
    val portee = rememberCoroutineScope()
    fun actualiser() {
        occupe = true
        portee.launch {
            for (l in SuiviDistance.liens(c).filter { it.role == SuiviDistance.Role.SUIT }) SuiviDistance.recevoir(c, l)
            occupe = false
        }
    }
    LaunchedEffect(Unit) { actualiser() }
    androidx.compose.foundation.lazy.LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = Planche.marge, end = Planche.marge,
            top = padding.calculateTopPadding() + Planche.marge, bottom = padding.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(Planche.espace),
    ) {
        for (l in suivis) item(key = l.code) {
            val r = remember(version) { SuiviDistance.dernierRecu(c, l) }
            Column(Modifier.fillMaxWidth().cadre().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(l.nom.ifEmpty { stringResource(R.string.sd_proche) }, style = MaterialTheme.typography.titleLarge)
                if (r == null) Text(stringResource(R.string.sd_rien_recu), style = MaterialTheme.typography.bodyMedium)
                else CompteRenduRecu(r)
                Text(etatDuLien(l), style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere)
                BoutonSecondaire(stringResource(R.string.sd_reglages_lien), { ouvert = l }, Modifier.fillMaxWidth())
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BoutonSecondaire(stringResource(if (occupe) R.string.sd_lecture else R.string.sd_actualiser), ::actualiser,
                    Modifier.weight(1f), enabled = !occupe, icone = R.drawable.ic_rafraichir)
                BoutonSecondaire(stringResource(R.string.sd_suivre), { ajouter = true }, Modifier.weight(1f), icone = R.drawable.ic_ajouter)
            }
        }
    }
    ouvert?.let { FeuilleProche(it, vm) { ouvert = null } }
    if (ajouter) FeuilleSuivre(vm) { ajouter = false }
}

/* ------------------------------------------------- LE COMPTE RENDU REÇU */

@Composable
private fun FeuilleProche(lien: SuiviDistance.Lien, vm: PilulierViewModel, fermer: () -> Unit) {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    var rapport by remember { mutableStateOf(SuiviDistance.dernierRecu(c, lien)) }
    var actuel by remember { mutableStateOf(lien) }
    var occupe by remember { mutableStateOf(false) }
    var rompre by remember { mutableStateOf(false) }
    fun actualiser() {
        occupe = true
        portee.launch {
            val r = SuiviDistance.recevoir(c, actuel)
            r.getOrNull()?.let { rapport = it.rapport; actuel = it.lien }
            r.exceptionOrNull()?.let { vm.annoncer(Message(texteLibre = it.message ?: "")) }
            occupe = false
        }
    }
    LaunchedEffect(Unit) { actualiser() }
    FeuilleDefilante(actuel.nom.ifEmpty { stringResource(R.string.sd_proche) }, fermer) {
        val repere = LocalCouleursStatut.current.repere
        val r = rapport
        if (r == null) {
            Text(stringResource(R.string.sd_rien_recu), style = MaterialTheme.typography.bodyMedium)
        } else {
            CompteRenduRecu(r)
        }
        Text(etatDuLien(actuel), style = MaterialTheme.typography.bodySmall, color = repere)
        BoutonSecondaire(stringResource(if (occupe) R.string.sd_lecture else R.string.sd_actualiser), ::actualiser,
            Modifier.fillMaxWidth(), enabled = !occupe, icone = R.drawable.ic_rafraichir)
        BoutonSecondaire(stringResource(R.string.sd_ne_plus_suivre), { rompre = true }, Modifier.fillMaxWidth(), danger = true)
    }
    if (rompre) com.rachk02.pilulier.ui.Confirmation(stringResource(R.string.sd_rompre_titre), stringResource(R.string.sd_rompre_suivi),
        stringResource(R.string.sd_ne_plus_suivre), danger = true,
        confirmer = { portee.launch { SuiviDistance.rompre(c, actuel); rompre = false; fermer() } }, annuler = { rompre = false })
}

private fun JsonObject.txt(k: String) = this[k]?.jsonPrimitive?.content.orEmpty()

@Composable
private fun CompteRenduRecu(r: JsonObject) {
    val repere = LocalCouleursStatut.current.repere
    val zone = ZoneId.systemDefault()
    val at = r["at"]?.jsonPrimitive?.longOrNull ?: 0
    val jour = runCatching { LocalDate.parse(r.txt("jour")) }.getOrNull()
    val fenetre = r["fenetre"]?.jsonPrimitive?.longOrNull ?: 90
    MicroLibelle(stringResource(R.string.sd_compte_rendu_de, Instant.ofEpochMilli(at).atZone(zone).toLocalTime().format(HH_MM), depuis(at)))

    r["alertes"]?.jsonArray?.forEach { a -> Bandeau(a.jsonPrimitive.content, null, grave = true) }

    /* Les prises du jour. Le retard se calcule ici, à l'heure de ce téléphone : si l'autre est resté sans
       réseau, une prise qui était « à prendre » au moment de l'envoi peut être en retard maintenant. */
    val aujourdhui = jour == LocalDate.now()
    val doses = r["doses"]?.jsonArray.orEmpty()
    MicroLibelle(stringResource(if (aujourdhui) R.string.sd_aujourdhui else R.string.sd_le_jour, jour?.toString().orEmpty()))
    if (doses.isEmpty()) Text(stringResource(R.string.sd_aucune_prise), style = MaterialTheme.typography.bodyMedium)
    else Column(Modifier.fillMaxWidth().cadre()) {
        doses.forEachIndexed { i, e ->
            val d = e.jsonObject
            if (i > 0) Filet()
            val heure = runCatching { LocalTime.parse(d.txt("heure")) }.getOrNull()
            val statut = d.txt("statut").let { s ->
                if ((s == "A_PRENDRE" || s == "A_VENIR") && aujourdhui && heure != null && LocalTime.now().isAfter(heure.plusMinutes(fenetre))) "EN_RETARD" else s
            }
            val mot = when (statut) {
                "PRIS" -> d["priseA"]?.jsonPrimitive?.longOrNull?.let { stringResource(R.string.sd_pris_a, Instant.ofEpochMilli(it).atZone(zone).toLocalTime().format(HH_MM)) }
                    ?: stringResource(R.string.sd_pris)
                "SAUTE" -> stringResource(R.string.sd_saute)
                "EN_RETARD" -> stringResource(R.string.sd_en_retard)
                else -> stringResource(R.string.sd_a_prendre)
            }
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(d.txt("heure"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("${d.txt("nom")} ${d.txt("dosage")}".trim(), style = MaterialTheme.typography.bodyLarge)
                    Text(d.txt("dose"), style = MaterialTheme.typography.bodySmall, color = repere)
                }
                Text(mot, style = MaterialTheme.typography.labelLarge,
                    color = if (statut == "EN_RETARD") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
        }
    }

    r["observance"]?.jsonObject?.let { o ->
        val total = o["total"]?.jsonPrimitive?.longOrNull ?: 0
        val prises = o["prises"]?.jsonPrimitive?.longOrNull ?: 0
        MicroLibelle(stringResource(R.string.sd_semaine))
        Row(verticalAlignment = Alignment.Bottom) {
            Valeur(if (total > 0) "${Math.round(prises * 100.0 / total)} %" else "-")
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.sd_semaine_detail, prises, total), style = MaterialTheme.typography.bodySmall, color = repere)
        }
    }

    val stocks = r["stocks"]?.jsonArray.orEmpty().map { it.jsonObject }.filter { it["urgent"]?.jsonPrimitive?.booleanOrNull == true }
    if (stocks.isNotEmpty()) {
        MicroLibelle(stringResource(R.string.sd_a_racheter))
        stocks.forEach { s -> Text(stringResource(R.string.sd_stock_ligne, s.txt("nom"), s.txt("jours")), style = MaterialTheme.typography.bodyMedium) }
    }
    val mesures = r["mesures"]?.jsonArray.orEmpty().map { it.jsonObject }
    if (mesures.isNotEmpty()) {
        MicroLibelle(stringResource(R.string.sd_constantes))
        mesures.forEach { m ->
            Text("${m.txt("libelle").replaceFirstChar { it.uppercase() }} : ${m.txt("valeur")}", style = MaterialTheme.typography.bodyMedium,
                color = if (m["hors"]?.jsonPrimitive?.booleanOrNull == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        }
    }
    val ressenti = r["ressenti"]?.jsonArray.orEmpty().map { it.jsonObject }
    if (ressenti.isNotEmpty()) {
        MicroLibelle(stringResource(R.string.sd_ressenti))
        ressenti.forEach { s -> Text(stringResource(R.string.sd_ressenti_ligne, s.txt("libelle"), s.txt("fois")), style = MaterialTheme.typography.bodyMedium) }
    }
    val tel = r["profil"]?.jsonObject?.txt("medecinTelephone").orEmpty()
    if (tel.isNotBlank()) {
        val c = LocalContext.current
        BoutonSecondaire(stringResource(R.string.suivi_appeler, r["profil"]!!.jsonObject.txt("medecinNom").ifBlank { stringResource(R.string.suivi_le_medecin) }),
            { com.rachk02.pilulier.ui.suivi.Envois.appeler(c, tel) }, Modifier.fillMaxWidth())
    }
}
