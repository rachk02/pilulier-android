package com.rachk02.pilulier.ui.suivi

import com.rachk02.pilulier.domaine.de
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.rachk02.pilulier.R
import com.rachk02.pilulier.domaine.DRAPEAUX_ROUGES
import com.rachk02.pilulier.domaine.Dossier
import com.rachk02.pilulier.domaine.SymptomeConnu
import com.rachk02.pilulier.domaine.Corpulence
import com.rachk02.pilulier.domaine.TypeMesure
import com.rachk02.pilulier.domaine.corpulence
import com.rachk02.pilulier.domaine.depassements
import com.rachk02.pilulier.domaine.imc
import com.rachk02.pilulier.domaine.nombreMesure
import com.rachk02.pilulier.domaine.tableauConstantes
import com.rachk02.pilulier.domaine.uniteAffichee
import com.rachk02.pilulier.domaine.versAffichage
import com.rachk02.pilulier.ui.Bandeau
import com.rachk02.pilulier.domaine.bilanDeLaSemaine
import com.rachk02.pilulier.domaine.bulletinDuJour
import com.rachk02.pilulier.domaine.dateCourte
import com.rachk02.pilulier.domaine.texteAxe
import com.rachk02.pilulier.domaine.formatDose
import com.rachk02.pilulier.domaine.formatMesure
import com.rachk02.pilulier.domaine.libelleSymptome
import com.rachk02.pilulier.domaine.suspects
import com.rachk02.pilulier.donnees.Mesure
import com.rachk02.pilulier.ui.BoutonPrincipal
import com.rachk02.pilulier.ui.BoutonSecondaire
import com.rachk02.pilulier.ui.Choix
import com.rachk02.pilulier.ui.Confirmation
import com.rachk02.pilulier.ui.EtatApp
import com.rachk02.pilulier.ui.Filet
import com.rachk02.pilulier.ui.LigneReglage
import com.rachk02.pilulier.ui.MicroLibelle
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.Valeur
import com.rachk02.pilulier.ui.cadre
import com.rachk02.pilulier.ui.capitales
import com.rachk02.pilulier.ui.espace
import com.rachk02.pilulier.ui.theme.LocalCouleursStatut
import com.rachk02.pilulier.ui.theme.Planche
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/* L'onglet Suivi (suivi.js) : l'observance dans le temps, les constantes, le ressenti, le stock, et les
   nouvelles à donner. Le rapport du médecin et la fiche d'urgence viendront avec l'impression. */

private sealed interface Feuille {
    data object Releve : Feuille
    data object Transmissions : Feuille
    data object Seuils : Feuille
    data class Ressenti(val s: SymptomeConnu) : Feuille
    data object TousRessentis : Feuille
    data object Historique : Feuille
    data object Pharmacie : Feuille
    data class Bulletin(val texte: String) : Feuille
    data object Urgence : Feuille
}

private fun jourDe(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EcranSuivi(etat: EtatApp, vm: PilulierViewModel, padding: PaddingValues, ouvrirProfil: () -> Unit = {}) {
    val profil = etat.profil ?: return
    val s = etat.suivi
    val o = s.observance
    val contexte = LocalContext.current
    val repere = LocalCouleursStatut.current.repere
    var feuille by remember { mutableStateOf<Feuille?>(null) }
    var aSupprimer by remember { mutableStateOf<Mesure?>(null) }
    val meds = etat.traitement.map { it.med }
    val dossier = Dossier(profil, etat.maintenant.toLocalDate(), etat.dosesDe, { contexte.getString(it.unite) },
        etat.symptomes, etat.mesures, s.stocks, etat.serie)

    LazyColumn(
        contentPadding = PaddingValues(
            start = Planche.marge, end = Planche.marge, top = padding.calculateTopPadding() + Planche.marge,
            bottom = padding.calculateBottomPadding() + 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(Planche.espace),
    ) {
        /* ------------------------------------------------------ OBSERVANCE */
        item {
            val periode = stringResource(R.string.suivi_n_jours, s.periode)
            /* Tant que rien n'est jugé, un « - » en grand ne dit rien : on compte ce qui est prévu. */
            CarteGraphique(
                stringResource(R.string.suivi_observance), periode,
                valeur = o.taux?.let { "$it%" } ?: s.prevues.toString(),
                unite = stringResource(if (o.taux == null) R.string.suivi_prises_prevues else R.string.suivi_des_prises),
                gauche = stringResource(R.string.suivi_une_gelule),
                droite = when {
                    o.total == 0 -> stringResource(R.string.suivi_rien_juge)
                    o.oubliees > 0 -> pluralStringResource(R.plurals.suivi_oubliees, o.oubliees, o.oubliees)
                    else -> stringResource(R.string.suivi_rien_oublie)
                },
            ) {
                Gelules(s.serie, stringResource(R.string.suivi_gelules_desc, s.periode,
                    s.serie.joinToString(", ") { j -> j.taux?.let { "$it%" } ?: "-" }))
                /* Les deux bouts de la série : sans eux, on ne sait pas quelle gélule est aujourd'hui. */
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    s.serie.firstOrNull()?.let { MicroLibelle(dateCourte(it.date).substringBeforeLast(' ')) }
                    MicroLibelle(stringResource(R.string.jour_aujourdhui))
                }
                LegendeDessin {
                    Legende({ EchantillonGelule(0) }, stringResource(R.string.suivi_leg_pris))
                    Legende({ EchantillonGelule(1) }, stringResource(R.string.suivi_leg_prevu))
                    Legende({ EchantillonGelule(2) }, stringResource(R.string.suivi_leg_rien))
                }
            }
        }
        item {
            CarteGraphique(
                stringResource(R.string.suivi_repartition), stringResource(R.string.suivi_n_jours, s.periode),
                droite = if (o.total > 0) stringResource(R.string.suivi_jugees, o.total) else stringResource(R.string.suivi_rien_juge),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    AnneauFendu(o.prises, o.oubliees, o.sautees, stringResource(R.string.suivi_anneau_desc, o.prises, o.oubliees, o.sautees))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        /* Chaque compte porte sa matière : c'est la légende de l'anneau. */
                        Compte(o.prises, stringResource(R.string.suivi_validees), 0)
                        Compte(o.oubliees, stringResource(R.string.suivi_oubliees_mot), 1)
                        Compte(o.sautees, stringResource(R.string.suivi_sautees_mot), 2)
                    }
                }
            }
        }
        /* Deux carnets à 100 % ne se ressemblent pas : l'un prend à l'heure, l'autre trois heures après. */
        if (s.ecarts.size >= 3) item {
            val median = s.ecarts.map { it.minutes }.sorted()[s.ecarts.size / 2]
            val texte = (if (median > 0) "+" else "") + median
            CarteGraphique(
                stringResource(R.string.suivi_ponctualite), stringResource(R.string.suivi_prises_validees_n, s.ecarts.size),
                valeur = texte, unite = stringResource(R.string.suivi_ecart_median),
                gauche = stringResource(R.string.suivi_heure_abscisse),
            ) {
                Nuage(s.ecarts.mapIndexed { i, e -> Point(e.heure, e.minutes.toDouble(), i == s.ecarts.lastIndex) },
                    5.0..24.0, -15.0..15.0, stringResource(R.string.suivi_ponctualite_desc, texte),
                    texteX = { "${it.toInt()} h" }, texteY = { (if (it > 0) "+" else "") + texteAxe(it) + " min" },
                    graduationsX = listOf(6.0, 12.0, 18.0, 24.0))
                LegendeDessin {
                    Legende({ Echantillon(1, 14.dp, leger = true) }, stringResource(R.string.suivi_leg_a_l_heure))
                    Legende({ EchantillonPoint(false) }, stringResource(R.string.suivi_leg_prise))
                    Legende({ EchantillonPoint(true) }, stringResource(R.string.suivi_leg_derniere))
                }
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 14, 30, 90).forEach { n -> Choix(s.periode == n, stringResource(R.string.suivi_n_jours, n)) { vm.changerPeriode(n) } }
            }
        }

        /* ----------------------------------------------- PAR MÉDICAMENT */
        if (s.parMedicament.isNotEmpty()) item {
            Titre(stringResource(R.string.suivi_par_medicament))
            Column(Modifier.fillMaxWidth().cadre()) {
                s.parMedicament.forEachIndexed { i, x ->
                    if (i > 0) Filet()
                    LigneReglage(x.med.nom, stringResource(R.string.suivi_prises_sur, x.prises, x.total), x.med.forme.icone) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Jauge(x.taux / 100f, when {
                                x.taux >= 90 -> LocalCouleursStatut.current.ok
                                x.taux >= 70 -> LocalCouleursStatut.current.attention
                                else -> MaterialTheme.colorScheme.error
                            })
                            Spacer(Modifier.width(10.dp))
                            Text("${x.taux}%", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        /* ---------------------------------------------------- CONSTANTES */
        val mmol = etat.reglages.glycemieMmol
        val seuils = etat.reglages.seuils[profil.id].orEmpty()
        item {
            FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Titre(stringResource(R.string.suivi_constantes), Modifier.weight(1f).padding(end = 12.dp))
                BoutonSecondaire(stringResource(R.string.cst_seuils), { feuille = Feuille.Seuils }, icone = R.drawable.ic_alerte)
                /* Le tableau des relevés, pour le dossier du soignant : un fichier, envoyé sur un geste. */
                if (etat.mesures.isNotEmpty()) BoutonSecondaire(stringResource(R.string.cst_exporter), {
                    val texte = tableauConstantes(profil.nom, etat.mesures, { contexte.getString(it.libelle) }, mmol)
                    val dossier = java.io.File(contexte.cacheDir, "export").apply { mkdirs() }
                    val nom = "constantes-" + profil.nom.filter { it.isLetterOrDigit() }.ifEmpty { "carnet" } + ".csv"
                    val f = java.io.File(dossier, nom).apply { writeText(texte, Charsets.UTF_8) }
                    if (!Envois.partagerFichier(contexte, f, "text/csv", contexte.getString(R.string.cst_exporter_titre, de(profil.nom))))
                        vm.annoncer(com.rachk02.pilulier.ui.Message(R.string.suivi_rien_ouvert))
                }, icone = R.drawable.ic_partager)
                BoutonPrincipal(stringResource(R.string.suivi_relever), { feuille = Feuille.Releve }, icone = R.drawable.ic_ajouter)
            }
        }
        val recents = etat.mesures.take(12)
        if (recents.isEmpty()) item {
            Text(stringResource(R.string.suivi_aucun_releve), style = MaterialTheme.typography.bodyMedium, color = repere,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().cadre().padding(20.dp))
        } else {
            /* La dernière valeur de chaque grandeur ; les relevés arrivent du plus récent au plus ancien. */
            val derniers = etat.mesures.groupBy { it.type }
            val alertes = derniers.mapNotNull { (t, l) -> depassements(l.first(), seuils[t]).takeIf { it.isNotEmpty() }?.let { l.first() to it } }
            if (alertes.isNotEmpty()) item {
                Bandeau(stringResource(R.string.cst_bandeau_titre),
                    alertes.map { (m, ds) -> "${formatMesure(m, mmol)} · " + ds.map { phraseDepassement(m.type, it, mmol) }.joinToString(", ") }
                        .joinToString("\n"),
                    grave = true, icone = R.drawable.ic_alerte)
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    derniers.forEach { (type, l) ->
                        val hors = depassements(l.first(), seuils[type]).isNotEmpty()
                        Column(Modifier.cadre(if (hors) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline).padding(14.dp)) {
                            Text(formatMesure(l.first(), mmol), style = MaterialTheme.typography.titleLarge,
                                color = if (hors) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                            MicroLibelle("${stringResource(type.libelle)} · ${dateCourte(jourDe(l.first().le))}")
                            val fil = l.take(12).reversed().map { it.v1 }
                            if (fil.size >= 2) Fil(fil, Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
            /* L'IMC, s'il y a un poids et une taille relevés. */
            val indice = imc(derniers[TypeMesure.POIDS]?.first()?.v1, derniers[TypeMesure.TAILLE]?.first()?.v1)
            if (indice != null) item {
                CarteGraphique(stringResource(R.string.cst_imc), stringResource(when (corpulence(indice)) {
                    Corpulence.MAIGREUR -> R.string.cst_maigreur
                    Corpulence.NORMALE -> R.string.cst_normale
                    Corpulence.SURPOIDS -> R.string.cst_surpoids
                    Corpulence.OBESITE -> R.string.cst_obesite
                }), valeur = nombreMesure(indice, 1), unite = "kg/m²", gauche = stringResource(R.string.cst_imc_detail)) {}
            }
            /* Moins de trois relevés, pas de courbe : elle ferait croire à une tendance. */
            val tension = etat.mesures.filter { it.type == TypeMesure.TENSION }.take(14).reversed()
            if (tension.size >= 3) {
                val basses = tension.mapNotNull { it.v2 }
                val st = seuils[TypeMesure.TENSION]
                item {
                    val der = tension.last()
                    CarteGraphique(
                        stringResource(R.string.suivi_tension), stringResource(R.string.suivi_releves, tension.size),
                        valeur = formatMesure(der).substringBefore(" ·"), unite = "mmHg",
                        gauche = stringResource(if (basses.size == tension.size) R.string.suivi_haute_basse else R.string.suivi_systolique),
                        droite = stringResource(R.string.suivi_depuis, dateCourte(jourDe(tension.first().le))),
                    ) {
                        val limitesT = listOfNotNull(st?.haut, st?.bas, st?.haut2, st?.bas2)
                        Courbe(if (basses.size == tension.size) listOf(tension.map { it.v1 }, basses) else listOf(tension.map { it.v1 }),
                            stringResource(R.string.suivi_tension_desc, tension.size, formatMesure(der)),
                            limites = limitesT)
                        LegendeCourbe(limitesT.isNotEmpty())
                    }
                }
                if (basses.size >= 3) item {
                    val couples = tension.filter { it.v2 != null }
                    CarteGraphique(
                        stringResource(R.string.suivi_haute_basse), stringResource(R.string.suivi_un_point),
                        gauche = stringResource(R.string.suivi_axes_tension),
                    ) {
                        Nuage(couples.mapIndexed { i, m -> Point(m.v1, m.v2!!, i == couples.lastIndex) },
                            100.0..140.0, 60.0..90.0, stringResource(R.string.suivi_tension_desc, couples.size, formatMesure(couples.last())),
                            hauteur = 200.dp)
                        LegendeDessin {
                            Legende({ Echantillon(1, 14.dp, leger = true) }, stringResource(R.string.suivi_leg_zone))
                            Legende({ EchantillonPoint(false) }, stringResource(R.string.suivi_leg_releve))
                            Legende({ EchantillonPoint(true) }, stringResource(R.string.suivi_leg_dernier))
                        }
                    }
                }
            }
            /* Les autres constantes : une courbe chacune, les seuils fixés tracés en pointillés. */
            for ((type, l) in derniers) {
                if (type == TypeMesure.TENSION || type == TypeMesure.TAILLE) continue
                val serie = l.take(14).reversed()
                if (serie.size < 3) continue
                item(key = "courbe-" + type.name) {
                    val s = seuils[type]
                    val der = serie.last()
                    CarteGraphique(
                        stringResource(type.libelle), stringResource(R.string.cst_releves_n, serie.size),
                        valeur = formatMesure(der, mmol).substringBeforeLast(' ').takeIf { type != TypeMesure.DOULEUR } ?: formatMesure(der),
                        unite = if (type == TypeMesure.DOULEUR) null else uniteAffichee(type, mmol),
                        droite = stringResource(R.string.suivi_depuis, dateCourte(jourDe(serie.first().le))),
                    ) {
                        val limitesC = listOfNotNull(s?.bas, s?.haut).map { versAffichage(type, it, mmol) }
                        Courbe(listOf(serie.map { versAffichage(type, it.v1, mmol) }),
                            stringResource(R.string.cst_courbe_desc, stringResource(type.libelle), serie.size, formatMesure(der, mmol)),
                            limites = limitesC)
                        LegendeCourbe(limitesC.isNotEmpty())
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().cadre()) {
                    recents.forEachIndexed { i, m ->
                        if (i > 0) Filet()
                        val hors = depassements(m, seuils[m.type]).isNotEmpty()
                        LigneReglage(formatMesure(m, mmol),
                            "${stringResource(m.type.libelle)} · ${dateCourte(jourDe(m.le))}" +
                                (if (hors) " · " + stringResource(R.string.cst_hors) else "") +
                                if (m.note.isNotBlank()) " · ${m.note}" else "",
                            when {
                                hors -> R.drawable.ic_alerte
                                m.type == TypeMesure.TENSION || m.type == TypeMesure.POULS -> R.drawable.ic_coeur
                                else -> R.drawable.ic_onglet_suivi
                            }) {
                            com.rachk02.pilulier.ui.BoutonCase(R.drawable.ic_supprimer, stringResource(R.string.supprimer), { aSupprimer = m })
                        }
                    }
                }
            }
        }

        /* ------------------------------------------------- TRANSMISSIONS */
        item {
            val notes by vm.transmissions(profil.id).collectAsState(emptyList())
            FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Titre(stringResource(R.string.trn_section), Modifier.padding(end = 12.dp))
                BoutonSecondaire(stringResource(R.string.trn_ecrire), { feuille = Feuille.Transmissions }, icone = R.drawable.ic_texte)
            }
            val derniere = notes.firstOrNull()
            Text(
                derniere?.let { "« ${it.texte} »" + (it.auteur.takeIf { a -> a.isNotBlank() }?.let { a -> " · $a" } ?: "") + " · " + dateCourte(jourDe(it.le)) }
                    ?: stringResource(R.string.trn_aucune),
                style = MaterialTheme.typography.bodyMedium,
                color = if (derniere?.important == true) MaterialTheme.colorScheme.error else repere,
                modifier = Modifier.fillMaxWidth().cadre().padding(16.dp),
            )
        }

        /* ------------------------------------------------------ RESSENTI */
        item {
            FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Titre(stringResource(R.string.suivi_ressenti), Modifier.padding(end = 12.dp))
                BoutonSecondaire(stringResource(R.string.suivi_historique), { feuille = Feuille.Historique })
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                s.surveilles.forEach { sy -> BoutonRessenti(sy.libelle, sy.cle in DRAPEAUX_ROUGES) { feuille = Feuille.Ressenti(sy) } }
                BoutonRessenti(stringResource(R.string.suivi_autre_chose), false) { feuille = Feuille.TousRessentis }
            }
            Text(stringResource(R.string.suivi_une_tape), style = MaterialTheme.typography.bodySmall, color = repere,
                modifier = Modifier.padding(top = 8.dp))
        }
        if (s.ressenti30.isNotEmpty()) item {
            Column(Modifier.fillMaxWidth().cadre()) {
                s.ressenti30.take(6).forEachIndexed { i, b ->
                    if (i > 0) Filet()
                    val qui = suspects(b.cle, meds)
                    LigneReglage(libelleSymptome(b.cle),
                        stringResource(R.string.suivi_fois, b.fois, dateCourte(jourDe(b.dernier))) +
                            if (qui.isNotEmpty()) " · " + stringResource(R.string.suivi_peut_venir, de(qui.joinToString(", ") { it.med.nom })) else "",
                        if (b.cle in DRAPEAUX_ROUGES) R.drawable.ic_alerte else R.drawable.ic_info) {
                        Text(b.fois.toString(), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }

        /* ------------------------------------------------- RENOUVELLEMENT */
        if (s.stocks.isNotEmpty()) {
            item {
                FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Titre(stringResource(R.string.suivi_stock), Modifier.padding(end = 12.dp))
                    BoutonPrincipal(stringResource(R.string.suivi_liste), { feuille = Feuille.Pharmacie }, icone = R.drawable.ic_partager)
                }
            }
            item {
                Column(Modifier.fillMaxWidth().cadre()) {
                    s.stocks.forEachIndexed { i, x ->
                        if (i > 0) Filet()
                        val unite = stringResource(x.med.forme.unite)
                        LigneReglage(x.med.nom, stringResource(R.string.suivi_stock_ligne, formatDose(x.med.stock ?: 0.0), unite, formatDose(x.parJour)),
                            if (x.urgent) R.drawable.ic_alerte else R.drawable.ic_boite) {
                            Valeur(x.restants?.let { stringResource(R.string.suivi_jours_court, it) } ?: "-")
                        }
                    }
                }
            }
        }

        /* ------------------------------------------------------ NOUVELLES */
        item {
            Titre(stringResource(R.string.suivi_nouvelles), Modifier.padding(top = 12.dp))
            Column(Modifier.fillMaxWidth().cadre().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.suivi_envoyer_a, etat.reglages.procheNom.ifBlank { stringResource(R.string.suivi_un_proche) }),
                    style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.suivi_nouvelles_detail), style = MaterialTheme.typography.bodySmall, color = repere)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BoutonSecondaire(stringResource(R.string.jour_aujourdhui), { feuille = Feuille.Bulletin(bulletinDuJour(dossier)) }, Modifier.weight(1f))
                    BoutonSecondaire(stringResource(R.string.suivi_semaine), { feuille = Feuille.Bulletin(bilanDeLaSemaine(dossier)) }, Modifier.weight(1f))
                }
            }
        }

        /* --------------------------------------------- MÉDECIN ET SECOURS */
        item {
            val portee = androidx.compose.runtime.rememberCoroutineScope()
            Column(Modifier.fillMaxWidth().cadre().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.urg_rapport_titre), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.urg_rapport_detail), style = MaterialTheme.typography.bodySmall, color = repere)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BoutonSecondaire(stringResource(R.string.urg_imprimer), { portee.launch { imprimerRapport(contexte, etat, vm) } },
                        icone = R.drawable.ic_telecharger)
                    BoutonSecondaire(stringResource(R.string.urg_titre), { feuille = Feuille.Urgence }, icone = R.drawable.ic_bouclier)
                }
            }
        }
    }

    when (val f = feuille) {
        Feuille.Releve -> FeuilleReleve(profil, etat.reglages.seuils[profil.id].orEmpty(), etat.reglages.glycemieMmol, vm) { feuille = null }
        Feuille.Transmissions -> com.rachk02.pilulier.ui.tournee.FeuilleTransmissions(profil, vm) { feuille = null }
        Feuille.Seuils -> FeuilleSeuils(profil, etat.reglages.seuils[profil.id].orEmpty(), etat.reglages.glycemieMmol, vm) { feuille = null }
        is Feuille.Ressenti -> FeuilleRessenti(f.s, profil, meds, vm) { feuille = null }
        Feuille.TousRessentis -> FeuilleTousRessentis({ feuille = Feuille.Ressenti(it) }) { feuille = null }
        Feuille.Historique -> FeuilleHistorique(etat.symptomes, vm) { feuille = null }
        Feuille.Pharmacie -> FeuillePharmacie(dossier, s.stocks, etat.reglages.devise, vm) { feuille = null }
        is Feuille.Bulletin -> FeuilleBulletin(f.texte, etat.reglages.procheTel, vm) { feuille = null }
        Feuille.Urgence -> FeuilleUrgence(etat, vm, ouvrirProfil) { feuille = null }
        null -> Unit
    }
    aSupprimer?.let { m ->
        Confirmation(stringResource(R.string.suivi_supprimer_releve),
            stringResource(R.string.suivi_supprimer_releve_detail, stringResource(m.type.libelle), formatMesure(m, etat.reglages.glycemieMmol)),
            stringResource(R.string.supprimer), danger = true,
            confirmer = { vm.supprimerMesure(m.id); aSupprimer = null }, annuler = { aSupprimer = null })
    }
}

@Composable
private fun Titre(t: String, modifier: Modifier = Modifier) =
    Text(t.capitales(), style = MaterialTheme.typography.labelLarge.espace(), modifier = modifier.padding(bottom = 4.dp))

@Composable
private fun Compte(n: Int, mot: String, matiere: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Echantillon(matiere)
        Spacer(Modifier.width(12.dp))
        Text(n.toString(), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(8.dp))
        Text(mot, style = MaterialTheme.typography.bodyLarge, color = LocalCouleursStatut.current.repere)
    }
}

/** La rangée de légende sous un dessin. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LegendeDessin(contenu: @Composable () -> Unit) {
    FlowRow(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) { contenu() }
}

/** La légende d'une courbe : le trait d'une mesure, et le pointillé d'un seuil quand il y en a un. */
@Composable
private fun LegendeCourbe(seuils: Boolean) {
    LegendeDessin {
        Legende({ EchantillonTrait(false) }, stringResource(R.string.suivi_leg_mesure))
        if (seuils) Legende({ EchantillonTrait(true) }, stringResource(R.string.suivi_leg_seuil))
    }
}

/** Une entrée de légende : l'échantillon dessiné, puis ce qu'il veut dire. */
@Composable
private fun Legende(echantillon: @Composable () -> Unit, texte: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        echantillon()
        Spacer(Modifier.width(8.dp))
        Text(texte, style = MaterialTheme.typography.bodySmall, color = LocalCouleursStatut.current.repere)
    }
}

/** Une jauge courte, remplie à proportion. */
@Composable
fun Jauge(part: Float, couleur: androidx.compose.ui.graphics.Color, largeur: androidx.compose.ui.unit.Dp = 72.dp) {
    Box(Modifier.width(largeur).height(10.dp).border(Planche.filet, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)) {
        Box(Modifier.fillMaxWidth(part.coerceIn(0f, 1f)).fillMaxHeight().background(couleur, MaterialTheme.shapes.small))
    }
}

@Composable
private fun BoutonRessenti(texte: String, rouge: Boolean, surClic: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.heightIn(min = Planche.cible).cadre(if (rouge) c.error else c.outline)
            .clickable(role = Role.Button, onClick = surClic).padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (rouge) {
                Icon(painterResource(R.drawable.ic_alerte), null, tint = c.error, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(texte, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
