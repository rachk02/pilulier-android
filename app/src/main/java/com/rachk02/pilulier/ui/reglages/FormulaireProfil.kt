package com.rachk02.pilulier.ui.reglages

import com.rachk02.pilulier.domaine.de
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.donnees.Profil
import com.rachk02.pilulier.ui.BarreHaut
import com.rachk02.pilulier.ui.BoutonCase
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Choix
import com.rachk02.pilulier.ui.Confirmation
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.domaine.graineDe
import com.rachk02.pilulier.domaine.hashGraine
import com.rachk02.pilulier.domaine.serieDeGraines
import com.rachk02.pilulier.ui.BoutonDiscret
import com.rachk02.pilulier.ui.Portrait
import com.rachk02.pilulier.ui.PortraitGraine
import com.rachk02.pilulier.ui.ageDe
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.theme.Planche

/* Les liens proposés (schema.js, RELATIONS). */
private val RELATIONS = listOf("Père", "Mère", "Moi", "Conjoint(e)", "Enfant", "Frère", "Sœur",
    "Grand-père", "Grand-mère", "Proche")

/**
 * La fiche d'un profil (profiles.js, openProfileForm). Le médecin et la pharmacie servent au bouton
 * « appeler » des signes à ne pas laisser passer et à la liste pour la pharmacie.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun FormulaireProfil(etat: EtatApp, profilId: Long?, vm: PilulierViewModel, fermer: () -> Unit) {
    val base = remember(profilId) { etat.profils.firstOrNull { it.id == profilId } ?: Profil(nom = "") }
    var nom by remember { mutableStateOf(base.nom) }
    var relation by remember { mutableStateOf(base.relation) }
    var medecin by remember { mutableStateOf(base.medecinNom) }
    var medecinTel by remember { mutableStateOf(base.medecinTelephone) }
    var pharmacie by remember { mutableStateOf(base.pharmacieNom) }
    var pharmacieTel by remember { mutableStateOf(base.pharmacieTelephone) }
    var notes by remember { mutableStateOf(base.notes) }
    var naissance by remember { mutableStateOf(base.naissance) }
    var sexe by remember { mutableStateOf(base.sexe) }
    var groupe by remember { mutableStateOf(base.groupeSanguin) }
    var poids by remember { mutableStateOf(base.poidsKg?.let { com.rachk02.pilulier.domaine.nombreMesure(it, 1) } ?: "") }
    var allergies by remember { mutableStateOf(base.allergies) }
    var aucuneAllergie by remember { mutableStateOf(base.aucuneAllergie) }
    var pathologies by remember { mutableStateOf(base.pathologies) }
    var urgenceNom by remember { mutableStateOf(base.urgenceNom) }
    var urgenceTel by remember { mutableStateOf(base.urgenceTelephone) }
    var choixDate by remember { mutableStateOf(false) }
    var nomManquant by remember { mutableStateOf(false) }
    var confirmer by remember { mutableStateOf(false) }

    /* Le portrait (profiles.js) : une planche de visages tirés de graines, une photo, ou les initiales. La
       graine choisie est gardée telle quelle : le visage ne changera plus. */
    var avatarType by remember { mutableStateOf(base.avatarType.ifEmpty { "doodle" }) }
    var avatarValeur by remember {
        mutableStateOf(if (base.avatarType.isEmpty()) graineDe("", "", base.nom).toUInt().toString() else base.avatarValeur)
    }
    var graines by remember {
        mutableStateOf(
            if (avatarType == "doodle" && avatarValeur.toLongOrNull() != null)
                listOf(avatarValeur.toLong().toInt()) + serieDeGraines(11, kotlin.random.Random.nextInt())
            else serieDeGraines(12, if (base.nom.isNotEmpty()) hashGraine(base.nom) else kotlin.random.Random.nextInt()))
    }
    val contexte = androidx.compose.ui.platform.LocalContext.current
    val portee = androidx.compose.runtime.rememberCoroutineScope()
    val choisirPhoto = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) portee.launch {
            val jpeg = com.rachk02.pilulier.boite.photoCarree(contexte, uri)
            val nomFichier = jpeg?.let { vm.garderPhoto(it) }
            if (nomFichier == null) vm.annoncer(com.rachk02.pilulier.ui.Message(R.string.boite_illisible))
            else { avatarType = "photo"; avatarValeur = nomFichier }
        }
    }

    fun enregistrer() {
        if (nom.isBlank()) { nomManquant = true; return }
        vm.enregistrerProfil(base.copy(nom = nom.trim(), relation = relation, medecinNom = medecin.trim(),
            medecinTelephone = medecinTel.trim(), pharmacieNom = pharmacie.trim(),
            pharmacieTelephone = pharmacieTel.trim(), notes = notes.trim(), naissance = naissance, sexe = sexe,
            groupeSanguin = groupe, poidsKg = poids.trim().replace(',', '.').toDoubleOrNull(),
            allergies = allergies.trim(), aucuneAllergie = aucuneAllergie && allergies.isBlank(),
            pathologies = pathologies.trim(), urgenceNom = urgenceNom.trim(), urgenceTelephone = urgenceTel.trim(),
            avatarType = avatarType, avatarValeur = avatarValeur))
        fermer()
    }

    Scaffold(
        topBar = {
            BarreHaut(if (base.id == 0L) stringResource(R.string.profil_nouveau) else base.nom) {
                BoutonCase(R.drawable.ic_valider, stringResource(R.string.enregistrer), ::enregistrer)
                Spacer(Modifier.size(8.dp))
                BoutonCase(R.drawable.ic_fermer, stringResource(R.string.fermer), fermer)
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = Planche.marge, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            /* ---------- le portrait ---------- */
            val apercu = base.copy(nom = nom, sexe = sexe, naissance = naissance, avatarType = avatarType, avatarValeur = avatarValeur)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Portrait(apercu, 104.dp)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoutonSecondaire(stringResource(R.string.portrait_photo), { com.rachk02.pilulier.verrou.Verrou.accompagner(contexte); choisirPhoto.launch("image/*") }, icone = R.drawable.ic_appareil)
                    BoutonSecondaire(stringResource(R.string.portrait_initiales), { avatarType = "initials" }, icone = R.drawable.ic_texte)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                MicroLibelle(stringResource(R.string.portrait_choisir), Modifier.weight(1f))
                BoutonDiscret(stringResource(R.string.portrait_autre_serie), { graines = serieDeGraines(12, kotlin.random.Random.nextInt()) })
            }
            /* La planche : quatre visages par rangée, sur toute la largeur. */
            val age = ageDe(naissance)
            graines.chunked(4).forEach { rangee -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rangee.forEach { g ->
                    val choisi = avatarType == "doodle" && avatarValeur == g.toUInt().toString()
                    PortraitGraine(g, sexe.ifEmpty { null }, age, androidx.compose.ui.unit.Dp.Unspecified,
                        Modifier.weight(1f).aspectRatio(1f).border(if (choisi) Planche.filetAppuye else Planche.filet,
                            if (choisi) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.shapes.small)
                            .clickable(onClickLabel = stringResource(R.string.portrait_ce_visage)) {
                                avatarType = "doodle"; avatarValeur = g.toUInt().toString()
                            })
                }
            } }
            Text(stringResource(R.string.portrait_aide), style = MaterialTheme.typography.bodySmall,
                color = com.rachk02.pilulier.ui.theme.LocalCouleursStatut.current.repere)
            Filet()
            OutlinedTextField(nom, { nom = it; nomManquant = false }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_nom)) }, singleLine = true, isError = nomManquant,
                supportingText = if (nomManquant) ({ Text(stringResource(R.string.champ_nom_requis)) }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            MicroLibelle(stringResource(R.string.profil_relation))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RELATIONS.forEach { r -> Choix(relation == r, r) { relation = if (relation == r) "" else r } }
            }
            Filet()
            OutlinedTextField(medecin, { medecin = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_medecin)) }, singleLine = true,
                placeholder = { Text("Dr Martin") })
            OutlinedTextField(medecinTel, { medecinTel = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_medecin_tel)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            OutlinedTextField(pharmacie, { pharmacie = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_pharmacie)) }, singleLine = true,
                placeholder = { Text("Pharmacie du Centre") })
            OutlinedTextField(pharmacieTel, { pharmacieTel = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_pharmacie_tel)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.champ_notes)) }, minLines = 2)

            /* Ce que lit un secouriste sur la fiche d'urgence. Rien n'est obligatoire. */
            Filet()
            MicroLibelle(stringResource(R.string.profil_pour_urgence))
            com.rachk02.pilulier.ui.BoutonSecondaire(
                naissance?.let { stringResource(R.string.profil_ne_le, com.rachk02.pilulier.domaine.dateCourte(it)) }
                    ?: stringResource(R.string.profil_naissance), { choixDate = true }, Modifier.fillMaxWidth())
            MicroLibelle(stringResource(R.string.profil_sexe))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choix(sexe == "M", stringResource(R.string.profil_homme)) { sexe = if (sexe == "M") "" else "M" }
                Choix(sexe == "F", stringResource(R.string.profil_femme)) { sexe = if (sexe == "F") "" else "F" }
            }
            MicroLibelle(stringResource(R.string.profil_groupe))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-").forEach { g ->
                    Choix(groupe == g, g) { groupe = if (groupe == g) "" else g }
                }
            }
            OutlinedTextField(poids, { poids = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.profil_poids)) },
                singleLine = true, suffix = { Text("kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(allergies, { allergies = it; if (it.isNotBlank()) aucuneAllergie = false }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_allergies)) }, minLines = 1)
            /* « Aucune » se déclare : un champ vide ne doit jamais s'imprimer « aucune allergie ». */
            if (allergies.isBlank()) {
                Choix(aucuneAllergie, stringResource(R.string.profil_aucune_allergie)) { aucuneAllergie = !aucuneAllergie }
            }
            OutlinedTextField(pathologies, { pathologies = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_pathologies)) }, minLines = 1)
            OutlinedTextField(urgenceNom, { urgenceNom = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_prevenir)) }, singleLine = true, placeholder = { Text("Marie Dupont") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            OutlinedTextField(urgenceTel, { urgenceTel = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.profil_prevenir_tel)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            BoutonPrincipal(stringResource(R.string.enregistrer), ::enregistrer, Modifier.fillMaxWidth())
            if (base.id != 0L) {
                BoutonSecondaire(stringResource(R.string.supprimer), { confirmer = true }, Modifier.fillMaxWidth(),
                    icone = R.drawable.ic_supprimer, danger = true)
            }
        }
    }

    if (choixDate) {
        val etatDate = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = (naissance ?: java.time.LocalDate.of(1955, 1, 1))
                .atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { choixDate = false },
            confirmButton = com.rachk02.pilulier.ui.theme.echelle {
                BoutonPrincipal(stringResource(R.string.choisir), {
                    /* Le sélecteur rend minuit UTC : on le relit en UTC pour ne pas glisser d'un jour. */
                    naissance = etatDate.selectedDateMillis?.let {
                        java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                    }
                    choixDate = false
                })
            },
            dismissButton = com.rachk02.pilulier.ui.theme.echelle {
                com.rachk02.pilulier.ui.BoutonDiscret(stringResource(R.string.annuler), { choixDate = false })
            },
            shape = MaterialTheme.shapes.small,
        ) { com.rachk02.pilulier.ui.theme.Echelle { androidx.compose.material3.DatePicker(etatDate) } }
    }

    if (confirmer) Confirmation(
        stringResource(R.string.profil_supprimer_titre, de(base.nom)), stringResource(R.string.profil_supprimer_message),
        stringResource(R.string.supprimer), danger = true,
        confirmer = { vm.supprimerProfil(base.id); confirmer = false; fermer() }, annuler = { confirmer = false },
    )
}
