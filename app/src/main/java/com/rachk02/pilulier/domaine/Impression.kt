package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import com.rachk02.pilulier.donnees.Mesure
import com.rachk02.pilulier.donnees.Plan
import com.rachk02.pilulier.donnees.Profil
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * Le contenu des deux pages imprimées (urgence.js et buildReport de l'ancien), séparé du dessin : on peut
 * le vérifier sans imprimante, et le dessin ne fait que poser ce qui est ici.
 */

val DATE_NUM: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val DATE_COURTE: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", LANGUE)

fun age(naissance: LocalDate?, aujourdhui: LocalDate): Int? =
    naissance?.let { Period.between(it, aujourdhui).years }?.takeIf { it in 0..130 }

/** Les allergies telles qu'un secouriste doit les lire : jamais « aucune » pour un champ simplement vide. */
fun allergiesLues(p: Profil): String = when {
    p.allergies.isNotBlank() -> p.allergies.trim()
    p.aucuneAllergie -> "Aucune connue"
    else -> "Non renseignées"
}

/** Les heures d'un traitement : « 08:00 1 gél. · 20:00 1 gél. », ou « si besoin ». */
fun horairesDits(plans: List<Plan>, unite: String, separateur: String = " · ", avecUnite: Boolean = true): String =
    plans.flatMap { it.horaires }.sortedBy { it.heure }
        .joinToString(separateur) { "${it.texte} ${formatDose(it.dose)}${if (avecUnite) " $unite" else ""}" }
        .ifEmpty { "si besoin" }

/* --------------------------------------------------------- LA FICHE */

/** Retire les accents en gardant la casse : « Non renseignées » devient « Non renseignees ». */
private fun sansDiacritiques(t: String) =
    java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/**
 * Le texte du QR (bulletin.js, emergencyText) : lisible par n'importe quel téléphone, sans application et
 * sans réseau. Sans accents ni tiret cadratin, comme l'ancien : il doit passer par tous les lecteurs.
 */
fun texteUrgence(p: Profil, meds: List<Medicament>, plansDe: (Long) -> List<Plan>, unite: (Forme) -> String,
                 aujourdhui: LocalDate): String {
    val l = mutableListOf("FICHE URGENCE / EMERGENCY")
    val ident = listOfNotNull(p.nom, age(p.naissance, aujourdhui)?.let { "$it ans" }, p.sexe.ifBlank { null })
    l += ident.joinToString(", ")
    if (p.groupeSanguin.isNotBlank()) l += "Groupe sanguin: ${p.groupeSanguin}"
    if (p.pathologies.isNotBlank()) l += "Pathologies: ${p.pathologies.trim()}"
    l += "Allergies: ${sansDiacritiques(allergiesLues(p))}"
    l += "TRAITEMENT EN COURS:"
    for (m in meds.filter { !it.archive }) {
        l += "- ${m.nom} ${m.dosage} ${horairesDits(plansDe(m.id), unite(m.forme), " ", avecUnite = false)}"
            .replace(Regex("\\s+"), " ").trim()
    }
    if (p.medecinNom.isNotBlank()) l += "Medecin: ${p.medecinNom} ${p.medecinTelephone}".trim()
    if (p.urgenceNom.isNotBlank()) l += "Prevenir: ${p.urgenceNom} ${p.urgenceTelephone}".trim()
    return l.joinToString("\n")
}

data class LigneFiche(val libelle: String, val valeur: String, val forte: Boolean = false)
data class TraitementFiche(val nom: String, val horaires: String)

data class FicheUrgence(
    val nom: String,
    val identite: String,
    val date: String,
    val avant: List<LigneFiche>,
    val traitement: List<TraitementFiche>,
    val apres: List<LigneFiche>,
    val manquants: List<String>,
    val texteQr: String,
)

fun ficheUrgence(p: Profil, meds: List<Medicament>, plansDe: (Long) -> List<Plan>, unite: (Forme) -> String,
                 aujourdhui: LocalDate): FicheUrgence {
    val identite = listOfNotNull(
        age(p.naissance, aujourdhui)?.let { "$it ans" },
        when (p.sexe) { "M" -> "Homme"; "F" -> "Femme"; else -> null },
        p.groupeSanguin.ifBlank { null }?.let { "Groupe $it" },
        p.poidsKg?.let { "${nombreMesure(it, 1)} kg" },
    ).joinToString(" · ")
    val avant = listOfNotNull(
        p.pathologies.ifBlank { null }?.let { LigneFiche("Pathologies", it.trim()) },
        LigneFiche("Allergies", allergiesLues(p), forte = p.allergies.isNotBlank()),
    )
    val apres = listOfNotNull(
        listOf(p.medecinNom, p.medecinTelephone).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null }
            ?.let { LigneFiche("Médecin", it) },
        listOf(p.pharmacieNom, p.pharmacieTelephone).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null }
            ?.let { LigneFiche("Pharmacie", it) },
        listOf(p.urgenceNom, p.urgenceTelephone).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null }
            ?.let { LigneFiche("Prévenir", it, forte = true) },
    )
    val manquants = listOfNotNull(
        "groupe sanguin".takeIf { p.groupeSanguin.isBlank() },
        "allergies".takeIf { p.allergies.isBlank() && !p.aucuneAllergie },
        "personne à prévenir".takeIf { p.urgenceTelephone.isBlank() },
    )
    return FicheUrgence(
        nom = p.nom, identite = identite, date = aujourdhui.format(DATE_NUM), avant = avant,
        traitement = meds.filter { !it.archive }.map {
            TraitementFiche("${it.nom} ${it.dosage}".trim(), horairesDits(plansDe(it.id), unite(it.forme)))
        },
        apres = apres, manquants = manquants,
        texteQr = texteUrgence(p, meds, plansDe, unite, aujourdhui),
    )
}

/* -------------------------------------------------------- LE RAPPORT */

data class LigneTraitementRapport(val nom: String, val dosage: String, val horaires: String, val consigne: String, val depuis: String)
data class JourRapport(val libelle: String, val statuts: List<Statut>)
data class MesureRapport(val date: String, val mesure: String, val valeur: String, val note: String)

data class Rapport(
    val patient: String,
    val naissance: String,
    val editeLe: String,
    val periode: String,
    val sousTitres: List<String>,
    val observance: Observance,
    val serie: Int,
    val traitement: List<LigneTraitementRapport>,
    val jours: List<JourRapport>,
    val mesures: List<MesureRapport>,
    val pied: String,
)

const val PIED_RAPPORT = "Document établi par Pilulier à partir des saisies de l’aidant. " +
    "Il ne remplace pas l’ordonnance : à vérifier avec le médecin ou le pharmacien."

/**
 * Le rapport pour le médecin : l'observance sur trente jours, le traitement, les sept derniers jours prise
 * par prise, et les constantes des soixante derniers jours (trente au plus).
 */
fun rapport(
    p: Profil, meds: List<Medicament>, plansDe: (Long) -> List<Plan>, dosesDe: (LocalDate) -> List<Dose>,
    mesures: List<Mesure>, serie: Int, repas: (Repas) -> String, libelleMesure: (TypeMesure) -> String,
    aujourdhui: LocalDate, zone: ZoneId = ZoneId.systemDefault(),
): Rapport {
    val sous = listOfNotNull(
        p.medecinNom.ifBlank { null }?.let { "Médecin : $it${if (p.medecinTelephone.isNotBlank()) " · ${p.medecinTelephone}" else ""}" },
        p.pathologies.ifBlank { null },
    )
    val traitement = meds.filter { !it.archive }.map { m ->
        LigneTraitementRapport(
            m.nom, m.dosage,
            plansDe(m.id).flatMap { it.horaires }.sortedBy { it.heure }.joinToString("  ") { "${it.texte} (${formatDose(it.dose)})" }
                .ifEmpty { "si besoin" },
            listOfNotNull(repas(m.repas).takeIf { m.repas != Repas.PEU_IMPORTE }, m.consignes.ifBlank { null }).joinToString(" · "),
            m.debut?.format(DATE_NUM) ?: "",
        )
    }
    val jours = (6 downTo 0).mapNotNull { i ->
        val d = aujourdhui.minusDays(i.toLong())
        dosesDe(d).takeIf { it.isNotEmpty() }?.let { l -> JourRapport(d.format(DATE_COURTE), l.map { it.statut }) }
    }
    val depuis = aujourdhui.minusDays(59).atStartOfDay(zone).toInstant().toEpochMilli()
    val lignesMesures = mesures.filter { it.le >= depuis }.sortedByDescending { it.le }.take(30).map {
        MesureRapport(Instant.ofEpochMilli(it.le).atZone(zone).toLocalDate().format(DATE_NUM), libelleMesure(it.type),
            formatMesure(it), it.note)
    }
    return Rapport(
        patient = p.nom, naissance = p.naissance?.format(DATE_NUM) ?: "-", editeLe = aujourdhui.format(DATE_NUM),
        periode = "30 jours", sousTitres = sous, observance = observance(aujourdhui, 30, dosesDe), serie = serie,
        traitement = traitement, jours = jours, mesures = lignesMesures, pied = PIED_RAPPORT,
    )
}
