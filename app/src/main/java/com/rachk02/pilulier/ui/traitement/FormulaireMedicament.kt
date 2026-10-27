package com.rachk02.pilulier.ui.traitement

import com.rachk02.pilulier.domaine.de
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.theme.Echelle
import com.rachk02.pilulier.ui.theme.echelle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import com.rachk02.pilulier.PilulierApplication
import com.rachk02.pilulier.domaine.Repertoire
import com.rachk02.pilulier.domaine.Specialite
import com.rachk02.pilulier.domaine.normaliser
import com.rachk02.pilulier.domaine.quantiteDe
import com.rachk02.pilulier.ui.cadre
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.domaine.EntreeCarnet
import com.rachk02.pilulier.domaine.chercherAuCarnet
import com.rachk02.pilulier.domaine.arrondiDevise
import com.rachk02.pilulier.domaine.devise
import com.rachk02.pilulier.domaine.Forme
import com.rachk02.pilulier.domaine.HH_MM
import com.rachk02.pilulier.domaine.Horaire
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.TypePlan
import com.rachk02.pilulier.domaine.dateCourte
import com.rachk02.pilulier.domaine.formatDose
import com.rachk02.pilulier.domaine.lireQuantite
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.BarreHaut
import com.rachk02.pilulier.ui.BoutonCase
import com.rachk02.pilulier.ui.BoutonDiscret
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Choix
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.LigneTraitement
import com.rachk02.pilulier.boite.cibleDePriseDeVue
import com.rachk02.pilulier.boite.lirePhoto
import com.rachk02.pilulier.domaine.CodeLu
import com.rachk02.pilulier.domaine.NiveauPeremption
import com.rachk02.pilulier.domaine.TypeCode
import com.rachk02.pilulier.domaine.etatPeremption
import com.rachk02.pilulier.domaine.lirePeremptionEcrite
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/* Une ligne d'horaire en cours de saisie : la dose reste du texte tant qu'on tape. */
private class LigneHoraire(heure: LocalTime, dose: String) {
    var heure by mutableStateOf(heure)
    var dose by mutableStateOf(dose)
}

private fun nombre(d: Double?): String = d?.let(::formatDose) ?: ""

/** Une suggestion de la saisie : une ligne à toucher, le nom et, dessous, ce qui le précise. */
@Composable
private fun LigneSuggestion(titre: String, detail: String?, choisir: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = choisir).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(titre, style = MaterialTheme.typography.bodyLarge)
        detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere) }
    }
}

/**
 * Le formulaire d'un médicament (meds.js, openMedForm). [medId] nul = nouveau. Un seul plan par
 * médicament, comme dans l'ancien formulaire.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FormulaireMedicament(etat: EtatApp, medId: Long?, vm: PilulierViewModel, fermer: () -> Unit) {
    val existant = remember(medId) { etat.traitement.firstOrNull { it.med.id == medId } }
    val base = existant?.med ?: Medicament(profilId = etat.profil?.id ?: 0, nom = "", debut = LocalDate.now())
    val planBase = existant?.plans?.firstOrNull()

    var nom by remember { mutableStateOf(base.nom) }
    var dci by remember { mutableStateOf(base.dci) }
    var dosage by remember { mutableStateOf(base.dosage) }
    var forme by remember { mutableStateOf(base.forme) }
    var repas by remember { mutableStateOf(base.repas) }
    var consignes by remember { mutableStateOf(base.consignes) }
    var notes by remember { mutableStateOf(base.notes) }
    var debut by remember { mutableStateOf(base.debut) }
    var fin by remember { mutableStateOf(base.fin) }
    var stock by remember { mutableStateOf(nombre(base.stock)) }
    var seuil by remember { mutableStateOf(nombre(base.seuilAlerte)) }
    var boite by remember { mutableStateOf(nombre(base.qteBoite)) }
    /* Un nouveau médicament part de 30 par boîte, valeur d'usage et non saisie : la boîte lue sur le
       code-barres la remplace tant qu'on n'a pas touché au champ. */
    var boiteTouchee by remember { mutableStateOf(existant != null) }
    fun boiteLibre() = boite.isBlank() || !boiteTouchee
    val laDevise = devise(etat.reglages.devise)
    var prix by remember { mutableStateOf(base.prixBoite?.let { String.format(java.util.Locale.FRENCH, "%.${laDevise.decimales}f", it) } ?: "") }
    var peremption by remember { mutableStateOf(base.peremption) }
    var peremptionEcrite by remember { mutableStateOf("") }
    var lot by remember { mutableStateOf(base.lot) }
    var gtin by remember { mutableStateOf(base.gtin) }
    var photo by remember { mutableStateOf(base.photo) }
    var photoDos by remember { mutableStateOf(base.photoDos) }

    var type by remember { mutableStateOf(planBase?.type ?: TypePlan.QUOTIDIEN) }
    val jours = remember { mutableStateListOf<Int>().apply { addAll(planBase?.joursSemaine ?: setOf(1, 2, 3, 4, 5)) } }
    var intervalle by remember { mutableStateOf((planBase?.intervalleJours?.takeIf { it > 1 } ?: 2).toString()) }
    var cycleOn by remember { mutableStateOf((planBase?.cycleOn?.takeIf { it > 0 } ?: 21).toString()) }
    var cycleOff by remember { mutableStateOf((planBase?.cycleOff?.takeIf { it > 0 } ?: 7).toString()) }
    val horaires = remember {
        mutableStateListOf<LigneHoraire>().apply {
            val h = planBase?.horaires.orEmpty().ifEmpty { listOf(Horaire(LocalTime.of(8, 0), 1.0)) }
            addAll(h.map { LigneHoraire(it.heure, formatDose(it.dose)) })
        }
    }

    var nomManquant by remember { mutableStateOf(false) }
    /* Le carnet ne propose qu'à la saisie d'un nouveau médicament : il ne retouche pas une fiche faite. */
    var reconnue by remember { mutableStateOf<EntreeCarnet?>(null) }
    var schemaRepris by remember { mutableStateOf<com.rachk02.pilulier.domaine.Schema?>(null) }
    val trouvailles = remember(nom, dci) {
        if (existant == null) chercherAuCarnet(nom).ifEmpty { chercherAuCarnet(dci) } else emptyList()
    }
    var heureEnCours by remember { mutableStateOf<LigneHoraire?>(null) }
    var dateEnCours by remember { mutableStateOf<String?>(null) }
    var confirmerSuppression by remember { mutableStateOf(false) }

    /* La lecture de la boîte. La face visée survit à l'aller-retour vers l'appareil photo. */
    val context = LocalContext.current
    val portee = rememberCoroutineScope()
    var dosVise by rememberSaveable { mutableStateOf(false) }
    var choixSource by remember { mutableStateOf(false) }
    var lectureEnCours by remember { mutableStateOf(false) }
    var ligneLecture by remember { mutableStateOf<String?>(null) }
    var loupe by remember { mutableStateOf<java.io.File?>(null) }
    var connue by remember { mutableStateOf<LigneTraitement?>(null) }

    /*
     * Les suggestions de la saisie : les médicaments déjà saisis (tous profils), puis le répertoire des
     * médicaments vendus en France. Comme le carnet, elles ne servent qu'à un nouveau médicament, et une
     * fois l'une choisie, la liste se tait tant que le nom n'est pas retouché.
     */
    val application = context.applicationContext as PilulierApplication
    var repertoire by remember { mutableStateOf<Repertoire?>(null) }
    var saisis by remember { mutableStateOf<List<Medicament>>(emptyList()) }
    var nomPropose by remember { mutableStateOf<String?>(null) }
    var specialite by remember { mutableStateOf<Specialite?>(null) }
    LaunchedEffect(Unit) {
        if (existant != null) {
            /* Un médicament déjà suivi dont on a lu la boîte : sa fiche de la base se retrouve par le code. */
            if (base.gtin.isBlank()) return@LaunchedEffect
            repertoire = application.repertoire.await()
            specialite = repertoire?.parCode(base.gtin)?.first
            return@LaunchedEffect
        }
        saisis = vm.medicamentsSaisis()
        repertoire = application.repertoire.await()
    }
    var dansLaBase by remember { mutableStateOf<List<Specialite>>(emptyList()) }
    LaunchedEffect(nom, repertoire) {
        if (existant != null || nom == nomPropose) { dansLaBase = emptyList(); return@LaunchedEffect }
        /* Une recherche par pause de frappe, hors du fil de l'écran : 12 000 noms sur un téléphone modeste. */
        delay(250)
        dansLaBase = withContext(Dispatchers.Default) { repertoire?.chercher(nom, 5).orEmpty() }
    }
    val dejaSaisis = remember(nom, saisis, nomPropose) {
        val q = normaliser(nom)
        if (existant != null || nom == nomPropose || q.length < 2) emptyList()
        else saisis.filter { normaliser(it.nom).startsWith(q) }.distinctBy { normaliser(it.nom) + "|" + it.dosage }.take(3)
    }
    fun choisirSaisi(m: Medicament) {
        nom = m.nom; nomPropose = m.nom; specialite = null
        dci = m.dci; dosage = m.dosage; forme = m.forme; repas = m.repas
        if (m.qteBoite != null) boite = nombre(m.qteBoite)
    }
    fun choisirSpecialite(s: Specialite) {
        nom = s.nom; nomPropose = s.nom; specialite = s; reconnue = null
        if (s.dci.isNotBlank()) dci = s.dci
        dosage = s.dosage
        s.forme?.let { forme = it }
        /* Une seule taille de boîte : on la reprend ; plusieurs : on les propose. */
        repertoire?.presentations(s)?.mapNotNull { quantiteDe(it.libelle, s.forme) }?.distinct()?.singleOrNull()
            ?.let { boite = nombre(it) }
    }

    /* Verse dans la fiche ce que dit le code. Le code-barres a raison sur la péremption et le lot : il est
       encodé, pas deviné. */
    fun appliquer(code: CodeLu?, rep: Repertoire?) {
        if (code == null) { ligneLecture = context.getString(R.string.boite_rien_lu); return }
        if (code.type == TypeCode.TEXTE) { ligneLecture = context.getString(R.string.boite_pas_un_code); return }
        val dit = mutableListOf<String>()
        code.gtin?.let { g ->
            gtin = g
            /* Une boîte vendue en France : son code dit le médicament. On ne remplit que ce qui est vide. */
            val trouve = rep?.parCode(g)
            if (trouve == null) dit += context.getString(R.string.boite_lu_code)
            else {
                val (s, p) = trouve
                dit += s.denomination
                if (nom.isBlank()) { nom = s.nom; nomPropose = s.nom; s.forme?.let { forme = it } }
                if (dosage.isBlank()) dosage = s.dosage
                if (dci.isBlank()) dci = s.dci
                quantiteDe(p.libelle, s.forme)?.let { q ->
                    if (boiteLibre()) boite = nombre(q)
                    dit += context.getString(R.string.boite_lu_quantite, nombre(q), context.getString(s.forme!!.unite))
                }
                specialite = s
            }
            /* Une boîte d'un médicament déjà suivi : proposer, ne rien faire sans l'appui. */
            if (existant == null) etat.traitement.firstOrNull { it.med.gtin == g }?.let { connue = it }
        }
        code.peremption?.let {
            peremption = it; peremptionEcrite = ""
            dit += context.getString(R.string.boite_lu_peremption, dateCourte(it))
        }
        code.lot?.let { lot = it; dit += context.getString(R.string.boite_lu_lot, it) }
        ligneLecture = context.getString(R.string.boite_lu, dit.joinToString(" · ")) +
            if (code.peremption == null) "\n" + context.getString(R.string.boite_sans_date) else ""
    }

    fun traiter(uri: Uri, dos: Boolean) {
        lectureEnCours = true
        ligneLecture = context.getString(R.string.boite_lecture)
        portee.launch {
            val lu = lirePhoto(context, uri, if (dos) 1100 else 720)
            val nomFichier = lu?.let { vm.garderPhoto(it.jpeg) }
            lectureEnCours = false
            if (lu == null || nomFichier == null) { ligneLecture = context.getString(R.string.boite_illisible); return@launch }
            if (dos) photoDos = nomFichier else photo = nomFichier
            appliquer(lu.code, lu.code?.gtin?.let { application.repertoire.await() })
        }
    }

    val priseDeVue = remember { cibleDePriseDeVue(context) }
    val prendre = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) traiter(priseDeVue, dosVise)
    }
    val choisirImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { traiter(it, dosVise) }
    }

    fun enregistrer() {
        if (nom.isBlank()) { nomManquant = true; return }
        val med = base.copy(
            nom = nom.trim(), dci = dci.trim(), dosage = dosage.trim(), forme = forme, repas = repas,
            consignes = consignes.trim(), notes = notes.trim(), debut = debut, fin = fin,
            stock = lireQuantite(stock), seuilAlerte = lireQuantite(seuil), qteBoite = lireQuantite(boite),
            prixBoite = lireQuantite(prix.replace(" ", ""))?.takeIf { it > 0 }?.let { arrondiDevise(it, laDevise.decimales) },
            peremption = peremption, lot = lot.trim(), gtin = gtin, photo = photo, photoDos = photoDos,
        )
        val plan = Plan(
            medId = med.id, profilId = med.profilId, type = type,
            horaires = if (type == TypePlan.SI_BESOIN) emptyList()
            else horaires.map { Horaire(it.heure, lireQuantite(it.dose)?.takeIf { d -> d > 0 } ?: 1.0) }
                .distinctBy { it.heure }.sortedBy { it.heure },
            joursSemaine = jours.toSet(),
            intervalleJours = intervalle.toIntOrNull()?.coerceIn(1, 90) ?: 1,
            cycleOn = cycleOn.toIntOrNull()?.coerceAtLeast(1) ?: 1,
            cycleOff = cycleOff.toIntOrNull()?.coerceAtLeast(0) ?: 0,
            /* Garder l'ancre : sans elle, « un jour sur deux » repartirait d'aujourd'hui à chaque modification. */
            ancre = planBase?.ancre,
        )
        vm.enregistrer(med, listOf(plan))
        fermer()
    }

    Scaffold(
        topBar = {
            BarreHaut(if (existant == null) stringResource(R.string.nouveau_medicament) else base.nom) {
                BoutonCase(R.drawable.ic_valider, stringResource(R.string.enregistrer), ::enregistrer)
                androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                BoutonCase(R.drawable.ic_fermer, stringResource(R.string.fermer), fermer)
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MicroLibelle(stringResource(R.string.boite_titre))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TuilePhoto(stringResource(R.string.boite_face), stringResource(R.string.boite_face_aide),
                    photo.takeIf { it.isNotBlank() }?.let(vm::fichierPhoto), Modifier.weight(1f)) {
                    dosVise = false; choixSource = true
                }
                TuilePhoto(stringResource(R.string.boite_dos), stringResource(R.string.boite_dos_aide),
                    photoDos.takeIf { it.isNotBlank() }?.let(vm::fichierPhoto), Modifier.weight(1f)) {
                    dosVise = true; choixSource = true
                }
            }
            Text(ligneLecture ?: stringResource(R.string.boite_aide), style = MaterialTheme.typography.bodySmall,
                color = if (ligneLecture != null && !lectureEnCours) MaterialTheme.colorScheme.onSurface
                else LocalCouleursStatut.current.repere)
            Filet()

            /* Le champ garde sa sélection ; un nom posé d'ailleurs (une suggestion, le code-barres) y
               arrive le curseur à la fin, pour continuer à taper. */
            var champNom by remember { mutableStateOf(TextFieldValue(nom, TextRange(nom.length))) }
            if (champNom.text != nom) champNom = TextFieldValue(nom, TextRange(nom.length))
            OutlinedTextField(
                champNom, {
                    champNom = it
                    if (it.text != nom) {
                        nom = it.text; nomManquant = false
                        /* Un autre nom : les tailles de boîte du médicament choisi avant ne valent plus. */
                        if (it.text != nomPropose) specialite = null
                    }
                }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.champ_nom)) }, singleLine = true,
                isError = nomManquant,
                supportingText = if (nomManquant) ({ Text(stringResource(R.string.champ_nom_requis)) }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            if (dejaSaisis.isNotEmpty() || dansLaBase.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().cadre()) {
                    dejaSaisis.forEachIndexed { i, m ->
                        if (i > 0) Filet()
                        LigneSuggestion(listOf(m.nom, m.dosage).filter { it.isNotBlank() }.joinToString(" "),
                            stringResource(R.string.repertoire_deja_saisi)) { choisirSaisi(m) }
                    }
                    dansLaBase.forEachIndexed { i, s ->
                        if (i > 0 || dejaSaisis.isNotEmpty()) Filet()
                        val precision = listOfNotNull(
                            s.dci.takeIf { it.isNotBlank() && !s.denomination.contains(it, ignoreCase = true) },
                            s.pays?.let { com.rachk02.pilulier.domaine.nomDuPays(it) },
                            if (s.homeopathie) stringResource(R.string.repertoire_homeopathie) else null,
                            if (!s.commercialisee) stringResource(R.string.repertoire_plus_vendu) else null,
                        ).joinToString(" · ").ifEmpty { null }
                        LigneSuggestion(s.denomination, precision) {
                            choisirSpecialite(s)
                        }
                    }
                }
                /* La source française, seulement quand une suggestion française est montrée. */
                if (dansLaBase.any { it.pays == null }) Text(
                    stringResource(R.string.repertoire_source, repertoire?.miseAJour.orEmpty()),
                    style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere,
                )
                /* Un pays dont la licence l'exige (la Belgique) a sa source sous chaque liste où il figure. */
                dansLaBase.mapNotNull { it.pays }.distinct().forEach { code ->
                    repertoire?.pays?.get(code)?.takeIf { mentionExigee(it) }?.let { SourcePays(code, it, conseil = false) }
                }
            }
            specialite?.let { s ->
                val tailles = remember(s, repertoire) {
                    repertoire?.presentations(s)?.mapNotNull { quantiteDe(it.libelle, s.forme) }?.distinct()?.sorted().orEmpty()
                }
                if (tailles.size > 1) {
                    MicroLibelle(stringResource(R.string.repertoire_boite))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        tailles.forEach { q ->
                            Choix(boite == nombre(q), "${nombre(q)} ${stringResource(forme.unite)}") { boite = nombre(q) }
                        }
                    }
                }
                /* Un médicament étranger n'a pas de fiche : sa source seule. */
                if (s.pays != null) SourcePays(s.pays!!, repertoire?.pays?.get(s.pays!!).orEmpty(), s.procedure)
                else repertoire?.let { r ->
                    /* Le Data Matrix porte « 0 » + le CIP à 13 chiffres. */
                    FicheBase(s, r, gtin.filter { it.isDigit() }.let { if (it.length == 14) it.removePrefix("0") else it }
                        .takeIf { c -> r.presentations(s).any { it.cip13 == c } })
                }
            }
            if (trouvailles.isNotEmpty()) {
                MicroLibelle(stringResource(R.string.carnet_reconnu))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    trouvailles.forEach { t ->
                        /* Une correspondance incertaine (faute de frappe rattrapée) le dit. */
                        Choix(reconnue == t.entree, t.entree.dci + if (t.score < 70) " ?" else "") {
                            reconnue = t.entree
                            dci = t.entree.dci; forme = t.entree.forme; repas = t.entree.repas
                        }
                    }
                }
            }
            reconnue?.let { e ->
                if (e.dosages.isNotEmpty()) {
                    MicroLibelle(stringResource(R.string.carnet_dosages))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        e.dosages.forEach { d -> Choix(dosage == d, d) { dosage = d } }
                    }
                }
                MicroLibelle(stringResource(R.string.carnet_schemas))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    e.schemas.forEach { s ->
                        Choix(schemaRepris == s, s.libelle) {
                            schemaRepris = s
                            if (s.horaires.isEmpty()) type = TypePlan.SI_BESOIN
                            else {
                                type = TypePlan.QUOTIDIEN
                                horaires.clear()
                                horaires.addAll(s.horaires.map { LigneHoraire(it.heure, formatDose(it.dose)) })
                            }
                        }
                    }
                }
                Bandeau(stringResource(R.string.carnet_confirmer), e.note, icone = R.drawable.ic_info)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(dosage, { dosage = it }, Modifier.weight(1f),
                    label = { Text(stringResource(R.string.champ_dosage)) },
                    placeholder = { Text(stringResource(R.string.champ_dosage_exemple)) }, singleLine = true)
                OutlinedTextField(dci, { dci = it }, Modifier.weight(1.4f),
                    label = { Text(stringResource(R.string.champ_dci)) }, singleLine = true)
            }

            MicroLibelle(stringResource(R.string.champ_forme))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Forme.entries.forEach { f ->
                    Choix(forme == f, stringResource(f.libelle), { forme = f })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ChampDate(stringResource(R.string.champ_peremption), peremption, Modifier.weight(1f)) { dateEnCours = "peremption" }
                OutlinedTextField(lot, { lot = it }, Modifier.weight(1f),
                    label = { Text(stringResource(R.string.champ_lot)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
            }
            OutlinedTextField(
                peremptionEcrite, { t -> peremptionEcrite = t; lirePeremptionEcrite(t)?.let { peremption = it } },
                Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.champ_peremption_ecrite)) },
                placeholder = { Text(stringResource(R.string.champ_peremption_exemple)) },
                singleLine = true,
            )
            etatPeremption(peremption)?.let { e ->
                Text(libellePeremption(e), style = MaterialTheme.typography.bodySmall,
                    color = if (e.niveau == NiveauPeremption.BON) LocalCouleursStatut.current.repere else MaterialTheme.colorScheme.error)
            }
            /* En grand texte, les deux boutons ne tiennent pas côte à côte : le second passe dessous
               plutôt que de couper son mot. */
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val aLire = (photoDos.takeIf { it.isNotBlank() } ?: photo.takeIf { it.isNotBlank() })?.let(vm::fichierPhoto)
                if (aLire != null) BoutonSecondaire(stringResource(R.string.boite_agrandir), { loupe = aLire }, icone = R.drawable.ic_loupe)
                if (peremption != null) BoutonDiscret(stringResource(R.string.sans_peremption), { peremption = null; peremptionEcrite = "" })
            }

            Filet()
            MicroLibelle(stringResource(R.string.champ_plan))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TypePlan.entries.forEach { t ->
                    Choix(type == t, stringResource(t.libelle), { type = t })
                }
            }
            when (type) {
                TypePlan.CERTAINS_JOURS -> {
                    MicroLibelle(stringResource(R.string.champ_jours))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        /* Lundi d'abord ; 0 = dimanche, comme l'ancien. */
                        listOf(1, 2, 3, 4, 5, 6, 0).forEach { j ->
                            Choix(j in jours, stringResource(JOURS_COURTS[j])) { if (j in jours) jours.remove(j) else jours.add(j) }
                        }
                    }
                }
                TypePlan.INTERVALLE -> OutlinedTextField(
                    intervalle, { intervalle = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.champ_intervalle)) },
                    supportingText = { Text(stringResource(R.string.champ_intervalle_aide)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                )
                TypePlan.CYCLE -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(cycleOn, { cycleOn = it.filter(Char::isDigit) }, Modifier.weight(1f),
                        label = { Text(stringResource(R.string.champ_cycle_on)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(cycleOff, { cycleOff = it.filter(Char::isDigit) }, Modifier.weight(1f),
                        label = { Text(stringResource(R.string.champ_cycle_off)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                else -> Unit
            }

            if (type != TypePlan.SI_BESOIN) {
                MicroLibelle(stringResource(R.string.champ_horaires))
                val unite = stringResource(forme.unite)
                horaires.forEach { l ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { heureEnCours = l }, Modifier.heightIn(min = 56.dp),
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(Planche.filet, MaterialTheme.colorScheme.onSurface)) {
                            Text(l.heure.format(HH_MM), style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface)
                        }
                        OutlinedTextField(
                            l.dose, { l.dose = it }, Modifier.weight(1f),
                            label = { Text(stringResource(R.string.champ_dose)) },
                            suffix = { Text(unite) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        IconButton(onClick = {
                            horaires.remove(l)
                            if (horaires.isEmpty()) horaires.add(LigneHoraire(LocalTime.of(8, 0), "1"))
                        }, Modifier.size(48.dp)) {
                            Icon(painterResource(R.drawable.ic_supprimer), stringResource(R.string.retirer))
                        }
                    }
                }
                BoutonSecondaire(stringResource(R.string.ajouter_heure), {
                    val derniere = horaires.lastOrNull()
                    val h = derniere?.let { minOf(23, it.heure.hour + 6) } ?: 8
                    horaires.add(LigneHoraire(LocalTime.of(h, 0), derniere?.dose ?: "1"))
                }, icone = R.drawable.ic_ajouter)
                Text(stringResource(R.string.avertissement_horaires), style = MaterialTheme.typography.bodySmall,
                    color = LocalCouleursStatut.current.repere)
            }

            MicroLibelle(stringResource(R.string.champ_repas))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Repas.entries.forEach { r ->
                    Choix(repas == r, stringResource(r.libelle), { repas = r })
                }
            }
            OutlinedTextField(consignes, { consignes = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.champ_consignes)) },
                placeholder = { Text(stringResource(R.string.champ_consignes_exemple)) })

            Filet()
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChampDate(stringResource(R.string.champ_debut), debut, Modifier.weight(1f)) { dateEnCours = "debut" }
                ChampDate(stringResource(R.string.champ_fin), fin, Modifier.weight(1f)) { dateEnCours = "fin" }
            }
            if (fin != null) BoutonDiscret(stringResource(R.string.sans_fin), { fin = null })

            Filet()
            /* L'un sous l'autre : côte à côte, en grand texte, les libellés sont coupés. */
            ChampNombre(stringResource(R.string.champ_stock), stock, Modifier.fillMaxWidth()) { stock = it }
            ChampNombre(stringResource(R.string.champ_seuil), seuil, Modifier.fillMaxWidth()) { seuil = it }
            ChampNombre(stringResource(R.string.champ_boite), boite, Modifier.fillMaxWidth()) { boite = it; boiteTouchee = true }
            Text(stringResource(R.string.champ_stock_aide), style = MaterialTheme.typography.bodySmall,
                color = LocalCouleursStatut.current.repere)
            ChampNombre(stringResource(R.string.champ_prix, laDevise.libelle), prix, Modifier.fillMaxWidth()) { prix = it }

            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.champ_notes)) },
                placeholder = { Text(stringResource(R.string.champ_notes_exemple)) }, minLines = 2)

            BoutonPrincipal(stringResource(R.string.enregistrer), ::enregistrer, Modifier.fillMaxWidth())
            if (existant != null) {
                BoutonSecondaire(stringResource(R.string.supprimer), { confirmerSuppression = true },
                    Modifier.fillMaxWidth(), icone = R.drawable.ic_supprimer, danger = true)
            }
        }
    }

    heureEnCours?.let { l ->
        val horloge = rememberTimePickerState(l.heure.hour, l.heure.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { heureEnCours = null },
            text = echelle { TimePicker(horloge) },
            confirmButton = echelle {
                BoutonPrincipal(stringResource(R.string.choisir), { l.heure = LocalTime.of(horloge.hour, horloge.minute); heureEnCours = null })
            },
            dismissButton = echelle { BoutonDiscret(stringResource(R.string.annuler), { heureEnCours = null }) },
            shape = MaterialTheme.shapes.small,
        )
    }

    dateEnCours?.let { quel ->
        val initiale = when (quel) { "debut" -> debut; "fin" -> fin; else -> peremption }
        val calendrier = rememberDatePickerState(
            initialSelectedDateMillis = (initiale ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { dateEnCours = null },
            confirmButton = echelle {
                BoutonPrincipal(stringResource(R.string.choisir), {
                    /* Le sélecteur rend minuit UTC : on le relit en UTC pour ne pas glisser d'un jour. */
                    val choisie = calendrier.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    when (quel) { "debut" -> debut = choisie; "fin" -> fin = choisie; else -> peremption = choisie }
                    dateEnCours = null
                })
            },
            dismissButton = echelle { BoutonDiscret(stringResource(R.string.annuler), { dateEnCours = null }) },
            shape = MaterialTheme.shapes.small,
        ) { Echelle { DatePicker(calendrier) } }
    }

    if (choixSource) {
        val actuelle = (if (dosVise) photoDos else photo).takeIf { it.isNotBlank() }
        AlertDialog(
            onDismissRequest = { choixSource = false },
            title = echelle {
                Text(stringResource(if (dosVise) R.string.boite_dos else R.string.boite_face), style = MaterialTheme.typography.titleMedium)
            },
            shape = MaterialTheme.shapes.small,
            text = echelle {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BoutonPrincipal(stringResource(R.string.boite_prendre), {
                        choixSource = false
                        /* Pas d'appareil photo : le dire, jamais un bouton qui ne fait rien. */
                        try { com.rachk02.pilulier.verrou.Verrou.accompagner(context); prendre.launch(priseDeVue) } catch (e: ActivityNotFoundException) {
                            ligneLecture = context.getString(R.string.boite_pas_d_appareil)
                        }
                    }, Modifier.fillMaxWidth(), icone = R.drawable.ic_appareil)
                    BoutonSecondaire(stringResource(R.string.boite_choisir), {
                        choixSource = false; com.rachk02.pilulier.verrou.Verrou.accompagner(context); choisirImage.launch("image/*")
                    }, Modifier.fillMaxWidth())
                    if (actuelle != null) {
                        BoutonSecondaire(stringResource(R.string.boite_agrandir), {
                            choixSource = false; loupe = vm.fichierPhoto(actuelle)
                        }, Modifier.fillMaxWidth(), icone = R.drawable.ic_loupe)
                        BoutonSecondaire(stringResource(R.string.boite_retirer), {
                            choixSource = false; if (dosVise) photoDos = "" else photo = ""
                        }, Modifier.fillMaxWidth(), icone = R.drawable.ic_supprimer, danger = true)
                    }
                }
            },
            confirmButton = echelle { BoutonDiscret(stringResource(R.string.annuler), { choixSource = false }) },
        )
    }

    loupe?.let { f -> Loupe(f) { loupe = null } }

    connue?.let { l ->
        val unite = stringResource(l.med.forme.unite)
        val plan = l.plans.firstOrNull()
        val repere = LocalCouleursStatut.current.repere
        AlertDialog(
            onDismissRequest = { connue = null },
            title = echelle { Text(stringResource(R.string.connue_titre), style = MaterialTheme.typography.titleMedium) },
            shape = MaterialTheme.shapes.small,
            text = echelle {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.connue_detail,
                        de(listOf(l.med.nom, l.med.dosage).filter { it.isNotBlank() }.joinToString(" "))))
                    plan?.horaires?.takeIf { it.isNotEmpty() }?.let { h ->
                        Text(stringResource(R.string.connue_horaires,
                            h.sortedBy { it.heure }.joinToString("   ") { "${it.texte} · ${formatDose(it.dose)} $unite" }),
                            style = MaterialTheme.typography.bodySmall, color = repere)
                    }
                    BoutonPrincipal(stringResource(R.string.connue_maj), {
                        /* La même fiche, la boîte neuve : péremption, lot et photos ; les horaires ne bougent pas. */
                        vm.enregistrer(l.med.copy(
                            peremption = peremption ?: l.med.peremption, lot = lot.trim().ifBlank { l.med.lot }, gtin = gtin,
                            photo = photo.ifBlank { l.med.photo }, photoDos = photoDos.ifBlank { l.med.photoDos },
                        ), l.plans)
                        vm.annoncer(context.getString(R.string.connue_mise_a_jour, de(l.med.nom)))
                        connue = null
                        fermer()
                    }, Modifier.fillMaxWidth())
                    Text(stringResource(R.string.connue_maj_detail), style = MaterialTheme.typography.bodySmall, color = repere)
                    BoutonSecondaire(stringResource(R.string.connue_reprendre), {
                        val m = l.med
                        nom = m.nom; dci = m.dci; dosage = m.dosage; forme = m.forme; repas = m.repas
                        consignes = m.consignes; notes = m.notes; boite = nombre(m.qteBoite)
                        plan?.let { p ->
                            type = p.type
                            jours.clear(); jours.addAll(p.joursSemaine)
                            if (p.intervalleJours > 1) intervalle = p.intervalleJours.toString()
                            if (p.cycleOn > 0) cycleOn = p.cycleOn.toString()
                            if (p.cycleOff > 0) cycleOff = p.cycleOff.toString()
                            if (p.horaires.isNotEmpty()) {
                                horaires.clear(); horaires.addAll(p.horaires.map { LigneHoraire(it.heure, formatDose(it.dose)) })
                            }
                        }
                        ligneLecture = context.getString(R.string.connue_repris, m.nom)
                        connue = null
                    }, Modifier.fillMaxWidth())
                    Text(stringResource(R.string.connue_reprendre_detail), style = MaterialTheme.typography.bodySmall, color = repere)
                }
            },
            confirmButton = echelle { BoutonDiscret(stringResource(R.string.connue_nouveau), { connue = null }) },
        )
    }

    if (confirmerSuppression && existant != null) {
        AlertDialog(
            onDismissRequest = { confirmerSuppression = false },
            title = echelle { Text(stringResource(R.string.supprimer_titre, existant.med.nom), style = MaterialTheme.typography.titleMedium) },
            shape = MaterialTheme.shapes.small,
            text = echelle { Text(stringResource(R.string.supprimer_detail)) },
            confirmButton = echelle {
                BoutonSecondaire(stringResource(R.string.supprimer),
                    { vm.supprimer(existant.med.id); confirmerSuppression = false; fermer() }, danger = true)
            },
            dismissButton = echelle { BoutonDiscret(stringResource(R.string.annuler), { confirmerSuppression = false }) },
        )
    }
}


@Composable
private fun ChampDate(libelle: String, valeur: LocalDate?, modifier: Modifier, ouvrir: () -> Unit) {
    OutlinedButton(onClick = ouvrir, modifier.heightIn(min = 56.dp), shape = MaterialTheme.shapes.small,
        border = BorderStroke(Planche.filet, MaterialTheme.colorScheme.outline)) {
        Column(horizontalAlignment = Alignment.Start, modifier = Modifier.fillMaxWidth()) {
            MicroLibelle(libelle)
            Text(valeur?.let { dateCourte(it) } ?: "-", style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ChampNombre(libelle: String, valeur: String, modifier: Modifier, changer: (String) -> Unit) {
    OutlinedTextField(
        valeur, changer, modifier, label = { Text(libelle) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}
