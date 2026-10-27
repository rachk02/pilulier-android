package com.rachk02.pilulier.ui.reglages

import com.rachk02.pilulier.domaine.de
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.CONSIGNES_GENERALES
import com.rachk02.pilulier.domaine.DEVISES
import com.rachk02.pilulier.domaine.devise
import com.rachk02.pilulier.domaine.taux
import com.rachk02.pilulier.donnees.Chiffrement
import com.rachk02.pilulier.donnees.ChoixTheme
import com.rachk02.pilulier.donnees.Reglages
import com.rachk02.pilulier.donnees.TailleTexte
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Confirmation
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.Feuille
import com.rachk02.pilulier.ui.FeuilleChoix
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.Interrupteur
import com.rachk02.pilulier.ui.LigneReglage
import com.rachk02.pilulier.ui.Message
import com.rachk02.pilulier.ui.Option
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.Section
import com.rachk02.pilulier.ui.Valeur
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/*
 * Les réglages (settings.js). Seules y figurent les lignes qui font quelque chose aujourd'hui : un bouton
 * qui ne répond pas est pire qu'un bouton absent. Sonnerie, voix, alarmes, suivi à distance, agenda et
 * fiche d'urgence viendront avec ce qu'ils règlent.
 */
private enum class Choix { THEME, TAILLE, FENETRE, DEBIT, DEVISE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EcranReglages(
    etat: EtatApp,
    vm: PilulierViewModel,
    padding: PaddingValues,
    ouvrirProfil: (Long?) -> Unit,
    allerAuSuivi: () -> Unit,
) {
    val r = etat.reglages
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var choix by remember { mutableStateOf<Choix?>(null) }
    var consignes by remember { mutableStateOf(false) }
    var urgence by remember { mutableStateOf(false) }
    var confirmerExemples by remember { mutableStateOf(false) }
    var confirmerEffacer by remember { mutableStateOf(false) }
    var aRestaurer by remember { mutableStateOf<String?>(null) }
    var aDechiffrer by remember { mutableStateOf<String?>(null) }
    var sauvegarde by remember { mutableStateOf(false) }
    /*
     * Le mot de passe attend en mémoire le temps de choisir où enregistrer ; il n'est jamais gardé ailleurs.
     * Le mode, lui, survit à une reconstruction de l'écran : s'il dit « chiffrée » et que le mot de passe a
     * disparu entre-temps, on refuse plutôt que d'enregistrer en clair sans le dire.
     */
    var mdpEnAttente by remember { mutableStateOf<CharArray?>(null) }
    var modeSauvegarde by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var conversion by remember { mutableStateOf<Conversion?>(null) }
    var sonnerie by remember { mutableStateOf(false) }
    /* Le groupe ouvert et la recherche ; le retour d'Android referme le groupe avant de quitter. */
    var groupeOuvert by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var recherche by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val g = groupeOuvert?.let { n -> Groupe.entries.firstOrNull { it.name == n } }
    androidx.activity.compose.BackHandler(enabled = g != null || recherche.isNotEmpty()) {
        if (g != null) groupeOuvert = null else recherche = ""
    }
    val ouvrir: (Groupe) -> Unit = { groupeOuvert = it.name; recherche = "" }
    /*
     * Ce qui coûte est pris une fois pour tout l'écran, pas dans les sections : la liste défile, chaque
     * section quitte puis retrouve l'écran, et y refaire ces appels figeait le défilement. La voix surtout :
     * ouvrir le moteur de synthèse se fait sur le fil de l'interface, à chaque retour de la section.
     */
    val (voix, etatVoix) = voixDeLEcran()
    val rappels = etatRappels()
    val sourcesPays by produceState<Map<String, Map<String, String>>>(emptyMap()) {
        value = (contexte.applicationContext as com.rachk02.pilulier.PilulierApplication).sourcesPays()
    }
    val majRepertoire by produceState<String?>(null) {
        value = (contexte.applicationContext as com.rachk02.pilulier.PilulierApplication).majRepertoire()
    }
    val version = remember {
        runCatching { contexte.packageManager.getPackageInfo(contexte.packageName, 0).versionName }.getOrNull() ?: "-"
    }

    val ecrire = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val mdp = mdpEnAttente
        val chiffree = modeSauvegarde == "chiffree"
        mdpEnAttente = null; modeSauvegarde = ""
        if (uri == null) { mdp?.fill('\u0000'); return@rememberLauncherForActivityResult }
        if (chiffree && mdp == null) { vm.annoncer(Message(R.string.sv_recommencer)); return@rememberLauncherForActivityResult }
        portee.launch {
            val ok = runCatching {
                val clair = vm.exporter()
                val texte = if (mdp != null) withContext(Dispatchers.Default) { Chiffrement.chiffrer(clair, mdp) } else clair
                withContext(Dispatchers.IO) {
                    contexte.contentResolver.openOutputStream(uri)?.use { it.write(texte.toByteArray()) } ?: error("flux")
                }
            }.isSuccess
            mdp?.fill('\u0000')
            vm.annoncer(Message(when {
                !ok -> R.string.reg_sauvegarde_echec
                mdp != null -> R.string.sv_ok
                else -> R.string.reg_sauvegarde_ok
            }))
        }
    }
    val lire = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        portee.launch {
            val texte = runCatching {
                withContext(Dispatchers.IO) { contexte.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }
            }.getOrNull()
            when {
                texte == null -> vm.annoncer(Message(R.string.reg_lecture_echec))
                Chiffrement.estChiffree(texte) -> aDechiffrer = texte
                else -> aRestaurer = texte
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = Planche.marge, end = Planche.marge, top = padding.calculateTopPadding() + Planche.marge,
            bottom = padding.calculateBottomPadding() + 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(Planche.espace),
    ) {
        if (g == null) {
            item { ChampRecherche(recherche) { recherche = it } }
            item { if (recherche.isBlank()) ListeGroupes(ouvrir) else ResultatsRecherche(recherche, ouvrir) }
        } else item { EnteteGroupe(g) { groupeOuvert = null } }
        if (g == Groupe.AFFICHAGE) item {
            Section(stringResource(R.string.reg_apparence)) {
                LigneReglage(stringResource(R.string.reg_theme), stringResource(R.string.reg_theme_detail), R.drawable.ic_lune,
                    { choix = Choix.THEME }) { Valeur(libelleTheme(r.theme)) }
                Filet()
                LigneReglage(stringResource(R.string.reg_taille), stringResource(R.string.reg_taille_detail), R.drawable.ic_texte,
                    { choix = Choix.TAILLE }) { Valeur(libelleTaille(r.taille)) }
                Filet()
                LigneReglage(stringResource(R.string.reg_contraste), stringResource(R.string.reg_contraste_detail), R.drawable.ic_soleil,
                    { vm.regler(Reglages.CONTRASTE, (!r.contraste).toString()) }) {
                    Interrupteur(r.contraste) { vm.regler(Reglages.CONTRASTE, it.toString()) }
                }
            }
        }
        if (g == Groupe.RAPPELS) item {
            Section(stringResource(R.string.reg_rappels)) {
                LigneReglage(stringResource(R.string.reg_fenetre), stringResource(R.string.reg_fenetre_detail), R.drawable.ic_heure,
                    { choix = Choix.FENETRE }) { Valeur(stringResource(R.string.reg_minutes, r.fenetreMinutes.toInt())) }
                Filet()
                LigneSonnerie { sonnerie = true }
            }
        }
        if (g == Groupe.SECURITE) item { com.rachk02.pilulier.verrou.SectionVerrou(vm) }
        if (g == Groupe.RAPPELS) item { Section(stringResource(R.string.reg_rappels_systeme)) { SectionRappelsSysteme(vm, rappels) } }
        if (g == Groupe.RAPPELS) item { Section(stringResource(R.string.voix_titre)) { SectionVoix(r, vm, voix, etatVoix) { choix = Choix.DEBIT } } }
        if (g == Groupe.PERSONNES) item { SectionProche(r, vm, allerAuSuivi) }
        if (g == Groupe.PERSONNES) item { com.rachk02.pilulier.ui.distance.SectionSuiviDistance(etat, vm) }
        if (g == Groupe.TRAITEMENT) item {
            Section(stringResource(R.string.reg_traitement)) {
                LigneReglage(stringResource(R.string.reg_stock), stringResource(R.string.reg_stock_detail), R.drawable.ic_boite,
                    { vm.regler(Reglages.STOCK_AUTO, (!r.stockAuto).toString()) }) {
                    Interrupteur(r.stockAuto) { vm.regler(Reglages.STOCK_AUTO, it.toString()) }
                }
                Filet()
                LigneReglage(stringResource(R.string.reg_devise), stringResource(R.string.reg_devise_detail),
                    surClic = { choix = Choix.DEVISE }) { Valeur(devise(r.devise).libelle) }
                Filet()
                /* Deux unités en usage selon le pays et le lecteur : on écrit celle de l'appareil. */
                LigneReglage(stringResource(R.string.reg_glycemie), stringResource(R.string.reg_glycemie_detail),
                    surClic = { vm.regler(Reglages.GLYCEMIE_MMOL, (!r.glycemieMmol).toString()) }) {
                    Valeur(if (r.glycemieMmol) "mmol/L" else "g/L")
                }
            }
        }
        if (g == Groupe.AFFICHAGE) item {
            Section(stringResource(R.string.reg_simple)) {
                LigneReglage(stringResource(R.string.reg_simple_ecran), stringResource(R.string.reg_simple_ecran_detail),
                    R.drawable.ic_personne, { vm.regler(Reglages.MODE_SIMPLE, (!r.modeSimple).toString()) }) {
                    Interrupteur(r.modeSimple) { vm.regler(Reglages.MODE_SIMPLE, it.toString()) }
                }
                Filet()
                LigneReglage(stringResource(R.string.reg_simple_sortie), stringResource(R.string.reg_simple_sortie_detail),
                    R.drawable.ic_bouclier, { vm.regler(Reglages.SORTIE_PROTEGEE, (!r.sortieProtegee).toString()) }) {
                    Interrupteur(r.sortieProtegee) { vm.regler(Reglages.SORTIE_PROTEGEE, it.toString()) }
                }
                Filet()
                Text(stringResource(R.string.reg_simple_note), style = MaterialTheme.typography.bodySmall,
                    color = LocalCouleursStatut.current.repere, modifier = Modifier.padding(16.dp))
            }
        }
        if (g == Groupe.PERSONNES) item {
            Section(stringResource(R.string.reg_profils)) {
                etat.profils.forEachIndexed { i, p ->
                    if (i > 0) Filet()
                    val nb = if (p.id == etat.profil?.id) etat.traitement.size else null
                    LigneReglage(
                        p.nom,
                        listOfNotNull(p.relation.takeIf { it.isNotBlank() },
                            nb?.let { contexte.resources.getQuantityString(R.plurals.nb_medicaments, it, it) })
                            .joinToString(" · ").ifEmpty { null },
                        R.drawable.ic_personne, { ouvrirProfil(p.id) }, debut = { com.rachk02.pilulier.ui.Portrait(p, 48.dp) },
                    ) {
                        if (p.id == etat.profil?.id) Valeur(stringResource(R.string.reg_ouvert))
                        else BoutonSecondaire(stringResource(R.string.reg_ouvrir), { vm.choisirProfil(p.id) })
                    }
                }
                if (etat.profils.isNotEmpty()) Filet()
                LigneReglage(stringResource(R.string.reg_ajouter_profil), icone = R.drawable.ic_ajouter, surClic = { ouvrirProfil(null) })
            }
        }
        if (g == Groupe.URGENCE) item {
            Section(stringResource(R.string.reg_urgence)) {
                if (etat.profil != null) {
                    LigneReglage(stringResource(R.string.urg_titre), stringResource(R.string.urg_ligne), R.drawable.ic_bouclier,
                        surClic = { urgence = true })
                    Filet()
                }
                LigneReglage(stringResource(R.string.reg_consignes), icone = R.drawable.ic_alerte, surClic = { consignes = true })
            }
        }
        if (g == Groupe.DONNEES) item {
            Section(stringResource(R.string.reg_donnees)) {
                LigneReglage(stringResource(R.string.reg_sauvegarder), stringResource(R.string.reg_sauvegarder_detail),
                    R.drawable.ic_telecharger, { sauvegarde = true })
                Filet()
                LigneReglage(stringResource(R.string.reg_restaurer), stringResource(R.string.reg_restaurer_detail),
                    R.drawable.ic_televerser, { com.rachk02.pilulier.verrou.Verrou.accompagner(contexte); lire.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) })
                Filet()
                /* Le traitement dans l'agenda du téléphone : un filet de sécurité de plus, tenu par l'agenda. */
                etat.profil?.let { p ->
                    LigneReglage(stringResource(R.string.reg_agenda), stringResource(R.string.reg_agenda_detail, de(p.nom)),
                        R.drawable.ic_onglet_mois, {
                            val a = com.rachk02.pilulier.domaine.agendaIcs(p, etat.traitement.map { it.med },
                                { id -> etat.traitement.firstOrNull { it.med.id == id }?.plans.orEmpty() }, { contexte.getString(it.unite) })
                            if (a.evenements == 0) vm.annoncer(Message(R.string.reg_agenda_vide))
                            else {
                                val dossier = java.io.File(contexte.cacheDir, "export").apply { mkdirs() }
                                val f = java.io.File(dossier, "traitement-" + p.nom.filter { it.isLetterOrDigit() }.ifEmpty { "carnet" } + ".ics")
                                f.writeText(a.texte, Charsets.UTF_8)
                                if (!com.rachk02.pilulier.ui.suivi.Envois.ouvrirFichier(contexte, f, "text/calendar", contexte.getString(R.string.reg_agenda)))
                                    vm.annoncer(Message(R.string.suivi_rien_ouvert))
                            }
                        })
                    Filet()
                }
                LigneReglage(stringResource(R.string.reg_exemples), stringResource(R.string.reg_exemples_detail),
                    R.drawable.ic_rafraichir, { confirmerExemples = true })
                Filet()
                LigneReglage(stringResource(R.string.reg_effacer), stringResource(R.string.reg_effacer_detail),
                    R.drawable.ic_supprimer, { confirmerEffacer = true })
            }
        }
        if (g == Groupe.A_PROPOS) item {
            Section(stringResource(R.string.reg_a_propos)) {
                LigneReglage(stringResource(R.string.reg_confidentialite), stringResource(R.string.reg_confidentialite_detail), R.drawable.ic_bouclier)
                Filet()
                /* La source et sa date, que les conditions de réutilisation de la base demandent de citer. */
                majRepertoire?.let {
                    LigneReglage(stringResource(R.string.reg_repertoire), stringResource(R.string.reg_repertoire_detail, it), R.drawable.ic_boite)
                    Filet()
                }
                /* Les autres pays de la même base : chacun sa source, sa licence et sa date ; pour la Belgique,
                   aussi la version, la mention « non officielle » et les logos qu'exige son contrat. */
                sourcesPays.forEach { (code, infos) ->
                    LigneReglage(com.rachk02.pilulier.domaine.nomDuPays(code),
                        stringResource(R.string.reg_repertoire_pays, com.rachk02.pilulier.ui.traitement.sourceDe(infos),
                            infos["maj"].orEmpty(), infos["licence"].orEmpty()), R.drawable.ic_boite)
                    com.rachk02.pilulier.ui.traitement.MentionsLicence(infos,
                        androidx.compose.ui.Modifier.padding(start = Planche.marge, end = Planche.marge, bottom = 12.dp))
                    Filet()
                }
                LigneReglage(stringResource(R.string.reg_version), icone = R.drawable.ic_info) { Valeur(version) }
                Filet()
                SectionMiseAJour(vm)
            }
        }
        if (g == null || g == Groupe.A_PROPOS) item {
            Text(stringResource(R.string.pl_avertissement), style = MaterialTheme.typography.bodySmall,
                color = LocalCouleursStatut.current.repere, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        }
    }

    when (choix) {
        Choix.THEME -> FeuilleChoix(stringResource(R.string.reg_theme), listOf(
            Option(ChoixTheme.AUTO, stringResource(R.string.reg_theme_auto), stringResource(R.string.reg_theme_auto_detail)),
            Option(ChoixTheme.CLAIR, stringResource(R.string.reg_theme_clair), stringResource(R.string.reg_theme_clair_detail)),
            Option(ChoixTheme.SOMBRE, stringResource(R.string.reg_theme_sombre), stringResource(R.string.reg_theme_sombre_detail)),
        ), r.theme, { vm.regler(Reglages.THEME, it.name) }, { choix = null })
        Choix.TAILLE -> FeuilleChoix(stringResource(R.string.reg_taille), listOf(
            Option(TailleTexte.NORMALE, stringResource(R.string.reg_taille_normale)),
            Option(TailleTexte.GRANDE, stringResource(R.string.reg_taille_grande), stringResource(R.string.reg_taille_grande_detail)),
            Option(TailleTexte.TRES_GRANDE, stringResource(R.string.reg_taille_tres_grande)),
        ), r.taille, { vm.regler(Reglages.TAILLE, it.name) }, { choix = null })
        Choix.FENETRE -> FeuilleChoix(stringResource(R.string.reg_fenetre),
            listOf(30L, 60L, 90L, 120L, 180L).map { Option(it, stringResource(R.string.reg_minutes, it.toInt())) },
            r.fenetreMinutes, { vm.regler(Reglages.FENETRE, it.toString()) }, { choix = null })
        Choix.DEBIT -> FeuilleChoix(stringResource(R.string.voix_debit),
            DEBITS.map { Option(it, stringResource(libelleDebit(it))) },
            DEBITS.minBy { kotlin.math.abs(it - r.debitVoix) }, { vm.regler(Reglages.DEBIT_VOIX, it.toString()) }, { choix = null })
        Choix.DEVISE -> FeuilleChoix(stringResource(R.string.reg_devise),
            DEVISES.map { Option(it.code, it.nom, "${it.libelle} · ${it.code}") }, r.devise, { apres ->
                if (apres != r.devise) portee.launch {
                    val prix = vm.prixDuDossier()
                    val t = taux(r.devise, apres)
                    /* Rien à convertir : l'étiquette change et on n'ennuie personne. */
                    if (prix.isEmpty() || t == null) vm.changerDevise(apres, null, direLeResultat = false)
                    else conversion = Conversion(r.devise, apres, prix, t)
                }
            }, { choix = null })
        null -> Unit
    }
    if (sonnerie) FeuilleSonnerie { sonnerie = false }
    conversion?.let { cv ->
        FeuilleConversion(cv, convertir = { vm.changerDevise(cv.apres, it) }, garder = { vm.changerDevise(cv.apres, null) },
            fermer = { conversion = null })
    }

    if (consignes) {
        Feuille(stringResource(R.string.reg_consignes_titre), rememberModalBottomSheetState(skipPartiallyExpanded = true),
            { consignes = false }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Planche.marge),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CONSIGNES_GENERALES.forEach { Bandeau(it, null, icone = R.drawable.ic_info) }
                Text(stringResource(R.string.reg_consignes_pied), style = MaterialTheme.typography.bodySmall,
                    color = LocalCouleursStatut.current.repere, modifier = Modifier.padding(bottom = 16.dp))
            }
        }
    }
    if (urgence) com.rachk02.pilulier.ui.suivi.FeuilleUrgence(etat, vm, { ouvrirProfil(etat.profil?.id) }) { urgence = false }
    if (confirmerExemples) Confirmation(
        stringResource(R.string.reg_exemples_titre),
        etat.profil?.let { stringResource(R.string.reg_exemples_message, de(it.nom)) } ?: stringResource(R.string.reg_exemples_message_vide),
        stringResource(R.string.charger), confirmer = { vm.chargerExemples(); confirmerExemples = false },
        annuler = { confirmerExemples = false },
    )
    if (confirmerEffacer) Confirmation(
        stringResource(R.string.reg_effacer) + " ?", stringResource(R.string.reg_effacer_message),
        stringResource(R.string.reg_effacer), danger = true,
        confirmer = { vm.toutEffacer(); confirmerEffacer = false }, annuler = { confirmerEffacer = false },
    )
    if (sauvegarde) FeuilleSauvegarde(
        fermer = { sauvegarde = false },
        chiffrer = { mdp ->
            mdpEnAttente = mdp; modeSauvegarde = "chiffree"; sauvegarde = false
            com.rachk02.pilulier.verrou.Verrou.accompagner(contexte); ecrire.launch("pilulier-sauvegarde-${LocalDate.now()}.json")
        },
        enClair = {
            mdpEnAttente = null; modeSauvegarde = "clair"; sauvegarde = false
            com.rachk02.pilulier.verrou.Verrou.accompagner(contexte); ecrire.launch("pilulier-sauvegarde-${LocalDate.now()}.json")
        },
    )
    aDechiffrer?.let { texte ->
        FeuilleMotDePasse(fermer = { aDechiffrer = null }) { mdp ->
            try {
                val clair = withContext(Dispatchers.Default) { Chiffrement.dechiffrer(texte, mdp) }
                aDechiffrer = null; aRestaurer = clair; null
            } catch (e: com.rachk02.pilulier.donnees.SauvegardeIllisible) {
                e.message
            } finally {
                mdp.fill('\u0000')
            }
        }
    }
    aRestaurer?.let { texte ->
        Confirmation(
            stringResource(R.string.reg_restaurer_titre), stringResource(R.string.reg_restaurer_message),
            stringResource(R.string.reg_restaurer), danger = true,
            confirmer = {
                aRestaurer = null
                portee.launch { vm.restaurer(texte)?.let { raison -> vm.annoncer(Message(texteLibre = raison)) } }
            },
            annuler = { aRestaurer = null },
        )
    }
}

/* Le nom et le numéro s'écrivent quand on quitte le champ, pas à chaque lettre. */
@Composable
private fun SectionProche(r: Reglages, vm: PilulierViewModel, allerAuSuivi: () -> Unit) {
    var nom by remember(r.procheNom) { mutableStateOf(r.procheNom) }
    var tel by remember(r.procheTel) { mutableStateOf(r.procheTel) }
    Section(stringResource(R.string.reg_proche)) {
        Column(Modifier.padding(Planche.marge), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(nom, { nom = it }, Modifier.fillMaxWidth().perteDeFocus { vm.regler(Reglages.PROCHE_NOM, nom.trim()) },
                label = { Text(stringResource(R.string.reg_proche_nom)) }, singleLine = true)
            OutlinedTextField(tel, { tel = it.filter { c -> c.isDigit() } },
                Modifier.fillMaxWidth().perteDeFocus { vm.regler(Reglages.PROCHE_TEL, tel) },
                label = { Text(stringResource(R.string.reg_proche_tel)) }, singleLine = true,
                supportingText = { Text(stringResource(R.string.reg_proche_tel_aide)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        }
        Filet()
        LigneReglage(stringResource(R.string.reg_envoyer_bulletin), icone = R.drawable.ic_partager, surClic = allerAuSuivi)
    }
}

@Composable
private fun Modifier.perteDeFocus(enregistrer: () -> Unit): Modifier {
    val avait = remember { booleanArrayOf(false) }
    return this.onFocusChanged { f ->
        if (avait[0] && !f.isFocused) enregistrer()
        avait[0] = f.isFocused
    }
}

@Composable
private fun libelleTheme(t: ChoixTheme) = stringResource(when (t) {
    ChoixTheme.AUTO -> R.string.reg_theme_auto
    ChoixTheme.CLAIR -> R.string.reg_theme_clair
    ChoixTheme.SOMBRE -> R.string.reg_theme_sombre
})

@Composable
private fun libelleTaille(t: TailleTexte) = stringResource(when (t) {
    TailleTexte.NORMALE -> R.string.reg_taille_normale
    TailleTexte.GRANDE -> R.string.reg_taille_grande
    TailleTexte.TRES_GRANDE -> R.string.reg_taille_tres_grande
})
