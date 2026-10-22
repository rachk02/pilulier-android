package com.rachk02.pilulier.domaine

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.rachk02.pilulier.R
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/* Les catalogues de l'ancien Pilulier (schema.js : FORMS, FOOD_RULES). Le texte vit dans strings.xml. */

enum class Forme(@StringRes val libelle: Int, @StringRes val unite: Int, @DrawableRes val icone: Int) {
    COMPRIME(R.string.forme_comprime, R.string.unite_comprime, R.drawable.ic_comprime),
    GELULE(R.string.forme_gelule, R.string.unite_gelule, R.drawable.ic_gelule),
    SIROP(R.string.forme_sirop, R.string.unite_sirop, R.drawable.ic_goutte),
    GOUTTES(R.string.forme_gouttes, R.string.unite_gouttes, R.drawable.ic_goutte),
    INJECTION(R.string.forme_injection, R.string.unite_injection, R.drawable.ic_seringue),
    INHALATEUR(R.string.forme_inhalateur, R.string.unite_inhalateur, R.drawable.ic_inhalateur),
    PATCH(R.string.forme_patch, R.string.unite_patch, R.drawable.ic_patch),
    SACHET(R.string.forme_sachet, R.string.unite_sachet, R.drawable.ic_boite),
    SUPPOSITOIRE(R.string.forme_suppositoire, R.string.unite_suppositoire, R.drawable.ic_gelule),
    CREME(R.string.forme_creme, R.string.unite_creme, R.drawable.ic_boite),
}

enum class Repas(@StringRes val libelle: Int) {
    PEU_IMPORTE(R.string.repas_peu_importe),
    AVANT(R.string.repas_avant),
    PENDANT(R.string.repas_pendant),
    APRES(R.string.repas_apres),
    A_JEUN(R.string.repas_a_jeun),
}

enum class TypePlan(@StringRes val libelle: Int) {
    QUOTIDIEN(R.string.plan_quotidien),
    CERTAINS_JOURS(R.string.plan_certains_jours),
    INTERVALLE(R.string.plan_intervalle),
    CYCLE(R.string.plan_cycle),
    /** « Si besoin » : aucune occurrence programmée, donc aucun rappel. */
    SI_BESOIN(R.string.plan_si_besoin),
}

/** Ce qui est écrit en base. « À venir », « c'est l'heure » et « en retard » se calculent. */
enum class StatutEnregistre { PRIS, SAUTE }

/** Une heure de prise et sa dose, en unités de la forme (0,5 = un demi-comprimé). */
data class Horaire(val heure: LocalTime, val dose: Double) {
    val texte: String get() = heure.format(HH_MM)
}

val HH_MM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/* Les constantes relevées (suivi.js, KINDS) et la précision avec laquelle on les écrit : une balance
   dit 74,3 kg, jamais 74,28599973136235. */
/* [mot] est le nom court, écrit tel quel dans le bilan envoyé au proche. [plausible] borne la première
   valeur : au-delà, c'est une faute de frappe (« 1300 » pour 130), pas une mesure. La glycémie est
   gardée en g/L ; l'écran peut l'écrire en mmol/L. */
enum class TypeMesure(
    @StringRes val libelle: Int, val unite: String, val decimales: Int, val champs: Int, val mot: String,
    val plausible: ClosedFloatingPointRange<Double>,
) {
    TENSION(R.string.mesure_tension, "mmHg", 0, 3, "tension", 40.0..300.0),
    POULS(R.string.mesure_pouls, "bpm", 0, 1, "pouls", 20.0..250.0),
    SATURATION(R.string.mesure_saturation, "%", 0, 1, "saturation", 50.0..100.0),
    TEMPERATURE(R.string.mesure_temperature, "°C", 1, 1, "température", 30.0..45.0),
    RESPIRATION(R.string.mesure_respiration, "/min", 0, 1, "respiration", 4.0..70.0),
    GLYCEMIE(R.string.mesure_glycemie, "g/L", 2, 1, "glycémie", 0.2..6.0),
    DOULEUR(R.string.mesure_douleur, "/10", 0, 1, "douleur", 0.0..10.0),
    POIDS(R.string.mesure_poids, "kg", 1, 1, "poids", 1.0..350.0),
    TAILLE(R.string.mesure_taille, "cm", 0, 1, "taille", 40.0..230.0),
}
